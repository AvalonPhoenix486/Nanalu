package app.nanalu.history

import app.nanalu.FakeChildProfileRepository
import app.nanalu.FakeSleepEpisodeRepository
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.presentation.history.EpisodeFormError
import app.nanalu.presentation.history.EpisodeFormViewModel
import app.nanalu.presentation.history.EpisodeSaveError
import app.nanalu.sampleProfile
import app.nanalu.testEpisode
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EpisodeFormViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-27T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 11, 27)
    private val yesterday = today.minusDays(1)
    private val sleep = FakeSleepEpisodeRepository(nowProvider = { clock.instant() })

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun create(profiles: FakeChildProfileRepository = FakeChildProfileRepository(sampleProfile())) =
        EpisodeFormViewModel(profiles, sleep, episodeId = null, clock = clock)

    private fun edit(id: String) = EpisodeFormViewModel(FakeChildProfileRepository(sampleProfile()), sleep, episodeId = id, clock = clock)

    private fun EpisodeFormViewModel.fill(sd: LocalDate, st: String, ed: LocalDate, et: String) {
        onStartDate(sd); onStartTime(LocalTime.parse(st)); onEndDate(ed); onEndTime(LocalTime.parse(et))
    }

    @Test fun createWithoutProfileIsReported() = runTest {
        assertTrue(create(FakeChildProfileRepository()).uiState.value.noProfile)
    }

    @Test fun createStartsOnTodayWithNoTimes() = runTest {
        val s = create().uiState.value
        assertFalse(s.isEditing)
        assertEquals(today, s.startDate)
        assertEquals(today, s.endDate)
        assertNull(s.startTime)
        assertFalse(s.isDirty)
    }

    @Test fun missingTimesAreReportedAndNothingIsSaved() = runTest {
        val vm = create()
        vm.save()
        assertEquals(EpisodeFormError.START_MISSING, vm.uiState.value.fieldError)
        vm.onStartTime(LocalTime.of(10, 0))
        vm.save()
        assertEquals(EpisodeFormError.END_MISSING, vm.uiState.value.fieldError)
        assertTrue(sleep.episodes.value.isEmpty())
    }

    @Test fun endBeforeStartAndFutureTimesAreRejected() = runTest {
        val vm = create()
        vm.fill(today, "10:00", today, "09:00")
        vm.save()
        assertEquals(EpisodeFormError.END_NOT_AFTER_START, vm.uiState.value.fieldError)
        vm.onEndTime(LocalTime.of(13, 0))
        vm.save()
        assertEquals(EpisodeFormError.END_IN_FUTURE, vm.uiState.value.fieldError)
        vm.onStartTime(LocalTime.of(12, 30))
        vm.onEndDate(today)
        vm.onEndTime(LocalTime.of(12, 45))
        vm.save()
        assertEquals(EpisodeFormError.START_IN_FUTURE, vm.uiState.value.fieldError)
        assertTrue(sleep.episodes.value.isEmpty())
    }

    @Test fun retroactiveEpisodeAcrossMidnightIsSavedWithTheRetroactiveMode() = runTest {
        val vm = create()
        vm.fill(yesterday, "22:30", today, "06:15")
        vm.onClassification(SleepClassification.NIGHTTIME)
        vm.onWake(WakeConfirmation.YES)
        vm.save()
        assertTrue(vm.uiState.value.saved)
        val e = sleep.episodes.value.single()
        assertEquals(Instant.parse("2026-11-26T22:30:00Z"), e.startedAt)
        assertEquals(Instant.parse("2026-11-27T06:15:00Z"), e.endedAt)
        assertEquals(SleepEntryMode.RETROACTIVE, e.entryMode)
        assertEquals(SleepClassification.NIGHTTIME, e.classification)
        assertEquals(true, e.wakeConfirmedAtEnd)
        assertEquals(SleepEpisodeStatus.COMPLETED, e.status)
    }

    @Test fun overlapListsConflictsAndSavesNothing() = runTest {
        sleep.episodes.value = listOf(testEpisode("2026-11-26T22:00:00Z", "2026-11-27T06:00:00Z", id = "existing"))
        val vm = create()
        vm.fill(yesterday, "23:00", today, "01:00")
        vm.save()
        val s = vm.uiState.value
        assertFalse(s.saved)
        assertEquals(1, s.conflicts.size)
        assertEquals(1, sleep.episodes.value.size)
        // Ajustar para ficar adjacente resolve o conflito.
        vm.onStartDate(today)
        vm.onStartTime(LocalTime.of(6, 0))
        vm.onEndDate(today)
        vm.onEndTime(LocalTime.of(7, 0))
        assertTrue(vm.uiState.value.conflicts.isEmpty())
        vm.save()
        assertTrue(vm.uiState.value.saved)
        assertEquals(2, sleep.episodes.value.size)
    }

    @Test fun storageFailureIsExplicitAndKeepsTheForm() = runTest {
        sleep.failure = IOException("x")
        val vm = create()
        vm.fill(today, "09:00", today, "10:00")
        vm.save()
        assertEquals(EpisodeSaveError.FAILED, vm.uiState.value.saveError)
        assertFalse(vm.uiState.value.saved)
        assertFalse(vm.uiState.value.isSaving)
        sleep.failure = null
        vm.save()
        assertTrue(vm.uiState.value.saved)
    }

    @Test fun dirtyTracking() = runTest {
        val vm = create()
        assertFalse(vm.uiState.value.isDirty)
        vm.onStartTime(LocalTime.of(9, 0))
        assertTrue(vm.uiState.value.isDirty)
    }

    @Test fun unknownEpisodeIsReported() = runTest {
        assertTrue(edit("nope").uiState.value.notFound)
    }

    @Test fun editLoadsValuesAndPreservesOriginAndCreation() = runTest {
        sleep.episodes.value = listOf(
            testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", id = "x", classification = SleepClassification.DAYTIME, wake = false),
        )
        val vm = edit("x")
        val s = vm.uiState.value
        assertTrue(s.isEditing)
        assertEquals(LocalTime.of(9, 0), s.startTime)
        assertEquals(WakeConfirmation.NO, s.wake)
        assertEquals(SleepEntryMode.LIVE, s.entryMode)
        assertFalse(s.isDirty)

        vm.onEndTime(LocalTime.of(10, 30))
        vm.onClassification(SleepClassification.NIGHTTIME)
        vm.onWake(WakeConfirmation.YES)
        assertTrue(vm.uiState.value.isDirty)
        vm.save()

        assertTrue(vm.uiState.value.saved)
        val e = sleep.episodes.value.single()
        assertEquals(Instant.parse("2026-11-27T10:30:00Z"), e.endedAt)
        assertEquals(SleepClassification.NIGHTTIME, e.classification)
        assertEquals(true, e.wakeConfirmedAtEnd)
        assertEquals(SleepEntryMode.LIVE, e.entryMode)
        assertEquals(Instant.EPOCH, e.createdAt)
        assertEquals(clock.instant(), e.updatedAt)
    }

    @Test fun editingTheOwnTimesIsNotAConflictButOverlappingAnotherIs() = runTest {
        sleep.episodes.value = listOf(
            testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", id = "x"),
            testEpisode("2026-11-27T11:00:00Z", "2026-11-27T12:00:00Z", id = "y"),
        )
        val vm = edit("x")
        vm.onEndTime(LocalTime.of(10, 30))
        vm.save()
        assertTrue(vm.uiState.value.saved)

        val vm2 = edit("x")
        vm2.onEndTime(LocalTime.of(11, 30))
        vm2.save()
        assertFalse(vm2.uiState.value.saved)
        assertEquals(1, vm2.uiState.value.conflicts.size)
        assertEquals(Instant.parse("2026-11-27T10:30:00Z"), sleep.episodes.value.first { it.id == "x" }.endedAt)
    }

    @Test fun activeEpisodeAllowsOnlyStartAndClassification() = runTest {
        sleep.episodes.value = listOf(testEpisode("2026-11-27T10:00:00Z", null, id = "live"))
        val vm = edit("live")
        assertTrue(vm.uiState.value.isActiveEpisode)
        vm.onStartTime(LocalTime.of(9, 30))
        vm.onClassification(SleepClassification.DAYTIME)
        vm.save()
        assertTrue(vm.uiState.value.saved)
        val e = sleep.episodes.value.single()
        assertEquals(Instant.parse("2026-11-27T09:30:00Z"), e.startedAt)
        assertNull(e.endedAt)
        assertEquals(SleepEpisodeStatus.ACTIVE, e.status)
    }

    @Test fun deleteRequiresConfirmationAndRemovesTheEpisode() = runTest {
        sleep.episodes.value = listOf(testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", id = "x"))
        val vm = edit("x")
        vm.requestDelete()
        assertTrue(vm.uiState.value.showDeleteConfirmation)
        assertEquals(1, sleep.episodes.value.size)
        vm.dismissDelete()
        assertFalse(vm.uiState.value.showDeleteConfirmation)
        vm.requestDelete()
        vm.confirmDelete()
        assertTrue(vm.uiState.value.deleted)
        assertTrue(sleep.episodes.value.isEmpty())
    }

    @Test fun deleteFailureKeepsTheEpisodeAndReportsTheError() = runTest {
        sleep.episodes.value = listOf(testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", id = "x"))
        val vm = edit("x")
        sleep.failure = IOException("x")
        vm.requestDelete()
        vm.confirmDelete()
        assertFalse(vm.uiState.value.deleted)
        assertEquals(EpisodeSaveError.FAILED, vm.uiState.value.saveError)
        assertEquals(1, sleep.episodes.value.size)
    }
}
