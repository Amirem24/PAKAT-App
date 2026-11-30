package com.pakat.core.data.aicore

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.MessageMetadataEntity
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.OtpGuard
import com.pakat.core.domain.model.RuleEngine
import com.pakat.core.domain.model.RuleEvidence
import com.pakat.core.domain.model.WarningFlag
import com.pakat.core.domain.repository.SenderReputationRepository
import com.pakat.core.domain.repository.TelephonyRepository

/**
 * The analysis pipeline (spec 02 §3): for each Provider message —
 * OTP Guard first, then the rule engine with the sender's reputation
 * as amplification — and the verdict lands in `message_metadata`.
 *
 * Everything here is fail-soft and post-insert: a failure leaves the
 * message exactly as it was, with the effective verdict Unknown
 * (§8.3.6). Analysis never touches the Provider and never moves a
 * message; in Advisory mode only the user's own tap quarantines.
 */
class MessageAnalysisRepository(
    private val dbSession: DbSession,
    private val telephonyRepository: TelephonyRepository,
    private val rulePackRepository: RulePackRepository,
    private val reputationRepository: SenderReputationRepository,
) {

    /**
     * Analyses up to [limit] not-yet-analysed messages, newest first.
     * Returns how many verdicts were stored. Idempotent: a message
     * with `analyzedAtMillis` set is skipped, so re-runs and batch
     * continuations never double-count reputation.
     */
    suspend fun analyzePending(limit: Int = DEFAULT_BATCH): Int {
        val db = dbSession.awaitDatabase() ?: return 0
        val dao = db.messageMetadataDao()
        val pack = rulePackRepository.activePack()
        val now = System.currentTimeMillis()
        var stored = 0
        for (candidate in telephonyRepository.listMessagesForAnalysis(limit)) {
            val existing = dao.get(candidate.providerId, candidate.transportType)
            if (existing?.analyzedAtMillis != null) continue
            if (existing == null) {
                dao.insertIfAbsent(
                    MessageMetadataEntity(
                        providerId = candidate.providerId,
                        transportType = candidate.transportType,
                        discoveredAtMillis = now,
                        threadId = candidate.threadId,
                    ),
                )
            }
            val verdict = computeVerdict(candidate.address, candidate.body, now)
            dao.updateAnalysis(
                providerId = candidate.providerId,
                transportType = candidate.transportType,
                category = verdict.category.name,
                labelsCsv = verdict.warningFlags
                    .joinToString(",") { it.name }
                    .ifEmpty { null },
                riskScore = verdict.risk,
                protectedFlag = verdict.protectedTransactional,
                reasonCodesCsv = verdict.reasonCodes
                    .joinToString(",")
                    .ifEmpty { null },
                threadId = candidate.threadId,
                analyzedAtMillis = now,
            )
            reputationRepository.recordVerdict(
                candidate.address,
                verdict,
                candidate.timestampMillis,
            )
            stored++
        }
        return stored
    }

    /** The full verdict computation for one message (guard → engine → merge). */
    suspend fun computeVerdict(
        sender: String,
        body: String,
        nowMillis: Long,
    ): MessageVerdict {
        val pack = rulePackRepository.activePack()
        val guard = OtpGuard.evaluate(sender, body, pack.transactionalSenders)
        val senderRisk = reputationRepository.riskFor(sender, nowMillis)
        val engine = RuleEngine.evaluate(pack, sender, body, nowMillis, senderRisk)
        val category = if (
            guard.protectedTransactional &&
            (engine.category == MessageCategory.UNKNOWN ||
                engine.category == MessageCategory.PERSONAL)
        ) {
            MessageCategory.BANKING_OTP
        } else {
            engine.category
        }
        return engine.copy(
            category = category,
            protectedTransactional = guard.protectedTransactional,
            warningFlags = guard.warningFlags,
        )
    }

    /** Rebuilds a stored verdict for display (why-page, badges). */
    suspend fun verdictFor(
        providerId: Long,
        transportType: String,
    ): MessageVerdict? {
        val db = dbSession.awaitDatabase() ?: return null
        val row = db.messageMetadataDao().get(providerId, transportType) ?: return null
        if (row.analyzedAtMillis == null) return null
        val category = row.aiCategory?.let {
            runCatching { MessageCategory.valueOf(it) }.getOrNull()
        } ?: MessageCategory.UNKNOWN
        val risk = row.riskScore ?: 0.0
        val flags = row.labelsCsv?.split(',')
            ?.mapNotNull {
                runCatching { WarningFlag.valueOf(it.trim()) }.getOrNull()
            }
            ?.toSet() ?: emptySet()
        val reasonCodes = row.reasonCodesCsv?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() } ?: emptyList()
        return MessageVerdict(
            category = category,
            risk = risk,
            evidence = reasonCodes.map { code ->
                RuleEvidence(
                    ruleId = "stored",
                    reasonCode = code,
                    category = category,
                    strength = risk,
                )
            },
            protectedTransactional = row.protectedFlag,
            warningFlags = flags,
        )
    }

    suspend fun quarantinedThreadIds(): Set<Long> {
        val db = dbSession.awaitDatabase() ?: return emptySet()
        return db.messageMetadataDao().quarantinedThreadIds().toSet()
    }

    /** Manual per-message quarantine (the only quarantine in Advisory). */
    suspend fun setQuarantined(
        providerId: Long,
        transportType: String,
        quarantined: Boolean,
    ) {
        val db = dbSession.awaitDatabase() ?: return
        val dao = db.messageMetadataDao()
        if (dao.get(providerId, transportType) == null) {
            dao.insertIfAbsent(
                MessageMetadataEntity(
                    providerId = providerId,
                    transportType = transportType,
                    discoveredAtMillis = System.currentTimeMillis(),
                ),
            )
        }
        dao.setQuarantined(providerId, transportType, quarantined)
    }

    companion object {
        const val DEFAULT_BATCH = 300
    }
}
