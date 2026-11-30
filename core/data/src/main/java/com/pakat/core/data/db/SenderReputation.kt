package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Per-sender verdict aggregates (spec 02 §7) — DB v13. Recent risky
 * timestamps ride as a comma-joined ring (≤50) in one column: enough
 * for the burst/sustained windows without a second table.
 */
@Entity(tableName = "sender_reputation")
data class SenderReputationEntity(
    @PrimaryKey val addressKey: String,
    val totalAnalyzed: Int,
    val riskyCount: Int,
    val promoCount: Int,
    val protectedCount: Int,
    val recentRiskyCsv: String,
)

@Dao
interface SenderReputationDao {

    @Query("SELECT * FROM sender_reputation WHERE addressKey = :key")
    suspend fun get(key: String): SenderReputationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: SenderReputationEntity)
}
