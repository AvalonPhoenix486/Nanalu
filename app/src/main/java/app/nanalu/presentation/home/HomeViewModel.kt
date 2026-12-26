package app.nanalu.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nanalu.domain.age.AgeCalculator
import app.nanalu.domain.estimation.EstimationParameters
import app.nanalu.domain.estimation.NapEstimator
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.stats.SleepStatistics
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.ChildProfileRepository
import app.nanalu.domain.repository.CompleteSleepResult
import app.nanalu.domain.repository.SleepEpisodeRepository
import app.nanalu.domain.repository.StartSleepResult
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    profiles: ChildProfileRepository,
    private val sleep: SleepEpisodeRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: ZoneId = clock.zone,
) : ViewModel() {

    private data class Local(
        val isWorking: Boolean = false,
        val pendingEnd: Instant? = null,
        val error: SleepActionError? = null,
    )

    private val local = MutableStateFlow(Local())
    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events: Flow<HomeEvent> = _events.receiveAsFlow()

    private val today = MutableStateFlow(LocalDate.now(clock))

    /** Chamado pela tela periodicamente para o painel acompanhar a virada do dia. */
    fun refreshToday() {
        today.value = LocalDate.now(clock)
    }

    private val persisted: Flow<HomeUiState> = profiles.observeProfile().flatMapLatest { profile ->
        if (profile == null) {
            flowOf(HomeUiState(isLoading = false))
        } else {
            today.flatMapLatest { date ->
                val child = ChildSummary(profile.id, profile.name, AgeCalculator.calculate(profile.birthDate, date))
                val from = date.minusDays(EstimationParameters.HISTORY_WINDOW_DAYS - 1L).atStartOfDay(zone).toInstant()
                val to = date.plusDays(1).atStartOfDay(zone).toInstant()
                sleep.observeEpisodes(profile.id, from, to).map { episodes ->
                    val active = episodes.firstOrNull { it.status == SleepEpisodeStatus.ACTIVE }
                    val last = SleepStatistics.completed(episodes).maxByOrNull { it.first.startedAt }?.first
                    HomeUiState(
                        isLoading = false,
                        child = child,
                        activeSleep = active?.let { ActiveSleep(it.id, it.startedAt) },
                        today = SleepStatistics.summarizeDay(date, episodes, zone),
                        lastEpisode = last?.let { e ->
                            e.endedAt?.let { end -> LastEpisode(e.startedAt, end, e.duration ?: Duration.ZERO, e.classification) }
                        },
                        napEstimate = NapEstimator.estimate(episodes, zone),
                    )
                }
            }
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        // Falha de leitura nunca vira "sem cadastro": o estado de erro é explícito.
        persisted.catch { emit(HomeUiState(isLoading = false, loadFailed = true)) },
        local,
    ) { data, ui ->
        data.copy(isWorking = ui.isWorking, pendingEnd = ui.pendingEnd, sleepError = ui.error)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** O início é o instante do toque, capturado antes de qualquer acesso ao banco. */
    fun startSleep() {
        val state = uiState.value
        val child = state.child ?: return
        if (state.activeSleep != null || local.value.isWorking) return
        val startedAt = clock.instant()
        local.value = Local(isWorking = true)
        viewModelScope.launch {
            try {
                when (sleep.start(child.id, startedAt)) {
                    is StartSleepResult.Started, is StartSleepResult.AlreadyActive -> Unit
                    StartSleepResult.ChildNotFound -> fail(SleepActionError.CHILD_NOT_FOUND)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(SleepActionError.SAVE_FAILED)
            } finally {
                local.update { it.copy(isWorking = false) }
            }
        }
    }

    /**
     * O término é o instante do toque em "Finalizar sono", não o de quando o responsável responde à pergunta
     * sobre o despertar. Esse instante fica guardado até a confirmação.
     */
    fun requestEndSleep() {
        if (uiState.value.activeSleep == null || local.value.isWorking) return
        local.value = Local(pendingEnd = clock.instant())
    }

    fun dismissEndSleep() {
        if (!local.value.isWorking) local.update { it.copy(pendingEnd = null, error = null) }
    }

    fun confirmEndSleep(confirmation: WakeConfirmation) {
        val active = uiState.value.activeSleep ?: return
        val endedAt = local.value.pendingEnd ?: return
        if (local.value.isWorking) return
        local.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            try {
                when (val result = sleep.complete(active.id, endedAt, confirmation)) {
                    is CompleteSleepResult.Completed -> {
                        local.update { it.copy(pendingEnd = null) }
                        _events.send(HomeEvent.SleepCompleted(result.episode.duration))
                    }
                    CompleteSleepResult.InvalidEndTime -> failAndClose(SleepActionError.INVALID_END_TIME)
                    CompleteSleepResult.NotFound, CompleteSleepResult.NotActive -> failAndClose(SleepActionError.NOT_ACTIVE)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Falha de armazenamento: mantém a confirmação aberta e o instante do término para nova tentativa.
                fail(SleepActionError.SAVE_FAILED)
            } finally {
                local.update { it.copy(isWorking = false) }
            }
        }
    }

    private fun fail(error: SleepActionError) = local.update { it.copy(error = error) }

    private fun failAndClose(error: SleepActionError) = local.update { it.copy(error = error, pendingEnd = null) }
}
