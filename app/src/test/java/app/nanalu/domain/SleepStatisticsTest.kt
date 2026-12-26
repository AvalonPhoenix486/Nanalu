package app.nanalu.domain

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.stats.SleepStatistics
import app.nanalu.testEpisode
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepStatisticsTest {
    private val zone = ZoneOffset.UTC
    private val d27 = LocalDate.of(2026, 11, 27)
    private val d28 = LocalDate.of(2026, 11, 28)

    @Test fun simpleEpisodeCT001() {
        val day = SleepStatistics.summarizeDay(d27, listOf(testEpisode("2026-11-27T13:00:00Z", "2026-11-27T14:30:00Z")), zone)
        assertEquals(Duration.ofMinutes(90), day.totalSleep)
        assertEquals(1, day.episodeCount)
    }

    @Test fun midnightCrossingSplitsTotalsButCountsEpisodeOnceCT002() {
        val night = testEpisode("2026-11-27T22:30:00Z", "2026-11-28T06:30:00Z", classification = SleepClassification.NIGHTTIME)
        val first = SleepStatistics.summarizeDay(d27, listOf(night), zone)
        val second = SleepStatistics.summarizeDay(d28, listOf(night), zone)
        assertEquals(Duration.ofMinutes(90), first.totalSleep)
        assertEquals(Duration.ofMinutes(390), second.totalSleep)
        assertEquals(1, first.episodeCount)
        assertEquals(0, second.episodeCount)
        assertTrue("a cauda do episódio do dia anterior é dado do dia", second.hasData)
        assertEquals(Duration.ofMinutes(390), second.nighttimeSleep)
    }

    @Test fun overlapIsCountedOnceInTheDayTotalCT004() {
        val list = listOf(
            testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:30:00Z"),
            testEpisode("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z"),
        )
        assertEquals(Duration.ofMinutes(120), SleepStatistics.summarizeDay(d27, list, zone).totalSleep)
    }

    @Test fun adjacentEpisodesCT005() {
        val list = listOf(
            testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z"),
            testEpisode("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z"),
        )
        assertEquals(Duration.ofMinutes(120), SleepStatistics.summarizeDay(d27, list, zone).totalSleep)
    }

    @Test fun activeEpisodeIsNotInCompletedTotalsCT006() {
        val day = SleepStatistics.summarizeDay(d27, listOf(testEpisode("2026-11-27T13:00:00Z", null)), zone)
        assertEquals(Duration.ZERO, day.totalSleep)
        assertEquals(0, day.episodeCount)
        assertTrue(day.hasActiveEpisode)
        assertTrue(day.hasData)
    }

    @Test fun invalidEndIsExcludedCT007() {
        val broken = testEpisode("2026-11-27T14:00:00Z", "2026-11-27T13:00:00Z")
        val invalidStatus = testEpisode("2026-11-27T15:00:00Z", "2026-11-27T16:00:00Z", status = SleepEpisodeStatus.INVALID)
        val day = SleepStatistics.summarizeDay(d27, listOf(broken, invalidStatus), zone)
        assertEquals(Duration.ZERO, day.totalSleep)
        assertEquals(0, day.episodeCount)
        assertFalse(day.hasData)
    }

    @Test fun dayWithoutRecordsIsNotZeroHoursOfSleepCT008() {
        val day = SleepStatistics.summarizeDay(d27, emptyList(), zone)
        assertFalse(day.hasData)
    }

    @Test fun totalsByClassificationAreSeparateAndUnclassifiedStaysInTheGeneralTotal() {
        val list = listOf(
            testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", classification = SleepClassification.DAYTIME),
            testEpisode("2026-11-27T13:00:00Z", "2026-11-27T14:30:00Z", classification = SleepClassification.UNCLASSIFIED),
            testEpisode("2026-11-27T22:00:00Z", "2026-11-27T23:00:00Z", classification = SleepClassification.NIGHTTIME),
        )
        val day = SleepStatistics.summarizeDay(d27, list, zone)
        assertEquals(Duration.ofMinutes(60), day.daytimeSleep)
        assertEquals(Duration.ofMinutes(90), day.unclassifiedSleep)
        assertEquals(Duration.ofMinutes(60), day.nighttimeSleep)
        assertEquals(Duration.ofMinutes(210), day.totalSleep)
        assertEquals(1, day.daytimeCount)
        assertEquals(1, day.unclassifiedCount)
        assertEquals(1, day.nighttimeCount)
    }

    @Test fun periodAveragesIgnoreDaysWithoutRecords() {
        val list = listOf(
            testEpisode("2026-11-26T10:00:00Z", "2026-11-26T12:00:00Z"),
            testEpisode("2026-11-28T10:00:00Z", "2026-11-28T11:00:00Z"),
        )
        val stats = SleepStatistics.summarizePeriod(LocalDate.of(2026, 11, 26), LocalDate.of(2026, 11, 30), list, zone)
        assertEquals(5, stats.days.size)
        assertEquals(2, stats.daysWithData)
        assertEquals(2, stats.daysWithSleep)
        assertEquals(2, stats.completedEpisodeCount)
        assertEquals(Duration.ofMinutes(90), stats.averageDailySleep)
        assertEquals(Duration.ofMinutes(90), stats.averageEpisodeDuration)
    }

    @Test fun emptyPeriodHasNoAverages() {
        val stats = SleepStatistics.summarizePeriod(d27, d28, emptyList(), zone)
        assertEquals(0, stats.daysWithData)
        assertNull(stats.averageDailySleep)
        assertNull(stats.averageEpisodeDuration)
    }

    @Test fun correctingAnEpisodeRecomputesDerivedValuesCT014() {
        val before = listOf(testEpisode("2026-11-27T13:00:00Z", "2026-11-27T13:30:00Z", id = "x"))
        val after = listOf(testEpisode("2026-11-27T13:00:00Z", "2026-11-27T13:45:00Z", id = "x"))
        assertEquals(Duration.ofMinutes(30), SleepStatistics.summarizeDay(d27, before, zone).totalSleep)
        assertEquals(Duration.ofMinutes(45), SleepStatistics.summarizeDay(d27, after, zone).totalSleep)
    }

    @Test fun deletedEpisodeNoLongerCountsCT015() {
        val list = listOf(testEpisode("2026-11-27T13:00:00Z", "2026-11-27T14:00:00Z", id = "x"))
        assertEquals(Duration.ofMinutes(60), SleepStatistics.summarizeDay(d27, list, zone).totalSleep)
        assertEquals(Duration.ZERO, SleepStatistics.summarizeDay(d27, list.filterNot { it.id == "x" }, zone).totalSleep)
    }
}
