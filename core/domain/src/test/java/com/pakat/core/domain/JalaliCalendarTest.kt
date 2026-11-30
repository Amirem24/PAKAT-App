package com.pakat.core.domain

import com.pakat.core.domain.model.JalaliCalendar
import com.pakat.core.domain.model.JalaliDate
import com.pakat.core.domain.model.MessageDateFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class JalaliCalendarTest {

    @Test
    fun `nowruz pairs`() {
        assertEquals(JalaliDate(1403, 1, 1), JalaliCalendar.toJalali(2024, 3, 20))
        assertEquals(JalaliDate(1404, 1, 1), JalaliCalendar.toJalali(2025, 3, 21))
        assertEquals(JalaliDate(1405, 1, 1), JalaliCalendar.toJalali(2026, 3, 21))
    }

    @Test
    fun `leap esfand boundaries`() {
        // 1403 is a leap year: Esfand has 30 days.
        assertEquals(JalaliDate(1403, 12, 30), JalaliCalendar.toJalali(2025, 3, 20))
        // 1404 is a common year: Esfand ends on the 29th.
        assertEquals(JalaliDate(1404, 12, 29), JalaliCalendar.toJalali(2026, 3, 20))
    }

    @Test
    fun `mid-year known pairs`() {
        assertEquals(JalaliDate(1403, 10, 12), JalaliCalendar.toJalali(2025, 1, 1))
        assertEquals(JalaliDate(1402, 12, 10), JalaliCalendar.toJalali(2024, 2, 29))
        assertEquals(JalaliDate(1405, 9, 9), JalaliCalendar.toJalali(2026, 11, 30))
    }
}

class MessageDateFormatTest {

    // 2026-11-30T00:00:00Z
    private val nov30MidnightUtc = 1795996800000L
    // 2026-11-30T18:05:00Z = 21:35 in Asia/Tehran
    private val nov30EveningUtc = 1796061900000L

    @Test
    fun `persian date renders jalali with persian digits`() {
        assertEquals(
            "۹ آذر ۱۴۰۵",
            MessageDateFormat.formatDate(nov30MidnightUtc, "UTC", persian = true),
        )
    }

    @Test
    fun `gregorian date stays numeric`() {
        assertEquals(
            "2026/11/30",
            MessageDateFormat.formatDate(nov30MidnightUtc, "UTC", persian = false),
        )
    }

    @Test
    fun `time respects the zone and digit set`() {
        assertEquals(
            "۲۱:۳۵",
            MessageDateFormat.formatTime(nov30EveningUtc, "Asia/Tehran", persian = true),
        )
        assertEquals(
            "21:35",
            MessageDateFormat.formatTime(nov30EveningUtc, "Asia/Tehran", persian = false),
        )
    }

    @Test
    fun `list timestamp - same day shows time, same year shows day and month`() {
        val now = nov30EveningUtc
        assertEquals(
            "۲۱:۳۵",
            MessageDateFormat.formatListTimestamp(nov30EveningUtc, now, "Asia/Tehran", true),
        )
        // 2026-11-29T18:05Z is 8 Azar in Tehran — same Jalali year.
        assertEquals(
            "۸ آذر",
            MessageDateFormat.formatListTimestamp(nov30EveningUtc - 86_400_000L, now, "Asia/Tehran", true),
        )
    }
}
