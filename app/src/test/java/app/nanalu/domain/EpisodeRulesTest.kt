package app.nanalu.domain

import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.sleep.EpisodeInputError
import app.nanalu.domain.sleep.EpisodeInputValidator
import app.nanalu.domain.sleep.EpisodeOverlap
import app.nanalu.domain.time.TimeInterval
import app.nanalu.testEpisode
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeRulesTest {
    private val now = Instant.parse("2026-11-27T20:00:00Z")
    private fun iv(a: String, b: String) = TimeInterval(Instant.parse(a), Instant.parse(b))

    @Test fun validInputPasses() {
        assertNull(EpisodeInputValidator.validate(Instant.parse("2026-11-27T10:00:00Z"), Instant.parse("2026-11-27T11:00:00Z"), now))
    }

    @Test fun endMustBeAfterStart() {
        val t = Instant.parse("2026-11-27T10:00:00Z")
        assertEquals(EpisodeInputError.END_NOT_AFTER_START, EpisodeInputValidator.validate(t, t, now))
        assertEquals(EpisodeInputError.END_NOT_AFTER_START, EpisodeInputValidator.validate(t, t.minusSeconds(60), now))
    }

    @Test fun futureTimesAreRejected() {
        assertEquals(EpisodeInputError.START_IN_FUTURE, EpisodeInputValidator.validate(now.plusSeconds(1), null, now))
        assertEquals(
            EpisodeInputError.END_IN_FUTURE,
            EpisodeInputValidator.validate(Instant.parse("2026-11-27T10:00:00Z"), now.plusSeconds(1), now),
        )
    }

    @Test fun activeEpisodeWithoutEndIsValidWhenStartIsNotInTheFuture() {
        assertNull(EpisodeInputValidator.validate(Instant.parse("2026-11-27T19:00:00Z"), null, now))
    }

    @Test fun overlappingEpisodesAreReportedAndAdjacentOnesAreNot() {
        val existing = listOf(testEpisode("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z", id = "a"))
        assertEquals(listOf("a"), EpisodeOverlap.conflicts(iv("2026-11-27T10:30:00Z", "2026-11-27T11:30:00Z"), existing, now).map { it.id })
        assertTrue(EpisodeOverlap.conflicts(iv("2026-11-27T11:00:00Z", "2026-11-27T12:00:00Z"), existing, now).isEmpty())
        assertTrue(EpisodeOverlap.conflicts(iv("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z"), existing, now).isEmpty())
    }

    @Test fun activeEpisodeOccupiesStartUntilNow() {
        val existing = listOf(testEpisode("2026-11-27T18:00:00Z", null, id = "active"))
        assertEquals(listOf("active"), EpisodeOverlap.conflicts(iv("2026-11-27T17:00:00Z", "2026-11-27T18:30:00Z"), existing, now).map { it.id })
        assertTrue(EpisodeOverlap.conflicts(iv("2026-11-27T16:00:00Z", "2026-11-27T18:00:00Z"), existing, now).isEmpty())
    }

    @Test fun ignoredIdAndInvalidEpisodesDoNotConflict() {
        val existing = listOf(
            testEpisode("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z", id = "self"),
            testEpisode("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z", id = "bad", status = SleepEpisodeStatus.INVALID),
        )
        assertTrue(EpisodeOverlap.conflicts(iv("2026-11-27T10:15:00Z", "2026-11-27T10:45:00Z"), existing, now, ignoreId = "self").isEmpty())
    }
}
