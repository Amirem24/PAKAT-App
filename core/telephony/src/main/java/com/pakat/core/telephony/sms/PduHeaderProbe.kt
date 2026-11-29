package com.pakat.core.telephony.sms

/**
 * Reads the UDHI flag (TP-User-Data-Header-Indicator) straight from a raw
 * GSM (3gpp) PDU: byte 0 is the SMSC address length, the first TPDU octet
 * follows it, and bit 6 (0x40) of that octet says whether the user data
 * carries a UDH at all.
 *
 * This is the ground truth the UDH parser cannot give about itself: UDHI=1
 * with no parsed concatenation info means the parser (or the stack's
 * userData bytes) is at fault; UDHI=0 means the sender transmitted the
 * parts as independent messages and no reassembly information exists.
 * Returns null for non-3gpp formats or malformed bytes.
 */
object PduHeaderProbe {

    fun hasUserDataHeader(pdu: ByteArray?, format: String?): Boolean? {
        if (pdu == null || format != FORMAT_3GPP) return null
        if (pdu.isEmpty()) return null
        val smscLength = pdu[0].toInt() and 0xFF
        val firstTpduOctet = 1 + smscLength
        if (firstTpduOctet >= pdu.size) return null
        return pdu[firstTpduOctet].toInt() and UDHI_BIT != 0
    }

    private const val FORMAT_3GPP = "3gpp"
    private const val UDHI_BIT = 0x40
}
