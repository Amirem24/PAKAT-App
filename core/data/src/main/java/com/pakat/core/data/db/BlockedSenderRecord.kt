package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Local reason/date record for a system-level block (spec 01 §7.5).
 *
 * This table is NOT the block itself: the system effect lives in
 * `BlockedNumberContract`, which stores no reason or date. This record only
 * enriches the in-app blocked list; a number blocked via system settings
 * has no row here and lists with null reason/date.
 */
@Entity(tableName = "blocked_senders")
data class BlockedSenderRecordEntity(
    @PrimaryKey val number: String,
    val reason: String?,
    val blockedAtMillis: Long,
)

@Dao
interface BlockedSenderRecordDao {

    @Query("SELECT * FROM blocked_senders")
    suspend fun all(): List<BlockedSenderRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: BlockedSenderRecordEntity)

    @Query("DELETE FROM blocked_senders WHERE number = :number")
    suspend fun remove(number: String)
}
