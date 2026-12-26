package app.nanalu.history

import app.nanalu.FakeChildProfileRepository
import app.nanalu.FakeSleepEpisodeRepository
import app.nanalu.presentation.stats.StatsViewModel
import app.nanalu.sampleProfile
import app.nanalu.testEpisode
import java.time.Clock
import java.time.Duration
import java.time.Instant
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModelTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-27T12:00:00Z"), ZoneOffset.UTC)
    private val sleep = FakeSleepEpisodeRepository()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(profiles: FakeChildProfileRepository = FakeChildProfileRepository(sampleProfile())): StatsViewModel {
        val vm = StatsViewModel(profiles, sleep, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test fun withoutProfileThereAreNoStats() = runTest {
        val s = vm(FakeChildProfileRepository()).uiState.value
        assertFalse(s.hasChild)
        assertNull(s.stats)
    }

    @Test fun emptyHistoryHasNoAveragesAndNoZeroes() = runTest {
        val stats = vm().uiState.value.stats!!
        assertEquals(0, stats.daysWithData)
        assertNull(stats.averageDailySleep)
    }

    @Test fun averagesUseOnlyCompletedDaysAndEpisodes() = runTest {
        sleep.episodes.value = listOf(
            testEpisode("2026-11-25T10:00:00Z", "2026-11-25T12:00:00Z"),
            testEpisode("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z"),
            testEpisode("2026-11-27T15:00:00Z", null, id = "active"),
        )
        val stats = vm().uiState.value.stats!!
        assertEquals(7, stats.days.size)
        assertEquals(2, stats.daysWithSleep)
        assertEquals(2, stats.completedEpisodeCount)
        assertEquals(Duration.ofMinutes(90), stats.averageDailySleep)
        assertEquals(Duration.ofMinutes(90), stats.averageEpisodeDuration)
    }

    @Test fun periodSelectionChangesTheWindowAndIgnoresInvalidValues() = runTest {
        val vm = vm()
        vm.selectPeriod(14)
        assertEquals(14, vm.uiState.value.periodDays)
        assertEquals(14, vm.uiState.value.stats!!.days.size)
        vm.selectPeriod(30)
        assertEquals(30, vm.uiState.value.stats!!.days.size)
        vm.selectPeriod(5)
        assertEquals(30, vm.uiState.value.periodDays)
        assertTrue(vm.uiState.value.hasChild)
    }
}
