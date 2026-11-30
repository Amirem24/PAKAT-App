package com.pakat.core.data.scheduled

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.ScheduledMessageEntity
import com.pakat.core.domain.model.ScheduledMessage
import com.pakat.core.domain.model.ScheduledMessageState
import com.pakat.core.domain.repository.ScheduledMessageRepository

/** §9 scheduled sends over [DbSession]; see the interface for the failure contract. */
class ScheduledMessageRepositoryImpl(
    private val session: DbSession,
) : ScheduledMessageRepository {

    override suspend fun schedule(message: ScheduledMessage): Long {
        val database = session.awaitDatabase() ?: return -1
        return runCatching {
            database.scheduledMessageDao().insert(message.toEntity())
        }.getOrDefault(-1)
    }

    override suspend fun get(id: Long): ScheduledMessage? {
        val database = session.awaitDatabase() ?: return null
        return runCatching {
            database.scheduledMessageDao().getById(id)?.toDomain()
        }.getOrNull()
    }

    override suspend fun listForThread(threadId: Long): List<ScheduledMessage> {
        val database = session.awaitDatabase() ?: return emptyList()
        return runCatching {
            database.scheduledMessageDao().getByThread(threadId).map { it.toDomain() }
        }.getOrDefault(emptyList())
    }

    override suspend fun listRequeueable(): List<ScheduledMessage> {
        val database = session.awaitDatabase() ?: return emptyList()
        return runCatching {
            database.scheduledMessageDao()
                .getByStates(
                    listOf(
                        ScheduledMessageState.PENDING.name,
                        ScheduledMessageState.BLOCKED_ROLE.name,
                    ),
                )
                .map { it.toDomain() }
        }.getOrDefault(emptyList())
    }

    override suspend fun cancel(id: Long): Boolean = delete(id)

    override suspend fun delete(id: Long): Boolean {
        val database = session.awaitDatabase() ?: return false
        return runCatching {
            database.scheduledMessageDao().deleteById(id)
            true
        }.getOrDefault(false)
    }

    override suspend fun updateState(
        id: Long,
        state: ScheduledMessageState,
        failureReason: String?,
    ): Boolean {
        val database = session.awaitDatabase() ?: return false
        return runCatching {
            database.scheduledMessageDao().updateState(id, state.name, failureReason)
            true
        }.getOrDefault(false)
    }

    override suspend fun updateSendAt(id: Long, sendAtMillis: Long, zoneId: String): Boolean {
        val database = session.awaitDatabase() ?: return false
        return runCatching {
            database.scheduledMessageDao().updateSendAt(id, sendAtMillis, zoneId)
            true
        }.getOrDefault(false)
    }

    private fun ScheduledMessageEntity.toDomain() = ScheduledMessage(
        id = id,
        threadId = threadId,
        recipients = recipients.split("\n").filter { it.isNotBlank() },
        body = body,
        subscriptionId = subscriptionId,
        sendAtMillis = sendAtMillis,
        wallTimeIso = wallTimeIso,
        zoneId = zoneId,
        state = runCatching { ScheduledMessageState.valueOf(state) }
            .getOrDefault(ScheduledMessageState.PENDING),
        failureReason = failureReason,
    )

    private fun ScheduledMessage.toEntity() = ScheduledMessageEntity(
        id = id,
        threadId = threadId,
        recipients = recipients.joinToString("\n"),
        body = body,
        subscriptionId = subscriptionId,
        sendAtMillis = sendAtMillis,
        wallTimeIso = wallTimeIso,
        zoneId = zoneId,
        state = state.name,
        failureReason = failureReason,
    )
}
