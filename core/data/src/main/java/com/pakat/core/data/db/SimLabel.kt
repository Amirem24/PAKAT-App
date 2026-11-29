package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * `SimLabel` from the spec 01 §4.4 local data model: the user's custom label
 * for one SIM subscription. PK: `subscriptionId` (§4.4). The telephony-side
 * facts (slot, carrier, display name) come from
 * [com.pakat.core.domain.model.SimInfo]; only the user's override lives here.
 */
@Entity(tableName = "sim_labels")
data class SimLabelEntity(
    @PrimaryKey val subscriptionId: Int,
    val label: String,
)

@Dao
interface SimLabelDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: SimLabelEntity)

    @Query("SELECT * FROM sim_labels")
    suspend fun all(): List<SimLabelEntity>

    @Query("DELETE FROM sim_labels WHERE subscriptionId = :subscriptionId")
    suspend fun clear(subscriptionId: Int)
}
