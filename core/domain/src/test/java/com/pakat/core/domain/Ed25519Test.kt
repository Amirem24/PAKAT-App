package com.pakat.core.domain

import com.pakat.core.domain.aicore.Ed25519
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RFC 8032 §7.1 test vectors for the pure-Kotlin verifier. */
class Ed25519Test {

    private fun hex(s: String): ByteArray =
        s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun rfcVector1EmptyMessage() {
        val publicKey = hex(
            "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a",
        )
        val signature = hex(
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155" +
                "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b",
        )
        assertTrue(Ed25519.verify(publicKey, ByteArray(0), signature))
    }

    @Test
    fun opensslVectorOneByteMessage() {
        // Generated with OpenSSL 3 (genpkey ED25519 + pkeyutl -sign
        // -rawin over the single byte 0x72) — a cross-implementation
        // vector that does not depend on hand-typed RFC hex strings.
        val publicKey = hex(
            "8f04819b2c0092cd3ded3f7196866406fd3126f4c870a48f540bd4e4e3cc58a8",
        )
        val signature = hex(
            "d3f429405ffce522c94ff2d8b509eed3e40da3c7ba0b5d6c36c014586d04f9c0" +
                "ecccc1a55ac42295006a1d93fce953cea0d5803ed87c7ff9435a79588b796302",
        )
        assertTrue(Ed25519.verify(publicKey, hex("72"), signature))
        assertFalse(Ed25519.verify(publicKey, hex("73"), signature))
    }

    @Test
    fun rfcVector3TwoByteMessage() {
        val publicKey = hex(
            "fc51cd8e6218a1a38da47ed00230f0580816ed13ba3303ac5deb911548908025",
        )
        val signature = hex(
            "6291d657deec24024827e69c3abe01a30ce548a284743a445e3680d7db5ac3ac" +
                "18ff9b538d16f290ae67f760984dc6594a7c15e9716ed28dc027beceea1ec40a",
        )
        assertTrue(Ed25519.verify(publicKey, hex("af82"), signature))
    }

    @Test
    fun tamperedMessageFails() {
        // The OpenSSL vector above with a different message byte.
        val publicKey = hex(
            "8f04819b2c0092cd3ded3f7196866406fd3126f4c870a48f540bd4e4e3cc58a8",
        )
        val signature = hex(
            "d3f429405ffce522c94ff2d8b509eed3e40da3c7ba0b5d6c36c014586d04f9c0" +
                "ecccc1a55ac42295006a1d93fce953cea0d5803ed87c7ff9435a79588b796302",
        )
        assertFalse(Ed25519.verify(publicKey, hex("73"), signature))
    }

    @Test
    fun tamperedSignatureFails() {
        val publicKey = hex(
            "d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a",
        )
        val signature = hex(
            "e5564300c360ac729086e2cc806e828a84877f1eb8e5d974d873e06522490155" +
                "5fb8821590a33bacc61e39701cf9b46bd25bf5f0595bbe24655141438e7a100b",
        )
        signature[10] = (signature[10] + 1).toByte()
        assertFalse(Ed25519.verify(publicKey, ByteArray(0), signature))
    }

    @Test
    fun malformedInputsFail() {
        assertFalse(Ed25519.verify(ByteArray(10), ByteArray(0), ByteArray(64)))
        assertFalse(Ed25519.verify(ByteArray(32), ByteArray(0), ByteArray(10)))
        assertFalse(Ed25519.verify(ByteArray(32), ByteArray(0), ByteArray(64)))
    }
}
