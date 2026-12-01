package com.pakat.core.domain.aicore

import com.pakat.core.domain.model.SearchNormalizer
import kotlin.math.sqrt

/** Sender classes for the structural features (spec 02 §5.3). */
enum class SenderKind { PERSON, ALPHANUMERIC, BULK, OTHER }

/**
 * Feature schema v1 for the ML layer (spec 02 §5.3, §6.3) — the
 * single written definition implemented identically by the app and
 * by the Python trainer in PAKAT-AI-Core, cross-checked by a shared
 * golden-vector file. The Personal AI Profile uses the same hashed
 * space, independent of any model tokenizer (§6.3).
 *
 * Layout: hashed word unigrams/bigrams + character 3–5 grams
 * (FNV-1a 32-bit into [HASH_BUCKETS] buckets, counts, L2-normalized)
 * followed by eight fixed structural features in [0, 1].
 */
object FeatureExtractor {

    const val SCHEMA_VERSION = 1
    const val HASH_BUCKETS = 262144 // 2^18

    const val IDX_URL_COUNT = HASH_BUCKETS + 0
    const val IDX_DIGIT_RATIO = HASH_BUCKETS + 1
    const val IDX_HAS_SHORTENER = HASH_BUCKETS + 2
    const val IDX_LEN_BUCKET = HASH_BUCKETS + 3
    const val IDX_SENDER_PERSON = HASH_BUCKETS + 4
    const val IDX_SENDER_ALPHA = HASH_BUCKETS + 5
    const val IDX_SENDER_BULK = HASH_BUCKETS + 6
    const val IDX_SENDER_OTHER = HASH_BUCKETS + 7
    const val TOTAL_DIM = HASH_BUCKETS + 8

    private val SHORTENERS = listOf("bit.ly", "tinyurl.com", "is.gd", "cutt.ly", "rb.gy")
    private val BULK_PREFIXES = listOf("989000", "983000", "985000", "3000", "5000")

    fun senderKind(address: String): SenderKind {
        if (address.any { it.isLetter() }) return SenderKind.ALPHANUMERIC
        val digits = address.filter { it.isDigit() }
        if (BULK_PREFIXES.any { digits.startsWith(it) }) return SenderKind.BULK
        return if (digits.length >= 10) SenderKind.PERSON else SenderKind.OTHER
    }

    /** FNV-1a 32-bit over UTF-8 bytes — identical in the trainer. */
    fun fnv1a(text: String): Int {
        var hash = 0x811c9dc5.toInt()
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            hash = hash xor (byte.toInt() and 0xFF)
            hash *= 0x01000193
        }
        return hash
    }

    private fun bucket(key: String): Int =
        (fnv1a(key) and 0x7fffffff) % HASH_BUCKETS

    /**
     * Extracts the sparse feature vector (index → value) for a
     * message. Only the message text and the sender's *kind* are
     * used — never the address itself, contacts or device data (§5.3).
     */
    fun extract(body: String, senderAddress: String): Map<Int, Float> {
        val normalized = SearchNormalizer.normalize(body)
        val counts = HashMap<Int, Float>()

        fun add(key: String) {
            val index = bucket(key)
            counts[index] = (counts[index] ?: 0f) + 1f
        }

        val tokens = normalized.split(' ').filter { it.isNotEmpty() }
        for (token in tokens) add("w:$token")
        for (i in 0 until tokens.size - 1) add("w:${tokens[i]} ${tokens[i + 1]}")
        if (normalized.isNotEmpty()) {
            for (n in 3..5) {
                if (normalized.length < n) break
                for (i in 0..normalized.length - n) {
                    add("c:" + normalized.substring(i, i + n))
                }
            }
        }

        var norm = 0.0
        for (value in counts.values) norm += value.toDouble() * value
        norm = sqrt(norm)
        val features = HashMap<Int, Float>()
        if (norm > 0) {
            for ((index, value) in counts) features[index] = (value / norm).toFloat()
        }

        val urlCount = countOccurrences(normalized, "http://") +
            countOccurrences(normalized, "https://") +
            countOccurrences(normalized, "www.")
        features[IDX_URL_COUNT] = (minOf(urlCount, 3) / 3f)
        val digitCount = normalized.count { it.isDigit() }
        features[IDX_DIGIT_RATIO] =
            if (normalized.isEmpty()) 0f else digitCount.toFloat() / normalized.length
        features[IDX_HAS_SHORTENER] =
            if (SHORTENERS.any { normalized.contains(it) }) 1f else 0f
        features[IDX_LEN_BUCKET] = minOf(normalized.length / 50, 4) / 4f
        val senderIndex = when (senderKind(senderAddress)) {
            SenderKind.PERSON -> IDX_SENDER_PERSON
            SenderKind.ALPHANUMERIC -> IDX_SENDER_ALPHA
            SenderKind.BULK -> IDX_SENDER_BULK
            SenderKind.OTHER -> IDX_SENDER_OTHER
        }
        features[senderIndex] = 1f
        return features
    }

    private fun countOccurrences(text: String, needle: String): Int {
        var count = 0
        var from = 0
        while (true) {
            val found = text.indexOf(needle, from)
            if (found < 0) return count
            count++
            from = found + needle.length
        }
    }
}
