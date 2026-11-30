package com.pakat.core.data.conversation

import com.pakat.core.data.db.AppSettingsEntity
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.ReactionEntity
import com.pakat.core.domain.repository.ReactionRepository

/**
 * [ReactionRepository] over the encrypted DB (DB v9 `reactions`).
 * The Tapback-SMS setting lives in AppSettings and defaults OFF (§7.3):
 * a stored value of exactly "true" is the only way it is on.
 */
class ReactionRepositoryImpl(
    private val session: DbSession,
) : ReactionRepository {

    override suspend fun reaction(providerId: Long, transport: String): String? =
        runCatching {
            session.awaitDatabase()?.reactionDao()?.get(providerId, transport)?.emoji
        }.getOrNull()

    override suspend fun reactionsFor(
        providerIds: List<Long>,
        transport: String,
    ): Map<Long, String> = runCatching {
        if (providerIds.isEmpty()) return emptyMap()
        session.awaitDatabase()?.reactionDao()?.getFor(providerIds, transport)
            ?.associate { it.providerId to it.emoji }
            .orEmpty()
    }.getOrDefault(emptyMap())

    override suspend fun setReaction(
        providerId: Long,
        transport: String,
        emoji: String?,
    ): Boolean = runCatching {
        val dao = session.awaitDatabase()?.reactionDao() ?: return false
        if (emoji == null) {
            dao.delete(providerId, transport)
        } else {
            dao.put(
                ReactionEntity(
                    providerId = providerId,
                    transportType = transport,
                    emoji = emoji,
                    updatedAtMillis = System.currentTimeMillis(),
                ),
            )
        }
        true
    }.getOrDefault(false)

    override suspend fun tapbackSmsEnabled(): Boolean =
        runCatching {
            session.awaitDatabase()?.appSettingsDao()?.get(KEY_TAPBACK_SMS) == "true"
        }.getOrDefault(false)

    override suspend fun setTapbackSmsEnabled(enabled: Boolean): Boolean =
        runCatching {
            val dao = session.awaitDatabase()?.appSettingsDao() ?: return false
            dao.put(AppSettingsEntity(key = KEY_TAPBACK_SMS, value = enabled.toString()))
            true
        }.getOrDefault(false)

    private companion object {
        const val KEY_TAPBACK_SMS = "reactions.tapback_sms"
    }
}
