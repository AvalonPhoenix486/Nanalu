package app.nanalu.settings

import app.nanalu.FakeChildProfileRepository
import app.nanalu.FakeSettingsRepository
import app.nanalu.domain.settings.TimeFormat
import app.nanalu.presentation.settings.DeleteAllEvent
import app.nanalu.presentation.settings.PrivacyViewModel
import app.nanalu.presentation.settings.SettingsViewModel
import app.nanalu.sampleProfile
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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
class SettingsViewModelsTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun timeFormatChangeIsPersistedAndExposed() = runTest {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.settings.collect {} }
        assertEquals(TimeFormat.SYSTEM, vm.settings.value.timeFormat)
        vm.setTimeFormat(TimeFormat.H24)
        assertEquals(TimeFormat.H24, repo.current.value.timeFormat)
        assertEquals(TimeFormat.H24, vm.settings.value.timeFormat)
    }

    @Test fun failureToSaveDoesNotChangeTheShownValue() = runTest {
        val repo = FakeSettingsRepository().apply { failure = IOException("x") }
        val vm = SettingsViewModel(repo)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.settings.collect {} }
        vm.setTimeFormat(TimeFormat.H12)
        assertEquals(TimeFormat.SYSTEM, vm.settings.value.timeFormat)
    }

    @Test fun deleteAllRemovesTheProfileAndResetsPreferences() = runTest {
        val profiles = FakeChildProfileRepository(sampleProfile())
        val settings = FakeSettingsRepository().apply { current.value = current.value.copy(timeFormat = TimeFormat.H24) }
        val vm = PrivacyViewModel(profiles, settings)
        vm.requestDeleteAll()
        assertTrue(vm.state.value.showConfirmation)
        assertNotNull(profiles.current.value)
        vm.confirmDeleteAll()
        assertEquals(DeleteAllEvent.DONE, vm.events.first())
        assertNull(profiles.current.value)
        assertEquals(1, settings.resetCalls)
        assertEquals(TimeFormat.SYSTEM, settings.current.value.timeFormat)
        assertFalse(vm.state.value.showConfirmation)
    }

    @Test fun deleteAllWithoutProfileStillResetsPreferences() = runTest {
        val settings = FakeSettingsRepository()
        val vm = PrivacyViewModel(FakeChildProfileRepository(), settings)
        vm.confirmDeleteAll()
        assertEquals(DeleteAllEvent.DONE, vm.events.first())
        assertEquals(1, settings.resetCalls)
    }

    @Test fun failureKeepsTheDataAndReportsIt() = runTest {
        val profiles = FakeChildProfileRepository(sampleProfile()).apply { writeFailure = IOException("x") }
        val settings = FakeSettingsRepository()
        val vm = PrivacyViewModel(profiles, settings)
        vm.confirmDeleteAll()
        assertEquals(DeleteAllEvent.FAILED, vm.events.first())
        assertNotNull(profiles.current.value)
        assertEquals(0, settings.resetCalls)
        assertFalse(vm.state.value.isDeleting)
    }

    @Test fun dismissingTheConfirmationDeletesNothing() = runTest {
        val profiles = FakeChildProfileRepository(sampleProfile())
        val vm = PrivacyViewModel(profiles, FakeSettingsRepository())
        vm.requestDeleteAll()
        vm.dismiss()
        assertFalse(vm.state.value.showConfirmation)
        assertNotNull(profiles.current.value)
        assertEquals(0, profiles.deleteCalls)
    }
}
