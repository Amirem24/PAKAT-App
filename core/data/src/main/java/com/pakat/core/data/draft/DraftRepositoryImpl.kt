package com.pakat.core.data.draft

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.DraftEntity
import com.pakat.core.domain.model.Draft
import com.pakat.core.domain.repository.DraftRepository

/**
 * [DraftRepository] over the encrypted DB via [DbSession] (the
 * SimPreferences pattern): reads fail soft to "no draft", writes report
 * success — while the DB is unhealthy nothing is half-persisted (§9).
 */
class DraftRepositoryImpl(
    private val session: DbSession,
) : DraftRepository {

    override suspend fun draftForThread(threadId: Long): Draft? =
        session.databaseOrNull()?.draftDao()?.getByThread(threadId)?.toDomain()

    override suspend fun drafts(): List<Draft> =
        session.databaseOrNull()?.draftDao()?.getAll()?.map { it.toDomain() } ?: emptyList()

    override suspend fun saveDraft(draft: Draft): Boolean {
        val dao = session.databaseOrNull()?.draftDao() ?: return false
        // One draft per thread: replace the thread's row atomically-ish by
        // deleting first, then inserting the fresh copy.
        draft.threadId?.let { dao.deleteByThread(it) }
        if (draft.id != 0L && draft.threadId == null) dao.deleteById(draft.id)
        dao.upsert(draft.toEntity())
        return true
    }

    override suspend fun deleteDraft(id: Long): Boolean {
        val dao = session.databaseOrNull()?.draftDao() ?: return false
        dao.deleteById(id)
        return true
    }

    private fun DraftEntity.toDomain(): Draft = Draft(
        id = id,
        threadId = threadId,
        recipients = recipients.splitLines(),
        body = body,
        simSubscriptionId = simSubscriptionId,
        attachmentUris = attachmentUris.splitLines(),
        updatedAtMillis = updatedAtMillis,
    )

    private fun Draft.toEntity(): DraftEntity = DraftEntity(
        // Thread drafts are re-inserted fresh (saveDraft deleted the old
        // row); standalone drafts keep their id for REPLACE semantics.
        id = if (threadId != null) 0 else id,
        threadId = threadId,
        recipients = recipients.joinToString("\n"),
        body = body,
        simSubscriptionId = simSubscriptionId,
        attachmentUris = attachmentUris.joinToString("\n"),
        updatedAtMillis = updatedAtMillis,
    )

    private fun String.splitLines(): List<String> =
        if (isEmpty()) emptyList() else split('\n')
}
