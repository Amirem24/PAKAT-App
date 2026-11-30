package com.pakat.core.domain

import com.pakat.core.domain.model.ScheduledSendTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduledSendTimeTest {

    @Test
    fun `epoch conversion round-trips in the same zone`() {
        val wall = "2026-12-01T09:30"
        val epoch = ScheduledSendTime.toEpochMillis(wall, "Asia/Tehran")
        assertEquals(wall, ScheduledSendTime.wallTimeIso(epoch, "Asia/Tehran"))
    }

    @Test
    fun `tehran is UTC+3-30 so 09-30 local is 06-00 UTC`() {
        // 2026-12-01T06:00:00Z in epoch millis.
        assertEquals(
            1796104800000L,
            ScheduledSendTime.toEpochMillis("2026-12-01T09:30", "Asia/Tehran"),
        )
    }

    @Test
    fun `recompute in a new zone preserves the wall clock, moves the instant`() {
        val tehran = ScheduledSendTime.toEpochMillis("2026-12-01T09:30", "Asia/Tehran")
        val london = ScheduledSendTime.recomputeInZone("2026-12-01T09:30", "Europe/London")
        // London is UTC in December: 09:30 local = 09:30 UTC, 3.5 h later.
        assertEquals(3_600_000L * 7 / 2, london - tehran)
        assertEquals(
            "2026-12-01T09:30",
            ScheduledSendTime.wallTimeIso(london, "Europe/London"),
        )
    }
}
