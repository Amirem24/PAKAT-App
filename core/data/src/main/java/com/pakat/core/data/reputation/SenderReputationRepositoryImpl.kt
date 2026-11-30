package com.pakat.core.data.reputation

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.SenderReputationEntity
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.ReputationCalculator
import com.pakat.core.domain.model.SenderReputationStats
import com.pakat.core.domain.repository.SenderReputationRepository

/**
 * [SenderReputationRepository] over the encrypted DB. Every operation
 * is fail-soft: reputation is an amplifier, and its absence must
 * degrade analysis to content-only, never break it.
 */
class SenderReputationRepositoryImpl(
    private val dbSession: DbSession,
) : SenderReputationRepository {

    override suspend fun recordVerdict(
        address: String,
        verdict: MessageVerdict,
        atMillis: Long,
    ) {
        runCatching {
            val db = dbSession.awaitDatabase() ?: return
            val dao = db.senderReputationDao()
            val key = ReputationCalculator.addressKey(address)
            val current = dao.get(key)
            val risky = ReputationCalculator.isRisky(verdict)
            val ring = parseRing(current?.recentRiskyCsv)
            val newRing = if (risky) {
                (ring + atMillis).takeLast(ReputationCalculator.MAX_RING)
            } else {
                ring
            }
            dao.put(
                SenderReputationEntity(
                    addressKey = key,
                    totalAnalyzed = (current?.totalAnalyzed ?: 0) + 1,
                    riskyCount = (current?.riskyCount ?: 0) + if (risky) 1 else 0,
                    promoCount = (current?.promoCount ?: 0) +
                        if (verdict.category == MessageCategory.PROMOTION) 1 else 0,
                    protectedCount = (current?.protectedCount ?: 0) +
                        if (verdict.protectedTransactional) 1 else 0,
                    recentRiskyCsv = newRing.joinToString(","),
                ),
            )
        }
    }

    override suspend fun statsFor(address: String): SenderReputationStats? =
        runCatching {
            val db = dbSession.awaitDatabase() ?: return null
            val key = ReputationCalculator.addressKey(address)
            db.senderReputationDao().get(key)?.let { entity ->
                SenderReputationStats(
                    addressKey = entity.addressKey,
                    totalAnalyzed = entity.totalAnalyzed,
                    riskyCount = entity.riskyCount,
                    promoCount = entity.promoCount,
                    protectedCount = entity.protectedCount,
                    recentRiskyAtMillis = parseRing(entity.recentRiskyCsv),
                )
            }
        }.getOrNull()

    override suspend fun riskFor(address: String, nowMillis: Long): Double =
        statsFor(address)?.let { ReputationCalculator.senderRisk(it, nowMillis) } ?: 0.0

    private fun parseRing(csv: String?): List<Long> =
        csv?.split(',')?.mapNotNull { it.trim().toLongOrNull() } ?: emptyList()
}
