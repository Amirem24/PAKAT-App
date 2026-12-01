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
    /** Analysis verdict fields (DB v14, spec 02 §8). */
    val riskScore: Double? = null,
    val protectedFlag: Boolean = false,
    val reasonCodesCsv: String? = null,
    val threadId: Long? = null,
    /** DB v16 (M3c): this quarantine was automatic (Protective). */
    val quarantinedAuto: Boolean = false,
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

    /** Stores one analysis verdict (M3a); written once per message version. */
    @Query(
        "UPDATE message_metadata SET aiCategory = :category, labelsCsv = :labelsCsv, " +
            "riskScore = :riskScore, protectedFlag = :protectedFlag, " +
            "reasonCodesCsv = :reasonCodesCsv, threadId = :threadId, " +
            "analyzedAtMillis = :analyzedAtMillis " +
            "WHERE providerId = :providerId AND transportType = :transportType",
    )
    suspend fun updateAnalysis(
        providerId: Long,
        transportType: String,
        category: String?,
        labelsCsv: String?,
        riskScore: Double?,
        protectedFlag: Boolean,
        reasonCodesCsv: String?,
        threadId: Long?,
        analyzedAtMillis: Long,
    )

    /** Threads containing at least one quarantined message (§7.2). */
    @Query(
        "SELECT DISTINCT threadId FROM message_metadata " +
            "WHERE quarantined = 1 AND threadId IS NOT NULL",
    )
    suspend fun quarantinedThreadIds(): List<Long>

    /**
     * Manual per-message quarantine (§8.4 — the only quarantine in
     * Advisory). Also backfills threadId when the row predates
     * analysis: without it the thread can never be segregated by
     * [quarantinedThreadIds] (device bug, 2026-12-01).
     */
    @Query(
        "UPDATE message_metadata SET quarantined = :quarantined, " +
            "quarantinedAuto = 0, " +
            "threadId = COALESCE(threadId, :threadId) " +
            "WHERE providerId = :providerId AND transportType = :transportType",
    )
    suspend fun setQuarantined(
        providerId: Long,
        transportType: String,
        quarantined: Boolean,
        threadId: Long?,
    )

    /**
     * Automatic quarantine (M3c, Protective mode): sets the flag
     * and the auto marker, so a later user release / not-spam can
     * be counted as feedback about the automation. Manual actions
     * always clear the marker (the row becomes user-owned).
     */
    @Query(
        "UPDATE message_metadata SET quarantined = 1, quarantinedAuto = 1, " +
            "threadId = COALESCE(threadId, :threadId) " +
            "WHERE providerId = :providerId AND transportType = :transportType",
    )
    suspend fun setQuarantinedAuto(
        providerId: Long,
        transportType: String,
        threadId: Long?,
    )

    /** Batch row load for one transport (thread-screen verdict join). */
    @Query(
        "SELECT * FROM message_metadata WHERE transportType = :transportType " +
            "AND providerId IN (:providerIds)",
    )
    suspend fun getByIds(
        transportType: String,
        providerIds: List<Long>,
    ): List<MessageMetadataEntity>

    /** Verdict rows for a set of threads (list-screen badge join). */
    @Query(
        "SELECT * FROM message_metadata WHERE threadId IN (:threadIds) " +
            "AND analyzedAtMillis IS NOT NULL",
    )
    suspend fun verdictRowsForThreads(threadIds: List<Long>): List<MessageMetadataEntity>

    /** User feedback marker (the note column carries `not_spam`). */
    @Query(
        "UPDATE message_metadata SET note = :note " +
            "WHERE providerId = :providerId AND transportType = :transportType",
    )
    suspend fun updateNote(providerId: Long, transportType: String, note: String?)
}
