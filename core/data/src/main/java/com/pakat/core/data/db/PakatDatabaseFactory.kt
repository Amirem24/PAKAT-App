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

    fun create(
        context: Context,
        passphrase: ByteArray,
        name: String = DATABASE_NAME,
        callback: androidx.room.RoomDatabase.Callback? = null,
    ): PakatDatabase {
        val builder = Room.databaseBuilder(context.applicationContext, PakatDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
        if (callback != null) builder.addCallback(callback)
        return builder.build()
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
        val createdOrMigrated = java.util.concurrent.atomic.AtomicBoolean(false)
        val db = try {
            create(
                context,
                keyManager.obtainKey(),
                name,
                callback = object : androidx.room.RoomDatabase.Callback() {
                    override fun onCreate(connection: androidx.sqlite.db.SupportSQLiteDatabase) {
                        createdOrMigrated.set(true)
                    }

                    override fun onMigrate(
                        connection: androidx.sqlite.db.SupportSQLiteDatabase,
                        oldVersion: Int,
                        newVersion: Int,
                    ) {
                        createdOrMigrated.set(true)
                    }
                },
            )
        } catch (e: Exception) {
            monitor.onOpenFailed(e)
            throw e
        }
        try {
            // Force the open + schema creation/migration (the probe query
            // is also the every-open key/header verification).
            db.appSettingsDao().get(HEALTH_PROBE_KEY)
            if (!fileExisted || createdOrMigrated.get()) {
                val cursor = db.openHelper.writableDatabase
                    .query("PRAGMA cipher_integrity_check")
                cursor.use {
                    if (it.moveToFirst()) {
                        // Any row from cipher_integrity_check reports corruption.
                        throw IllegalStateException("cipher_integrity_check reported errors")
                    }
                }
            }
            monitor.onOpenSucceeded()
            return db
        } catch (e: Exception) {
            runCatching { db.close() }
            monitor.onOpenFailed(e)
            throw e
        }
    }

    private const val HEALTH_PROBE_KEY = "__health_probe__"
}
