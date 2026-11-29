package com.pakat.app.notif

import android.content.Context
import com.pakat.core.domain.repository.ConversationRepository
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
 * (spec 04 M1 item 2). Delegates to the M0 [Notifications] helper; the
 * MessagingStyle replacement (M1 item 7) swaps this one class.
 *
 * M2b: a muted conversation (§7.1) posts no notification. The check is
 * a DB read, so it runs on this notifier's own scope — the receive path
 * itself stays synchronous and fail-open.
 */
@Singleton
class AppIncomingSmsNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val conversationRepository: ConversationRepository,
) : IncomingSmsNotifier {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun notifyIncomingSms(sender: String, body: String, timestampMillis: Long) {
        scope.launch {
            if (!conversationRepository.isMutedForAddress(sender)) {
                Notifications.notifyIncomingSms(context, sender, body, timestampMillis)
            }
        }
    }
}
