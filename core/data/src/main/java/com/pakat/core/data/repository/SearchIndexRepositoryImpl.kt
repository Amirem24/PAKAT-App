package com.pakat.core.data.repository

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.MessageFtsEntity
import com.pakat.core.domain.model.SearchFilters
import com.pakat.core.domain.model.SearchHit
import com.pakat.core.domain.model.SearchNormalizer
import com.pakat.core.domain.repository.SearchIndexRepository
import com.pakat.core.domain.repository.TelephonyRepository
import javax.inject.Inject

/**
 * Scan-based incremental FTS sync (§8): diffs the Provider's SMS rows
 * against the index keys — missing rows are inserted (normalized),
 * vanished rows are deleted — so the pass is idempotent, resumable
 * (a cancelled pass simply leaves work for the next one) and converges
 * after a DB rebuild. Chunked inserts keep any single transaction
 * small; the pass runs on WorkManager, never on a UI path.
 */
class SearchIndexRepositoryImpl @Inject constructor(
    private val session: DbSession,
    private val telephonyRepository: TelephonyRepository,
) : SearchIndexRepository {

    override suspend fun syncNewMessages(): Int {
        val database = session.awaitDatabase() ?: return 0
        val dao = database.messageFtsDao()
        val providerRows = telephonyRepository.listSmsForSearchIndex(MAX_SCAN_ROWS)
        if (providerRows.isEmpty()) return 0

        val existing = dao.allKeys()
            .map { "${it.transport}:${it.providerId}" }
            .toHashSet()
        val providerKeys = providerRows
            .map { "$TRANSPORT_SMS:${it.providerId}" }
            .toHashSet()

        // Rows deleted from the Provider outside PAKAT (another app, a
        // system cleanup) leave the index too — SMS transport only;
        // other transports manage their own keys.
        dao.allKeys()
            .filter { it.transport == TRANSPORT_SMS && "${it.transport}:${it.providerId}" !in providerKeys }
            .forEach { dao.deleteKey(it.providerId, it.transport) }

        val missing = providerRows.filter { "$TRANSPORT_SMS:${it.providerId}" !in existing }
        missing.chunked(INSERT_CHUNK).forEach { chunk ->
            dao.insertAll(
                chunk.map { row ->
                    MessageFtsEntity(
                        providerId = row.providerId.toString(),
                        transport = TRANSPORT_SMS,
                        threadId = row.threadId.toString(),
                        address = row.address,
                        body = SearchNormalizer.normalize(row.body),
                        bodyOriginal = row.body,
                        timestampMillis = row.timestampMillis.toString(),
                    )
                },
            )
        }
        return missing.size
    }

    override suspend fun search(query: String, limit: Int): List<SearchHit> {
        val matchQuery = SearchNormalizer.toMatchQuery(query)
        if (matchQuery.isBlank()) return emptyList()
        val database = session.awaitDatabase() ?: return emptyList()
        return runCatching {
            database.messageFtsDao().search(matchQuery, limit).map { entity ->
                SearchHit(
                    providerId = entity.providerId.toLongOrNull() ?: 0L,
                    transport = entity.transport,
                    threadId = entity.threadId.toLongOrNull() ?: 0L,
                    address = entity.address,
                    body = entity.bodyOriginal,
                    timestampMillis = entity.timestampMillis.toLongOrNull() ?: 0L,
                )
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun search(
        query: String,
        filters: SearchFilters,
        limit: Int,
    ): List<SearchHit> {
        val matchQuery = SearchNormalizer.toMatchQuery(query)
        if (matchQuery.isBlank()) return emptyList()
        val database = session.awaitDatabase() ?: return emptyList()
        return runCatching {
            database.messageFtsDao()
                .searchRaw(SearchQueryBuilder.build(matchQuery, filters, limit))
                .map { entity ->
                    SearchHit(
                        providerId = entity.providerId.toLongOrNull() ?: 0L,
                        transport = entity.transport,
                        threadId = entity.threadId.toLongOrNull() ?: 0L,
                        address = entity.address,
                        body = entity.bodyOriginal,
                        timestampMillis = entity.timestampMillis.toLongOrNull() ?: 0L,
                    )
                }
        }.getOrDefault(emptyList())
    }

    override suspend fun indexedCount(): Int {
        val database = session.awaitDatabase() ?: return 0
        return runCatching { database.messageFtsDao().count() }.getOrDefault(0)
    }

    private companion object {
        const val TRANSPORT_SMS = "sms"
        const val MAX_SCAN_ROWS = 100_000
        const val INSERT_CHUNK = 500
    }
}
