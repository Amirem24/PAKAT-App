package com.pakat.core.domain.repository

import com.pakat.core.domain.model.Folder
import com.pakat.core.domain.model.InboxMode
import com.pakat.core.domain.model.SmartRule

/**
 * User folders (§4.4 Folder / FolderMembership) and the inbox layout
 * preference (§7.1). All state lives in the encrypted DB through
 * DbSession: reads fail soft (empty/defaults), writes report whether
 * they persisted.
 */
interface FolderRepository {

    suspend fun listFolders(): List<Folder>

    /** Creates a folder; returns its id, or null when the write failed. */
    suspend fun createFolder(name: String, smartRule: SmartRule? = null): Long?

    suspend fun renameFolder(folderId: Long, name: String): Boolean

    /** Deletes the folder and its memberships (never any conversation). */
    suspend fun deleteFolder(folderId: Long): Boolean

    suspend fun setMembership(folderId: Long, threadId: Long, member: Boolean): Boolean

    /** Thread ids explicitly assigned to a custom folder. */
    suspend fun folderThreadIds(folderId: Long): Set<Long>

    /** Folder ids a thread is explicitly assigned to. */
    suspend fun threadFolderIds(threadId: Long): Set<Long>
}

/** The §7.1 inbox layout preference (AppSettings-backed). */
interface InboxPreferencesRepository {

    suspend fun inboxMode(): InboxMode

    suspend fun setInboxMode(mode: InboxMode): Boolean
}
