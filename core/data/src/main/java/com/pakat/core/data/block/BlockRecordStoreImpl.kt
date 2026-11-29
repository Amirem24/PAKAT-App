package com.pakat.core.data.block

import com.pakat.core.data.db.BlockedSenderRecordEntity
import com.pakat.core.data.db.DbSession
import com.pakat.core.domain.block.BlockRecord
import com.pakat.core.domain.block.BlockRecordStore

/**
 * [BlockRecordStore] over the encrypted DB via [DbSession]. Best-effort by
 * design: the system block itself lives in BlockedNumberContract and must
 * not depend on DB health (§7.5 gates blocking on the user + the role, not
 * on Room), so an unhealthy DB simply means the reason/date enrichment is
 * skipped.
 */
class BlockRecordStoreImpl(
    private val session: DbSession,
) : BlockRecordStore {

    override suspend fun records(): List<BlockRecord> =
        session.databaseOrNull()?.blockedSenderRecordDao()?.all()?.map {
            BlockRecord(it.number, it.reason, it.blockedAtMillis)
        } ?: emptyList()

    override suspend fun put(record: BlockRecord) {
        session.databaseOrNull()?.blockedSenderRecordDao()?.put(
            BlockedSenderRecordEntity(record.number, record.reason, record.blockedAtMillis),
        )
    }

    override suspend fun remove(number: String) {
        session.databaseOrNull()?.blockedSenderRecordDao()?.remove(number)
    }
}
