package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * `scheduled_messages` (§4.4/§9): a scheduled SMS. Recipients are
 * newline-joined (phone numbers contain no newlines). The durable
 * intent is [wallTimeIso] + [zoneId]; [sendAtMillis] is derived and
 * recomputed on requeue. [state] stores the enum name.
 */
@Entity(tableName = "scheduled_messages")
data class ScheduledMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val recipients: String = "",
    val body: String = "",
    val subscriptionId: Int? = null,
    val sendAtMillis: Long = 0,
    val wallTimeIso: String = "",
    val zoneId: String = "",
    val state: String = "PENDING",
    val failureReason: String? = null,
)

@Dao
interface ScheduledMessageDao {

    @Query("SELECT * FROM scheduled_messages WHERE id = :id")
    suspend fun getById(id: Long): ScheduledMessageEntity?

    @Query("SELECT * FROM scheduled_messages WHERE threadId = :threadId ORDER BY sendAtMillis ASC")
    suspend fun getByThread(threadId: Long): List<ScheduledMessageEntity>

    @Query("SELECT * FROM scheduled_messages WHERE state IN (:states) ORDER BY sendAtMillis ASC")
    suspend fun getByStates(states: List<String>): List<ScheduledMessageEntity>

    @Insert
    suspend fun insert(entity: ScheduledMessageEntity): Long

    @Query("DELETE FROM scheduled_messages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE scheduled_messages SET state = :state, failureReason = :failureReason WHERE id = :id")
    suspend fun updateState(id: Long, state: String, failureReason: String?)

    @Query("UPDATE scheduled_messages SET sendAtMillis = :sendAtMillis, zoneId = :zoneId WHERE id = :id")
    suspend fun updateSendAt(id: Long, sendAtMillis: Long, zoneId: String)
}
