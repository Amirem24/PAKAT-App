package com.pakat.core.data.conversation

import com.pakat.core.data.db.AppSettingsEntity
import com.pakat.core.data.db.DbSession
import com.pakat.core.domain.model.InboxMode
import com.pakat.core.domain.repository.InboxPreferencesRepository

/**
 * [InboxPreferencesRepository]: the §7.1 layout choice as one
 * AppSettings value. Reads fail soft to CLASSIC (the spec default).
 */
class InboxPreferencesRepositoryImpl(
    private val session: DbSession,
) : InboxPreferencesRepository {

    override suspend fun inboxMode(): InboxMode =
        runCatching {
            val stored = session.awaitDatabase()?.appSettingsDao()?.get(KEY_INBOX_MODE)
            InboxMode.fromStored(stored)
        }.getOrDefault(InboxMode.CLASSIC)

    override suspend fun setInboxMode(mode: InboxMode): Boolean =
        runCatching {
            val dao = session.awaitDatabase()?.appSettingsDao() ?: return false
            dao.put(AppSettingsEntity(key = KEY_INBOX_MODE, value = mode.name))
            true
        }.getOrDefault(false)

    private companion object {
        const val KEY_INBOX_MODE = "inbox.mode"
    }
}
