package com.pakat.core.domain.repository

/**
 * Pin / Archive / Mute writes (spec 01 §7.1–7.2) over the ThreadMetadata
 * overlay. Each returns whether the change was persisted; while the DB
 * is unhealthy the write reports false and the UI keeps the old state —
 * organisation state is PAKAT-local, so a failed write must never look
 * successful.
 */
interface ConversationOrganisationRepository {

    suspend fun setPinned(threadId: Long, pinned: Boolean): Boolean

    suspend fun setArchived(threadId: Long, archived: Boolean): Boolean

    suspend fun setMuted(threadId: Long, muted: Boolean): Boolean
}
