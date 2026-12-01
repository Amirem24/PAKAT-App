package com.pakat.core.domain.aicore

import com.pakat.core.domain.model.RuleEvidence
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Calibrator parameters (spec 02 §8.2), trained on independent
 * validation data and shipped in the signed AI Core package —
 * never hand-picked. [features] fixes the input order; the sender
 * term of the §8.2 formula is masked in schema v1 (senders never
 * cross dataset splits, so its coefficient is not estimable
 * offline; the mask is declared in the shipped params).
 */
data class CalibratorParams(
    val bias: Double,
    val features: List<String>,
    val coefficients: List<Double>,
    val tWarning: Double,
    val tQuarantine: Double,
) {
    init {
        require(features.size == coefficients.size) { "calibrator shape mismatch" }
        require(tWarning in 0.0..1.0 && tQuarantine in 0.0..1.0) { "threshold range" }
    }

    fun coefficient(name: String): Double {
        val index = features.indexOf(name)
        return if (index >= 0) coefficients[index] else 0.0
    }

    companion object {
        /** Feature names, in the trainer's fixed order. */
        val FEATURE_NAMES = listOf(
            "logitPml", "threat", "weakSum", "strongSum",
            "shortUrl", "optOut", "prizeLang",
        )
    }
}

/** The rule-evidence inputs of the calibrator, from engine evidence. */
data class RuleFeatures(
    val threat: Double,
    val weakSum: Double,
    val strongSum: Double,
    val shortUrl: Double,
    val optOut: Double,
    val prizeLang: Double,
) {
    companion object {
        /**
         * The same five values the trainer computes from the rule
         * pack (documented in calibrator-params.json): threat = any
         * threat evidence; weakSum = matched weak strengths capped
         * at the §4.2 cap; strongSum = matched non-weak strengths
         * capped at 1; the rest are reason-code presence flags.
         */
        fun fromEvidence(evidence: List<RuleEvidence>): RuleFeatures {
            var weak = 0.0
            var strong = 0.0
            var threat = 0.0
            val codes = HashSet<String>()
            for (item in evidence) {
                codes += item.reasonCode
                if (item.threat) threat = 1.0
                if (item.weak) weak += item.strength else strong += item.strength
            }
            return RuleFeatures(
                threat = threat,
                weakSum = min(weak, 0.45),
                strongSum = min(strong, 1.0),
                shortUrl = if ("SHORT_URL_DETECTED" in codes) 1.0 else 0.0,
                optOut = if ("PROMOTIONAL_OPT_OUT_MARKER" in codes) 1.0 else 0.0,
                prizeLang = if ("PRIZE_OR_URGENT_MONEY_LANGUAGE" in codes) 1.0 else 0.0,
            )
        }
    }
}

object RiskCalibrator {

    private const val EPS = 1e-6

    /** P_calibrated = sigmoid(b0 + Σ bj·feature_j) (§8.2 stage 1). */
    fun calibratedRisk(
        params: CalibratorParams,
        modelRisk: Double,
        rule: RuleFeatures,
    ): Double {
        val p = modelRisk.coerceIn(EPS, 1 - EPS)
        val values = mapOf(
            "logitPml" to ln(p / (1 - p)),
            "threat" to rule.threat,
            "weakSum" to rule.weakSum,
            "strongSum" to rule.strongSum,
            "shortUrl" to rule.shortUrl,
            "optOut" to rule.optOut,
            "prizeLang" to rule.prizeLang,
        )
        var z = params.bias
        for ((name, coefficient) in params.features.zip(params.coefficients)) {
            z += coefficient * (values[name] ?: 0.0)
        }
        return ModelScorer.sigmoid(z)
    }

    /** P_final = clamp(P_calibrated + delta_personal, 0.01, 0.99) (§8.2 stage 2). */
    fun finalRisk(calibrated: Double, deltaPersonal: Double): Double =
        (calibrated + deltaPersonal).coerceIn(0.01, 0.99)

    /** The personal offset is bounded by the package's D_max (§8.2). */
    fun clampDelta(delta: Double, dMax: Double): Double =
        max(-dMax, min(dMax, delta))
}
