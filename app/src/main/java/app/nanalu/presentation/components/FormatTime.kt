package app.nanalu.presentation.components

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import app.nanalu.R
import app.nanalu.domain.settings.TimeFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Preferência de formato de horário vigente (FR-061), fornecida na raiz da interface. */
val LocalTimeFormat = compositionLocalOf { TimeFormat.SYSTEM }

private fun timeFormatter(format: TimeFormat): DateTimeFormatter = when (format) {
    TimeFormat.SYSTEM -> DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    TimeFormat.H24 -> DateTimeFormatter.ofPattern("HH:mm")
    TimeFormat.H12 -> DateTimeFormatter.ofPattern("hh:mm a")
}

/** Hora local do aparelho (RG-006). O instante armazenado não muda; só a apresentação usa o fuso. */
fun formatTime(instant: Instant, format: TimeFormat = TimeFormat.SYSTEM, zone: ZoneId = ZoneId.systemDefault()): String =
    timeFormatter(format).withZone(zone).format(instant)

fun formatLocalTime(time: java.time.LocalTime, format: TimeFormat = TimeFormat.SYSTEM): String =
    timeFormatter(format).format(time)

/** "27/11 22:30": dia e mês só quando o episódio não é do dia exibido. */
fun formatInstantInDay(instant: Instant, day: LocalDate, format: TimeFormat, zone: ZoneId = ZoneId.systemDefault()): String {
    val local = instant.atZone(zone)
    val time = timeFormatter(format).format(local)
    return if (local.toLocalDate() == day) time else DateTimeFormatter.ofPattern("dd/MM").format(local) + " " + time
}

fun formatDayMonth(date: LocalDate): String = DateTimeFormatter.ofPattern("EEE dd/MM").format(date)

fun formatLongDate(date: LocalDate): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).format(date)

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
