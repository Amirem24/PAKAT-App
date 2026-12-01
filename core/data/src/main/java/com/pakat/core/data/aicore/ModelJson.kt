package com.pakat.core.data.aicore

import com.pakat.core.domain.aicore.CalibratorParams
import com.pakat.core.domain.aicore.FeatureExtractor
import com.pakat.core.domain.aicore.LinearModel
import com.pakat.core.domain.aicore.PersonalizationLimits
import com.pakat.core.domain.aicore.SparseWeights
import com.pakat.core.domain.model.MessageCategory
import org.json.JSONArray
import org.json.JSONObject

/**
 * Strict parsers for the AI Core model artefacts (spec 02 §5/§8.2):
 * model.json, calibrator-params.json, personalization-limits.json.
 * All-or-nothing like [RulePackJson]: any structural problem is an
 * Invalid result and the caller falls back (baseline, then
 * fail-open). These files are data only — no code, ever (§10).
 */
object ModelJson {

    sealed interface Result<out T> {
        data class Ok<T>(val value: T) : Result<T>
        data class Invalid(val reason: String) : Result<Nothing>
    }

    private const val MAX_MODEL_BYTES = 4 * 1024 * 1024
    private const val MAX_SMALL_BYTES = 64 * 1024
    private const val MAX_SPARSE_ENTRIES = 60_000
    private val CATEGORY_ORDER = listOf(
        "PERSONAL", "BANKING_OTP", "SERVICE", "PROMOTION",
        "SCAM", "PHISHING", "UNKNOWN",
    )

    fun parseModel(json: String): Result<LinearModel> {
        if (json.length > MAX_MODEL_BYTES) return Result.Invalid("model too large")
        return runCatching {
            val root = JSONObject(json)
            require(root.getInt("formatVersion") == 1) { "formatVersion" }
            require(root.getString("runtime") == "pakat-linear-1") { "runtime" }
            require(
                root.getInt("featureSchemaVersion") == FeatureExtractor.SCHEMA_VERSION,
            ) { "featureSchemaVersion" }
            val categoriesJson = root.getJSONArray("categories")
            val names = (0 until categoriesJson.length()).map { categoriesJson.getString(it) }
            require(names == CATEGORY_ORDER) { "categories order" }
            val head = root.getJSONObject("categoryHead")
            val bias = head.getJSONArray("bias").toDoubles()
            require(bias.size == CATEGORY_ORDER.size) { "bias size" }
            val weightsJson = head.getJSONArray("weights")
            require(weightsJson.length() == CATEGORY_ORDER.size) { "weights size" }
            val weights = (0 until weightsJson.length()).map {
                parseSparse(weightsJson.getJSONObject(it))
            }
            val risk = root.getJSONObject("riskHead")
            val riskBias = risk.getDouble("bias")
            require(riskBias.isFinite()) { "risk bias" }
            val riskWeights = parseSparse(risk.getJSONObject("weights"))
            Result.Ok(
                LinearModel(
                    featureSchemaVersion = FeatureExtractor.SCHEMA_VERSION,
                    categories = CATEGORY_ORDER.map { MessageCategory.valueOf(it) },
                    categoryBias = bias,
                    categoryWeights = weights,
                    riskBias = riskBias,
                    riskWeights = riskWeights,
                ),
            )
        }.getOrElse { Result.Invalid(it.message ?: "parse error") }
    }

    fun parseCalibrator(json: String): Result<CalibratorParams> {
        if (json.length > MAX_SMALL_BYTES) return Result.Invalid("calibrator too large")
        return runCatching {
            val root = JSONObject(json)
            require(root.getInt("formatVersion") == 1) { "formatVersion" }
            val featuresJson = root.getJSONArray("features")
            val features = (0 until featuresJson.length()).map { featuresJson.getString(it) }
            require(features == CalibratorParams.FEATURE_NAMES) { "features" }
            val coefficients = root.getJSONArray("coefficients").toDoubles()
            require(coefficients.size == features.size) { "coefficients size" }
            require(coefficients.all { it.isFinite() && kotlin.math.abs(it) <= 50.0 }) {
                "coefficients range"
            }
            val bias = root.getDouble("bias")
            require(bias.isFinite()) { "bias" }
            Result.Ok(
                CalibratorParams(
                    bias = bias,
                    features = features,
                    coefficients = coefficients.toList(),
                    tWarning = root.getDouble("tWarning"),
                    tQuarantine = root.getDouble("tQuarantine"),
                ),
            )
        }.getOrElse { Result.Invalid(it.message ?: "parse error") }
    }

    fun parseLimits(json: String): Result<PersonalizationLimits> {
        if (json.length > MAX_SMALL_BYTES) return Result.Invalid("limits too large")
        return runCatching {
            val root = JSONObject(json)
            require(root.getInt("formatVersion") == 1) { "formatVersion" }
            val limits = PersonalizationLimits(
                dMax = root.getDouble("dMax"),
                profileSchemaVersion = root.getInt("profileSchemaVersion"),
                featureSchemaVersion = root.getInt("featureSchemaVersion"),
                compatibleFeatureSchemaMin = root.getInt("compatibleFeatureSchemaMin"),
                compatibleFeatureSchemaMax = root.getInt("compatibleFeatureSchemaMax"),
            )
            require(limits.dMax > 0.0 && limits.dMax <= 0.5) { "dMax range" }
            require(limits.profileSchemaVersion >= 1) { "profile schema" }
            require(
                limits.compatibleFeatureSchemaMin <= limits.compatibleFeatureSchemaMax,
            ) { "compat window" }
            Result.Ok(limits)
        }.getOrElse { Result.Invalid(it.message ?: "parse error") }
    }

    private fun parseSparse(obj: JSONObject): SparseWeights {
        val indices = obj.getJSONArray("indices")
        val values = obj.getJSONArray("values")
        require(indices.length() == values.length()) { "sparse shape" }
        require(indices.length() <= MAX_SPARSE_ENTRIES) { "sparse too large" }
        val idx = IntArray(indices.length())
        val vals = FloatArray(values.length())
        var previous = -1
        for (i in 0 until indices.length()) {
            val index = indices.getInt(i)
            require(index in 0 until FeatureExtractor.TOTAL_DIM) { "index range" }
            require(index > previous) { "indices must be strictly increasing" }
            previous = index
            val value = values.getDouble(i)
            require(value.isFinite() && kotlin.math.abs(value) <= 100.0) { "value range" }
            idx[i] = index
            vals[i] = value.toFloat()
        }
        return SparseWeights(idx, vals)
    }

    private fun JSONArray.toDoubles(): DoubleArray {
        val out = DoubleArray(length())
        for (i in 0 until length()) {
            out[i] = getDouble(i)
            require(out[i].isFinite()) { "non-finite number" }
        }
        return out
    }
}
