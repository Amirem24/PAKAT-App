package com.pakat.core.telephony.telephony

import android.content.Context
import android.net.Uri
import android.util.Log
import com.klinker.android.send_message.MmsReceivedReceiver
import com.pakat.core.telephony.di.TelephonyEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking

/**
 * MMS receive callback — part of the Default SMS app contract
 * (spec 01 §5.2, §6.3).
 *
 * The mechanics are the library's (org.fossify:mmslib, the artifact
 * Fossify Messages ships; M2a spike decision): the library's PushReceiver
 * takes the WAP_PUSH_DELIVER broadcast, its TransactionService downloads
 * the message from the carrier and inserts it into the Provider, and this
 * receiver — invoked through the library's MMS_RECEIVED broadcast — is
 * where PAKAT's own policy plugs in, exactly the integration shape
 * Fossify uses:
 *
 * - [isAddressBlocked]: senders on the System Block list (§7.5) are
 *   screened before the message is kept.
 * - [onMessageReceived]: the message is already in the Provider; PAKAT
 *   only raises its notification (metadata registration happens through
 *   the regular reconciliation path).
 *
 * The send path (library Transaction) is wired with the M2b composer,
 * where it can be device-gated; nothing here sends.
 */
class MmsReceiver : MmsReceivedReceiver() {

    override fun isAddressBlocked(context: Context, address: String): Boolean = runCatching {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            TelephonyEntryPoint::class.java,
        )
        // The library invokes this synchronously on its worker thread;
        // the block check is a single Provider query underneath.
        runBlocking { entryPoint.systemBlockService().isBlocked(address) }
    }.getOrDefault(false)

    override fun isContentBlocked(context: Context, content: String): Boolean =
        // Content rules are the M3a Rule Engine's job; v1 M2a screens by
        // sender only.
        false

    override fun onMessageReceived(context: Context, messageUri: Uri?) {
        if (messageUri == null) {
            Log.w(TAG, "MMS received without a message Uri — nothing to notify")
            return
        }
        val preview = MmsPreviewReader.read(context, messageUri) ?: run {
            Log.w(TAG, "MMS preview read failed — message stays in Provider, no notification")
            return
        }
        runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                TelephonyEntryPoint::class.java,
            )
            entryPoint.incomingSmsNotifier()
                .notifyIncomingSms(preview.sender, preview.text, preview.timestampMillis)
        }.onFailure { throwable ->
            // Masked logging only — no message body or number (§15).
            Log.w(TAG, "MMS notification failed (message stays in Provider)", throwable)
        }
    }

    override fun onError(context: Context, error: String) {
        // The library's error string can carry the content-location URL;
        // log only the fact, never the string (§15).
        Log.w(TAG, "MMS download/receive failed")
    }

    private companion object {
        const val TAG = "PAKAT.MmsReceiver"
    }
}
