package com.pakat.core.domain.aicore

import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.OtpGuard
import com.pakat.core.domain.model.RuleEvidence

/**
 * Score fusion (spec 02 §8): merges the OTP Guard, the rule engine
 * and — when a model is installed — the ML model + calibrator into
 * the stored verdict.
 *
 * Category precedence: protected (§4.3 merge) > threat-rule
 * category > model argmax at ≥ [MODEL_CATEGORY_FLOOR] > rule
 * category > Unknown. Risk: with a model and calibrator, the
 * verdict risk is `P_final` (calibrated + bounded personal offset);
 * without them it stays the M3a rule-evidence aggregation
 * (fail-open, §8.3.6 — also the permanent path for MMS, which
 * never enters ML, §5.3).
 *
 * The hard gates are structural here: the guard's protection and
 * warning flags pass through untouched, and the personal offset is
 * clamped to the package D_max before it can move anything.
 */
object VerdictFusion {

    const val MODEL_CATEGORY_FLOOR = 0.60
    const val MODEL_EVIDENCE_FLOOR = 0.90
    const val MODEL_RULE_ID = "model-risk-head"
    const val MODEL_REASON_CODE = "MODEL_HIGH_SPAM_PROBABILITY"
    const val MODEL_CATEGORY_RULE_ID = "model-category-head"
    const val MODEL_CATEGORY_REASON_CODE = "MODEL_PREDICTED_CATEGORY"

    fun fuse(
        engine: MessageVerdict,
        guard: OtpGuard.Result,
        model: ModelOutput?,
        calibrator: CalibratorParams?,
        deltaPersonal: Double = 0.0,
        dMax: Double = 0.0,
    ): MessageVerdict {
        val evidence = engine.evidence.toMutableList()
        var risk = engine.risk
        var warningThreshold = MessageVerdict.WARNING_RISK_THRESHOLD

        if (model != null && model.riskProbability >= MODEL_EVIDENCE_FLOOR) {
            evidence += RuleEvidence(
                ruleId = MODEL_RULE_ID,
                reasonCode = MODEL_REASON_CODE,
                category = model.topCategory ?: MessageCategory.UNKNOWN,
                strength = model.riskProbability,
            )
        }

        if (model != null && calibrator != null) {
            val calibrated = RiskCalibrator.calibratedRisk(
                calibrator,
                model.riskProbability,
                RuleFeatures.fromEvidence(engine.evidence),
            )
            risk = RiskCalibrator.finalRisk(
                calibrated,
                RiskCalibrator.clampDelta(deltaPersonal, dMax),
            )
            warningThreshold = calibrator.tWarning
        }

        val threatCategory = engine.evidence
            .firstOrNull { it.threat }
            ?.category
            ?.takeIf { it == MessageCategory.SCAM || it == MessageCategory.PHISHING }
        val modelCategory = model
            ?.takeIf { it.topProbability >= MODEL_CATEGORY_FLOOR }
            ?.topCategory
            ?.takeIf { it != MessageCategory.UNKNOWN }

        val category = when {
            guard.protectedTransactional &&
                (engine.category == MessageCategory.UNKNOWN ||
                    engine.category == MessageCategory.PERSONAL) ->
                MessageCategory.BANKING_OTP

            threatCategory != null -> threatCategory
            modelCategory != null -> modelCategory
            else -> engine.category
        }

        // A category the model assigned must still explain itself:
        // without this evidence the verdict stores no reason codes
        // and the UI has nothing honest to show behind «چرا؟» —
        // model-labelled promotions rendered a label with no button
        // at all (device report, 2026-12-01).
        if (modelCategory != null && category == modelCategory && model != null) {
            evidence += RuleEvidence(
                ruleId = MODEL_CATEGORY_RULE_ID,
                reasonCode = MODEL_CATEGORY_REASON_CODE,
                category = modelCategory,
                strength = model.topProbability,
            )
        }

        return MessageVerdict(
            category = category,
            risk = risk,
            evidence = evidence,
            protectedTransactional = guard.protectedTransactional,
            warningFlags = guard.warningFlags,
            warningThreshold = warningThreshold,
        )
    }
}
