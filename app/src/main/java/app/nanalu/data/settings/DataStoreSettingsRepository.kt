package app.nanalu.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.nanalu.domain.settings.AppSettings
import app.nanalu.domain.settings.SettingsRepository
import app.nanalu.domain.settings.TimeFormat
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Preferências locais em DataStore (decisão técnica aprovada). Armazenamento privado, fora do backup. */
class DataStoreSettingsRepository(private val dataStore: DataStore<Preferences>) : SettingsRepository {
    private val timeFormatKey = stringPreferencesKey("time_format")

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs ->
            val format = TimeFormat.entries.firstOrNull { it.name == prefs[timeFormatKey] } ?: TimeFormat.SYSTEM
            AppSettings(timeFormat = format)
        }

    override suspend fun setTimeFormat(format: TimeFormat) {
        dataStore.edit { it[timeFormatKey] = format.name }
    }

    override suspend fun reset() {
        dataStore.edit { it.clear() }
    }
}
