package com.pakat.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.pakat.app.R
import com.pakat.app.role.SmsRoleUiState
import com.pakat.core.domain.repository.ConversationOrganisationRepository
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.DraftRepository
import com.pakat.core.domain.repository.FolderRepository
import com.pakat.core.domain.repository.InboxPreferencesRepository
import com.pakat.core.domain.repository.ReactionRepository
import com.pakat.core.domain.repository.ContactProfileRepository
import com.pakat.core.domain.repository.DeviceContactsRepository
import com.pakat.core.domain.repository.NotificationPreferencesRepository
import com.pakat.core.domain.repository.ScheduledMessageRepository
import com.pakat.core.domain.repository.SearchIndexRepository
import com.pakat.core.domain.repository.SimPreferencesRepository
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.domain.repository.TrashRepository

/**
 * Root switch:
 *  - no telephony feature  → unsupported-device screen
 *  - role HELD             → the home navigation (conversation list →
 * * conversation → composer)
 *  - anything else         → role gate screen (explainer only — no provider access)
 */
@Composable
fun AppRoot(
    appearance: com.pakat.app.appearance.AppearanceController,
    state: SmsRoleUiState,
    telephonySupported: Boolean,
    telephonyRepository: TelephonyRepository,
    conversationRepository: ConversationRepository,
    organisationRepository: ConversationOrganisationRepository,
    draftRepository: DraftRepository,
    simPreferencesRepository: SimPreferencesRepository,
    folderRepository: FolderRepository,
    inboxPreferencesRepository: InboxPreferencesRepository,
    trashRepository: TrashRepository,
    reactionRepository: ReactionRepository,
    searchIndexRepository: SearchIndexRepository,
    deviceContactsRepository: DeviceContactsRepository,
    contactProfileRepository: ContactProfileRepository,
    notificationPreferencesRepository: NotificationPreferencesRepository,
    scheduledMessageRepository: ScheduledMessageRepository,
    messageAnalysisRepository: com.pakat.core.data.aicore.MessageAnalysisRepository,
    rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
    aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller,
    aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository,
    aiCoreUpdater: com.pakat.core.data.aicore.AiCoreUpdater,
    protectionGate: com.pakat.core.data.aicore.ProtectionGate,
    personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
    openConversationSender: String? = null,
    onOpenConversationConsumed: () -> Unit = {},
    onRequestRole: () -> Unit,
    onLater: () -> Unit,
) {
    when {
        !telephonySupported -> UnsupportedDeviceScreen()
        state == SmsRoleUiState.HELD -> HomeRoot(
            appearance = appearance,
            telephonyRepository = telephonyRepository,
            conversationRepository = conversationRepository,
            organisationRepository = organisationRepository,
            draftRepository = draftRepository,
            simPreferencesRepository = simPreferencesRepository,
            folderRepository = folderRepository,
            inboxPreferencesRepository = inboxPreferencesRepository,
            trashRepository = trashRepository,
            reactionRepository = reactionRepository,
            searchIndexRepository = searchIndexRepository,
            deviceContactsRepository = deviceContactsRepository,
            contactProfileRepository = contactProfileRepository,
            notificationPreferencesRepository = notificationPreferencesRepository,
            scheduledMessageRepository = scheduledMessageRepository,
            messageAnalysisRepository = messageAnalysisRepository,
            rulePackRepository = rulePackRepository,
            aiCoreInstaller = aiCoreInstaller,
            aiCoreSettingsRepository = aiCoreSettingsRepository,
            aiCoreUpdater = aiCoreUpdater,
            protectionGate = protectionGate,
            personalProfileRepository = personalProfileRepository,
            openConversationSender = openConversationSender,
            onOpenConversationConsumed = onOpenConversationConsumed,
        )
        else -> RoleGateScreen(
            state = state,
            onRequestRole = onRequestRole,
            onLater = onLater,
        )
    }
}

private sealed interface HomeDestination {
    data object List : HomeDestination
    data class Thread(val threadId: Long) : HomeDestination
    data object Trash : HomeDestination
    data object Search : HomeDestination
    data object SmartFilter : HomeDestination
    data object TestMessage : HomeDestination
    data object Privacy : HomeDestination
}

/** The three primary bottom-navigation destinations (override §5). */
private enum class HomeTab { MESSAGES, CONTACTS, SETTINGS }

@Composable
private fun HomeRoot(
    appearance: com.pakat.app.appearance.AppearanceController,
    telephonyRepository: TelephonyRepository,
    conversationRepository: ConversationRepository,
    organisationRepository: ConversationOrganisationRepository,
    draftRepository: DraftRepository,
    simPreferencesRepository: SimPreferencesRepository,
    folderRepository: FolderRepository,
    inboxPreferencesRepository: InboxPreferencesRepository,
    trashRepository: TrashRepository,
    reactionRepository: ReactionRepository,
    searchIndexRepository: SearchIndexRepository,
    deviceContactsRepository: DeviceContactsRepository,
    contactProfileRepository: ContactProfileRepository,
    notificationPreferencesRepository: NotificationPreferencesRepository,
    scheduledMessageRepository: ScheduledMessageRepository,
    messageAnalysisRepository: com.pakat.core.data.aicore.MessageAnalysisRepository,
    rulePackRepository: com.pakat.core.data.aicore.RulePackRepository,
    aiCoreInstaller: com.pakat.core.data.aicore.AiCoreInstaller,
    aiCoreSettingsRepository: com.pakat.core.data.aicore.AiCoreSettingsRepository,
    aiCoreUpdater: com.pakat.core.data.aicore.AiCoreUpdater,
    protectionGate: com.pakat.core.data.aicore.ProtectionGate,
    personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
    openConversationSender: String? = null,
    onOpenConversationConsumed: () -> Unit = {},
) {
    var destination by remember { mutableStateOf<HomeDestination>(HomeDestination.List) }
    var tab by remember { mutableStateOf(HomeTab.MESSAGES) }

    // Notification deep link: resolve the tapped conversation's
    // sender to its thread and open it. Runs once per request —
    // the sender is consumed whether or not a match was found (a
    // stale notification must not reopen a chat on every recompose).
    androidx.compose.runtime.LaunchedEffect(openConversationSender) {
        val sender = openConversationSender ?: return@LaunchedEffect
        val match = runCatching { conversationRepository.listConversations() }
            .getOrDefault(emptyList())
            .firstOrNull { conversation ->
                conversation.summary.addresses.any { address ->
                    com.pakat.core.domain.model.AddressMatch
                        .matches(address, sender)
                }
            }
        if (match != null) {
            tab = HomeTab.MESSAGES
            destination = HomeDestination.Thread(match.summary.threadId)
        }
        onOpenConversationConsumed()
    }

    BackHandler(enabled = destination != HomeDestination.List) {
        destination = HomeDestination.List
    }

    when (val current = destination) {
        // Sub-destinations render full-screen above the tab shell.
        HomeDestination.Search -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            SearchScreen(
                searchIndexRepository = searchIndexRepository,
                onOpenThread = { destination = HomeDestination.Thread(it) },
            )
        }
        HomeDestination.Trash -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            TrashScreen(trashRepository = trashRepository)
        }
        HomeDestination.SmartFilter -> Column {
            TextButton(onClick = { destination = HomeDestination.List }) {
                Text(stringResource(R.string.common_back))
            }
            SmartFilterScreen(
                onOpenTestMessage = { destination = HomeDestination.TestMessage },
                onOpenPrivacy = { destination = HomeDestination.Privacy },
                rulePackRepository = rulePackRepository,
                aiCoreInstaller = aiCoreInstaller,
                aiCoreSettingsRepository = aiCoreSettingsRepository,
                aiCoreUpdater = aiCoreUpdater,
                protectionGate = protectionGate,
                personalProfileRepository = personalProfileRepository,
            )
        }
        HomeDestination.TestMessage -> Column {
            TextButton(onClick = { destination = HomeDestination.SmartFilter }) {
                Text(stringResource(R.string.common_back))
            }
            TestMessageScreen(
                messageAnalysisRepository = messageAnalysisRepository,
            )
        }
        HomeDestination.Privacy -> Column {
            TextButton(onClick = { destination = HomeDestination.SmartFilter }) {
                Text(stringResource(R.string.common_back))
            }
            PrivacyScreen()
        }
        is HomeDestination.Thread -> ConversationScreen(
            threadId = current.threadId,
            conversationRepository = conversationRepository,
            telephonyRepository = telephonyRepository,
            draftRepository = draftRepository,
            simPreferencesRepository = simPreferencesRepository,
            reactionRepository = reactionRepository,
            scheduledMessageRepository = scheduledMessageRepository,
            messageAnalysisRepository = messageAnalysisRepository,
            onBack = { destination = HomeDestination.List },
        )
        HomeDestination.List -> Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = tab == HomeTab.MESSAGES,
                        onClick = { tab = HomeTab.MESSAGES },
                        icon = {
                            Icon(
                                Icons.Filled.Sms,
                                contentDescription = stringResource(R.string.conv_title),
                            )
                        },
                        label = { Text(stringResource(R.string.conv_title)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    NavigationBarItem(
                        selected = tab == HomeTab.CONTACTS,
                        onClick = { tab = HomeTab.CONTACTS },
                        icon = {
                            Icon(
                                Icons.Filled.Contacts,
                                contentDescription = stringResource(R.string.contacts_title),
                            )
                        },
                        label = { Text(stringResource(R.string.contacts_title)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    NavigationBarItem(
                        selected = tab == HomeTab.SETTINGS,
                        onClick = { tab = HomeTab.SETTINGS },
                        icon = {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                            )
                        },
                        label = { Text(stringResource(R.string.settings_title)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when (tab) {
                    HomeTab.MESSAGES -> ConversationListScreen(
                        conversationRepository = conversationRepository,
                        organisationRepository = organisationRepository,
                        folderRepository = folderRepository,
                        inboxPreferencesRepository = inboxPreferencesRepository,
                        trashRepository = trashRepository,
                        onOpenThread = { destination = HomeDestination.Thread(it) },
                        onOpenTrash = { destination = HomeDestination.Trash },
                        onOpenSettings = { tab = HomeTab.SETTINGS },
                        onOpenSearch = { destination = HomeDestination.Search },
                        onOpenContacts = { tab = HomeTab.CONTACTS },
                    )
                    HomeTab.CONTACTS -> ContactsScreen(
                        deviceContactsRepository = deviceContactsRepository,
                        contactProfileRepository = contactProfileRepository,
                    )
                    HomeTab.SETTINGS -> SettingsScreen(
                        appearance = appearance,
                        reactionRepository = reactionRepository,
                        notificationPreferencesRepository = notificationPreferencesRepository,
                        onOpenSmartFilter = {
                            tab = HomeTab.SETTINGS
                            destination = HomeDestination.SmartFilter
                        },
                    )
                }
            }
        }
    }
}
