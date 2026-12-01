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
    private val personalProfileRepository:
        com.pakat.core.domain.repository.PersonalProfileRepository,
    private val protectionGate: ProtectionGate,
    private val contactProfileRepository:
        com.pakat.core.domain.repository.ContactProfileRepository,
    private val aiCoreSettingsRepository: AiCoreSettingsRepository,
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
        var stored = 0
        for (candidate in telephonyRepository.listMessagesForAnalysis(limit)) {
            val existing = dao.get(candidate.providerId, candidate.transportType)
            if (existing?.analyzedAtMillis != null) continue
            analyzeCandidate(candidate, existing, dao)
            stored++
        }
        return stored
    }

    /**
     * Analyses one SMS by Provider id right now (M3c step 3): the
     * Protective notification path calls this for the just-arrived
     * message so an auto-quarantine can suppress its notification
     * (§8.4). Returns true when the message is automatically
     * quarantined (including by an earlier analysis). Fail-soft:
     * any problem returns false and the caller notifies normally.
     */
    suspend fun analyzeOne(providerId: Long): Boolean = runCatching {
        val db = dbSession.awaitDatabase() ?: return false
        val dao = db.messageMetadataDao()
        val existing = dao.get(providerId, "SMS")
        if (existing?.analyzedAtMillis != null) {
            return existing.quarantined && existing.quarantinedAuto
        }
        val candidate = telephonyRepository
            .messageForFeedback(providerId) ?: return false
        analyzeCandidate(candidate, existing, dao)
    }.getOrDefault(false)

    /** One message through the pipeline; true when auto-quarantined. */
    private suspend fun analyzeCandidate(
        candidate: com.pakat.core.domain.model.AnalysisCandidate,
        existing: MessageMetadataEntity?,
        dao: com.pakat.core.data.db.MessageMetadataDao,
    ): Boolean {
        val now = System.currentTimeMillis()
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
        return maybeAutoQuarantine(candidate, verdict, existing?.note)
    }

    /**
     * M3c: in Protective mode, a verdict that passes every §8.3
     * safety gate quarantines its message automatically — that
     * message only. Automatic quarantine is NOT user feedback, so
     * the Personal AI Profile does not learn from it; it learns
     * when the user later releases the message or reports it
     * not-spam. Best-effort throughout: a failure here never
     * affects the stored verdict or the message.
     */
    private suspend fun maybeAutoQuarantine(
        candidate: com.pakat.core.domain.model.AnalysisCandidate,
        verdict: MessageVerdict,
        existingNote: String?,
    ): Boolean = runCatching {
        val artefacts = if (candidate.transportType == "SMS") {
            modelRepository.active()
        } else {
            null
        }
        val trusted = contactProfileRepository
            .profileFor(candidate.address)?.trusted == true
        val quarantine = com.pakat.core.domain.aicore
            .AutoQuarantinePolicy.shouldQuarantine(
                protectiveActive = protectionGate.protectiveActive(),
                transportType = candidate.transportType,
                modelPathUsed = artefacts != null,
                verdict = verdict,
                tQuarantine = artefacts?.calibrator?.tQuarantine
                    ?: Double.MAX_VALUE,
                senderTrusted = trusted,
                userMarkedNotSpam = existingNote == NOT_SPAM_NOTE,
            )
        if (quarantine) {
            val db = dbSession.awaitDatabase() ?: return@runCatching false
            db.messageMetadataDao().setQuarantinedAuto(
                candidate.providerId,
                candidate.transportType,
                candidate.threadId,
            )
            aiCoreSettingsRepository.bumpProtectionStat(
                AiCoreSettingsRepository.KEY_STAT_AUTO_QUARANTINED,
            )
        }
        quarantine
    }.getOrDefault(false)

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
            // The Personal AI Profile's bounded offset (§6.3): the
            // profile repository already returns 0 when frozen or
            // untrained; the fusion clamps to ±D_max regardless.
            deltaPersonal = personalProfileRepository.deltaFor(
                sender,
                body,
                artefacts.limits.dMax,
            ),
            dMax = artefacts.limits.dMax,
        )
    }

    /**
     * Feeds one explicit user judgement into the Personal AI
     * Profile (§6.2). SMS only (MMS never enters ML), and protected
     * transactional messages are excluded from training (§6.2) —
     * the profile must never learn to distrust a bank. Learning is
     * best-effort: it never fails the user's action.
     */
    private suspend fun learnFromFeedback(
        providerId: Long,
        transportType: String,
        isSpam: Boolean,
    ) {
        if (transportType != "SMS") return
        runCatching {
            val db = dbSession.awaitDatabase() ?: return
            val row = db.messageMetadataDao().get(providerId, transportType)
            if (row?.protectedFlag == true) return
            val candidate = telephonyRepository
                .messageForFeedback(providerId) ?: return
            if (candidate.body.isBlank()) return
            personalProfileRepository.recordFeedback(
                candidate.address,
                candidate.body,
                isSpam,
            )
        }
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
     * without a stored verdict are absent from the maps. The third
     * set is the subset of quarantined keys the Protective mode
     * quarantined automatically (DB v16 marker), so the UI can say
     * who made the decision — the user or the filter.
     */
    suspend fun verdictsFor(
        keys: List<Pair<Long, String>>,
    ): Triple<Map<String, MessageVerdict>, Set<String>, Set<String>> {
        val db = dbSession.awaitDatabase()
            ?: return Triple(emptyMap(), emptySet(), emptySet())
        val dao = db.messageMetadataDao()
        val verdicts = mutableMapOf<String, MessageVerdict>()
        val quarantined = mutableSetOf<String>()
        val quarantinedAuto = mutableSetOf<String>()
        for ((transport, ids) in keys.groupBy({ it.second }, { it.first })) {
            for (row in dao.getByIds(transport, ids)) {
                val key = "$transport:${row.providerId}"
                rowToVerdict(row)?.let { verdicts[key] = it }
                if (row.quarantined) {
                    quarantined += key
                    if (row.quarantinedAuto) quarantinedAuto += key
                }
            }
        }
        return Triple(verdicts, quarantined, quarantinedAuto)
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
     * warning is dismissed, the feedback is stored on the row, and
     * the Personal AI Profile learns a ham example (§6.2).
     */
    suspend fun recordNotSpam(providerId: Long, transportType: String) {
        val db = dbSession.awaitDatabase() ?: return
        val dao = db.messageMetadataDao()
        // A not-spam report against an automatically quarantined
        // message is a reported false positive (M3c dashboard).
        if (dao.get(providerId, transportType)?.quarantinedAuto == true) {
            aiCoreSettingsRepository.bumpProtectionStat(
                AiCoreSettingsRepository.KEY_STAT_AUTO_FP,
            )
        }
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
        learnFromFeedback(providerId, transportType, isSpam = false)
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
        // Releasing an automatically quarantined message is both
        // a ham signal (below) and a dashboard event (M3c).
        val wasAuto = dao.get(providerId, transportType)?.quarantinedAuto == true
        dao.setQuarantined(providerId, transportType, quarantined, threadId)
        if (wasAuto && !quarantined) {
            aiCoreSettingsRepository.bumpProtectionStat(
                AiCoreSettingsRepository.KEY_STAT_AUTO_RELEASED,
            )
        }
        // Manual quarantine is the profile's spam signal; removing
        // a message from quarantine is a ham signal (§6.2).
        learnFromFeedback(providerId, transportType, isSpam = quarantined)
    }

    companion object {
        const val DEFAULT_BATCH = 300
        const val NOT_SPAM_NOTE = "not_spam"
    }
}
