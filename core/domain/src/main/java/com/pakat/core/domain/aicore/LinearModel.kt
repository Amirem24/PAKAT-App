package com.pakat.core.domain.aicore

import com.pakat.core.domain.model.MessageCategory
import kotlin.math.exp

/** One sparse weight vector of the linear model (schema v1). */
class SparseWeights(
    val indices: IntArray,
    val values: FloatArray,
) {
    init {
        require(indices.size == values.size) { "sparse vector shape mismatch" }
    }

    fun dot(features: Map<Int, Float>): Double {
        var sum = 0.0
        for (i in indices.indices) {
            val feature = features[indices[i]]
            if (feature != null) sum += values[i].toDouble() * feature
        }
        return sum
    }

    companion object {
        val EMPTY = SparseWeights(IntArray(0), FloatArray(0))
    }
}

/**
 * The trained linear model (runtime `pakat-linear-1`, spec 02 §5):
 * a 7-way category softmax head and an independent binary risk
 * head over feature schema v1. [categories] order is the head's
 * output order and is part of the format.
 */
class LinearModel(
    val featureSchemaVersion: Int,
    val categories: List<MessageCategory>,
    val categoryBias: DoubleArray,
    val categoryWeights: List<SparseWeights>,
    val riskBias: Double,
    val riskWeights: SparseWeights,
) {
    init {
        require(categories.size == categoryBias.size) { "category bias shape" }
        require(categories.size == categoryWeights.size) { "category weights shape" }
    }
}

/** The model's two independent outputs (§5.1/§8.1). */
data class ModelOutput(
    val categoryProbabilities: Map<MessageCategory, Double>,
    val riskProbability: Double,
) {
    val topCategory: MessageCategory?
        get() = categoryProbabilities.maxByOrNull { it.value }?.key

    val topProbability: Double
        get() = categoryProbabilities.values.maxOrNull() ?: 0.0
}

object ModelScorer {

    fun score(model: LinearModel, features: Map<Int, Float>): ModelOutput {
        val logits = DoubleArray(model.categories.size) { k ->
            model.categoryBias[k] + model.categoryWeights[k].dot(features)
        }
        val max = logits.max()
        var sum = 0.0
        val probs = DoubleArray(logits.size)
        for (k in logits.indices) {
            probs[k] = exp(logits[k] - max)
            sum += probs[k]
        }
        val byCategory = model.categories.indices.associate { k ->
            model.categories[k] to probs[k] / sum
        }
        val riskLogit = model.riskBias + model.riskWeights.dot(features)
        return ModelOutput(byCategory, sigmoid(riskLogit))
    }

    fun sigmoid(x: Double): Double = 1.0 / (1.0 + exp(-x.coerceIn(-35.0, 35.0)))
}
