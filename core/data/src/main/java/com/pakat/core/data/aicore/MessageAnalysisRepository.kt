package com.pakat.core.data.aicore

import com.pakat.core.data.db.DbSession
import com.pakat.core.data.db.MessageMetadataEntity
import com.pakat.core.domain.aicore.FeatureExtractor
import com.pakat.core.domain.aicore.ModelScorer
import com.pakat.core.domain.aicore.VerdictFusion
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
    private val modelRepository: ModelRepository,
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
            val verdict = computeVerdict(
                candidate.address,
                candidate.body,
                now,
                candidate.transportType,
            )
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

    /**
     * The full verdict computation for one message (guard → engine →
     * fusion, spec 02 §3/§8). SMS messages run the ML fusion when a
     * model is installed; MMS never enters ML (§5.3) and keeps the
     * rule-only path, as does any message when no valid model set
     * exists (fail-open, §8.3.6).
     */
    suspend fun computeVerdict(
        sender: String,
        body: String,
        nowMillis: Long,
        transportType: String = "SMS",
    ): MessageVerdict {
        val pack = rulePackRepository.activePack()
        val guard = OtpGuard.evaluate(sender, body, pack.transactionalSenders)
        val senderRisk = reputationRepository.riskFor(sender, nowMillis)
        val engine = RuleEngine.evaluate(pack, sender, body, nowMillis, senderRisk)
        val artefacts = if (transportType == "SMS") modelRepository.active() else null
        if (artefacts == null) {
            return VerdictFusion.fuse(engine, guard, null, null)
        }
        val features = FeatureExtractor.extract(body, sender)
        val output = ModelScorer.score(artefacts.model, features)
        return VerdictFusion.fuse(
            engine = engine,
            guard = guard,
            model = output,
            calibrator = artefacts.calibrator,
            // The personal offset (§6) is wired in M3b step 6; until
            // then delta is 0 and P_final is the calibrated risk.
            deltaPersonal = 0.0,
            dMax = artefacts.limits.dMax,
        )
    }

    /** Rebuilds a stored verdict for display (why-page, badges). */
    suspend fun verdictFor(
        providerId: Long,
        transportType: String,
    ): MessageVerdict? {
        val db = dbSession.awaitDatabase() ?: return null
        val row = db.messageMetadataDao().get(providerId, transportType) ?: return null
        return rowToVerdict(row)
    }

    /**
     * Batch verdicts + quarantine flags for a set of messages, keyed
     * `"TRANSPORT:providerId"` — the thread screen's join. Messages
     * without a stored verdict are absent from the maps.
     */
    suspend fun verdictsFor(
        keys: List<Pair<Long, String>>,
    ): Pair<Map<String, MessageVerdict>, Set<String>> {
        val db = dbSession.awaitDatabase() ?: return emptyMap<String, MessageVerdict>() to emptySet()
        val dao = db.messageMetadataDao()
        val verdicts = mutableMapOf<String, MessageVerdict>()
        val quarantined = mutableSetOf<String>()
        for ((transport, ids) in keys.groupBy({ it.second }, { it.first })) {
            for (row in dao.getByIds(transport, ids)) {
                val key = "$transport:${row.providerId}"
                rowToVerdict(row)?.let { verdicts[key] = it }
                if (row.quarantined) quarantined += key
            }
        }
        return verdicts to quarantined
    }

    private fun rowToVerdict(row: MessageMetadataEntity): MessageVerdict? {
        if (row.analyzedAtMillis == null) return null
        val category = row.aiCategory?.let {
            runCatching { MessageCategory.valueOf(it) }.getOrNull()
        } ?: MessageCategory.UNKNOWN
        // "Not spam" feedback (§8.6 loop): the verdict stays on record
        // (category + reasons), but the warning is user-dismissed.
        val dismissed = row.note == NOT_SPAM_NOTE
        val risk = if (dismissed) 0.0 else row.riskScore ?: 0.0
        val flags = if (dismissed) {
            emptySet()
        } else {
            row.labelsCsv?.split(',')
                ?.mapNotNull {
                    runCatching { WarningFlag.valueOf(it.trim()) }.getOrNull()
                }
                ?.toSet() ?: emptySet()
        }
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
            // The stored risk was produced under the active package's
            // thresholds; rebuild the warning decision with the same
            // T_warning (§8.5), not the M3a constant.
            warningThreshold = modelRepository.active()?.calibrator?.tWarning
                ?: MessageVerdict.WARNING_RISK_THRESHOLD,
        )
    }

    /**
     * Records the user's "not spam" feedback for one message: the
     * warning is dismissed and the feedback is stored on the row.
     * (Learning a personal offset from feedback is M3b §6; M3a only
     * records it and honours the dismissal.)
     */
    suspend fun recordNotSpam(providerId: Long, transportType: String) {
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
        dao.updateNote(providerId, transportType, NOT_SPAM_NOTE)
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
        threadId: Long? = null,
    ) {
        val db = dbSession.awaitDatabase() ?: return
        val dao = db.messageMetadataDao()
        if (dao.get(providerId, transportType) == null) {
            dao.insertIfAbsent(
                MessageMetadataEntity(
                    providerId = providerId,
                    transportType = transportType,
                    discoveredAtMillis = System.currentTimeMillis(),
                    threadId = threadId,
                ),
            )
        }
        dao.setQuarantined(providerId, transportType, quarantined, threadId)
    }

    companion object {
        const val DEFAULT_BATCH = 300
        const val NOT_SPAM_NOTE = "not_spam"
    }
}
