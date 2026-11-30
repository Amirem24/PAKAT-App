package com.pakat.core.telephony.mms

import android.content.Context
import android.net.Uri
import com.klinker.android.send_message.Message
import com.klinker.android.send_message.Settings
import com.klinker.android.send_message.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One attachment to send with an MMS: a content [Uri] the app may read. */
data class MmsAttachment(
    val uri: Uri,
    val mimeType: String?,
    val displayName: String?,
)

/**
 * MMS send path (spec 01 §6.3/§6.4), built on the same mmslib
 * transaction Fossify Messages uses: the library resolves the carrier
 * APN from system data, writes the message into the Provider and runs
 * the send through its TransactionService. PAKAT feeds it the
 * SimChoiceResolver's subscription — never a silent SIM switch (§6.5) —
 * and sets the group flag for multi-recipient threads (group messaging
 * is MMS on this stack).
 *
 * The result is a hand-off result: [Result.HandedOff] means the library
 * accepted the message without an exception; carrier delivery is
 * reported by the platform, not by this call. Any exception maps to a
 * short [Result.Failed] reason for the composer's §6.4 error line —
 * exception text is truncated and never carries message content.
 */
object MmsSender {

    sealed interface Result {
        data object HandedOff : Result
        data class Failed(val reason: String) : Result
    }

    /** Memory-safety bound for reading an attachment into a PDU. */
    private const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024

    suspend fun send(
        context: Context,
        addresses: List<String>,
        text: String,
        attachment: MmsAttachment?,
        subscriptionId: Int?,
    ): Result = withContext(Dispatchers.IO) {
        if (addresses.isEmpty()) return@withContext Result.Failed("no recipients")
        runCatching {
            val settings = Settings().apply {
                setSubscriptionId(subscriptionId)
                setGroup(addresses.size > 1)
            }
            val message = Message(text, addresses.toTypedArray())
            if (attachment != null) {
                val resolver = context.contentResolver
                val bytes = resolver.openInputStream(attachment.uri)?.use { stream ->
                    val buffer = ByteArray(MAX_ATTACHMENT_BYTES + 1)
                    var total = 0
                    while (true) {
                        val read = stream.read(buffer, total, buffer.size - total)
                        if (read < 0) break
                        total += read
                        if (total > MAX_ATTACHMENT_BYTES) break
                    }
                    if (total > MAX_ATTACHMENT_BYTES) {
                        return@withContext Result.Failed("attachment too large")
                    }
                    buffer.copyOf(total)
                } ?: return@withContext Result.Failed("attachment unreadable")
                val mime = attachment.mimeType
                    ?: resolver.getType(attachment.uri)
                    ?: "application/octet-stream"
                val name = attachment.displayName ?: "attachment"
                message.addMedia(bytes, mime, name, name)
            }
            Transaction(context.applicationContext, settings).sendNewMessage(message)
            Result.HandedOff
        }.getOrElse { throwable ->
            Result.Failed(
                (throwable.message ?: throwable.javaClass.simpleName).take(120),
            )
        }
    }
}
