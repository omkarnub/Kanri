package com.omkarnub.kanri.ui.lending

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Thread-safe, zero-allocation date/time formatters backed by java.time (minSdk 26+).
 */
object LendingDateFormatters {
    private fun zone(): ZoneId = ZoneId.systemDefault()
    private fun locale(): Locale = Locale.getDefault()

    private val shortFmt = DateTimeFormatter.ofPattern("d MMM")
    private val mediumFmt = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val monthHeaderFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val longFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
    private val shortDateTimeFmt = DateTimeFormatter.ofPattern("d MMM, h:mm a")
    private val dateTimeFmt = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a")
    private val fullDateTimeFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy \u2022 h:mm a")

    private fun zoned(timestamp: Long) = Instant.ofEpochMilli(timestamp).atZone(zone())

    fun formatShort(timestamp: Long): String =
        zoned(timestamp).format(shortFmt.withLocale(locale()))

    fun formatMedium(timestamp: Long): String =
        zoned(timestamp).format(mediumFmt.withLocale(locale()))

    fun formatMonthHeader(timestamp: Long): String =
        zoned(timestamp).format(monthHeaderFmt.withLocale(locale()))

    fun formatLong(timestamp: Long): String =
        zoned(timestamp).format(longFmt.withLocale(locale()))

    fun formatTime(timestamp: Long): String =
        zoned(timestamp).format(timeFmt.withLocale(locale()))

    fun formatShortDateTime(timestamp: Long): String {
        val target = zoned(timestamp)
        val today = LocalDate.now(zone())
        val targetDate = target.toLocalDate()
        val timeStr = target.format(timeFmt.withLocale(locale()))
        return when (targetDate) {
            today -> "Today, $timeStr"
            today.minusDays(1) -> "Yesterday, $timeStr"
            else -> target.format(shortDateTimeFmt.withLocale(locale()))
        }
    }

    fun formatDateTime(timestamp: Long): String =
        zoned(timestamp).format(dateTimeFmt.withLocale(locale()))

    fun formatFullDateTime(timestamp: Long): String =
        zoned(timestamp).format(fullDateTimeFmt.withLocale(locale()))
}
