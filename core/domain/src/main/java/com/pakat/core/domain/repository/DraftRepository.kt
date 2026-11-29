package com.pakat.core.domain.repository

import com.pakat.core.domain.model.Draft

/**
 * Composer drafts (spec 01 §9) in the encrypted DB. Writes report
 * success; while the DB is unhealthy a save reports false and the
 * composer keeps its in-memory text — a draft is never silently
 * half-persisted.
 */
interface DraftRepository {

    /** The draft attached to a conversation, or null. */
    suspend fun draftForThread(threadId: Long): Draft?

    /** All drafts, newest first (the Drafts view). */
    suspend fun drafts(): List<Draft>

    /** Creates or replaces the draft for its thread (or a standalone draft). */
    suspend fun saveDraft(draft: Draft): Boolean

    /** Removes a draft (sent, discarded, or deleted conversation). */
    suspend fun deleteDraft(id: Long): Boolean
}
