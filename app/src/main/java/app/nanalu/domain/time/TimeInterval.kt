package app.nanalu.domain.time

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Intervalo semiaberto [start, end): o início pertence ao intervalo e o fim não (SLEEP_CALCULATION_SPEC §10 e CT-013). */
data class TimeInterval(val start: Instant, val end: Instant) {
    init {
        require(end.isAfter(start)) { "O fim deve ser posterior ao início" }
    }

    val duration: Duration get() = Duration.between(start, end)

    /** Intervalos adjacentes ([9h,10h) e [10h,11h)) não se sobrepõem. */
    fun overlaps(other: TimeInterval): Boolean = start.isBefore(other.end) && other.start.isBefore(end)

    fun intersect(other: TimeInterval): TimeInterval? {
        val s = maxOf(start, other.start)
        val e = minOf(end, other.end)
        return if (e.isAfter(s)) TimeInterval(s, e) else null
    }
}

object IntervalMath {
    /** União de intervalos: sobrepostos ou adjacentes viram um só, para nunca contar o mesmo tempo duas vezes. */
    fun union(intervals: List<TimeInterval>): List<TimeInterval> {
        if (intervals.isEmpty()) return emptyList()
        val sorted = intervals.sortedBy { it.start }
        val result = mutableListOf<TimeInterval>()
        var current = sorted.first()
        for (next in sorted.drop(1)) {
            if (!next.start.isAfter(current.end)) {
                if (next.end.isAfter(current.end)) current = TimeInterval(current.start, next.end)
            } else {
                result += current
                current = next
            }
        }
        result += current
        return result
    }

    fun total(intervals: List<TimeInterval>): Duration =
        union(intervals).fold(Duration.ZERO) { acc, interval -> acc + interval.duration }

    /** Janela do dia local entre duas meias-noites reais; um dia pode ter 23 ou 25 horas em mudanças de horário. */
    fun dayWindow(date: LocalDate, zone: ZoneId): TimeInterval =
        TimeInterval(date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant())

    /** Fragmentos dos intervalos que caem no dia local; o episódio original não é alterado. */
    fun clipToDay(intervals: List<TimeInterval>, date: LocalDate, zone: ZoneId): List<TimeInterval> {
        val window = dayWindow(date, zone)
        return intervals.mapNotNull { it.intersect(window) }
    }
}
