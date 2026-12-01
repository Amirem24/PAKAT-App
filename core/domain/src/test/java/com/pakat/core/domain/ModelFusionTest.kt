package com.pakat.core.domain

import com.pakat.core.domain.aicore.CalibratorParams
import com.pakat.core.domain.aicore.LinearModel
import com.pakat.core.domain.aicore.ModelOutput
import com.pakat.core.domain.aicore.ModelScorer
import com.pakat.core.domain.aicore.RiskCalibrator
import com.pakat.core.domain.aicore.RuleFeatures
import com.pakat.core.domain.aicore.SparseWeights
import com.pakat.core.domain.aicore.VerdictFusion
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.OtpGuard
import com.pakat.core.domain.model.RuleEvidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ModelFusionTest {

    private fun calibrator(tWarning: Double = 0.30) = CalibratorParams(
        bias = 0.0,
        features = CalibratorParams.FEATURE_NAMES,
        coefficients = listOf(1.0, 2.0, 1.0, 1.0, 0.5, -3.0, 0.5),
        tWarning = tWarning,
        tQuarantine = 0.93,
    )

    private fun guard(protected: Boolean = false) =
        OtpGuard.Result(protected, emptySet(), false)

    // ---------------- ModelScorer ----------------

    @Test
    fun `softmax sums to one and risk is a sigmoid`() {
        val model = LinearModel(
            featureSchemaVersion = 1,
            categories = listOf(MessageCategory.PERSONAL, MessageCategory.SCAM),
            categoryBias = doubleArrayOf(0.0, 0.0),
            categoryWeights = listOf(
                SparseWeights(intArrayOf(7), floatArrayOf(2.0f)),
                SparseWeights(intArrayOf(7), floatArrayOf(-1.0f)),
            ),
            riskBias = 0.0,
            riskWeights = SparseWeights(intArrayOf(7), floatArrayOf(1.0f)),
        )
        val out = ModelScorer.score(model, mapOf(7 to 1.0f))
        val sum = out.categoryProbabilities.values.sum()
        assertTrue(abs(sum - 1.0) < 1e-9)
        assertEquals(MessageCategory.PERSONAL, out.topCategory)
        assertTrue(out.riskProbability > 0.5)
    }

    // ---------------- RuleFeatures + Calibrator ----------------

    @Test
    fun `rule features cap weak sum and read reason codes`() {
        val evidence = listOf(
            RuleEvidence("a", "SHORT_URL_DETECTED", MessageCategory.PHISHING, 0.3, weak = true),
            RuleEvidence("b", "PRIZE_OR_URGENT_MONEY_LANGUAGE", MessageCategory.SCAM, 0.3, weak = true),
            RuleEvidence("c", "KNOWN_PHISHING_DOMAIN", MessageCategory.PHISHING, 0.9, threat = true),
        )
        val features = RuleFeatures.fromEvidence(evidence)
        assertEquals(0.45, features.weakSum, 1e-9)
        assertEquals(0.9, features.strongSum, 1e-9)
        assertEquals(1.0, features.threat, 1e-9)
        assertEquals(1.0, features.shortUrl, 1e-9)
        assertEquals(1.0, features.prizeLang, 1e-9)
        assertEquals(0.0, features.optOut, 1e-9)
    }

    @Test
    fun `final risk clamps to the spec range and delta to dMax`() {
        assertEquals(0.99, RiskCalibrator.finalRisk(0.98, 0.5), 1e-9)
        assertEquals(0.01, RiskCalibrator.finalRisk(0.02, -0.5), 1e-9)
        assertEquals(0.15, RiskCalibrator.clampDelta(0.9, 0.15), 1e-9)
        assertEquals(-0.15, RiskCalibrator.clampDelta(-0.9, 0.15), 1e-9)
    }

    // ---------------- Fusion ----------------

    @Test
    fun `protected merge still upgrades unknown to banking`() {
        val engine = MessageVerdict(MessageCategory.UNKNOWN, risk = 0.1)
        val fused = VerdictFusion.fuse(engine, guard(protected = true), null, null)
        assertEquals(MessageCategory.BANKING_OTP, fused.category)
        assertTrue(fused.protectedTransactional)
        assertEquals(0.1, fused.risk, 1e-9)
    }

    @Test
    fun `threat category beats the model`() {
        val engine = MessageVerdict(
            MessageCategory.PHISHING,
            risk = 0.95,
            evidence = listOf(
                RuleEvidence("t", "KNOWN_PHISHING_DOMAIN", MessageCategory.PHISHING, 0.9, threat = true),
            ),
        )
        val model = ModelOutput(
            mapOf(MessageCategory.PERSONAL to 0.9, MessageCategory.PHISHING to 0.1),
            riskProbability = 0.2,
        )
        val fused = VerdictFusion.fuse(engine, guard(), model, calibrator())
        assertEquals(MessageCategory.PHISHING, fused.category)
    }

    @Test
    fun `model category wins above the floor and risk becomes P_final`() {
        val engine = MessageVerdict(MessageCategory.UNKNOWN, risk = 0.0)
        val model = ModelOutput(
            mapOf(MessageCategory.PROMOTION to 0.7, MessageCategory.PERSONAL to 0.3),
            riskProbability = 0.8,
        )
        val fused = VerdictFusion.fuse(engine, guard(), model, calibrator())
        assertEquals(MessageCategory.PROMOTION, fused.category)
        val expected = RiskCalibrator.finalRisk(
            RiskCalibrator.calibratedRisk(calibrator(), 0.8, RuleFeatures(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)),
            0.0,
        )
        assertEquals(expected, fused.risk, 1e-9)
        assertEquals(0.30, fused.warningThreshold, 1e-9)
        assertTrue(fused.hasWarning)
    }

    @Test
    fun `model assigned category carries its own reason code`() {
        // Regression (device report 2026-12-01): a promotion the
        // model labelled stored no reason codes, so the UI showed
        // the label with no «چرا؟» button.
        val engine = MessageVerdict(MessageCategory.UNKNOWN, risk = 0.0)
        val model = ModelOutput(
            mapOf(MessageCategory.PROMOTION to 0.7, MessageCategory.PERSONAL to 0.3),
            riskProbability = 0.2,
        )
        val fused = VerdictFusion.fuse(engine, guard(), model, calibrator())
        assertEquals(MessageCategory.PROMOTION, fused.category)
        assertTrue(
            fused.reasonCodes.contains(VerdictFusion.MODEL_CATEGORY_REASON_CODE),
        )
    }

    @Test
    fun `model below the category floor leaves the rule category`() {
        val engine = MessageVerdict(MessageCategory.PROMOTION, risk = 0.2)
        val model = ModelOutput(
            mapOf(MessageCategory.PERSONAL to 0.55, MessageCategory.PROMOTION to 0.45),
            riskProbability = 0.4,
        )
        val fused = VerdictFusion.fuse(engine, guard(), model, calibrator())
        assertEquals(MessageCategory.PROMOTION, fused.category)
    }

    @Test
    fun `model evidence code appears only at high model risk`() {
        val engine = MessageVerdict(MessageCategory.UNKNOWN, risk = 0.0)
        val hot = ModelOutput(mapOf(MessageCategory.SCAM to 0.9), riskProbability = 0.95)
        val warm = ModelOutput(mapOf(MessageCategory.SCAM to 0.9), riskProbability = 0.5)
        assertTrue(
            VerdictFusion.fuse(engine, guard(), hot, calibrator())
                .reasonCodes.contains(VerdictFusion.MODEL_REASON_CODE),
        )
        assertFalse(
            VerdictFusion.fuse(engine, guard(), warm, calibrator())
                .reasonCodes.contains(VerdictFusion.MODEL_REASON_CODE),
        )
    }

    @Test
    fun `personal delta cannot exceed dMax inside fusion`() {
        val engine = MessageVerdict(MessageCategory.UNKNOWN, risk = 0.0)
        val model = ModelOutput(mapOf(MessageCategory.SCAM to 0.9), riskProbability = 0.5)
        val base = VerdictFusion.fuse(engine, guard(), model, calibrator())
        val pushed = VerdictFusion.fuse(
            engine, guard(), model, calibrator(),
            deltaPersonal = 0.9, dMax = 0.15,
        )
        assertTrue(abs(pushed.risk - base.risk) <= 0.15 + 1e-9)
    }
}
