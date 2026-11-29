package com.pakat.core.telephony.sms

import org.junit.Assert.assertEquals
import org.junit.Test

class MultipartAssemblerTest {

    private fun part(
        body: String,
        sender: String = "+989120000000",
        ts: Long = 1_000L,
        sub: Int? = 3,
        ref: Int? = null,
        total: Int? = null,
        seq: Int? = null,
    ) = SmsPart(sender, body, ts, sub, ref, total, seq)

    @Test
    fun `single part without UDH passes through`() {
        val out = MultipartAssembler.assemble(listOf(part("سلام")))
        assertEquals(1, out.size)
        assertEquals("سلام", out[0].body)
        assertEquals(3, out[0].subscriptionId)
    }

    @Test
    fun `complete two-part group merges in sequence order`() {
        val out = MultipartAssembler.assemble(
            listOf(
                part("world", ts = 2_000L, ref = 7, total = 2, seq = 2),
                part("hello ", ts = 1_000L, ref = 7, total = 2, seq = 1),
            ),
        )
        assertEquals(1, out.size)
        assertEquals("hello world", out[0].body)
        assertEquals(2_000L, out[0].timestampMillis)
    }

    @Test
    fun `incomplete group stays independent`() {
        val out = MultipartAssembler.assemble(
            listOf(part("only part", ref = 7, total = 2, seq = 1)),
        )
        assertEquals(1, out.size)
        assertEquals("only part", out[0].body)
    }

    @Test
    fun `duplicate sequence numbers are not merged`() {
        val out = MultipartAssembler.assemble(
            listOf(
                part("a", ref = 7, total = 2, seq = 1),
                part("b", ref = 7, total = 2, seq = 1),
            ),
        )
        assertEquals(2, out.size)
    }

    @Test
    fun `disagreeing totals are not merged`() {
        val out = MultipartAssembler.assemble(
            listOf(
                part("a", ref = 7, total = 2, seq = 1),
                part("b", ref = 7, total = 3, seq = 2),
            ),
        )
        assertEquals(2, out.size)
    }

    @Test
    fun `different references stay separate`() {
        val out = MultipartAssembler.assemble(
            listOf(
                part("a1", ref = 7, total = 2, seq = 1),
                part("a2", ref = 7, total = 2, seq = 2),
                part("b1", ref = 9, total = 2, seq = 1),
                part("b2", ref = 9, total = 2, seq = 2),
            ),
        )
        assertEquals(2, out.size)
        assertEquals(setOf("a1a2", "b1b2"), out.map { it.body }.toSet())
    }

    @Test
    fun `same reference from different senders is not merged`() {
        val out = MultipartAssembler.assemble(
            listOf(
                part("a", sender = "+1", ref = 7, total = 2, seq = 1),
                part("b", sender = "+2", ref = 7, total = 2, seq = 2),
            ),
        )
        assertEquals(2, out.size)
    }

    @Test
    fun `mixed standalone and multipart in one broadcast`() {
        val out = MultipartAssembler.assemble(
            listOf(
                part("solo"),
                part("x", ref = 5, total = 2, seq = 1),
                part("y", ref = 5, total = 2, seq = 2),
            ),
        )
        assertEquals(2, out.size)
        assertEquals(setOf("solo", "xy"), out.map { it.body }.toSet())
    }
}
