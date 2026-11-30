package com.pakat.core.domain.repository

import com.pakat.core.domain.model.TrashEntry
import com.pakat.core.domain.model.TrashOutcome

/**
 * Trash (§7.4): snapshot-first deletion. Every operation is pre-flighted
 * through the DB health gate — while the encrypted DB is not HEALTHY,
 * nothing is deleted from the Provider and nothing is purged, whatever
 * the user asked. The Provider stays the truth for live messages; Trash
 * is a local archive of deleted ones.
 */
interface TrashRepository {

    /**
     * Snapshots the whole thread into Trash (commit + read-back verified),
     * and only then deletes the thread's Provider rows. A thread holding
     * MMS rows is refused ([TrashOutcome.ContainsMms]) until MMS
     * attachment capture lands — attachments are never silently lost.
     */
    suspend fun trashConversation(threadId: Long): TrashOutcome

    suspend fun listTrash(): List<TrashEntry>

    /**
     * Puts a snapshot's messages back into the Provider (thread rebuilt
     * by the Provider, read state/time preserved, duplicates skipped).
     * On failure the snapshot stays in Trash.
     */
    suspend fun restore(snapshotId: Long): TrashOutcome

    /** Removes a snapshot permanently. Health-gated like every destructive op. */
    suspend fun deleteForever(snapshotId: Long): Boolean

    /** Deletes snapshots past the retention window; returns how many. */
    suspend fun purgeExpired(nowMillis: Long): Int

    suspend fun retentionDays(): Int

    suspend fun setRetentionDays(days: Int): Boolean
}
