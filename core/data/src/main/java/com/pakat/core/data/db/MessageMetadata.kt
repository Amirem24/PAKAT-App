package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * `MessageMetadata` from the spec 01 §4.4 local data model: everything PAKAT
 * knows ABOUT a message — never the message itself. The Telephony Provider
 * stays the source of truth; deleting a row here never deletes a message.
 *
 * Composite PK: `providerId` + `transportType` (§4.4). A row with
 * `analyzedAtMillis == null` means "discovered by reconciliation, analysis
 * pending" — its effective verdict is `Unknown` (§6.1), and no AI fields are
 * populated until the M3a analysis pipeline runs.
 */
@Entity(
    tableName = "message_metadata",
    primaryKeys = ["providerId", "transportType"],
)
data class MessageMetadataEntity(
    val providerId: Long,
    val transportType: String,
    val aiCategory: String? = null,
    val labelsCsv: String? = null,
    val quarantined: Boolean = false,
    val pinned: Boolean = false,
    val note: String? = null,
    val analyzedAtMillis: Long? = null,
    val discoveredAtMillis: Long,
) {
    companion object {
        const val TRANSPORT_SMS = "SMS"
        const val TRANSPORT_MMS = "MMS"
    }
}

@Dao
interface MessageMetadataDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(entity: MessageMetadataEntity): Long

    @Query("SELECT providerId FROM message_metadata WHERE transportType = :transportType")
    suspend fun providerIds(transportType: String): List<Long>

    @Query(
        "SELECT * FROM message_metadata WHERE providerId = :providerId AND transportType = :transportType",
    )
    suspend fun get(providerId: Long, transportType: String): MessageMetadataEntity?

    @Query("SELECT COUNT(*) FROM message_metadata")
    suspend fun count(): Int

    /** Quarantined-message counter for the Classic inbox (§7.1). */
    @Query("SELECT COUNT(*) FROM message_metadata WHERE quarantined = 1")
    suspend fun countQuarantined(): Int
}
