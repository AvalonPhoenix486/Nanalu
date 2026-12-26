package app.nanalu

import app.nanalu.domain.settings.AppSettings
import app.nanalu.domain.settings.SettingsRepository
import app.nanalu.domain.settings.TimeFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    val current = MutableStateFlow(initial)
    var resetCalls = 0
    var failure: Exception? = null
    override val settings: Flow<AppSettings> = current

    override suspend fun setTimeFormat(format: TimeFormat) {
        failure?.let { throw it }
        current.value = current.value.copy(timeFormat = format)
    }

    override suspend fun reset() {
        failure?.let { throw it }
        resetCalls++
        current.value = AppSettings()
    }
}
