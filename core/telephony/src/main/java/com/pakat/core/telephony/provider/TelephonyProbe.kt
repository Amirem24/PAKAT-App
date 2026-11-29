package com.pakat.core.telephony.provider

import android.content.Context
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import com.pakat.core.domain.model.ProviderStats
import com.pakat.core.telephony.data.TelephonyRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * Read-capability probe against the Telephony Provider
 * (spec 04 — M0 item 5: real runtime read/write capability, not manifest presence).
 *
 * Post-role only. Nothing in this object may be called before the Default SMS role
 * is held (spec 01 §5.1).
 *
 * M1: [stats] is a diagnostics shim over
 * [com.pakat.core.domain.repository.TelephonyRepository] — the repository owns
 * Provider access (spec 01 §4.3); [sendPath] stays here because it reads
 * telephony state, not Provider content.
 */
object TelephonyProbe {

    fun stats(context: Context): ProviderStats =
        runBlocking(Dispatchers.IO) {
            TelephonyRepositoryImpl(context.applicationContext).providerStats()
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

}
