package com.pakat.core.data.notifications

import com.pakat.core.data.db.AppSettingsEntity
import com.pakat.core.data.db.DbSession
import com.pakat.core.domain.model.LockScreenPrivacy
import com.pakat.core.domain.repository.NotificationPreferencesRepository

/** §11 preferences over the AppSettings table; reads fail soft to FULL. */
class NotificationPreferencesRepositoryImpl(
    private val session: DbSession,
) : NotificationPreferencesRepository {

    override suspend fun lockScreenPrivacy(): LockScreenPrivacy {
        val database = session.awaitDatabase() ?: return LockScreenPrivacy.FULL
        val stored = runCatching {
            database.appSettingsDao().get(KEY_PRIVACY)
        }.getOrNull()
        return runCatching {
            stored?.let { LockScreenPrivacy.valueOf(it) }
        }.getOrNull() ?: LockScreenPrivacy.FULL
    }

    override suspend fun setLockScreenPrivacy(privacy: LockScreenPrivacy): Boolean {
        val database = session.awaitDatabase() ?: return false
        return runCatching {
            database.appSettingsDao().put(AppSettingsEntity(KEY_PRIVACY, privacy.name))
            true
        }.getOrDefault(false)
    }

    private companion object {
        const val KEY_PRIVACY = "notifications.lockscreen_privacy"
    }
}
