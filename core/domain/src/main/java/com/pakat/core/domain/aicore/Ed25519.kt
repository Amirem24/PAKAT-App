package com.pakat.core.domain.aicore

import java.math.BigInteger
import java.security.MessageDigest

/**
 * Ed25519 signature verification (RFC 8032 §5.1.7), pure Kotlin over
 * [BigInteger] field arithmetic. Verification only — the app never
 * signs. One verification per AI Core update, so clarity beats speed.
 *
 * Validated against the RFC 8032 §7.1 test vectors in Ed25519Test.
 */
object Ed25519 {

    private val P: BigInteger = BigInteger.valueOf(2).pow(255) - BigInteger.valueOf(19)
    private val L: BigInteger = BigInteger.valueOf(2).pow(252) +
        BigInteger("27742317777372353535851937790883648493")
    private val D: BigInteger = mod(
        BigInteger.valueOf(-121665) * modInverse(BigInteger.valueOf(121666)),
    )
    private val SQRT_M1: BigInteger = BigInteger.valueOf(2).modPow(
        (P - BigInteger.ONE) / BigInteger.valueOf(4),
        P,
    )
    /**
     * The base point, decoded from its canonical encoding
     * (0x58 followed by 31 × 0x66) instead of typed-out coordinates —
     * a single wrong digit in a 76-digit constant silently breaks
     * every verification, which is exactly what the first version of
     * this file shipped. Decoding keeps one source of truth.
     */
    private val BASE: Point by lazy {
        val encoding = ByteArray(32) { index ->
            if (index == 0) 0x58.toByte() else 0x66.toByte()
        }
        decodePoint(encoding) ?: error("base point must decode")
    }

    private data class Point(val x: BigInteger, val y: BigInteger)

    private fun mod(x: BigInteger): BigInteger = x.mod(P)
    private fun modInverse(x: BigInteger): BigInteger = mod(x).modInverse(P)

    private fun add(p1: Point, p2: Point): Point {
        val t = mod(D * p1.x * p2.x * p1.y * p2.y)
        val x3 = mod(
            (p1.x * p2.y + p2.x * p1.y) * modInverse(BigInteger.ONE + t),
        )
        val y3 = mod(
            (p1.y * p2.y + p1.x * p2.x) * modInverse(BigInteger.ONE - t),
        )
        return Point(x3, y3)
    }

    private fun multiply(point: Point, scalar: BigInteger): Point {
        var result = Point(BigInteger.ZERO, BigInteger.ONE) // identity
        var addend = point
        var s = scalar
        while (s > BigInteger.ZERO) {
            if (s.testBit(0)) result = add(result, addend)
            addend = add(addend, addend)
            s = s.shiftRight(1)
        }
        return result
    }

    /** Decodes a 32-byte little-endian point encoding; null when invalid. */
    private fun decodePoint(bytes: ByteArray): Point? {
        if (bytes.size != 32) return null
        val bits = ByteArray(32)
        for (i in 0 until 32) bits[i] = bytes[31 - i]
        val yWithSign = BigInteger(1, bits)
        val xSign = yWithSign.testBit(255)
        val y = yWithSign.clearBit(255)
        if (y >= P) return null
        // x = sqrt((y^2 - 1) / (d*y^2 + 1)), p ≡ 5 (mod 8) method.
        val yy = mod(y * y)
        val u = mod(yy - BigInteger.ONE)
        val v = mod(D * yy + BigInteger.ONE)
        val xx = mod(u * modInverse(v))
        var x = xx.modPow((P + BigInteger.valueOf(3)) / BigInteger.valueOf(8), P)
        if (mod(x * x) != xx) x = mod(x * SQRT_M1)
        if (mod(x * x) != xx) return null
        if (x.testBit(0) != xSign) x = P - x
        return Point(mod(x), y)
    }

    private fun littleEndianToBigInteger(bytes: ByteArray): BigInteger {
        val reversed = ByteArray(bytes.size)
        for (i in bytes.indices) reversed[i] = bytes[bytes.size - 1 - i]
        return BigInteger(1, reversed)
    }

    /**
     * Verifies a 64-byte Ed25519 [signature] over [message] under the
     * 32-byte [publicKey]. Any malformed input is simply false.
     */
    fun verify(publicKey: ByteArray, message: ByteArray, signature: ByteArray): Boolean {
        if (publicKey.size != 32 || signature.size != 64) return false
        val a = decodePoint(publicKey) ?: return false
        val rBytes = signature.copyOfRange(0, 32)
        val s = littleEndianToBigInteger(signature.copyOfRange(32, 64))
        if (s >= L) return false
        val r = decodePoint(rBytes) ?: return false

        val digest = MessageDigest.getInstance("SHA-512")
        digest.update(rBytes)
        digest.update(publicKey)
        digest.update(message)
        val h = littleEndianToBigInteger(digest.digest()).mod(L)

        val left = multiply(BASE, s)
        val right = add(r, multiply(a, h))
        return left.x == right.x && left.y == right.y
    }
}
