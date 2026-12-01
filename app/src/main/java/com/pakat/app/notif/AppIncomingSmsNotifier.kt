package com.pakat.app.notif

import android.content.Context
import com.pakat.core.domain.model.ContactNotifyPreference
import com.pakat.core.domain.repository.ContactProfileRepository
import com.pakat.core.domain.repository.ConversationRepository
import com.pakat.core.domain.repository.NotificationPreferencesRepository
import com.pakat.core.telephony.notify.IncomingSmsNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-side implementation of the telephony layer's notification port
 * (spec 04 M1 item 2). Delegates to the M1 [Notifications] helper.
 *
 * §11 controls applied here, on this notifier's own scope (the receive
 * path itself stays synchronous and fail-open):
 * - a muted conversation (§7.1) posts nothing;
 * - the OPEN conversation posts nothing (the user is looking at it);
 * - a contact profile's SILENT/PRIORITY preference routes the channel;
 * - the lock-screen privacy setting shapes the public version.
 */
@Singleton
class AppIncomingSmsNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val conversationRepository: ConversationRepository,
    private val contactProfileRepository: ContactProfileRepository,
    private val notificationPreferencesRepository: NotificationPreferencesRepository,
    private val messageAnalysisRepository:
        com.pakat.core.data.aicore.MessageAnalysisRepository,
    private val protectionGate: com.pakat.core.data.aicore.ProtectionGate,
) : IncomingSmsNotifier {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun notifyIncomingSms(
        sender: String,
        body: String,
        timestampMillis: Long,
        providerId: Long?,
    ) {
        scope.launch {
            if (conversationRepository.isMutedForAddress(sender)) return@launch
            if (OpenConversationTracker.isOpenFor(sender)) return@launch
            // M3c (§8.4): in Protective mode an auto-quarantined
            // message gets NO normal notification. Analyse exactly
            // this message first; any failure falls through to the
            // normal notification (fail-open).
            if (providerId != null &&
                runCatching { protectionGate.protectiveActive() }
                    .getOrDefault(false)
            ) {
                val quarantined = runCatching {
                    messageAnalysisRepository.analyzeOne(providerId)
                }.getOrDefault(false)
                if (quarantined) return@launch
            }
            val preference = contactProfileRepository.profileFor(sender)
                ?.notifyPreference
                ?: ContactNotifyPreference.DEFAULT
            val privacy = notificationPreferencesRepository.lockScreenPrivacy()
            Notifications.notifyIncomingSms(
                context,
                sender,
                body,
                timestampMillis,
                preference = preference,
                lockScreenPrivacy = privacy,
                otpCode = com.pakat.core.domain.model.OtpDetector.extractCode(body),
            )
        }
    }
}
