package app.nanalu.domain

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.sleep.SleepEpisodeRules
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepEpisodeTest {
    private fun episode(start: String, end: String?, status: SleepEpisodeStatus) = SleepEpisode(
        id = "e", childId = "c", startedAt = Instant.parse(start), endedAt = end?.let { Instant.parse(it) },
        wakeConfirmedAtEnd = null, status = status, classification = SleepClassification.UNCLASSIFIED,
        source = SleepSource.MANUAL, entryMode = SleepEntryMode.LIVE,
        createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH,
    )

    @Test fun durationIsTheDifferenceBetweenInstants() {
        val e = episode("2026-11-27T13:00:00Z", "2026-11-27T14:30:00Z", SleepEpisodeStatus.COMPLETED)
        assertEquals(Duration.ofMinutes(90), e.duration)
    }

    @Test fun durationAcrossMidnight() {
        val e = episode("2026-11-27T22:30:00Z", "2026-11-28T06:15:00Z", SleepEpisodeStatus.COMPLETED)
        assertEquals(Duration.ofMinutes(7 * 60 + 45), e.duration)
    }

    @Test fun activeEpisodeHasNoDuration() {
        assertNull(episode("2026-11-27T13:00:00Z", null, SleepEpisodeStatus.ACTIVE).duration)
    }

    @Test fun invalidEpisodeHasNoDuration() {
        assertNull(episode("2026-11-27T13:00:00Z", "2026-11-27T14:00:00Z", SleepEpisodeStatus.INVALID).duration)
    }

    @Test fun endMustBeStrictlyAfterStart() {
        val start = Instant.parse("2026-11-27T13:00:00Z")
        assertTrue(SleepEpisodeRules.isEndAfterStart(start, start.plusMillis(1)))
        assertFalse(SleepEpisodeRules.isEndAfterStart(start, start))
        assertFalse(SleepEpisodeRules.isEndAfterStart(start, start.minusSeconds(1)))
    }

    @Test fun wakeConfirmationMapsToTheThreeStoredStates() {
        assertEquals(true, WakeConfirmation.YES.value)
        assertEquals(false, WakeConfirmation.NO.value)
        assertNull(WakeConfirmation.UNKNOWN.value)
    }
}
