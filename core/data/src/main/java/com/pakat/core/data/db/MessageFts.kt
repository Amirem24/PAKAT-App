package com.pakat.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery

/**
 * Full-text index over message bodies (spec 01 §8), an FTS4 virtual
 * table INSIDE the encrypted database — the index inherits SQLCipher
 * encryption; no plaintext index exists. All values are stored as text
 * (FTS columns are text by nature). `body` holds the SearchNormalizer
 * output that MATCH runs against (column-scoped); `bodyOriginal` keeps
 * the display text for search results. Epoch-millis timestamps are
 * 13-digit strings in this era, so text ordering = numeric ordering.
 */
@Fts4
@Entity(tableName = "message_fts")
data class MessageFtsEntity(
    val providerId: String,
    val transport: String,
    val threadId: String,
    val address: String,
    val body: String,
    val bodyOriginal: String,
    val timestampMillis: String,
)

/** (providerId, transport) projection for sync diffs. */
data class FtsKey(
    val providerId: String,
    val transport: String,
)

@Dao
interface MessageFtsDao {

    @Insert
    suspend fun insertAll(items: List<MessageFtsEntity>)

    @Query("SELECT providerId, transport FROM message_fts")
    suspend fun allKeys(): List<FtsKey>

    @Query("SELECT COUNT(*) FROM message_fts")
    suspend fun count(): Int

    @Query(
        "SELECT * FROM message_fts WHERE message_fts MATCH :matchQuery " +
            "ORDER BY timestampMillis DESC LIMIT :limit",
    )
    suspend fun search(matchQuery: String, limit: Int): List<MessageFtsEntity>

    /** Issue #114: filtered search; the SQL is built by SearchQueryBuilder. */
    @RawQuery
    suspend fun searchRaw(query: SupportSQLiteQuery): List<MessageFtsEntity>

    @Query("DELETE FROM message_fts WHERE providerId = :providerId AND transport = :transport")
    suspend fun deleteKey(providerId: String, transport: String)

    @Query("DELETE FROM message_fts")
    suspend fun clear()
}
