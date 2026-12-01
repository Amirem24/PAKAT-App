package com.pakat.core.domain.aicore

import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * The Personal AI Profile's learner (spec 02 §6.3): FTRL-Proximal
 * logistic regression over the SAME hashed feature space as the
 * global model. Its state is two sparse accumulators per feature
 * (z, n) plus example counts — never raw text or message content
 * (§6.1/§9.3).
 *
 * The profile never classifies on its own. It estimates a personal
 * spam probability for a message, which the fusion turns into the
 * bounded offset `delta = D_max · (2p − 1)` (§6.3, §8.2) — so the
 * profile can nudge a verdict by at most ±D_max and can never move
 * a protected transactional message (those are excluded from
 * training by the caller and from risk by the fusion).
 */
class FtrlProfile(
    val accumulators: MutableMap<Int, Accumulator> = mutableMapOf(),
    var spamExamples: Int = 0,
    var hamExamples: Int = 0,
) {
    /** FTRL per-coordinate state. */
    data class Accumulator(var z: Double, var n: Double)

    val totalExamples: Int get() = spamExamples + hamExamples

    /** The implied weight of one feature under FTRL-Proximal. */
    fun weight(featureIndex: Int): Double {
        val acc = accumulators[featureIndex] ?: return 0.0
        if (abs(acc.z) <= LAMBDA1) return 0.0
        return -(acc.z - sign(acc.z) * LAMBDA1) /
            ((BETA + sqrt(acc.n)) / ALPHA + LAMBDA2)
    }

    /** Personal spam probability for one feature vector. */
    fun probability(features: Map<Int, Float>): Double {
        var logit = 0.0
        for ((index, value) in features) {
            if (value != 0f) logit += weight(index) * value
        }
        return ModelScorer.sigmoid(logit)
    }

    /** One online update from explicit user feedback. */
    fun learn(features: Map<Int, Float>, isSpam: Boolean) {
        val y = if (isSpam) 1.0 else 0.0
        val p = probability(features)
        for ((index, value) in features) {
            if (value == 0f) continue
            val x = value.toDouble()
            val acc = accumulators.getOrPut(index) { Accumulator(0.0, 0.0) }
            val w = weight(index)
            val g = (p - y) * x
            val sigma = (sqrt(acc.n + g * g) - sqrt(acc.n)) / ALPHA
            acc.z += g - sigma * w
            acc.n += g * g
        }
        if (isSpam) spamExamples++ else hamExamples++
    }

    /**
     * The bounded personal offset for one message (§6.3). Zero
     * until the profile has seen at least [MIN_EXAMPLES] feedback
     * examples — a near-empty profile has p ≈ 0.5 anyway, but the
     * gate keeps the intent explicit.
     */
    fun delta(features: Map<Int, Float>, dMax: Double): Double {
        if (totalExamples < MIN_EXAMPLES) return 0.0
        return dMax * (2.0 * probability(features) - 1.0)
    }

    companion object {
        // FTRL-Proximal settings for a small personal model over
        // L2-normalised sparse features: alpha 1.0 (with alpha 0.1
        // the (beta + sqrt(n)) / alpha denominator crushes early
        // weights — a handful of corrections would move the
        // probability by ~0.05, which makes the profile useless;
        // verified against the learner's unit tests), beta
        // stabilises early updates, lambda2 is a light L2.
        // Lambda1 is 0: the profile's sparsity comes from only
        // ever touching features the user gave feedback on.
        const val ALPHA = 1.0
        const val BETA = 1.0
        const val LAMBDA1 = 0.0
        const val LAMBDA2 = 0.01
        const val MIN_EXAMPLES = 3
    }
}
