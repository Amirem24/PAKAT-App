package com.pakat.app.ui

import com.pakat.core.domain.model.MessageDateFormat
import java.time.ZoneId
import java.util.Locale

/**
 * UI-side access to the single date-formatting entry point (spec 03
 * §2): the Persian branch is chosen from the default locale, the zone
 * from the device. All rendering goes through [MessageDateFormat] —
 * no screen formats dates on its own.
 */
object PakatDates {

    private fun persian(): Boolean = Locale.getDefault().language == "fa"
    private fun zone(): String = ZoneId.systemDefault().id

    fun time(epochMillis: Long): String =
        MessageDateFormat.formatTime(epochMillis, zone(), persian())

    fun date(epochMillis: Long): String =
        MessageDateFormat.formatDate(epochMillis, zone(), persian())

    fun dateTime(epochMillis: Long): String =
        MessageDateFormat.formatDateTime(epochMillis, zone(), persian())

    fun listTimestamp(epochMillis: Long): String =
        MessageDateFormat.formatListTimestamp(
            epochMillis,
            System.currentTimeMillis(),
            zone(),
            persian(),
        )
}
