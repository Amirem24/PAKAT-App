package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * `contact_profiles` (§4.4/§10): PAKAT's profile layer keyed by the
 * address as picked. notifyPreference stores the enum name.
 */
@Entity(tableName = "contact_profiles")
data class ContactProfileEntity(
    @PrimaryKey val address: String,
    val alias: String? = null,
    val favorite: Boolean = false,
    val category: String? = null,
    val trusted: Boolean = false,
    val notifyPreference: String = "DEFAULT",
)

@Dao
interface ContactProfileDao {

    @Query("SELECT * FROM contact_profiles")
    suspend fun getAll(): List<ContactProfileEntity>

    @Query("SELECT * FROM contact_profiles WHERE address = :address")
    suspend fun get(address: String): ContactProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ContactProfileEntity)

    @Query("DELETE FROM contact_profiles WHERE address = :address")
    suspend fun delete(address: String)
}
