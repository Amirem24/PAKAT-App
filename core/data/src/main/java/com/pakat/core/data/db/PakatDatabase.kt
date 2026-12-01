package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase

/**
 * `AppSettings` from the spec 01 §4.4 local data model — the first §4.4 table
 * to land; the rest of the model arrives with its owning M1/M2 steps.
 */
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Dao
interface AppSettingsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: AppSettingsEntity)

    @Query("SELECT value FROM app_settings WHERE key = :key")
    suspend fun get(key: String): String?
}

/**
 * The single encrypted Room database (spec 01 §4.1.1): all Room tables —
 * metadata, FTS, Trash snapshots — live in this one SQLCipher DB.
 *
 * Schema export stays off for the spike; it is enabled with the migration
 * discipline when the full §4.4 model lands.
 */
@Database(
    entities = [
        AppSettingsEntity::class,
        MessageMetadataEntity::class,
        SimLabelEntity::class,
        ThreadMetadataEntity::class,
        BlockedSenderRecordEntity::class,
        DraftEntity::class,
        FolderEntity::class,
        FolderMembershipEntity::class,
        TrashSnapshotEntity::class,
        TrashSnapshotMessageEntity::class,
        ReactionEntity::class,
        MessageFtsEntity::class,
        ContactProfileEntity::class,
        ScheduledMessageEntity::class,
        SenderReputationEntity::class,
        PersonalProfileWeightEntity::class,
    ],
    version = 16,
    exportSchema = false,
)
abstract class PakatDatabase : RoomDatabase() {
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun messageMetadataDao(): MessageMetadataDao
    abstract fun simLabelDao(): SimLabelDao
    abstract fun threadMetadataDao(): ThreadMetadataDao
    abstract fun blockedSenderRecordDao(): BlockedSenderRecordDao
    abstract fun draftDao(): DraftDao
    abstract fun folderDao(): FolderDao
    abstract fun trashDao(): TrashDao
    abstract fun reactionDao(): ReactionDao
    abstract fun messageFtsDao(): MessageFtsDao
    abstract fun contactProfileDao(): ContactProfileDao
    abstract fun scheduledMessageDao(): ScheduledMessageDao
    abstract fun senderReputationDao(): SenderReputationDao
    abstract fun personalProfileDao(): PersonalProfileDao
}
