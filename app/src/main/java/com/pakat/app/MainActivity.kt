package com.pakat.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.pakat.core.telephony.role.SmsRoleManager
import com.pakat.app.notif.Notifications
import com.pakat.app.role.SmsRoleUiState
import com.pakat.app.ui.AppRoot
import com.pakat.core.designsystem.theme.PAKATTheme
import com.pakat.app.appearance.AppearanceController
import com.pakat.app.appearance.wrapAppearanceLocale
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * M0 host activity.
 *
 *  - Standard SplashScreen + edge-to-edge (spec 01 §3.1)
 *  - Default SMS role gate with Granted / Denied / Later / Revoked states
 *    (spec 01 §5.1, spec 04 M0 item 3)
 *  - Re-checks the role on every resume and on ACTION_DEFAULT_SMS_PACKAGE_CHANGED
 *  - Before the role is held, only the explainer screen is shown — no provider
 *    query happens (spec 01 §5.1, spec 04 M0 item 2)
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val appearanceController by lazy {
        AppearanceController(this).also { controller ->
            controller.onLanguageChanged = { recreate() }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(wrapAppearanceLocale(newBase))
    }

    @Inject
    lateinit var smsRole: SmsRoleManager

    @Inject
    lateinit var reconciliationCoordinator: com.pakat.app.work.ReconciliationCoordinator

    @Inject
    lateinit var telephonyRepository: com.pakat.core.domain.repository.TelephonyRepository

    @Inject
    lateinit var conversationRepository: com.pakat.core.domain.repository.ConversationRepository

    @Inject
    lateinit var organisationRepository: com.pakat.core.domain.repository.ConversationOrganisationRepository

    @Inject
    lateinit var draftRepository: com.pakat.core.domain.repository.DraftRepository

    @Inject
    lateinit var simPreferencesRepository: com.pakat.core.domain.repository.SimPreferencesRepository

    @Inject
    lateinit var folderRepository: com.pakat.core.domain.repository.FolderRepository

    @Inject
    lateinit var inboxPreferencesRepository: com.pakat.core.domain.repository.InboxPreferencesRepository

    @Inject
    lateinit var trashRepository: com.pakat.core.domain.repository.TrashRepository

    @Inject
    lateinit var reactionRepository: com.pakat.core.domain.repository.ReactionRepository

    @Inject
    lateinit var scheduledMessageRepository: com.pakat.core.domain.repository.ScheduledMessageRepository

    @Inject
    lateinit var searchIndexRepository: com.pakat.core.domain.repository.SearchIndexRepository

    @Inject
    lateinit var messageAnalysisRepository: com.pakat.core.data.aicore.MessageAnalysisRepository

    @Inject
    lateinit var rulePackRepository: com.pakat.core.data.aicore.RulePackRepository

    @Inject
    lateinit var aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller

    @Inject
    lateinit var aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository

    @Inject
    lateinit var aiCoreUpdater: com.pakat.core.data.aicore.AiCoreUpdater

    @Inject
    lateinit var protectionGate: com.pakat.core.data.aicore.ProtectionGate

    @Inject
    lateinit var deviceContactsRepository: com.pakat.core.domain.repository.DeviceContactsRepository

    @Inject
    lateinit var contactProfileRepository: com.pakat.core.domain.repository.ContactProfileRepository

    @Inject
    lateinit var systemBlockService: com.pakat.core.domain.block.SystemBlockService

    @Inject
    lateinit var notificationPreferencesRepository: com.pakat.core.domain.repository.NotificationPreferencesRepository

    @Inject
    lateinit var personalProfileRepository: com.pakat.core.domain.repository.PersonalProfileRepository

    private val telephonySupported: Boolean by lazy { SmsRoleManager.isTelephonySupported(this) }

    private var roleUiState by mutableStateOf(SmsRoleUiState.UNKNOWN)

    /**
     * Notification deep link: the sender whose conversation should
     * open (set from the launch intent, consumed by AppRoot once it
     * has navigated). Null for ordinary launcher opens.
     */
    private var openConversationSender by mutableStateOf<String?>(null)

    /** Set once the role has been observed as held — used to detect REVOKED afterwards. */
    private var hasEverBeenHeld = false

    private val requestRoleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshRoleState(fromPicker = true)
        }

    /** Spec 01 §5.1: react to the system default-SMS-package-changed broadcast. */
    private val defaultSmsChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshRoleState(fromPicker = false)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openConversationSender =
            intent.getStringExtra(Notifications.EXTRA_SENDER)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        openConversationSender =
            intent?.getStringExtra(Notifications.EXTRA_SENDER)
        enableEdgeToEdge()

        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                // Settings round-trips, revocation and transfers are all covered by this.
                refreshRoleState(fromPicker = false)
            }
        })

        // Protected system broadcast (only the system can send it), hence exported
        // registration is safe (spec 01 §5.1).
        ContextCompat.registerReceiver(
            this,
            defaultSmsChangedReceiver,
            IntentFilter(ACTION_DEFAULT_SMS_PACKAGE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )

        setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * appearanceController.fontScale,
                ),
            ) {
            PAKATTheme(fontFamily = appearanceController.fontFamily) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppRoot(
                        appearance = appearanceController,
                        state = roleUiState,
                        telephonySupported = telephonySupported,
                        telephonyRepository = telephonyRepository,
                        conversationRepository = conversationRepository,
                        organisationRepository = organisationRepository,
                        draftRepository = draftRepository,
                        simPreferencesRepository = simPreferencesRepository,
                        folderRepository = folderRepository,
                        inboxPreferencesRepository = inboxPreferencesRepository,
                        trashRepository = trashRepository,
                        reactionRepository = reactionRepository,
                        scheduledMessageRepository = scheduledMessageRepository,
                        messageAnalysisRepository = messageAnalysisRepository,
                        rulePackRepository = rulePackRepository,
                        aiCoreInstaller = aiCoreInstaller,
                        aiCoreSettingsRepository = aiCoreSettingsRepository,
                        aiCoreUpdater = aiCoreUpdater,
                        protectionGate = protectionGate,
                        personalProfileRepository = personalProfileRepository,
                        searchIndexRepository = searchIndexRepository,
                        deviceContactsRepository = deviceContactsRepository,
                        contactProfileRepository = contactProfileRepository,
                        systemBlockService = systemBlockService,
                        notificationPreferencesRepository = notificationPreferencesRepository,
                        openConversationSender = openConversationSender,
                        onOpenConversationConsumed = {
                            openConversationSender = null
                        },
                        onRequestRole = {
                            smsRole.createRequestRoleIntent()?.let(requestRoleLauncher::launch)
                        },
                        onLater = {
                            if (roleUiState == SmsRoleUiState.NOT_HELD ||
                                roleUiState == SmsRoleUiState.UNKNOWN
                            ) {
                                roleUiState = SmsRoleUiState.LATER
                            }
                        },
                    )
                }
            }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(defaultSmsChangedReceiver) }
        super.onDestroy()
    }

    private fun refreshRoleState(fromPicker: Boolean) {
        val held = smsRole.isSmsRoleHeld
        roleUiState = when {
            held -> {
                hasEverBeenHeld = true
                // Provider access is legal from this moment (spec 01 §5.1):
                // kick the reconciliation pass + periodic backstop.
                reconciliationCoordinator.onRoleGranted()
                SmsRoleUiState.HELD
            }
            // Role was held before and is now lost/transferred (spec 01 §5.1).
            hasEverBeenHeld -> SmsRoleUiState.REVOKED
            // Picker returned without granting.
            fromPicker -> SmsRoleUiState.DENIED
            roleUiState == SmsRoleUiState.UNKNOWN -> SmsRoleUiState.NOT_HELD
            else -> roleUiState // keep LATER / DENIED / NOT_HELD
        }
    }

    private companion object {
        /**
         * TelephonyIntents.ACTION_DEFAULT_SMS_PACKAGE_CHANGED — the constant lives in a
         * non-public API surface, so the literal is pinned here intentionally.
         */
        const val ACTION_DEFAULT_SMS_PACKAGE_CHANGED =
            "android.app.action.ACTION_DEFAULT_SMS_PACKAGE_CHANGED"
    }
}
