package com.pakat.core.domain.model

import java.security.MessageDigest

/**
 * One Provider message captured into a Trash snapshot (§7.4): everything
 * restore needs to put the message back — content, time, read state,
 * direction and SIM — keyed by its original Provider id.
 */
data class SnapshotMessage(
    val providerId: Long,
    val transport: String,
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val read: Boolean,
    val outgoing: Boolean,
    val subscriptionId: Int?,
)

/** A Trash row as lists show it (§7.4): a deleted conversation's snapshot. */
data class TrashEntry(
    val snapshotId: Long,
    val threadId: Long,
    val addresses: List<String>,
    val messageCount: Int,
    val trashedAtMillis: Long,
    val snippet: String,
)

/** Outcomes of the health-gated Trash operations (§7.4). */
sealed interface TrashOutcome {
    data object Success : TrashOutcome

    /** The DB is not HEALTHY: nothing was touched, anywhere (§7.4's hard rule). */
    data object DbUnhealthy : TrashOutcome

    /** The snapshot could not be committed/verified: the Provider is untouched. */
    data object SnapshotFailed : TrashOutcome

    /** The snapshot is safe in Trash, but the Provider delete failed. */
    data object ProviderDeleteFailed : TrashOutcome

    /** The thread holds MMS rows; Trash refuses until attachment capture lands. */
    data object ContainsMms : TrashOutcome

    data object NothingToTrash : TrashOutcome
    data object NotFound : TrashOutcome
}

/**
 * Duplicate-prevention fingerprint of a snapshot (§7.4): a stable hash
 * over the captured messages' identities, stored with the snapshot so a
 * restore can recognise its own content.
 */
object TrashFingerprint {

    fun compute(messages: List<SnapshotMessage>): String {
        val canonical = messages
            .map { "${it.transport}|${it.providerId}|${it.timestampMillis}|${it.address}" }
            .sorted()
            .joinToString("\n")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/** Trash retention (§7.4: 30 days by default, configurable in Settings). */
object TrashRetention {

    const val DEFAULT_DAYS = 30
    const val MILLIS_PER_DAY = 86_400_000L

    fun isExpired(trashedAtMillis: Long, nowMillis: Long, retentionDays: Int): Boolean =
        nowMillis - trashedAtMillis >= retentionDays * MILLIS_PER_DAY
}
