package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * `ThreadMetadata` from the spec 01 §4.4 local data model: Pin, Archive,
 * Mute, folder, custom title, selected SIM. PK: `threadId` (the Provider
 * thread id). M2a uses [simSubscriptionId]; the organisation fields are
 * M2b's, landed now so that milestone needs no migration.
 */
@Entity(tableName = "thread_metadata")
data class ThreadMetadataEntity(
    @PrimaryKey val threadId: Long,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val muted: Boolean = false,
    val folderId: Long? = null,
    val customTitle: String? = null,
    val simSubscriptionId: Int? = null,
)

@Dao
interface ThreadMetadataDao {

    @Query("SELECT * FROM thread_metadata WHERE threadId = :threadId")
    suspend fun get(threadId: Long): ThreadMetadataEntity?

    @Query("SELECT * FROM thread_metadata")
    suspend fun getAll(): List<ThreadMetadataEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: ThreadMetadataEntity)

    @Query("UPDATE thread_metadata SET simSubscriptionId = :subscriptionId WHERE threadId = :threadId")
    suspend fun updateSim(threadId: Long, subscriptionId: Int?)

    @Query("UPDATE thread_metadata SET pinned = :pinned WHERE threadId = :threadId")
    suspend fun updatePinned(threadId: Long, pinned: Boolean)

    @Query("UPDATE thread_metadata SET archived = :archived WHERE threadId = :threadId")
    suspend fun updateArchived(threadId: Long, archived: Boolean)

    @Query("UPDATE thread_metadata SET muted = :muted WHERE threadId = :threadId")
    suspend fun updateMuted(threadId: Long, muted: Boolean)
}
