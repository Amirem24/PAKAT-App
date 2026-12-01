package com.pakat.core.data.db

import android.content.Context
import androidx.room.Room
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Builds [PakatDatabase] over SQLCipher and verifies it into a health state.
 *
 * [openVerified] is the only sanctioned way to obtain a usable DB: it runs a
 * real probe query on every open (a wrong key or a damaged header fails
 * there), plus SQLCipher's full `cipher_integrity_check` when the file was
 * just created or migrated — the two moments its content is new. The full
 * check is O(file size) and ran on every cold start until 2026-11-30, when
 * the owner reported the conversation list lagging on app open; steady-state
 * corruption past the probe page still fails closed at read time (SQLCipher
 * authenticates every page it reads). Only after verification is the
 * monitor marked [com.pakat.core.domain.DbHealth.HEALTHY]; any failure is
 * mapped onto the health state machine and rethrown — the DB layer stays
 * fail-closed (spec 01 §4.1.1).
 */
object PakatDatabaseFactory {

    const val DATABASE_NAME = "pakat.db"

    init {
        System.loadLibrary("sqlcipher")
    }

    fun create(context: Context, passphrase: ByteArray, name: String = DATABASE_NAME): PakatDatabase =
        Room.databaseBuilder(context.applicationContext, PakatDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .addMigrations(
                MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
                MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14,
                MIGRATION_14_15,
                MIGRATION_15_16,
            )
            .build()

    /** v11 → v12: adds the §9 `scheduled_messages` table (additive only). */
    val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `scheduled_messages` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`threadId` INTEGER NOT NULL, " +
                    "`recipients` TEXT NOT NULL, " +
                    "`body` TEXT NOT NULL, " +
                    "`subscriptionId` INTEGER, " +
                    "`sendAtMillis` INTEGER NOT NULL, " +
                    "`wallTimeIso` TEXT NOT NULL, " +
                    "`zoneId` TEXT NOT NULL, " +
                    "`state` TEXT NOT NULL, " +
                    "`failureReason` TEXT)",
            )
        }
    }

    /** v10 → v11: adds the §10 `contact_profiles` table (additive only). */
    val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `contact_profiles` (" +
                    "`address` TEXT NOT NULL, " +
                    "`alias` TEXT, " +
                    "`favorite` INTEGER NOT NULL, " +
                    "`category` TEXT, " +
                    "`trusted` INTEGER NOT NULL, " +
                    "`notifyPreference` TEXT NOT NULL, " +
                    "PRIMARY KEY(`address`))",
            )
        }
    }

    /** v9 → v10: adds the §8 `message_fts` FTS4 index inside the encrypted DB. */
    val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE VIRTUAL TABLE IF NOT EXISTS `message_fts` USING FTS4(" +
                    "`providerId` TEXT NOT NULL, " +
                    "`transport` TEXT NOT NULL, " +
                    "`threadId` TEXT NOT NULL, " +
                    "`address` TEXT NOT NULL, " +
                    "`body` TEXT NOT NULL, " +
                    "`bodyOriginal` TEXT NOT NULL, " +
                    "`timestampMillis` TEXT NOT NULL)",
            )
        }
    }

    /** v8 → v9: adds the §4.4 `reactions` table (additive only). */
    val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `reactions` (" +
                    "`providerId` INTEGER NOT NULL, " +
                    "`transportType` TEXT NOT NULL, " +
                    "`emoji` TEXT NOT NULL, " +
                    "`updatedAtMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`providerId`, `transportType`))",
            )
        }
    }

    /** v7 → v8: adds the §4.4/§7.4 `trash_snapshots` + messages tables (additive only). */
    val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `trash_snapshots` (" +
                    "`snapshotId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`threadId` INTEGER NOT NULL, " +
                    "`addresses` TEXT NOT NULL, " +
                    "`providerFingerprint` TEXT NOT NULL, " +
                    "`trashedAtMillis` INTEGER NOT NULL)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `trash_snapshot_messages` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`snapshotId` INTEGER NOT NULL, " +
                    "`providerId` INTEGER NOT NULL, " +
                    "`transport` TEXT NOT NULL, " +
                    "`address` TEXT NOT NULL, " +
                    "`body` TEXT NOT NULL, " +
                    "`timestampMillis` INTEGER NOT NULL, " +
                    "`read` INTEGER NOT NULL, " +
                    "`outgoing` INTEGER NOT NULL, " +
                    "`subscriptionId` INTEGER)",
            )
        }
    }

    /** v6 → v7: adds the §4.4 `folders` + `folder_memberships` tables (additive only). */
    val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `folders` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`kind` TEXT NOT NULL, " +
                    "`ruleText` TEXT)",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `folder_memberships` (" +
                    "`folderId` INTEGER NOT NULL, " +
                    "`threadId` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`folderId`, `threadId`))",
            )
        }
    }

    /** v5 → v6: adds the §4.4/§9 `drafts` table (additive only). */
    val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `drafts` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`threadId` INTEGER, " +
                    "`recipients` TEXT NOT NULL, " +
                    "`body` TEXT NOT NULL, " +
                    "`simSubscriptionId` INTEGER, " +
                    "`attachmentUris` TEXT NOT NULL, " +
                    "`updatedAtMillis` INTEGER NOT NULL)",
            )
        }
    }

    /** v4 → v5: adds the §7.5 `blocked_senders` reason/date records (additive only). */
    val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `blocked_senders` (" +
                    "`number` TEXT NOT NULL, " +
                    "`reason` TEXT, " +
                    "`blockedAtMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`number`))",
            )
        }
    }

    /** v3 → v4: adds the §4.4 `thread_metadata` table (additive only). */
    val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `thread_metadata` (" +
                    "`threadId` INTEGER NOT NULL, " +
                    "`pinned` INTEGER NOT NULL, " +
                    "`archived` INTEGER NOT NULL, " +
                    "`muted` INTEGER NOT NULL, " +
                    "`folderId` INTEGER, " +
                    "`customTitle` TEXT, " +
                    "`simSubscriptionId` INTEGER, " +
                    "PRIMARY KEY(`threadId`))",
            )
        }
    }

    /** v2 → v3: adds the §4.4 `sim_labels` table (additive only). */
    val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `sim_labels` (" +
                    "`subscriptionId` INTEGER NOT NULL, " +
                    "`label` TEXT NOT NULL, " +
                    "PRIMARY KEY(`subscriptionId`))",
            )
        }
    }

    /** v1 → v2: adds the §4.4 `message_metadata` table (additive only). */
    val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
        override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `message_metadata` (" +
                    "`providerId` INTEGER NOT NULL, " +
                    "`transportType` TEXT NOT NULL, " +
                    "`aiCategory` TEXT, " +
                    "`labelsCsv` TEXT, " +
                    "`quarantined` INTEGER NOT NULL, " +
                    "`pinned` INTEGER NOT NULL, " +
                    "`note` TEXT, " +
                    "`analyzedAtMillis` INTEGER, " +
                    "`discoveredAtMillis` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`providerId`, `transportType`))",
            )
        }
    }

    /**
     * Opens the DB, verifies integrity, and records the outcome in [monitor].
     * Returns the verified DB on success; throws the original failure after
     * recording the mapped health state.
     */
    suspend fun openVerified(
        context: Context,
        keyManager: DatabaseKeyManager,
        monitor: DbHealthMonitor,
        name: String = DATABASE_NAME,
    ): PakatDatabase {
        val fileExisted = context.getDatabasePath(name).exists()
        val db = try {
            create(context, keyManager.obtainKey(), name)
        } catch (e: Exception) {
            monitor.onOpenFailed(e)
            throw e
        }
        try {
            // Force the open + schema creation/migration (the probe query
            // is also the every-open key/header verification).
            db.appSettingsDao().get(HEALTH_PROBE_KEY)
            // The full integrity check runs when the file is new or its
            // schema version moved since the last verified open (tracked
            // in a plain marker — the DB itself cannot be read pre-open).
            val prefs = context.getSharedPreferences(VERIFY_PREFS, Context.MODE_PRIVATE)
            val markerKey = VERIFIED_VERSION_PREFIX + name
            val currentVersion = db.openHelper.writableDatabase.version
            if (!fileExisted || prefs.getInt(markerKey, -1) != currentVersion) {
                val cursor = db.openHelper.writableDatabase
                    .query("PRAGMA cipher_integrity_check")
                cursor.use {
                    if (it.moveToFirst()) {
                        // Any row from cipher_integrity_check reports corruption.
                        throw IllegalStateException("cipher_integrity_check reported errors")
                    }
                }
                prefs.edit().putInt(markerKey, currentVersion).apply()
            }
            monitor.onOpenSucceeded()
            return db
        } catch (e: Exception) {
            runCatching { db.close() }
            monitor.onOpenFailed(e)
            throw e
        }
    }

    private const val VERIFY_PREFS = "pakat_db_verify"
    private const val VERIFIED_VERSION_PREFIX = "verified_version_"

    private const val HEALTH_PROBE_KEY = "__health_probe__"
}

/** v12 → v13 (M3a step 4): sender_reputation aggregates (spec 02 §7). */
val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `sender_reputation` (" +
                "`addressKey` TEXT NOT NULL, " +
                "`totalAnalyzed` INTEGER NOT NULL, " +
                "`riskyCount` INTEGER NOT NULL, " +
                "`promoCount` INTEGER NOT NULL, " +
                "`protectedCount` INTEGER NOT NULL, " +
                "`recentRiskyCsv` TEXT NOT NULL, " +
                "PRIMARY KEY(`addressKey`))",
        )
    }
}

/** v13 → v14 (M3a step 5): verdict columns + thread id on message_metadata. */
val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `message_metadata` ADD COLUMN `riskScore` REAL")
        db.execSQL(
            "ALTER TABLE `message_metadata` ADD COLUMN `protectedFlag` " +
                "INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL("ALTER TABLE `message_metadata` ADD COLUMN `reasonCodesCsv` TEXT")
        db.execSQL("ALTER TABLE `message_metadata` ADD COLUMN `threadId` INTEGER")
    }
}

/** v14 → v15 (M3b step 6): Personal AI Profile FTRL accumulators. */
val MIGRATION_14_15 = object : androidx.room.migration.Migration(14, 15) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `personal_profile_weights` (" +
                "`featureIndex` INTEGER NOT NULL, " +
                "`z` REAL NOT NULL, " +
                "`n` REAL NOT NULL, " +
                "PRIMARY KEY(`featureIndex`))",
        )
    }
}

/** v15 → v16 (M3c step 2): automatic-quarantine marker. */
val MIGRATION_15_16 = object : androidx.room.migration.Migration(15, 16) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "ALTER TABLE `message_metadata` ADD COLUMN `quarantinedAuto` " +
                "INTEGER NOT NULL DEFAULT 0",
        )
    }
}
