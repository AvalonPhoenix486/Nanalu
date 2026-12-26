package app.nanalu.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.nanalu.data.settings.DataStoreSettingsRepository
import app.nanalu.domain.settings.TimeFormat
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStoreSettingsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private fun TestScope.store(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "settings.preferences_pb") }

    @Test fun defaultsToTheSystemFormat() = runTest {
        assertEquals(TimeFormat.SYSTEM, DataStoreSettingsRepository(store()).settings.first().timeFormat)
    }

    @Test fun savedFormatIsReadBack() = runTest {
        val repo = DataStoreSettingsRepository(store())
        repo.setTimeFormat(TimeFormat.H24)
        assertEquals(TimeFormat.H24, repo.settings.first().timeFormat)
        repo.setTimeFormat(TimeFormat.H12)
        assertEquals(TimeFormat.H12, repo.settings.first().timeFormat)
    }

    @Test fun resetRemovesEverything() = runTest {
        val repo = DataStoreSettingsRepository(store())
        repo.setTimeFormat(TimeFormat.H24)
        repo.reset()
        assertEquals(TimeFormat.SYSTEM, repo.settings.first().timeFormat)
    }

    @Test fun unknownStoredValueFallsBackToTheSystemFormat() = runTest {
        val dataStore = store()
        dataStore.edit { it[stringPreferencesKey("time_format")] = "FORMATO_INEXISTENTE" }
        assertEquals(TimeFormat.SYSTEM, DataStoreSettingsRepository(dataStore).settings.first().timeFormat)
    }
}
