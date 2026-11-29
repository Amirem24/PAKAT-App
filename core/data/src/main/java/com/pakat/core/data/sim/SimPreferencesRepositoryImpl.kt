package com.pakat.core.data.sim

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.SimLabelEntity
import com.pakat.core.data.db.ThreadMetadataEntity
import com.pakat.core.domain.repository.SimPreferencesRepository

/**
 * [SimPreferencesRepository] over the encrypted DB via [DbSession]: every
 * access goes through the health gate, so an unhealthy DB reads as
 * "no preference stored" and refuses writes — preferences never bypass
 * the fail-closed DB contract (spec 01 §4.1.1).
 */
class SimPreferencesRepositoryImpl(
    private val session: DbSession,
) : SimPreferencesRepository {

    override suspend fun conversationSim(threadId: Long): Int? =
        session.databaseOrNull()?.threadMetadataDao()?.get(threadId)?.simSubscriptionId

    override suspend fun setConversationSim(threadId: Long, subscriptionId: Int?): Boolean {
        val dao = session.databaseOrNull()?.threadMetadataDao() ?: return false
        dao.insertIfAbsent(ThreadMetadataEntity(threadId = threadId))
        dao.updateSim(threadId, subscriptionId)
        return true
    }

    override suspend fun appDefaultSim(): Int? =
        session.databaseOrNull()?.appSettingsDao()?.get(KEY_DEFAULT_SIM)?.toIntOrNull()

    override suspend fun setAppDefaultSim(subscriptionId: Int?): Boolean {
        val dao = session.databaseOrNull()?.appSettingsDao() ?: return false
        dao.put(
            com.pakat.core.data.db.AppSettingsEntity(
                key = KEY_DEFAULT_SIM,
                value = subscriptionId?.toString() ?: "",
            ),
        )
        return true
    }

    override suspend fun simLabel(subscriptionId: Int): String? =
        session.databaseOrNull()?.simLabelDao()?.all()
            ?.firstOrNull { it.subscriptionId == subscriptionId }?.label

    override suspend fun setSimLabel(subscriptionId: Int, label: String?): Boolean {
        val dao = session.databaseOrNull()?.simLabelDao() ?: return false
        if (label.isNullOrBlank()) {
            dao.clear(subscriptionId)
        } else {
            dao.put(SimLabelEntity(subscriptionId = subscriptionId, label = label))
        }
        return true
    }

    private companion object {
        const val KEY_DEFAULT_SIM = "sim.default_subscription_id"
    }
}
