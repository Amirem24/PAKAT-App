package com.pakat.core.telephony.sms

/**
 * The conservative duplicate predicate of spec 01 §6.1.3, as a pure function.
 *
 * A Provider row counts as "the same message" only when sender, body,
 * subscription AND the exact timestamp all match. The timestamp is the
 * service-centre timestamp (SCTS) carried by the PDU: a platform redelivery
 * of the SAME PDU (broadcast retry, process-death redispatch) repeats it
 * exactly, while two independent sends — even of identical text from the
 * same sender — carry different timestamps and must never be merged
 * (spec 04 M1 exit criterion). Any doubt resolves to "not a duplicate".
 */
object DuplicateHeuristic {

    data class RowFingerprint(
        val sender: String,
        val body: String,
        val timestampMillis: Long,
        val subscriptionId: Int?,
    )

    fun isDuplicate(existing: RowFingerprint, incoming: RowFingerprint): Boolean =
        existing.sender == incoming.sender &&
            existing.body == incoming.body &&
            existing.timestampMillis == incoming.timestampMillis &&
            existing.subscriptionId == incoming.subscriptionId
}
