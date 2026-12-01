package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Personal AI Profile weights (spec 02 §6.3, DB v15): the sparse
 * FTRL accumulators, one row per touched feature hash. Only these
 * numbers are stored — never message text (§6.1/§9.3).
 */
@Entity(tableName = "personal_profile_weights")
data class PersonalProfileWeightEntity(
    @PrimaryKey val featureIndex: Int,
    val z: Double,
    val n: Double,
)

@Dao
interface PersonalProfileDao {

    @Query("SELECT * FROM personal_profile_weights")
    suspend fun all(): List<PersonalProfileWeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<PersonalProfileWeightEntity>)

    @Query("DELETE FROM personal_profile_weights")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM personal_profile_weights")
    suspend fun count(): Int
}
