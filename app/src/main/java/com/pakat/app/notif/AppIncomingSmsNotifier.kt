package com.pakat.app.notif

import android.content.Context
import com.pakat.core.telephony.notify.IncomingSmsNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * App-side implementation of the telephony layer's notification port
 * (spec 04 M1 item 2). Delegates to the M0 [Notifications] helper; the
 * MessagingStyle replacement (M1 item 7) swaps this one class.
 */
@Singleton
class AppIncomingSmsNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : IncomingSmsNotifier {

    override fun notifyIncomingSms(sender: String, body: String, timestampMillis: Long) {
        Notifications.notifyIncomingSms(context, sender, body, timestampMillis)
    }
}
