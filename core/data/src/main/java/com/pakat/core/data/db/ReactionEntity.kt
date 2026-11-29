package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * `Reaction` from the spec 01 §4.4 local data model (§7.3): one local
 * reaction per message, keyed by the message's composite identity —
 * the same (providerId, transportType) pair MessageMetadata uses.
 */
@Entity(
    tableName = "reactions",
    primaryKeys = ["providerId", "transportType"],
)
data class ReactionEntity(
    val providerId: Long,
    val transportType: String,
    val emoji: String,
    val updatedAtMillis: Long,
)

@Dao
interface ReactionDao {

    @Query(
        "SELECT * FROM reactions WHERE providerId = :providerId AND transportType = :transportType",
    )
    suspend fun get(providerId: Long, transportType: String): ReactionEntity?

    @Query(
        "SELECT * FROM reactions WHERE transportType = :transportType AND providerId IN (:providerIds)",
    )
    suspend fun getFor(providerIds: List<Long>, transportType: String): List<ReactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: ReactionEntity)

    @Query(
        "DELETE FROM reactions WHERE providerId = :providerId AND transportType = :transportType",
    )
    suspend fun delete(providerId: Long, transportType: String)
}
