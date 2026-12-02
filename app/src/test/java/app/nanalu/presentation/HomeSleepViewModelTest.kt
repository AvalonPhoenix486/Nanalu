package app.nanalu.presentation

import app.nanalu.FakeChildProfileRepository
import app.nanalu.FakeSleepEpisodeRepository
import app.nanalu.TestClock
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.presentation.home.HomeEvent
import app.nanalu.presentation.home.HomeViewModel
import app.nanalu.presentation.home.SleepActionError
import app.nanalu.sampleProfile
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeSleepViewModelTest {
    private val t0 = Instant.parse("2026-11-27T14:05:00Z")
    private val clock = TestClock(t0)
    private val sleep = FakeSleepEpisodeRepository()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vmWithChild(profile: FakeChildProfileRepository = FakeChildProfileRepository(sampleProfile())): HomeViewModel {
        val vm = HomeViewModel(profile, sleep, clock)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        return vm
    }

    @Test fun withoutProfileThereIsNoSleepActionAvailable() = runTest {
        val vm = vmWithChild(FakeChildProfileRepository())
        vm.startSleep()
        assertEquals(0, sleep.startCalls)
        assertNull(vm.uiState.value.child)
        assertNull(vm.uiState.value.activeSleep)
    }

    @Test fun startUsesTheInstantOfTheTapAndShowsActiveEpisode() = runTest {
        val vm = vmWithChild()
        vm.startSleep()
        val active = vm.uiState.value.activeSleep
        assertNotNull(active)
        assertEquals(t0, active!!.startedAt)
        assertFalse(vm.uiState.value.isWorking)
        assertNull(vm.uiState.value.sleepError)
    }

    @Test fun cannotStartWhileOneIsActive() = runTest {
        val vm = vmWithChild()
        vm.startSleep()
        clock.current = t0.plusSeconds(60)
        vm.startSleep()
        assertEquals(1, sleep.startCalls)
        assertEquals(t0, vm.uiState.value.activeSleep!!.startedAt)
    }

    @Test fun endCapturesTheInstantOfTheTapNotOfTheConfirmation() = runTest {
        val vm = vmWithChild()
        vm.startSleep()
        clock.current = t0.plus(Duration.ofMinutes(90))
        vm.requestEndSleep()
        assertEquals(clock.current, vm.uiState.value.pendingEnd)

        clock.current = t0.plus(Duration.ofMinutes(95)) // o responsável demorou para responder
        vm.confirmEndSleep(WakeConfirmation.YES)

        assertEquals(t0.plus(Duration.ofMinutes(90)), sleep.lastEndedAt)
    }

    @Test fun completionClearsActiveEpisodeAndEmitsDuration() = runTest {
        val vm = vmWithChild()
        vm.startSleep()
        clock.current = t0.plus(Duration.ofMinutes(90))
        vm.requestEndSleep()
        vm.confirmEndSleep(WakeConfirmation.NO)

        assertNull(vm.uiState.value.activeSleep)
        assertNull(vm.uiState.value.pendingEnd)
        val event = vm.events.first() as HomeEvent.SleepCompleted
        assertEquals(Duration.ofMinutes(90), event.duration)
        assertEquals(WakeConfirmation.NO, sleep.lastConfirmation)
        assertEquals(SleepEpisodeStatus.COMPLETED, sleep.episodes.value.single().status)
    }

    @Test fun threeWakeConfirmationsAreForwarded() = runTest {
        for (confirmation in WakeConfirmation.entries) {
            val vm = vmWithChild()
            vm.startSleep()
            clock.current = clock.current.plusSeconds(600)
            vm.requestEndSleep()
            vm.confirmEndSleep(confirmation)
            assertEquals(confirmation, sleep.lastConfirmation)
            assertEquals(confirmation.value, sleep.episodes.value.last().wakeConfirmedAtEnd)
        }
    }

    @Test fun dismissingTheConfirmationDoesNotEndTheSleep() = runTest {
        val vm = vmWithChild()
        vm.startSleep()
        clock.current = t0.plusSeconds(600)
        vm.requestEndSleep()
        vm.dismissEndSleep()
        assertNull(vm.uiState.value.pendingEnd)
        assertNotNull(vm.uiState.value.activeSleep)
        assertEquals(0, sleep.completeCalls)
    }

    @Test fun endBeforeStartIsReportedAndSleepStaysActive() = runTest {
        val vm = vmWithChild()
        vm.startSleep()
        clock.current = t0.minusSeconds(120) // relógio do aparelho voltou
        vm.requestEndSleep()
        vm.confirmEndSleep(WakeConfirmation.UNKNOWN)

        assertEquals(SleepActionError.INVALID_END_TIME, vm.uiState.value.sleepError)
        assertNotNull(vm.uiState.value.activeSleep)
        assertNull(vm.uiState.value.pendingEnd)
    }

    @Test fun storageFailureOnStartIsExplicit() = runTest {
        sleep.failure = IOException("disco")
        val vm = vmWithChild()
        vm.startSleep()
        assertEquals(SleepActionError.SAVE_FAILED, vm.uiState.value.sleepError)
        assertNull(vm.uiState.value.activeSleep)
        assertFalse(vm.uiState.value.isWorking)
    }

    @Test fun storageFailureOnEndKeepsTheConfirmationAndTheOriginalInstant() = runTest {
        val vm = vmWithChild()
        vm.startSleep()
        clock.current = t0.plusSeconds(3600)
        vm.requestEndSleep()
        sleep.failure = IOException("disco")
        vm.confirmEndSleep(WakeConfirmation.YES)
        assertEquals(SleepActionError.SAVE_FAILED, vm.uiState.value.sleepError)
        assertEquals(t0.plusSeconds(3600), vm.uiState.value.pendingEnd)
        assertNotNull(vm.uiState.value.activeSleep)

        sleep.failure = null
        clock.current = t0.plusSeconds(4000)
        vm.confirmEndSleep(WakeConfirmation.YES)
        assertNull(vm.uiState.value.activeSleep)
        assertEquals(t0.plusSeconds(3600), sleep.lastEndedAt)
    }

    @Test fun cannotRequestEndWithoutActiveSleep() = runTest {
        val vm = vmWithChild()
        vm.requestEndSleep()
        assertNull(vm.uiState.value.pendingEnd)
        assertTrue(sleep.episodes.value.isEmpty())
    }
}
