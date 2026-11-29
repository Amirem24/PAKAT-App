package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * `TrashSnapshot` from the spec 01 §4.4 local data model (§7.4): the
 * restorable snapshot of a deleted conversation — the ONLY table that
 * holds full message bodies, because restore needs them. Messages are
 * child rows (no serialized blobs), and [providerFingerprint] supports
 * duplicate prevention on restore. The snapshot is committed and read
 * back BEFORE any Provider row is deleted; the Provider remains the
 * truth for everything still live.
 */
@Entity(tableName = "trash_snapshots")
data class TrashSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val snapshotId: Long = 0,
    val threadId: Long,
    /** Newline-joined conversation addresses (numbers contain no newlines). */
    val addresses: String,
    val providerFingerprint: String,
    val trashedAtMillis: Long,
)

@Entity(tableName = "trash_snapshot_messages")
data class TrashSnapshotMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val snapshotId: Long,
    val providerId: Long,
    val transport: String,
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val read: Boolean,
    val outgoing: Boolean,
    val subscriptionId: Int?,
)

@Dao
interface TrashDao {

    @Insert
    suspend fun insertSnapshot(snapshot: TrashSnapshotEntity): Long

    @Insert
    suspend fun insertMessages(messages: List<TrashSnapshotMessageEntity>)

    @Query("SELECT * FROM trash_snapshots ORDER BY trashedAtMillis DESC")
    suspend fun getAllSnapshots(): List<TrashSnapshotEntity>

    @Query("SELECT * FROM trash_snapshots WHERE snapshotId = :snapshotId")
    suspend fun getSnapshot(snapshotId: Long): TrashSnapshotEntity?

    @Query(
        "SELECT * FROM trash_snapshot_messages WHERE snapshotId = :snapshotId " +
            "ORDER BY timestampMillis ASC",
    )
    suspend fun getMessages(snapshotId: Long): List<TrashSnapshotMessageEntity>

    @Query("SELECT COUNT(*) FROM trash_snapshot_messages WHERE snapshotId = :snapshotId")
    suspend fun countMessages(snapshotId: Long): Int

    @Query("DELETE FROM trash_snapshot_messages WHERE snapshotId = :snapshotId")
    suspend fun deleteMessages(snapshotId: Long)

    @Query("DELETE FROM trash_snapshots WHERE snapshotId = :snapshotId")
    suspend fun deleteSnapshot(snapshotId: Long): Int
}
