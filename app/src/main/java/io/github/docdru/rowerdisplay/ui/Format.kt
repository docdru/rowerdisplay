package io.github.docdru.rowerdisplay.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formats whole seconds as m:ss below an hour and h:mm:ss from an hour on,
 * e.g. 128 -> "2:08", 3725 -> "1:02:05". Negative input is clamped to 0.
 */
fun formatClock(totalSeconds: Int): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) "$h:${m.twoDigits()}:${s.twoDigits()}" else "$m:${s.twoDigits()}"
}

/**
 * Formats metres with a space as thousands separator, e.g. 1720 -> "1 720". Big numbers
 * draw that space narrower.
 */
fun formatMetres(metres: Int): String {
    val digits = metres.coerceAtLeast(0).toString()
    return digits.reversed().chunked(3).joinToString(" ").reversed()
}

private fun Int.twoDigits(): String = if (this < 10) "0$this" else toString()

/** Wall-clock time as hours and minutes, e.g. "14:33" (or "2:33" on a 12-hour clock). */
fun formatTimeOfDay(wallMs: Long, zone: ZoneId, is24Hour: Boolean = true): String {
    val time = Instant.ofEpochMilli(wallMs).atZone(zone)
    val hour = if (is24Hour) time.hour else (time.hour + 11) % 12 + 1
    return "$hour:${time.minute.twoDigits()}"
}

/** The date for the summary, e.g. "Mon 30 Nov". */
fun formatDay(wallMs: Long, zone: ZoneId): String =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
        .format(Instant.ofEpochMilli(wallMs).atZone(zone))
