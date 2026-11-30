package com.pakat.core.domain.repository

import com.pakat.core.domain.model.ScheduledMessage
import com.pakat.core.domain.model.ScheduledMessageState

/**
 * Scheduled sends (§9), stored in the encrypted DB. Writes fail closed
 * (an unsaved schedule must never look scheduled); reads fail soft.
 */
interface ScheduledMessageRepository {

    /** Persists the message; returns its id, or -1 when the DB is unavailable. */
    suspend fun schedule(message: ScheduledMessage): Long

    suspend fun get(id: Long): ScheduledMessage?

    /** All rows for a thread (any state), earliest first. */
    suspend fun listForThread(threadId: Long): List<ScheduledMessage>

    /** Rows the requeue owns: PENDING plus role-blocked ones. */
    suspend fun listRequeueable(): List<ScheduledMessage>

    suspend fun cancel(id: Long): Boolean

    suspend fun delete(id: Long): Boolean

    suspend fun updateState(
        id: Long,
        state: ScheduledMessageState,
        failureReason: String? = null,
    ): Boolean

    suspend fun updateSendAt(id: Long, sendAtMillis: Long, zoneId: String): Boolean
}
