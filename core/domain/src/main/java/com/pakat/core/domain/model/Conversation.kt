package com.pakat.core.domain.model

/**
 * One conversation (Provider thread) as the Provider reports it
 * (spec 01 §7.1): the Telephony Threads row plus its canonical recipient
 * addresses. PAKAT-local state lives in [Conversation], not here.
 */
data class ConversationSummary(
    val threadId: Long,
    val addresses: List<String>,
    val snippet: String,
    val timestampMillis: Long,
    val messageCount: Int,
    val hasUnread: Boolean,
)

/**
 * A conversation with its PAKAT-local overlay (§4.4 ThreadMetadata)
 * applied: pin / archive / mute / folder / custom title / chosen SIM.
 * Overlay defaults apply when no metadata row exists or the DB is
 * unhealthy (fail-soft reads — the Provider stays the truth).
 */
data class Conversation(
    val summary: ConversationSummary,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val muted: Boolean = false,
    val folderId: Long? = null,
    val customTitle: String? = null,
    val simSubscriptionId: Int? = null,
    /** Resolved contact display name (§10): PAKAT alias, else the device contact name. */
    val contactName: String? = null,
    /** True when any message in this thread is manually quarantined (§7.2). */
    val hasQuarantinedMessages: Boolean = false,
    /** Strongest stored verdict in this thread (Advisory list badge). */
    val verdictCategory: MessageCategory? = null,
    val verdictRisk: Double = 0.0,
) {
    val threadId: Long get() = summary.threadId

    /** What lists display: custom title, else contact name, else the addresses. */
    val displayTitle: String
        get() = customTitle?.takeIf { it.isNotBlank() }
            ?: contactName?.takeIf { it.isNotBlank() }
            ?: summary.addresses.joinToString(", ")
}

/**
 * One message row inside a conversation, from the unified mms-sms
 * thread view. [transport] is "sms" or "mms"; for MMS rows [body]
 * carries the subject when the view exposes one (full part rendering
 * is a later surface concern).
 */
data class ThreadMessage(
    val id: Long,
    val transport: String,
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val outgoing: Boolean,
    val subscriptionId: Int?,
)

/**
 * Tolerant address matching for notification-time lookups: the Provider
 * stores senders in whatever format the network delivered (+98912…,
 * 0912…, 98912…), while conversation addresses come from canonical
 * resolution. Compare digits only; for numbers of 10+ digits the last
 * 10 digits decide (national significant number), shorter codes must
 * match exactly.
 */
object AddressMatch {

    fun matches(a: String, b: String): Boolean {
        val da = a.filter(Char::isDigit)
        val db = b.filter(Char::isDigit)
        if (da.isEmpty() || db.isEmpty()) return a.trim() == b.trim()
        if (da.length >= 10 && db.length >= 10) return da.takeLast(10) == db.takeLast(10)
        return da == db
    }
}

/** Pure list shaping for the inbox layouts (§7.1) — unit-tested. */
object ConversationOrdering {

    /** Classic inbox: non-archived; pinned first; newest first inside each group. */
    fun inbox(conversations: List<Conversation>): List<Conversation> =
        conversations
            .filterNot { it.archived }
            .sortedWith(
                compareByDescending<Conversation> { it.pinned }
                    .thenByDescending { it.summary.timestampMillis },
            )

    /** Archive view: archived only, newest first. */
    fun archived(conversations: List<Conversation>): List<Conversation> =
        conversations
            .filter { it.archived }
            .sortedByDescending { it.summary.timestampMillis }
}
