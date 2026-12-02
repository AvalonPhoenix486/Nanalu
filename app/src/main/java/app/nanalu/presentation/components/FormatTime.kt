package app.nanalu.presentation.components

import android.content.Context
import app.nanalu.R
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Hora local do aparelho (RG-006). O instante armazenado não muda; só a apresentação usa o fuso. */
fun formatTime(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(zone).format(instant)

fun durationText(context: Context, duration: Duration): String {
    val totalMinutes = duration.toMinutes()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        totalMinutes < 1 -> context.getString(R.string.duration_less_than_minute)
        hours == 0L -> context.getString(R.string.duration_minutes, minutes)
        minutes == 0L -> context.getString(R.string.duration_hours, hours)
        else -> context.getString(R.string.duration_hours_minutes, hours, minutes)
    }
}
