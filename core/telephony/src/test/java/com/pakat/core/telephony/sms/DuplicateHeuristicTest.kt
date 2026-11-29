package com.pakat.core.telephony.sms

import com.pakat.core.telephony.sms.DuplicateHeuristic.RowFingerprint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateHeuristicTest {

    private fun row(
        sender: String = "+989120000000",
        body: String = "سلام",
        ts: Long = 1_700_000_000_000L,
        sub: Int? = 3,
    ) = RowFingerprint(sender, body, ts, sub)

    @Test
    fun `same PDU redelivered is a duplicate`() {
        assertTrue(DuplicateHeuristic.isDuplicate(row(), row()))
    }

    @Test
    fun `identical text sent one second later is NOT a duplicate`() {
        assertFalse(
            DuplicateHeuristic.isDuplicate(row(), row(ts = 1_700_000_001_000L)),
        )
    }

    @Test
    fun `different body is not a duplicate`() {
        assertFalse(DuplicateHeuristic.isDuplicate(row(), row(body = "سلام!")))
    }

    @Test
    fun `different sender is not a duplicate`() {
        assertFalse(DuplicateHeuristic.isDuplicate(row(), row(sender = "+989350000000")))
    }

    @Test
    fun `different SIM is not a duplicate`() {
        assertFalse(DuplicateHeuristic.isDuplicate(row(), row(sub = 4)))
    }

    @Test
    fun `unknown SIM versus known SIM is not a duplicate`() {
        assertFalse(DuplicateHeuristic.isDuplicate(row(), row(sub = null)))
    }
}
