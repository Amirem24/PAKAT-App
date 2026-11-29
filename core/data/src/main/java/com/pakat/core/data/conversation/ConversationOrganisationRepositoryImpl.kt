package com.pakat.core.data.conversation

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.ThreadMetadataEntity
import com.pakat.core.domain.repository.ConversationOrganisationRepository

/**
 * [ConversationOrganisationRepository] over the encrypted DB via
 * [DbSession]: insert-if-absent then update the one field, the same
 * shape as the SIM-choice writes. Unhealthy DB → false, nothing faked.
 */
class ConversationOrganisationRepositoryImpl(
    private val session: DbSession,
) : ConversationOrganisationRepository {

    override suspend fun setPinned(threadId: Long, pinned: Boolean): Boolean =
        update(threadId) { it.updatePinned(threadId, pinned) }

    override suspend fun setArchived(threadId: Long, archived: Boolean): Boolean =
        update(threadId) { it.updateArchived(threadId, archived) }

    override suspend fun setMuted(threadId: Long, muted: Boolean): Boolean =
        update(threadId) { it.updateMuted(threadId, muted) }

    private suspend fun update(
        threadId: Long,
        write: suspend (com.pakat.core.data.db.ThreadMetadataDao) -> Unit,
    ): Boolean {
        val dao = session.databaseOrNull()?.threadMetadataDao() ?: return false
        dao.insertIfAbsent(ThreadMetadataEntity(threadId = threadId))
        write(dao)
        return true
    }
}
