package com.pakat.core.telephony.notify

/**
 * Port for "a new SMS arrived" user notification. The telephony layer owns
 * the receive pipeline but not the notification UI: the app module provides
 * the implementation (M0: the basic [com.pakat.app.notif.Notifications]
 * helper; M1 item 7 replaces it with the MessagingStyle set of spec 01 §11).
 */
interface IncomingSmsNotifier {
    fun notifyIncomingSms(sender: String, body: String, timestampMillis: Long)
}
