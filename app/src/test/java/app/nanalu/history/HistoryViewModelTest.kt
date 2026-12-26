package app.nanalu.history

import app.nanalu.FakeChildProfileRepository
import app.nanalu.FakeSleepEpisodeRepository
import app.nanalu.domain.model.SleepClassification
import app.nanalu.presentation.history.HistoryViewModel
import app.nanalu.sampleProfile
import app.nanalu.testEpisode
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-27T12:00:00Z"), ZoneOffset.UTC)
    private val today = LocalDate.of(2026, 11, 27)
    private val sleep = FakeSleepEpisodeRepository()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(profiles: FakeChildProfileRepository = FakeChildProfileRepository(sampleProfile())): HistoryViewModel {
        val vm = HistoryViewModel(profiles, sleep, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test fun startsLoadingOnToday() = runTest {
        val vm = HistoryViewModel(FakeChildProfileRepository(sampleProfile()), sleep, clock)
        assertTrue(vm.uiState.value.isLoading)
        assertEquals(today, vm.uiState.value.selectedDate)
    }

    @Test fun withoutProfileThereIsNoHistory() = runTest {
        val state = vm(FakeChildProfileRepository()).uiState.value
        assertFalse(state.isLoading)
        assertFalse(state.hasChild)
    }

    @Test fun dayShowsEpisodesAndSummary() = runTest {
        sleep.episodes.value = listOf(
            testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", id = "a", classification = SleepClassification.DAYTIME),
            testEpisode("2026-11-27T11:00:00Z", "2026-11-27T11:30:00Z", id = "b"),
        )
        val state = vm().uiState.value
        assertEquals(listOf("a", "b"), state.episodes.map { it.id })
        assertEquals(Duration.ofMinutes(90), state.day!!.totalSleep)
        assertEquals(1, state.day!!.daytimeCount)
        assertEquals(Duration.ofMinutes(60), state.episodes.first().duration)
    }

    @Test fun overnightEpisodeAppearsOnBothDaysWithSplitTotals() = runTest {
        sleep.episodes.value = listOf(
            testEpisode("2026-11-26T22:30:00Z", "2026-11-27T06:30:00Z", id = "night", classification = SleepClassification.NIGHTTIME),
        )
        val vm = vm()
        assertEquals(listOf("night"), vm.uiState.value.episodes.map { it.id })
        assertEquals(Duration.ofMinutes(390), vm.uiState.value.day!!.totalSleep)
        vm.previousDay()
        assertEquals(today.minusDays(1), vm.uiState.value.selectedDate)
        assertEquals(listOf("night"), vm.uiState.value.episodes.map { it.id })
        assertEquals(Duration.ofMinutes(90), vm.uiState.value.day!!.totalSleep)
    }

    @Test fun cannotNavigatePastToday() = runTest {
        val vm = vm()
        assertTrue(vm.uiState.value.isToday)
        vm.nextDay()
        assertEquals(today, vm.uiState.value.selectedDate)
        vm.previousDay()
        vm.previousDay()
        assertFalse(vm.uiState.value.isToday)
        vm.nextDay()
        assertEquals(today.minusDays(1), vm.uiState.value.selectedDate)
        vm.goToToday()
        assertEquals(today, vm.uiState.value.selectedDate)
        vm.selectDate(today.plusDays(5))
        assertEquals(today, vm.uiState.value.selectedDate)
    }

    @Test fun weekHasSevenDaysAndCountsOnlyDaysWithRecords() = runTest {
        sleep.episodes.value = listOf(
            testEpisode("2026-11-25T10:00:00Z", "2026-11-25T11:00:00Z"),
            testEpisode("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z"),
        )
        val state = vm().uiState.value
        assertEquals(7, state.week.size)
        assertEquals(today, state.week.last().date)
        assertEquals(today.minusDays(6), state.week.first().date)
        assertEquals(2, state.week.count { it.hasData })
    }

    @Test fun dayWithoutRecordsHasNoDataInsteadOfZero() = runTest {
        val state = vm().uiState.value
        assertTrue(state.episodes.isEmpty())
        assertFalse(state.day!!.hasData)
    }

    @Test fun listUpdatesAutomaticallyAfterChanges() = runTest {
        val vm = vm()
        assertTrue(vm.uiState.value.episodes.isEmpty())
        sleep.episodes.value = listOf(testEpisode("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z", id = "new"))
        assertEquals(listOf("new"), vm.uiState.value.episodes.map { it.id })
        sleep.episodes.value = emptyList()
        assertTrue(vm.uiState.value.episodes.isEmpty())
    }

    @Test fun activeEpisodeIsListedAndFlagged() = runTest {
        sleep.episodes.value = listOf(testEpisode("2026-11-27T10:00:00Z", null, id = "now"))
        val item = vm().uiState.value.episodes.single()
        assertEquals(null, item.endedAt)
        assertEquals(null, item.duration)
    }

    @Test fun readFailureIsExplicit() = runTest {
        val profiles = FakeChildProfileRepository().apply { observeFailure = IOException("x") }
        val state = vm(profiles).uiState.value
        assertTrue(state.loadFailed)
        assertFalse(state.isLoading)
    }
}
