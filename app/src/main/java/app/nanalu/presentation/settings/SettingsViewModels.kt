package app.nanalu.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nanalu.domain.repository.ChildProfileRepository
import app.nanalu.domain.settings.AppSettings
import app.nanalu.domain.settings.SettingsRepository
import app.nanalu.domain.settings.TimeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {
    val settings: StateFlow<AppSettings> = repository.settings
        .catch { emit(AppSettings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setTimeFormat(format: TimeFormat) {
        viewModelScope.launch {
            try {
                repository.setTimeFormat(format)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Preferência não salva: a tela continua mostrando o valor persistido.
            }
        }
    }
}

enum class DeleteAllEvent { DONE, FAILED }

data class PrivacyUiState(val showConfirmation: Boolean = false, val isDeleting: Boolean = false)

/** SCR-056: remove o perfil (e, em cascata, todos os episódios) e as preferências. */
class PrivacyViewModel(
    private val profiles: ChildProfileRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(PrivacyUiState())
    val state: StateFlow<PrivacyUiState> = _state
    private val _events = Channel<DeleteAllEvent>(Channel.BUFFERED)
    val events: Flow<DeleteAllEvent> = _events.receiveAsFlow()

    fun requestDeleteAll() = _state.update { it.copy(showConfirmation = true) }

    fun dismiss() {
        if (!_state.value.isDeleting) _state.update { it.copy(showConfirmation = false) }
    }

    fun confirmDeleteAll() {
        if (_state.value.isDeleting) return
        _state.update { it.copy(isDeleting = true) }
        viewModelScope.launch {
            try {
                profiles.observeProfile().first()?.let { profiles.delete(it.id) }
                settings.reset()
                _events.send(DeleteAllEvent.DONE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(DeleteAllEvent.FAILED)
            } finally {
                _state.value = PrivacyUiState()
            }
        }
    }
}
