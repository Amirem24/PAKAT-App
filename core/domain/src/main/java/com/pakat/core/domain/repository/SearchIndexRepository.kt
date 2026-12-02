package com.pakat.core.domain.repository

import com.pakat.core.domain.model.SearchFilters
import com.pakat.core.domain.model.SearchHit

/**
 * The encrypted full-text search index (spec 01 §8; M2c step 1). The
 * FTS table lives inside the same SQLCipher database as all other Room
 * tables — no plaintext index exists anywhere. Sync is scan-based and
 * incremental: Provider rows missing from the index are added, index
 * rows whose Provider row vanished are removed, so a rebuild after DB
 * recovery converges to the same state (M2c exit criterion).
 */
interface SearchIndexRepository {

    /**
     * Incremental sync from the Provider. Returns how many messages
     * were newly indexed (0 when already in sync). Never throws:
     * an unhealthy DB or Provider failure reports 0.
     */
    suspend fun syncNewMessages(): Int

    /** Full-text search over normalized bodies; newest first. */
    suspend fun search(query: String, limit: Int = 50): List<SearchHit>

    /**
     * Issue #114: full-text search with the §8 [filters] applied in
     * the index query itself (date range over the indexed timestamp,
     * link presence, AI category via the verdict store, pinned
     * threads via the thread overlay) — not by trimming an
     * unfiltered result list in memory.
     */
    suspend fun search(
        query: String,
        filters: SearchFilters,
        limit: Int = 50,
    ): List<SearchHit>

    /** How many messages the index currently holds. */
    suspend fun indexedCount(): Int
}
