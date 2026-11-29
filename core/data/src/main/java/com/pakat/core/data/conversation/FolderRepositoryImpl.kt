package com.pakat.core.data.conversation

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.FolderEntity
import com.pakat.core.data.db.FolderMembershipEntity
import com.pakat.core.domain.model.Folder
import com.pakat.core.domain.model.SmartRule
import com.pakat.core.domain.repository.FolderRepository

/**
 * [FolderRepository] over the encrypted DB (DB v7 `folders` +
 * `folder_memberships`). Every operation goes through [DbSession]:
 * reads fail soft, writes report whether they persisted.
 */
class FolderRepositoryImpl(
    private val session: DbSession,
) : FolderRepository {

    override suspend fun listFolders(): List<Folder> =
        runCatching {
            session.awaitDatabase()?.folderDao()?.getAll()
                ?.map { it.toDomain() }
                .orEmpty()
        }.getOrDefault(emptyList())

    override suspend fun createFolder(name: String, smartRule: SmartRule?): Long? =
        runCatching {
            val dao = session.awaitDatabase()?.folderDao() ?: return null
            val (kind, ruleText) = when (smartRule) {
                null -> KIND_CUSTOM to null
                is SmartRule.SenderContains -> KIND_SMART_SENDER to smartRule.text
                is SmartRule.SnippetContains -> KIND_SMART_SNIPPET to smartRule.text
            }
            dao.insert(FolderEntity(name = name, kind = kind, ruleText = ruleText))
        }.getOrNull()

    override suspend fun renameFolder(folderId: Long, name: String): Boolean =
        runCatching {
            val dao = session.awaitDatabase()?.folderDao() ?: return false
            dao.rename(folderId, name) > 0
        }.getOrDefault(false)

    override suspend fun deleteFolder(folderId: Long): Boolean =
        runCatching {
            val dao = session.awaitDatabase()?.folderDao() ?: return false
            dao.clearMemberships(folderId)
            dao.delete(folderId) > 0
        }.getOrDefault(false)

    override suspend fun setMembership(
        folderId: Long,
        threadId: Long,
        member: Boolean,
    ): Boolean = runCatching {
        val dao = session.awaitDatabase()?.folderDao() ?: return false
        if (member) {
            dao.addMembership(FolderMembershipEntity(folderId, threadId))
        } else {
            dao.removeMembership(folderId, threadId)
        }
        true
    }.getOrDefault(false)

    override suspend fun folderThreadIds(folderId: Long): Set<Long> =
        runCatching {
            session.awaitDatabase()?.folderDao()?.threadIds(folderId)
                ?.toSet()
                .orEmpty()
        }.getOrDefault(emptySet())

    override suspend fun threadFolderIds(threadId: Long): Set<Long> =
        runCatching {
            session.awaitDatabase()?.folderDao()?.folderIds(threadId)
                ?.toSet()
                .orEmpty()
        }.getOrDefault(emptySet())

    private fun FolderEntity.toDomain(): Folder = Folder(
        id = id,
        name = name,
        smartRule = when (kind) {
            KIND_SMART_SENDER -> ruleText?.let { SmartRule.SenderContains(it) }
            KIND_SMART_SNIPPET -> ruleText?.let { SmartRule.SnippetContains(it) }
            else -> null
        },
    )

    private companion object {
        const val KIND_CUSTOM = "CUSTOM"
        const val KIND_SMART_SENDER = "SMART_SENDER"
        const val KIND_SMART_SNIPPET = "SMART_SNIPPET"
    }
}
