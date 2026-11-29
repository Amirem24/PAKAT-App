package com.pakat.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashLogicTest {

    private fun message(
        providerId: Long,
        timestamp: Long = 1_000L,
        address: String = "09121234567",
        body: String = "سلام",
    ) = SnapshotMessage(
        providerId = providerId,
        transport = "sms",
        address = address,
        body = body,
        timestampMillis = timestamp,
        read = true,
        outgoing = false,
        subscriptionId = null,
    )

    @Test
    fun `fingerprint is stable and order-insensitive`() {
        val a = listOf(message(1), message(2, timestamp = 2_000L))
        val b = listOf(message(2, timestamp = 2_000L), message(1))
        assertEquals(TrashFingerprint.compute(a), TrashFingerprint.compute(b))
    }

    @Test
    fun `fingerprint changes when a message identity changes`() {
        val a = listOf(message(1))
        val b = listOf(message(1, address = "09351111111"))
        assertNotEquals(TrashFingerprint.compute(a), TrashFingerprint.compute(b))
    }

    @Test
    fun `retention expires exactly at the window edge`() {
        val trashedAt = 1_000_000L
        val day = TrashRetention.MILLIS_PER_DAY
        assertFalse(TrashRetention.isExpired(trashedAt, trashedAt + 30 * day - 1, 30))
        assertTrue(TrashRetention.isExpired(trashedAt, trashedAt + 30 * day, 30))
    }

    @Test
    fun `retention honours custom windows`() {
        val trashedAt = 0L
        val day = TrashRetention.MILLIS_PER_DAY
        assertTrue(TrashRetention.isExpired(trashedAt, 8 * day, 7))
        assertFalse(TrashRetention.isExpired(trashedAt, 8 * day, 90))
    }
}
