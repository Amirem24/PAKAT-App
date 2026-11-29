package com.pakat.app.provider

import android.content.Context
import android.os.Build
import android.provider.Telephony
import android.provider.BaseColumns
import android.telephony.SmsManager
import android.telephony.SubscriptionManager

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
        ProviderAccessAudit.record("TelephonyProbe.stats")
        val resolver = context.contentResolver
        ProviderStats(
            queryOk = true,
            totalSms = count(resolver, Telephony.Sms.CONTENT_URI),
            inboxSms = count(resolver, Telephony.Sms.Inbox.CONTENT_URI),
        )
    } catch (t: Throwable) {
        ProviderStats(queryOk = false, totalSms = -1, inboxSms = -1, error = t.message ?: t.javaClass.simpleName)
    }

    /**
     * Send-path state the diagnostics screen needs to interpret a send failure
     * (added after M0 device session #1: a send failed with
     * RESULT_NO_DEFAULT_SMS_APP (32) while the role was held — these three
     * values are what separate "role held but telephony's default-SMS package
     * differs" from "dual-SIM device with no default SMS subscription set").
     */
    data class SendPathProbe(
        val defaultSmsPackage: String?,
        val defaultSmsSubscriptionId: Int,
        val activeSubscriptions: List<String>,
        /** (simSlotIndex, subscriptionId) pairs, in slot order — feeds the SIM picker. */
        val activeSubscriptionIds: List<Pair<Int, Int>>,
    )

    fun sendPath(context: Context): SendPathProbe {
        val defaultPackage = runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)
        }.getOrNull()
        val defaultSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager.getDefaultSmsSubscriptionId()
        } else {
            SubscriptionManager.getDefaultSmsSubscriptionId()
        }
        val activeInfos = runCatching {
            context.getSystemService(SubscriptionManager::class.java)
                ?.activeSubscriptionInfoList
        }.getOrNull().orEmpty()
        return SendPathProbe(
            defaultSmsPackage = defaultPackage,
            defaultSmsSubscriptionId = defaultSubId,
            activeSubscriptions = activeInfos.map { info ->
                "slot ${info.simSlotIndex}: sub ${info.subscriptionId}"
            },
            activeSubscriptionIds = activeInfos.map { info ->
                info.simSlotIndex to info.subscriptionId
            },
        )
    }

    private fun count(
        resolver: android.content.ContentResolver,
        uri: android.net.Uri,
    ): Int =
        resolver.query(uri, arrayOf(BaseColumns._ID), null, null, null)?.use { it.count } ?: -1
}
