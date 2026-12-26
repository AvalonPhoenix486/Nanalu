package app.nanalu.domain

import app.nanalu.domain.time.IntervalMath
import app.nanalu.domain.time.TimeInterval
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntervalMathTest {
    private fun iv(a: String, b: String) = TimeInterval(Instant.parse(a), Instant.parse(b))
    private val utc: ZoneId = ZoneOffset.UTC

    @Test fun intervalMustHavePositiveLength() {
        val t = Instant.parse("2026-11-27T10:00:00Z")
        assertTrue(runCatching { TimeInterval(t, t) }.isFailure)
        assertTrue(runCatching { TimeInterval(t, t.minusSeconds(1)) }.isFailure)
    }

    @Test fun halfOpenIntervalsDoNotOverlapWhenAdjacent() {
        val a = iv("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z")
        val b = iv("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z")
        assertFalse(a.overlaps(b))
        assertFalse(b.overlaps(a))
        assertNull(a.intersect(b))
    }

    @Test fun partialOverlapCountsOnceCT004() {
        val a = iv("2026-11-27T09:00:00Z", "2026-11-27T10:30:00Z")
        val b = iv("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z")
        assertTrue(a.overlaps(b))
        assertEquals(Duration.ofMinutes(150), a.duration + b.duration)
        assertEquals(Duration.ofMinutes(120), IntervalMath.total(listOf(a, b)))
    }

    @Test fun adjacentIntervalsAreMergedAndTotalledCT005() {
        val a = iv("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z")
        val b = iv("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z")
        assertEquals(1, IntervalMath.union(listOf(b, a)).size)
        assertEquals(Duration.ofMinutes(120), IntervalMath.total(listOf(a, b)))
    }

    @Test fun unionOfThreeIntervalsCT010() {
        val list = listOf(
            iv("2026-11-27T08:00:00Z", "2026-11-27T09:00:00Z"),
            iv("2026-11-27T08:30:00Z", "2026-11-27T10:00:00Z"),
            iv("2026-11-27T09:30:00Z", "2026-11-27T11:00:00Z"),
        )
        assertEquals(Duration.ofMinutes(240), list.fold(Duration.ZERO) { a, i -> a + i.duration })
        assertEquals(Duration.ofMinutes(180), IntervalMath.total(list))
    }

    @Test fun separateIntervalsAreNotMergedCT003() {
        val list = listOf(
            iv("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z"),
            iv("2026-11-27T11:00:00Z", "2026-11-27T12:30:00Z"),
        )
        assertEquals(2, IntervalMath.union(list).size)
        assertEquals(Duration.ofMinutes(150), IntervalMath.total(list))
    }

    @Test fun emptyListHasZeroTotal() {
        assertEquals(Duration.ZERO, IntervalMath.total(emptyList()))
    }

    @Test fun midnightCrossingIsSplitAcrossDaysCT002() {
        val night = iv("2026-11-27T22:30:00Z", "2026-11-28T06:30:00Z")
        assertEquals(Duration.ofMinutes(480), night.duration)
        val day1 = IntervalMath.clipToDay(listOf(night), LocalDate.of(2026, 11, 27), utc)
        val day2 = IntervalMath.clipToDay(listOf(night), LocalDate.of(2026, 11, 28), utc)
        assertEquals(Duration.ofMinutes(90), IntervalMath.total(day1))
        assertEquals(Duration.ofMinutes(390), IntervalMath.total(day2))
    }

    @Test fun episodeAcrossThreeDaysCT009() {
        val long = iv("2026-11-27T23:00:00Z", "2026-11-29T01:00:00Z")
        assertEquals(Duration.ofHours(26), long.duration)
        fun day(d: Int) = IntervalMath.total(IntervalMath.clipToDay(listOf(long), LocalDate.of(2026, 11, d), utc))
        assertEquals(Duration.ofMinutes(60), day(27))
        assertEquals(Duration.ofMinutes(1440), day(28))
        assertEquals(Duration.ofMinutes(60), day(29))
    }

    @Test fun dayWindowFollowsRealDayLengthAroundDstCT012() {
        val ny = ZoneId.of("America/New_York")
        assertEquals(Duration.ofHours(23), IntervalMath.dayWindow(LocalDate.of(2026, 3, 8), ny).duration)
        assertEquals(Duration.ofHours(25), IntervalMath.dayWindow(LocalDate.of(2026, 11, 1), ny).duration)
        assertEquals(Duration.ofHours(24), IntervalMath.dayWindow(LocalDate.of(2026, 6, 1), ny).duration)
    }

    @Test fun durationIsIndependentOfDisplayZoneCT011() {
        val e = iv("2026-11-27T22:30:00Z", "2026-11-28T06:30:00Z")
        assertEquals(Duration.ofMinutes(480), e.duration)
        // O mesmo intervalo, visto em outro fuso, tem a mesma duração real; só a divisão por dias muda.
        val tokyo = ZoneId.of("Asia/Tokyo")
        val total = generateSequence(LocalDate.of(2026, 11, 27)) { it.plusDays(1) }.take(3)
            .map { IntervalMath.total(IntervalMath.clipToDay(listOf(e), it, tokyo)) }
            .fold(Duration.ZERO) { a, d -> a + d }
        assertEquals(Duration.ofMinutes(480), total)
    }
}
