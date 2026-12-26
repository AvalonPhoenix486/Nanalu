package app.nanalu.domain.settings

import kotlinx.coroutines.flow.Flow

/** SYSTEM segue o aparelho; H24 e H12 forçam o formato de horário (FR-061). */
enum class TimeFormat { SYSTEM, H24, H12 }

data class AppSettings(val timeFormat: TimeFormat = TimeFormat.SYSTEM)

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setTimeFormat(format: TimeFormat)

    /** Remove todas as preferências salvas (parte da exclusão de todos os dados). */
    suspend fun reset()
}
