package com.pakat.core.data.conversation

import com.pakat.core.data.db.AppSettingsEntity
import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.TrashSnapshotEntity
import com.pakat.core.data.db.TrashSnapshotMessageEntity
import com.pakat.core.domain.model.SnapshotMessage
import com.pakat.core.domain.model.TrashEntry
import com.pakat.core.domain.model.TrashFingerprint
import com.pakat.core.domain.model.TrashOutcome
import com.pakat.core.domain.model.TrashRetention
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.domain.repository.TrashRepository

/**
 * [TrashRepository] (§7.4). The order of operations is the spec's hard
 * rule, and it is not negotiable in this class:
 *
 * 1. The DB health gate passes ([DbSession.requireHealthyForDestructive])
 *    — otherwise NOTHING happens, on either side.
 * 2. The snapshot is written to the encrypted DB and read back; the
 *    stored message count and fingerprint must match what was captured.
 * 3. Only then are the Provider rows deleted.
 *
 * A failure at step 2 leaves the Provider untouched; a failure at step 3
 * leaves the verified snapshot in Trash as the safety net.
 */
class TrashRepositoryImpl(
    private val session: DbSession,
    private val telephonyRepository: TelephonyRepository,
) : TrashRepository {

    /** Opens the DB if needed, then applies the destructive-op gate. */
    private suspend fun gateOpen(): Boolean {
        session.ensureOpen()
        return session.requireHealthyForDestructive()
    }

    override suspend fun trashConversation(threadId: Long): TrashOutcome {
        if (!gateOpen()) return TrashOutcome.DbUnhealthy
        val db = session.databaseOrNull() ?: return TrashOutcome.DbUnhealthy
        val messages = telephonyRepository.listThreadForSnapshot(threadId)
        if (messages.isEmpty()) return TrashOutcome.NothingToTrash
        if (messages.any { it.transport == "mms" }) return TrashOutcome.ContainsMms

        val addresses = messages.map { it.address }.distinct()
        val fingerprint = TrashFingerprint.compute(messages)
        val snapshotId = runCatching {
            val id = db.trashDao().insertSnapshot(
                TrashSnapshotEntity(
                    threadId = threadId,
                    addresses = addresses.joinToString("\n"),
                    providerFingerprint = fingerprint,
                    trashedAtMillis = System.currentTimeMillis(),
                ),
            )
            db.trashDao().insertMessages(messages.map { it.toEntity(id) })
            id
        }.getOrElse { return TrashOutcome.SnapshotFailed }

        // Read-back verification (§7.4): count + fingerprint must match.
        val verified = runCatching {
            val stored = db.trashDao().getSnapshot(snapshotId)
            stored != null &&
                stored.providerFingerprint == fingerprint &&
                db.trashDao().countMessages(snapshotId) == messages.size
        }.getOrDefault(false)
        if (!verified) {
            runCatching {
                db.trashDao().deleteMessages(snapshotId)
                db.trashDao().deleteSnapshot(snapshotId)
            }
            return TrashOutcome.SnapshotFailed
        }

        return if (telephonyRepository.deleteThread(threadId)) {
            TrashOutcome.Success
        } else {
            TrashOutcome.ProviderDeleteFailed
        }
    }

    override suspend fun listTrash(): List<TrashEntry> =
        runCatching {
            val dao = session.awaitDatabase()?.trashDao() ?: return emptyList()
            dao.getAllSnapshots().map { snapshot ->
                val messages = dao.getMessages(snapshot.snapshotId)
                TrashEntry(
                    snapshotId = snapshot.snapshotId,
                    threadId = snapshot.threadId,
                    addresses = snapshot.addresses.split("\n").filter { it.isNotBlank() },
                    messageCount = messages.size,
                    trashedAtMillis = snapshot.trashedAtMillis,
                    snippet = messages.lastOrNull()?.body.orEmpty(),
                )
            }
        }.getOrDefault(emptyList())

    override suspend fun restore(snapshotId: Long): TrashOutcome {
        if (!gateOpen()) return TrashOutcome.DbUnhealthy
        val db = session.databaseOrNull() ?: return TrashOutcome.DbUnhealthy
        val dao = db.trashDao()
        val snapshot = runCatching { dao.getSnapshot(snapshotId) }.getOrNull()
            ?: return TrashOutcome.NotFound
        val messages = runCatching { dao.getMessages(snapshotId) }.getOrDefault(emptyList())
        if (messages.any { it.transport == "mms" }) return TrashOutcome.ContainsMms

        for (entity in messages) {
            val message = entity.toDomain()
            val alreadyThere = telephonyRepository.messageExists(
                message.address,
                message.body,
                message.timestampMillis,
            )
            if (!alreadyThere && !telephonyRepository.insertRestoredSms(message)) {
                // Partial restore: the snapshot stays in Trash so nothing
                // is lost; a retry resumes against the duplicate check.
                return TrashOutcome.ProviderDeleteFailed
            }
        }
        runCatching {
            dao.deleteMessages(snapshotId)
            dao.deleteSnapshot(snapshotId)
        }
        return TrashOutcome.Success
    }

    override suspend fun deleteForever(snapshotId: Long): Boolean {
        if (!gateOpen()) return false
        val db = session.databaseOrNull() ?: return false
        return runCatching {
            db.trashDao().deleteMessages(snapshotId)
            db.trashDao().deleteSnapshot(snapshotId) > 0
        }.getOrDefault(false)
    }

    override suspend fun purgeExpired(nowMillis: Long): Int {
        if (!gateOpen()) return 0
        val db = session.databaseOrNull() ?: return 0
        val days = retentionDays()
        return runCatching {
            val expired = db.trashDao().getAllSnapshots().filter {
                TrashRetention.isExpired(it.trashedAtMillis, nowMillis, days)
            }
            expired.forEach {
                db.trashDao().deleteMessages(it.snapshotId)
                db.trashDao().deleteSnapshot(it.snapshotId)
            }
            expired.size
        }.getOrDefault(0)
    }

    override suspend fun retentionDays(): Int =
        runCatching {
            session.awaitDatabase()?.appSettingsDao()?.get(KEY_RETENTION_DAYS)
                ?.toIntOrNull()
                ?.takeIf { it in 1..365 }
                ?: TrashRetention.DEFAULT_DAYS
        }.getOrDefault(TrashRetention.DEFAULT_DAYS)

    override suspend fun setRetentionDays(days: Int): Boolean =
        runCatching {
            if (days !in 1..365) return false
            val dao = session.awaitDatabase()?.appSettingsDao() ?: return false
            dao.put(AppSettingsEntity(key = KEY_RETENTION_DAYS, value = days.toString()))
            true
        }.getOrDefault(false)

    private fun SnapshotMessage.toEntity(snapshotId: Long) = TrashSnapshotMessageEntity(
        snapshotId = snapshotId,
        providerId = providerId,
        transport = transport,
        address = address,
        body = body,
        timestampMillis = timestampMillis,
        read = read,
        outgoing = outgoing,
        subscriptionId = subscriptionId,
    )

    private fun TrashSnapshotMessageEntity.toDomain() = SnapshotMessage(
        providerId = providerId,
        transport = transport,
        address = address,
        body = body,
        timestampMillis = timestampMillis,
        read = read,
        outgoing = outgoing,
        subscriptionId = subscriptionId,
    )

    private companion object {
        const val KEY_RETENTION_DAYS = "trash.retention_days"
    }
}
