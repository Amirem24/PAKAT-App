package com.pakat.core.data

import com.pakat.core.data.aicore.ModelJson
import com.pakat.core.data.aicore.RulePackJson
import com.pakat.core.domain.aicore.FeatureExtractor
import com.pakat.core.domain.aicore.ModelScorer
import com.pakat.core.domain.aicore.VerdictFusion
import com.pakat.core.domain.model.OtpGuard
import com.pakat.core.domain.model.RuleEngine
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * M3b step 7: the app-side reproduction of the §5.4 precision
 * gate. The trainer measured the shipped artefacts in Python
 * (98.87% precision at T_quarantine on the untouched test split);
 * this test runs the SAME frozen split (a copy of
 * PAKAT-AI-Core/evaluation/datasets/2026-12-fa-v1/test.jsonl)
 * through the app's real path — OtpGuard → RuleEngine → feature
 * extraction → model → calibrator → fusion, delta 0, no
 * reputation (offline evaluation has no sender history, exactly
 * like the harness) — over the bundled baseline assets, and
 * asserts the gate still holds: precision ≥ 0.98 at the package's
 * T_quarantine and zero Banking/OTP false positives.
 *
 * A failure here means the Kotlin path diverges from the trainer
 * — the release must not ship until it is understood.
 */
class GateReproductionTest {

    @Test
    fun bundledArtefactsReproduceThePrecisionGate() {
        val assets = File("src/main/assets")
        val pack = (
            RulePackJson.parse(
                File(assets, "rulepack_baseline.json").readText(),
            ) as RulePackJson.Result.Ok
            ).pack
        val model = (
            ModelJson.parseModel(
                File(assets, "model_baseline.json").readText(),
            ) as ModelJson.Result.Ok
            ).value
        val calibrator = (
            ModelJson.parseCalibrator(
                File(assets, "calibrator_baseline.json").readText(),
            ) as ModelJson.Result.Ok
            ).value
        val limits = (
            ModelJson.parseLimits(
                File(assets, "personalization_limits_baseline.json")
                    .readText(),
            ) as ModelJson.Result.Ok
            ).value

        val stream = javaClass.getResourceAsStream("/gate/test.jsonl")
        assertTrue("frozen test split missing", stream != null)
        val rows = stream!!.bufferedReader().readLines()
            .filter { it.isNotBlank() }
            .map { JSONObject(it) }
        assertTrue("split should hold ~1633 rows", rows.size > 1500)

        var tp = 0
        var fp = 0
        var bankingFp = 0
        var serviceFp = 0
        for (row in rows) {
            val body = row.getString("body")
            val sender = row.getString("sender")
            val guard = OtpGuard.evaluate(
                sender,
                body,
                pack.transactionalSenders,
            )
            val engine = RuleEngine.evaluate(
                pack,
                sender,
                body,
                NOW_MILLIS,
                senderRisk = 0.0,
            )
            val output = ModelScorer.score(
                model,
                FeatureExtractor.extract(body, sender),
            )
            val verdict = VerdictFusion.fuse(
                engine,
                guard,
                output,
                calibrator,
                deltaPersonal = 0.0,
                dMax = limits.dMax,
            )
            if (verdict.risk >= calibrator.tQuarantine) {
                if (row.getBoolean("risky")) {
                    tp++
                } else {
                    fp++
                    when (row.getString("category")) {
                        "BANKING_OTP" -> bankingFp++
                        "SERVICE" -> serviceFp++
                    }
                }
            }
        }
        val precision = tp.toDouble() / (tp + fp)
        assertEquals(
            "Banking/OTP false positives must be zero",
            0,
            bankingFp,
        )
        assertEquals(
            "Service false positives must be zero",
            0,
            serviceFp,
        )
        assertTrue(
            "precision $precision (tp=$tp, fp=$fp) must be ≥ 0.98",
            precision >= 0.98,
        )
    }

    private companion object {
        // Fixed "now" (2026-01-01) — the baseline pack has no
        // time-windowed rules, so the value cannot affect matches.
        const val NOW_MILLIS = 1_767_225_600_000L
    }
}
