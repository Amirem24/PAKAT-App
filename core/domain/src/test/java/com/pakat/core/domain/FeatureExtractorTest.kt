package com.pakat.core.domain

import com.pakat.core.domain.aicore.FeatureExtractor
import com.pakat.core.domain.aicore.SenderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Pins the Kotlin extractor to the shared golden vectors produced
 * by the Python trainer implementation (feature-golden.json,
 * generated in PAKAT-AI-Core by tools/make_golden.py). If the two
 * implementations ever drift, this test and its Python twin fail.
 */
class FeatureExtractorTest {

    @Test
    fun `golden vectors match the trainer implementation`() {
        val text = javaClass.getResourceAsStream("/feature-golden.json")!!
            .readBytes().toString(Charsets.UTF_8)
        val samples = MiniJson.parse(text) as List<*>
        assertTrue("golden file must carry samples", samples.isNotEmpty())
        for (sample in samples) {
            val obj = sample as Map<*, *>
            val body = obj["body"] as String
            val sender = obj["sender"] as String
            val expected = (obj["features"] as Map<*, *>).entries.associate {
                (it.key as String).toInt() to (it.value as Double)
            }
            val actual = FeatureExtractor.extract(body, sender)
            assertEquals(
                "feature index drift for: $body",
                expected.keys,
                actual.keys,
            )
            for ((index, value) in expected) {
                val diff = abs(actual.getValue(index).toDouble() - value)
                assertTrue(
                    "feature $index drift for '$body': expected $value, " +
                        "got ${actual[index]}",
                    diff < 2e-4,
                )
            }
        }
    }

    @Test
    fun `sender kinds follow the schema`() {
        assertEquals(SenderKind.ALPHANUMERIC, FeatureExtractor.senderKind("MellatBank"))
        assertEquals(SenderKind.BULK, FeatureExtractor.senderKind("989000123456"))
        assertEquals(SenderKind.BULK, FeatureExtractor.senderKind("3000123456"))
        assertEquals(SenderKind.PERSON, FeatureExtractor.senderKind("+989121234567"))
        assertEquals(SenderKind.OTHER, FeatureExtractor.senderKind("12345"))
    }

    @Test
    fun `structural features land in range`() {
        val features = FeatureExtractor.extract(
            "برنده شدید http://bit.ly/x",
            "989000111222",
        )
        assertEquals(1f, features[FeatureExtractor.IDX_HAS_SHORTENER])
        assertEquals(1f, features[FeatureExtractor.IDX_SENDER_BULK])
        assertTrue(features.getValue(FeatureExtractor.IDX_URL_COUNT) > 0f)
        assertTrue(features.getValue(FeatureExtractor.IDX_DIGIT_RATIO) in 0f..1f)
    }

    @Test
    fun `empty body still yields the sender feature`() {
        val features = FeatureExtractor.extract("", "+989121234567")
        assertEquals(1f, features[FeatureExtractor.IDX_SENDER_PERSON])
    }
}

/** Minimal JSON reader for the controlled golden-file format. */
private object MiniJson {

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val value = parser.value()
        parser.skipWs()
        return value
    }

    private class Parser(private val text: String) {
        private var pos = 0

        fun skipWs() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        fun value(): Any? {
            skipWs()
            return when (text[pos]) {
                '{' -> obj()
                '[' -> arr()
                '"' -> string()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> number()
            }
        }

        private fun obj(): Map<String, Any?> {
            val out = LinkedHashMap<String, Any?>()
            pos++
            skipWs()
            if (text[pos] == '}') {
                pos++
                return out
            }
            while (true) {
                skipWs()
                val key = string()
                skipWs()
                check(text[pos] == ':')
                pos++
                out[key] = value()
                skipWs()
                if (text[pos] == '}') {
                    pos++
                    return out
                }
                check(text[pos] == ',')
                pos++
            }
        }

        private fun arr(): List<Any?> {
            val out = ArrayList<Any?>()
            pos++
            skipWs()
            if (text[pos] == ']') {
                pos++
                return out
            }
            while (true) {
                out.add(value())
                skipWs()
                if (text[pos] == ']') {
                    pos++
                    return out
                }
                check(text[pos] == ',')
                pos++
            }
        }

        private fun string(): String {
            val out = StringBuilder()
            pos++
            while (text[pos] != '"') {
                if (text[pos] == '\\') {
                    pos++
                    when (text[pos]) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        'u' -> {
                            out.append(text.substring(pos + 1, pos + 5).toInt(16).toChar())
                            pos += 4
                        }
                        else -> out.append(text[pos])
                    }
                    pos++
                } else {
                    out.append(text[pos])
                    pos++
                }
            }
            pos++
            return out.toString()
        }

        private fun number(): Double {
            val start = pos
            while (pos < text.length && text[pos] in "-+0123456789.eE") pos++
            return text.substring(start, pos).toDouble()
        }

        private fun literal(word: String, value: Any?): Any? {
            check(text.startsWith(word, pos))
            pos += word.length
            return value
        }
    }
}
