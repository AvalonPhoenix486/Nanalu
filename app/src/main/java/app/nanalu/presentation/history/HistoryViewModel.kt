package app.nanalu.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.repository.ChildProfileRepository
import app.nanalu.domain.repository.SleepEpisodeRepository
import app.nanalu.domain.stats.DaySummary
import app.nanalu.domain.stats.SleepStatistics
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class EpisodeItem(
    val id: String,
    val startedAt: Instant,
    val endedAt: Instant?,
    val duration: Duration?,
    val classification: SleepClassification,
    val status: SleepEpisodeStatus,
    val entryMode: SleepEntryMode,
    val wakeConfirmedAtEnd: Boolean?,
)

data class HistoryUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val hasChild: Boolean = false,
    val selectedDate: LocalDate,
    val isToday: Boolean = true,
    /** Episódios que ocupam algum instante do dia selecionado, em ordem cronológica. */
    val episodes: List<EpisodeItem> = emptyList(),
    val day: DaySummary? = null,
    /** Os 7 dias terminados no dia selecionado. Dia sem registro não é zero: veja [DaySummary.hasData]. */
    val week: List<DaySummary> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val profiles: ChildProfileRepository,
    private val sleep: SleepEpisodeRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: ZoneId = clock.zone,
) : ViewModel() {

    private val selected = MutableStateFlow(LocalDate.now(clock))

    val uiState: StateFlow<HistoryUiState> = selected.flatMapLatest { date ->
        val isToday = date == LocalDate.now(clock)
        profiles.observeProfile().flatMapLatest { profile ->
            if (profile == null) {
                flowOf(HistoryUiState(isLoading = false, hasChild = false, selectedDate = date, isToday = isToday))
            } else {
                val from = date.minusDays(6).atStartOfDay(zone).toInstant()
                val to = date.plusDays(1).atStartOfDay(zone).toInstant()
                val dayStart = date.atStartOfDay(zone).toInstant()
                sleep.observeEpisodes(profile.id, from, to).map { episodes ->
                    val onDay = episodes.filter { e -> e.startedAt.isBefore(to) && (e.endedAt == null || e.endedAt.isAfter(dayStart)) }
                    HistoryUiState(
                        isLoading = false,
                        hasChild = true,
                        selectedDate = date,
                        isToday = isToday,
                        episodes = onDay.map {
                            EpisodeItem(it.id, it.startedAt, it.endedAt, it.duration, it.classification, it.status, it.entryMode, it.wakeConfirmedAtEnd)
                        },
                        day = SleepStatistics.summarizeDay(date, episodes, zone),
                        week = (6 downTo 0).map { SleepStatistics.summarizeDay(date.minusDays(it.toLong()), episodes, zone) },
                    )
                }
            }
        }
    }.catch { emit(HistoryUiState(isLoading = false, loadFailed = true, selectedDate = selected.value)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState(selectedDate = selected.value))

    fun previousDay() {
        selected.value = selected.value.minusDays(1)
    }

    /** Não avança além de hoje: o histórico não tem dias futuros. */
    fun nextDay() {
        val today = LocalDate.now(clock)
        if (selected.value.isBefore(today)) selected.value = selected.value.plusDays(1)
    }

    fun goToToday() {
        selected.value = LocalDate.now(clock)
    }

    fun selectDate(date: LocalDate) {
        selected.value = date.coerceAtMost(LocalDate.now(clock))
    }
}
