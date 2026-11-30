package com.pakat.core.domain.model

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The single date-formatting entry point (spec 03 §2): data stays epoch
 * millis everywhere; only rendering branches — Persian renders Jalali
 * with Persian digits and month names, everything else renders
 * Gregorian. All functions are pure (zone and "now" are parameters).
 */
object MessageDateFormat {

    private val JALALI_MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    private val GREGORIAN_MONTHS_SHORT = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    private const val PERSIAN_DIGITS = "۰۱۲۳۴۵۶۷۸۹"

    fun toPersianDigits(text: String): String = buildString(text.length) {
        for (ch in text) {
            append(if (ch in '0'..'9') PERSIAN_DIGITS[ch - '0'] else ch)
        }
    }

    fun formatTime(epochMillis: Long, zoneId: String, persian: Boolean): String {
        val zoned = zoned(epochMillis, zoneId)
        val raw = "%02d:%02d".format(zoned.hour, zoned.minute)
        return if (persian) toPersianDigits(raw) else raw
    }

    fun formatDate(epochMillis: Long, zoneId: String, persian: Boolean): String {
        val zoned = zoned(epochMillis, zoneId)
        return if (persian) {
            val j = JalaliCalendar.toJalali(zoned.year, zoned.monthValue, zoned.dayOfMonth)
            toPersianDigits("${j.day} ${JALALI_MONTHS[j.month - 1]} ${j.year}")
        } else {
            "%04d/%02d/%02d".format(zoned.year, zoned.monthValue, zoned.dayOfMonth)
        }
    }

    fun formatDateTime(epochMillis: Long, zoneId: String, persian: Boolean): String =
        if (persian) {
            "${formatDate(epochMillis, zoneId, true)}، ${formatTime(epochMillis, zoneId, true)}"
        } else {
            "${formatDate(epochMillis, zoneId, false)} ${formatTime(epochMillis, zoneId, false)}"
        }

    /**
     * Conversation-list style: today → time; same year (in the active
     * calendar) → day + month; older → full date.
     */
    fun formatListTimestamp(
        epochMillis: Long,
        nowMillis: Long,
        zoneId: String,
        persian: Boolean,
    ): String {
        if (epochMillis <= 0) return ""
        val then = zoned(epochMillis, zoneId)
        val now = zoned(nowMillis, zoneId)
        if (persian) {
            val jThen = JalaliCalendar.toJalali(then.year, then.monthValue, then.dayOfMonth)
            val jNow = JalaliCalendar.toJalali(now.year, now.monthValue, now.dayOfMonth)
            return when {
                jThen.year == jNow.year && jThen.month == jNow.month && jThen.day == jNow.day ->
                    formatTime(epochMillis, zoneId, true)
                jThen.year == jNow.year ->
                    toPersianDigits("${jThen.day} ${JALALI_MONTHS[jThen.month - 1]}")
                else -> formatDate(epochMillis, zoneId, true)
            }
        }
        return when {
            then.year == now.year && then.dayOfYear == now.dayOfYear ->
                formatTime(epochMillis, zoneId, false)
            then.year == now.year ->
                "${then.dayOfMonth} ${GREGORIAN_MONTHS_SHORT[then.monthValue - 1]}"
            else -> formatDate(epochMillis, zoneId, false)
        }
    }

    private fun zoned(epochMillis: Long, zoneId: String): ZonedDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of(zoneId))
}
