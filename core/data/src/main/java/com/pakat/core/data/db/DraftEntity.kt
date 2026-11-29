package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * `Draft` from the spec 01 §4.4 local data model (§9 behaviour):
 * auto-saved composer text, recipients, chosen SIM and attachment URI
 * references. PK is independent; `threadId` is null for a draft started
 * from a new conversation. Recipients and attachment URIs are stored
 * newline-joined (neither phone numbers nor content URIs contain
 * newlines).
 */
@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long? = null,
    val recipients: String = "",
    val body: String = "",
    val simSubscriptionId: Int? = null,
    val attachmentUris: String = "",
    val updatedAtMillis: Long = 0,
)

@Dao
interface DraftDao {

    @Query("SELECT * FROM drafts WHERE threadId = :threadId")
    suspend fun getByThread(threadId: Long): DraftEntity?

    @Query("SELECT * FROM drafts ORDER BY updatedAtMillis DESC")
    suspend fun getAll(): List<DraftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DraftEntity): Long

    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM drafts WHERE threadId = :threadId")
    suspend fun deleteByThread(threadId: Long)
}
