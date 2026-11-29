package com.pakat.core.telephony.telephony

import android.content.Context
import android.net.Uri
import android.provider.Telephony
import androidx.core.net.toUri

/** Notification-grade preview of an MMS the library inserted into the Provider. */
data class MmsPreview(
    val sender: String,
    val text: String,
    val timestampMillis: Long,
)

/**
 * Reads just enough of a stored MMS for a notification: the FROM address,
 * the concatenated text/plain parts, and the message date. Everything is
 * best-effort — a preview failure never affects the message itself, which
 * the library has already written to the Provider (fail-open, §6.3).
 */
object MmsPreviewReader {

    /** Telephony.Mms.Addr type value for the FROM address. */
    private const val ADDR_TYPE_FROM = 137

    private const val CONTENT_TYPE_TEXT_PLAIN = "text/plain"

    fun read(context: Context, messageUri: Uri): MmsPreview? = runCatching {
        val resolver = context.contentResolver
        val messageId = messageUri.lastPathSegment ?: return null

        var timestampMillis = System.currentTimeMillis()
        resolver.query(messageUri, arrayOf(Telephony.Mms.DATE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                // Telephony.Mms.DATE is in seconds.
                timestampMillis = cursor.getLong(0) * 1000L
            }
        }

        var sender: String? = null
        val addrUri = "content://mms/$messageId/addr".toUri()
        resolver.query(
            addrUri,
            arrayOf(Telephony.Mms.Addr.ADDRESS, Telephony.Mms.Addr.TYPE),
            null, null, null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getInt(1) == ADDR_TYPE_FROM) {
                    sender = cursor.getString(0)
                    break
                }
            }
        }
        val from = sender?.takeIf { it.isNotBlank() } ?: return null

        val text = StringBuilder()
        resolver.query(
            Telephony.Mms.Part.CONTENT_URI,
            arrayOf(Telephony.Mms.Part.CONTENT_TYPE, Telephony.Mms.Part.TEXT),
            "${Telephony.Mms.Part.MSG_ID} = ?",
            arrayOf(messageId),
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                if (cursor.getString(0) == CONTENT_TYPE_TEXT_PLAIN) {
                    cursor.getString(1)?.let { text.append(it) }
                }
            }
        }

        MmsPreview(sender = from, text = text.toString(), timestampMillis = timestampMillis)
    }.getOrNull()
}
