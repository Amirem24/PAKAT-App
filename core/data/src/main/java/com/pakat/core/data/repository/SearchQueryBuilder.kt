package com.pakat.core.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.pakat.core.domain.model.SearchFilters

/**
 * Issue #114: builds the filtered search SQL over the encrypted FTS
 * index. Date bounds compare the indexed epoch-millis timestamp;
 * the category filter joins the verdict store (message_metadata,
 * keyed by provider id + transport, case-insensitive because the
 * index stores lowercase transports and the verdict store uppercase);
 * the pinned filter joins the thread overlay. The link filter reads
 * the stored original body. Pure string/args construction — unit
 * tested on the JVM.
 */
object SearchQueryBuilder {

    fun build(matchQuery: String, filters: SearchFilters, limit: Int): SupportSQLiteQuery {
        val args = mutableListOf<Any>(matchQuery)
        val sql = StringBuilder(
            "SELECT message_fts.* FROM message_fts " +
                "LEFT JOIN message_metadata m " +
                "ON m.providerId = CAST(message_fts.providerId AS INTEGER) " +
                "AND m.transportType = message_fts.transport COLLATE NOCASE " +
                "LEFT JOIN thread_metadata t " +
                "ON t.threadId = CAST(message_fts.threadId AS INTEGER) " +
                "WHERE message_fts MATCH ?",
        )
        val fromMillis = filters.fromMillis
        if (fromMillis != null) {
            sql.append(" AND CAST(message_fts.timestampMillis AS INTEGER) >= ?")
            args.add(fromMillis)
        }
        val toMillis = filters.toMillis
        if (toMillis != null) {
            sql.append(" AND CAST(message_fts.timestampMillis AS INTEGER) <= ?")
            args.add(toMillis)
        }
        if (filters.hasLink) {
            sql.append(" AND (message_fts.bodyOriginal LIKE '%http%' OR message_fts.bodyOriginal LIKE '%www.%')")
        }
        val category = filters.category
        if (category != null) {
            sql.append(" AND m.aiCategory = ?")
            args.add(category.name)
        }
        if (filters.pinnedOnly) {
            sql.append(" AND t.pinned = 1")
        }
        sql.append(" ORDER BY message_fts.timestampMillis DESC LIMIT ?")
        args.add(limit)
        return SimpleSQLiteQuery(sql.toString(), args.toTypedArray())
    }
}
