package com.pakat.core.telephony.sms

/** Concatenated-SMS fields extracted from a User Data Header (3GPP TS 23.040). */
data class ConcatInfo(
    val refNumber: Int,
    val totalParts: Int,
    val sequenceNumber: Int,
)

/**
 * Extracts the concatenated-SMS IEI from the raw TP user-data bytes
 * (`SmsMessage.getUserData()`, which includes the UDH when the sender set
 * one). `SmsMessage.getUserDataHeader()` is a hidden API and not callable,
 * so the header is parsed directly.
 *
 * Deliberately strict: the header-length byte must fit the data, the IEI
 * walk must consume the header exactly, and the concatenation values must
 * be sane — otherwise the bytes are treated as "no UDH".
 *
 * Diagnostics only since 2026-11-29: message assembly no longer depends
 * on this parser (the receiver joins each broadcast's parts directly,
 * the mainstream-app pattern); the parse result is still recorded in the
 * receive log next to the raw-PDU UDHI bits so a misbehaving stack stays
 * visible.
 */
object UdhParser {

    private const val IEI_CONCAT_8BIT = 0x00
    private const val IEI_CONCAT_16BIT = 0x08

    /** Sanity cap for the header length (real UDHs are a handful of bytes). */
    private const val MAX_UDHL = 64

    fun parseConcat(userData: ByteArray?): ConcatInfo? {
        if (userData == null || userData.isEmpty()) return null
        val udhl = userData[0].toInt() and 0xFF
        if (udhl == 0 || udhl > MAX_UDHL || userData.size < 1 + udhl) return null

        val headerEnd = 1 + udhl // exclusive
        var pos = 1
        var found: ConcatInfo? = null
        while (pos + 2 <= headerEnd) {
            val iei = userData[pos].toInt() and 0xFF
            val iedl = userData[pos + 1].toInt() and 0xFF
            val dataStart = pos + 2
            if (dataStart + iedl > headerEnd) return null // malformed IEI walk
            when (iei) {
                IEI_CONCAT_8BIT -> if (iedl == 3) {
                    found = ConcatInfo(
                        refNumber = userData[dataStart].toInt() and 0xFF,
                        totalParts = userData[dataStart + 1].toInt() and 0xFF,
                        sequenceNumber = userData[dataStart + 2].toInt() and 0xFF,
                    )
                }
                IEI_CONCAT_16BIT -> if (iedl == 4) {
                    found = ConcatInfo(
                        refNumber = ((userData[dataStart].toInt() and 0xFF) shl 8) or
                            (userData[dataStart + 1].toInt() and 0xFF),
                        totalParts = userData[dataStart + 2].toInt() and 0xFF,
                        sequenceNumber = userData[dataStart + 3].toInt() and 0xFF,
                    )
                }
            }
            pos = dataStart + iedl
        }
        if (pos != headerEnd) return null // walk must consume the header exactly

        val info = found ?: return null
        if (info.totalParts < 1 || info.sequenceNumber !in 1..info.totalParts) return null
        return info
    }
}
