package app.nanalu.domain.stats

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.time.IntervalMath
import app.nanalu.domain.time.TimeInterval
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * Resumo de um dia local. Ausência de registro não é zero: use [hasData]. Episódios ativos não entram nos
 * totais concluídos. A soma das categorias pode exceder o total geral quando categorias diferentes se
 * sobrepõem (SLEEP_CALCULATION_SPEC §34); o total geral é a união de todos os intervalos.
 */
data class DaySummary(
    val date: LocalDate,
    /** Episódios concluídos cujo início cai neste dia local (regra de atribuição das contagens). */
    val episodeCount: Int,
    val daytimeCount: Int,
    val nighttimeCount: Int,
    val unclassifiedCount: Int,
    val totalSleep: Duration,
    val daytimeSleep: Duration,
    val nighttimeSleep: Duration,
    val unclassifiedSleep: Duration,
    val hasActiveEpisode: Boolean,
) {
    val hasData: Boolean get() = episodeCount > 0 || hasActiveEpisode || !totalSleep.isZero
}

data class PeriodStats(
    val from: LocalDate,
    val to: LocalDate,
    val days: List<DaySummary>,
    val daysWithData: Int,
    /** Dias com tempo de sono concluído registrado: base da média diária. */
    val daysWithSleep: Int,
    val completedEpisodeCount: Int,
    val averageEpisodeDuration: Duration?,
    val averageDailySleep: Duration?,
    val daytimeTotal: Duration,
    val nighttimeTotal: Duration,
    val unclassifiedTotal: Duration,
)

object SleepStatistics {
    /** Somente episódios concluídos e válidos (término posterior ao início). */
    fun completed(episodes: List<SleepEpisode>): List<Pair<SleepEpisode, TimeInterval>> =
        episodes.mapNotNull { e ->
            val end = e.endedAt
            if (e.status == SleepEpisodeStatus.COMPLETED && end != null && end.isAfter(e.startedAt)) {
                e to TimeInterval(e.startedAt, end)
            } else {
                null
            }
        }

    fun summarizeDay(date: LocalDate, episodes: List<SleepEpisode>, zone: ZoneId): DaySummary {
        val done = completed(episodes)
        fun total(filter: (SleepEpisode) -> Boolean): Duration =
            IntervalMath.total(IntervalMath.clipToDay(done.filter { filter(it.first) }.map { it.second }, date, zone))
        val startsToday: (SleepEpisode) -> Boolean = { it.startedAt.atZone(zone).toLocalDate() == date }
        val startedToday = done.map { it.first }.filter(startsToday)
        return DaySummary(
            date = date,
            episodeCount = startedToday.size,
            daytimeCount = startedToday.count { it.classification == SleepClassification.DAYTIME },
            nighttimeCount = startedToday.count { it.classification == SleepClassification.NIGHTTIME },
            unclassifiedCount = startedToday.count { it.classification == SleepClassification.UNCLASSIFIED },
            totalSleep = total { true },
            daytimeSleep = total { it.classification == SleepClassification.DAYTIME },
            nighttimeSleep = total { it.classification == SleepClassification.NIGHTTIME },
            unclassifiedSleep = total { it.classification == SleepClassification.UNCLASSIFIED },
            hasActiveEpisode = episodes.any { it.status == SleepEpisodeStatus.ACTIVE && startsToday(it) },
        )
    }

    fun summarizePeriod(from: LocalDate, to: LocalDate, episodes: List<SleepEpisode>, zone: ZoneId): PeriodStats {
        require(!to.isBefore(from)) { "Período inválido" }
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }
            .map { summarizeDay(it, episodes, zone) }.toList()
        val startedInPeriod = completed(episodes).filter {
            val d = it.first.startedAt.atZone(zone).toLocalDate()
            !d.isBefore(from) && !d.isAfter(to)
        }
        val withSleep = days.filter { !it.totalSleep.isZero }
        return PeriodStats(
            from = from,
            to = to,
            days = days,
            daysWithData = days.count { it.hasData },
            daysWithSleep = withSleep.size,
            completedEpisodeCount = startedInPeriod.size,
            averageEpisodeDuration = average(startedInPeriod.map { it.second.duration }),
            averageDailySleep = average(withSleep.map { it.totalSleep }),
            daytimeTotal = days.fold(Duration.ZERO) { a, d -> a + d.daytimeSleep },
            nighttimeTotal = days.fold(Duration.ZERO) { a, d -> a + d.nighttimeSleep },
            unclassifiedTotal = days.fold(Duration.ZERO) { a, d -> a + d.unclassifiedSleep },
        )
    }

    private fun average(durations: List<Duration>): Duration? =
        if (durations.isEmpty()) null else Duration.ofSeconds(durations.sumOf { it.seconds } / durations.size)
}
