package app.nanalu.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nanalu.domain.repository.ChildProfileRepository
import app.nanalu.domain.repository.SleepEpisodeRepository
import app.nanalu.domain.stats.PeriodStats
import app.nanalu.domain.stats.SleepStatistics
import java.time.Clock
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

/** Períodos móveis oferecidos (SLEEP_CALCULATION_SPEC §21). */
val StatsPeriods = listOf(7, 14, 30)

data class StatsUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val hasChild: Boolean = false,
    val periodDays: Int = StatsPeriods.first(),
    val stats: PeriodStats? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val profiles: ChildProfileRepository,
    private val sleep: SleepEpisodeRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: ZoneId = clock.zone,
) : ViewModel() {
    private val period = MutableStateFlow(StatsPeriods.first())

    val uiState: StateFlow<StatsUiState> = period.flatMapLatest { days ->
        profiles.observeProfile().flatMapLatest { profile ->
            if (profile == null) {
                flowOf(StatsUiState(isLoading = false, hasChild = false, periodDays = days))
            } else {
                val to = LocalDate.now(clock)
                val from = to.minusDays(days - 1L)
                sleep.observeEpisodes(profile.id, from.atStartOfDay(zone).toInstant(), to.plusDays(1).atStartOfDay(zone).toInstant())
                    .map { StatsUiState(isLoading = false, hasChild = true, periodDays = days, stats = SleepStatistics.summarizePeriod(from, to, it, zone)) }
            }
        }
    }.catch { emit(StatsUiState(isLoading = false, loadFailed = true, periodDays = period.value)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun selectPeriod(days: Int) {
        if (days in StatsPeriods) period.value = days
    }
}
