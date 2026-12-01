package com.pakat.core.data.aicore

import android.content.Context
import android.util.Log
import com.pakat.core.domain.aicore.CalibratorParams
import com.pakat.core.domain.aicore.LinearModel
import com.pakat.core.domain.aicore.PersonalizationLimits
import java.io.File

/**
 * Source of the active ML artefacts (spec 02 §9): the installed,
 * signature-verified AI Core package when present, otherwise the
 * bundled baseline. Model, calibrator and limits move as one set —
 * a partial or unparsable installed set falls back to the baseline
 * set as a whole, and a broken baseline degrades analysis to the
 * rule-only path (fail-open, §8.3.6), never a crash.
 */
class ModelRepository(
    private val context: Context,
) {

    data class Artefacts(
        val model: LinearModel,
        val calibrator: CalibratorParams,
        val limits: PersonalizationLimits,
    )

    @Volatile
    private var cached: Artefacts? = null

    @Volatile
    private var resolved = false

    /** The active artefacts, or null when no valid set exists. */
    fun active(): Artefacts? {
        if (!resolved) {
            cached = loadInstalled() ?: loadBaseline()
            resolved = true
        }
        return cached
    }

    /** Drops the cache after an AI Core install/rollback. */
    fun invalidate() {
        resolved = false
        cached = null
    }

    private fun loadInstalled(): Artefacts? {
        val dir = File(context.filesDir, "aicore/current")
        val modelFile = File(dir, "model/model.json")
        val calibratorFile = File(dir, "metadata/calibrator-params.json")
        val limitsFile = File(dir, "metadata/personalization-limits.json")
        if (!modelFile.exists() || !calibratorFile.exists() || !limitsFile.exists()) {
            return null
        }
        return runCatching {
            parseSet(
                modelFile.readText(),
                calibratorFile.readText(),
                limitsFile.readText(),
            )
        }.getOrNull()
    }

    private fun loadBaseline(): Artefacts? {
        val parsed = runCatching {
            fun asset(name: String) = context.assets.open(name)
                .bufferedReader()
                .use { it.readText() }
            parseSet(
                asset(MODEL_ASSET),
                asset(CALIBRATOR_ASSET),
                asset(LIMITS_ASSET),
            )
        }.getOrNull()
        if (parsed == null) {
            Log.w(TAG, "baseline model artefacts unavailable; rule-only analysis")
        }
        return parsed
    }

    private fun parseSet(
        modelJson: String,
        calibratorJson: String,
        limitsJson: String,
    ): Artefacts? {
        val model = (ModelJson.parseModel(modelJson) as? ModelJson.Result.Ok)?.value
            ?: return null
        val calibrator =
            (ModelJson.parseCalibrator(calibratorJson) as? ModelJson.Result.Ok)?.value
                ?: return null
        val limits = (ModelJson.parseLimits(limitsJson) as? ModelJson.Result.Ok)?.value
            ?: return null
        return Artefacts(model, calibrator, limits)
    }

    private companion object {
        const val TAG = "PAKAT.Model"
        const val MODEL_ASSET = "model_baseline.json"
        const val CALIBRATOR_ASSET = "calibrator_baseline.json"
        const val LIMITS_ASSET = "personalization_limits_baseline.json"
    }
}
