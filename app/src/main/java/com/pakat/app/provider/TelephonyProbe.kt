package com.pakat.app.provider

import android.content.Context
import android.provider.Telephony
import android.provider.BaseColumns

/**
 * M0 read-capability probe against the Telephony Provider
 * (spec 04 — M0 item 5: real runtime read/write capability, not manifest presence).
 *
 * Post-role only. Nothing in this object may be called before the Default SMS role
 * is held (spec 01 §5.1).
 */
object TelephonyProbe {

    data class ProviderStats(
        val queryOk: Boolean,
        val totalSms: Int,
        val inboxSms: Int,
        val error: String? = null,
    )

    fun stats(context: Context): ProviderStats = try {
        val resolver = context.contentResolver
        ProviderStats(
            queryOk = true,
            totalSms = count(resolver, Telephony.Sms.CONTENT_URI),
            inboxSms = count(resolver, Telephony.Sms.Inbox.CONTENT_URI),
        )
    } catch (t: Throwable) {
        ProviderStats(queryOk = false, totalSms = -1, inboxSms = -1, error = t.message ?: t.javaClass.simpleName)
    }

    private fun count(
        resolver: android.content.ContentResolver,
        uri: android.net.Uri,
    ): Int =
        resolver.query(uri, arrayOf(BaseColumns._ID), null, null, null)?.use { it.count } ?: -1
}
