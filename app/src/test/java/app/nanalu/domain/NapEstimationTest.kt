package app.nanalu.domain

import app.nanalu.domain.estimation.NapContext
import app.nanalu.domain.estimation.NapEstimate
import app.nanalu.domain.estimation.NapEstimator
import app.nanalu.domain.model.SleepClassification.DAYTIME
import app.nanalu.domain.model.SleepClassification.NIGHTTIME
import app.nanalu.domain.model.SleepClassification.UNCLASSIFIED
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepSource
import app.nanalu.testEpisode
import java.time.Duration
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Elegibilidade e avaliação (ESTIMATION_VALIDATION_PLAN §4). Os critérios mínimos e o método da janela
 * estão PENDENTES: nenhum teste aqui afirma um horário estimado, e a estimativa nunca é produzida.
 * ET-002, ET-003, ET-004, ET-005, ET-007, ET-011 e ET-013 dependem desses critérios e não estão cobertos.
 */
class NapEstimationTest {
    private val zone = ZoneOffset.UTC
    private val night = testEpisode("2026-11-26T20:00:00Z", "2026-11-27T06:00:00Z", id = "night", classification = NIGHTTIME, wake = true)
    private val nap1 = testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", id = "nap1", classification = DAYTIME, wake = true)
    private val nap2 = testEpisode("2026-11-27T13:00:00Z", "2026-11-27T14:00:00Z", id = "nap2", classification = DAYTIME, wake = true)

    @Test fun emptyHistoryHasNoIntervalsET001() {
        val assessment = NapEstimator.assess(emptyList(), zone)
        assertEquals(0, assessment.eligibleIntervals)
        assertEquals(0, assessment.distinctDays)
    }

    @Test fun firstNapAndBetweenNapsAreSeparateContextsET006() {
        val intervals = NapEstimator.eligibleIntervals(listOf(night, nap1, nap2))
        assertEquals(2, intervals.size)
        val first = intervals.first { it.context == NapContext.FIRST_NAP_OF_DAY }
        val between = intervals.first { it.context == NapContext.BETWEEN_NAPS }
        assertEquals(Duration.ofHours(3), first.duration)
        assertEquals(Duration.ofHours(3), between.duration)
        val assessment = NapEstimator.assess(listOf(night, nap1, nap2), zone)
        assertEquals(1, assessment.firstNapIntervals)
        assertEquals(1, assessment.betweenNapsIntervals)
    }

    @Test fun wakeMustBeConfirmedToStartAnInterval() {
        val unknown = nap1.copy(wakeConfirmedAtEnd = null)
        val denied = nap1.copy(wakeConfirmedAtEnd = false)
        assertTrue(NapEstimator.eligibleIntervals(listOf(unknown, nap2)).isEmpty())
        assertTrue(NapEstimator.eligibleIntervals(listOf(denied, nap2)).isEmpty())
    }

    @Test fun incompleteEpisodesAreExcludedET008() {
        val active = testEpisode("2026-11-27T09:00:00Z", null, id = "active", classification = DAYTIME)
        assertTrue(NapEstimator.eligibleIntervals(listOf(night, active)).isEmpty())
    }

    @Test fun unclassifiedEpisodesDoNotAllowIdentifyingTheContext() {
        val unclassified = nap2.copy(classification = UNCLASSIFIED)
        assertTrue(NapEstimator.eligibleIntervals(listOf(nap1, unclassified)).isEmpty())
    }

    @Test fun overlappingOrAdjacentEpisodesAreNotIntervals() {
        val adjacent = nap2.copy(startedAt = nap1.endedAt!!, endedAt = nap1.endedAt!!.plusSeconds(3600))
        assertTrue(NapEstimator.eligibleIntervals(listOf(nap1, adjacent)).isEmpty())
        val overlapping = nap2.copy(startedAt = nap1.startedAt.plusSeconds(600), endedAt = nap1.endedAt!!.plusSeconds(1800))
        assertTrue(NapEstimator.eligibleIntervals(listOf(nap1, overlapping)).isEmpty())
    }

    @Test fun anEpisodeBetweenBreaksTheSequence() {
        val between = testEpisode("2026-11-27T11:00:00Z", "2026-11-27T11:30:00Z", id = "mid", classification = DAYTIME, wake = false)
        val intervals = NapEstimator.eligibleIntervals(listOf(nap1, between, nap2))
        // nap1 -> mid (nap1 confirmado) é elegível; mid -> nap2 não, pois mid não tem despertar confirmado.
        assertEquals(1, intervals.size)
        assertEquals("mid", intervals.single().nextEpisodeId)
    }

    @Test fun correctionAndDeletionRecomputeIntervalsET009ET010() {
        assertEquals(Duration.ofHours(3), NapEstimator.eligibleIntervals(listOf(nap1, nap2)).single().duration)
        val corrected = nap1.copy(endedAt = nap1.endedAt!!.plusSeconds(1800))
        assertEquals(Duration.ofMinutes(150), NapEstimator.eligibleIntervals(listOf(corrected, nap2)).single().duration)
        assertTrue(NapEstimator.eligibleIntervals(listOf(nap1)).isEmpty())
    }

    @Test fun retroactiveEntriesAreFlaggedNotFilteredAndNonManualSourcesAreExcluded() {
        val retro = nap2.copy(entryMode = SleepEntryMode.RETROACTIVE)
        assertTrue(NapEstimator.eligibleIntervals(listOf(nap1, retro)).single().nextIsRetroactive)
        val imported = nap2.copy(source = SleepSource.IMPORTED)
        assertTrue(NapEstimator.eligibleIntervals(listOf(nap1, imported)).isEmpty())
    }

    @Test fun resultIsReproducibleET012() {
        val list = listOf(night, nap1, nap2)
        assertEquals(NapEstimator.estimate(list, zone), NapEstimator.estimate(list.reversed(), zone))
    }

    @Test fun noEstimateWindowIsProducedWhileTheMethodIsNotValidated() {
        val estimate = NapEstimator.estimate(listOf(night, nap1, nap2), zone)
        assertTrue(estimate is NapEstimate.MethodNotValidated)
        assertEquals(2, estimate.assessment.eligibleIntervals)
    }
}
