package com.pakat.core.telephony.sms

import com.pakat.core.domain.model.IncomingSms

/**
 * One parsed PDU of a received SMS, with its UDH concatenation fields when
 * present (spec 01 §6.1.2). [sequenceNumber] is 1-based.
 */
data class SmsPart(
    val sender: String,
    val body: String,
    val timestampMillis: Long,
    val subscriptionId: Int?,
    val concatRef: Int?,
    val totalParts: Int?,
    val sequenceNumber: Int?,
)

/**
 * Conservative UDH multipart reassembly (spec 01 §6.1.2).
 *
 * The platform normally dispatches a concatenated SMS's parts together in
 * one SMS_DELIVER broadcast; this assembler validates them against the UDH
 * instead of blindly joining PDU order:
 *
 * - A group (same sender + subscription + reference) merges ONLY when it is
 *   complete and consistent: exactly `totalParts` parts, distinct sequence
 *   numbers covering 1..totalParts, one agreed total. Body = parts ordered
 *   by sequence; timestamp = the latest part's.
 * - Anything else — missing/broken UDH, an incomplete group, duplicate
 *   sequence numbers, disagreeing totals — keeps every part as its own
 *   independent message. Parts are never guess-merged and never dropped.
 */
object MultipartAssembler {

    fun assemble(parts: List<SmsPart>): List<IncomingSms> {
        if (parts.isEmpty()) return emptyList()

        val candidates = parts.filter { it.isConcatCandidate() }
        val passThrough = parts.filterNot { it.isConcatCandidate() }

        val assembled = mutableListOf<IncomingSms>()
        assembled += passThrough.map { it.toIncoming() }

        val groups = candidates.groupBy { GroupKey(it.sender, it.subscriptionId, it.concatRef!!) }
        for ((_, group) in groups) {
            val merged = assembleGroup(group)
            if (merged != null) {
                assembled.add(merged)
            } else {
                assembled.addAll(group.map { it.toIncoming() })
            }
        }
        return assembled
    }

    /** Returns the merged message, or null when the group is not provably complete. */
    private fun assembleGroup(group: List<SmsPart>): IncomingSms? {
        val total = group.first().totalParts!!
        if (group.size != total) return null
        if (group.any { it.totalParts != total }) return null
        val sequences = group.map { it.sequenceNumber!! }
        if (sequences.toSet() != (1..total).toSet()) return null

        val ordered = group.sortedBy { it.sequenceNumber }
        val first = group.first()
        return IncomingSms(
            sender = first.sender,
            body = ordered.joinToString(separator = "") { it.body },
            timestampMillis = group.maxOf { it.timestampMillis },
            subscriptionId = first.subscriptionId,
        )
    }

    private fun SmsPart.isConcatCandidate(): Boolean =
        concatRef != null &&
            totalParts != null && totalParts > 1 &&
            sequenceNumber != null && sequenceNumber in 1..totalParts

    private fun SmsPart.toIncoming(): IncomingSms =
        IncomingSms(sender, body, timestampMillis, subscriptionId)

    private data class GroupKey(val sender: String, val subscriptionId: Int?, val concatRef: Int)
}
