package com.pakat.core.domain.repository

import com.pakat.core.domain.model.LockScreenPrivacy

/** User-level notification preferences (§11), stored in AppSettings. */
interface NotificationPreferencesRepository {
    suspend fun lockScreenPrivacy(): LockScreenPrivacy
    suspend fun setLockScreenPrivacy(privacy: LockScreenPrivacy): Boolean
}
