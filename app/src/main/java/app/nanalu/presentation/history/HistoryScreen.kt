package app.nanalu.presentation.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nanalu.R
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.presentation.components.LocalTimeFormat
import app.nanalu.presentation.components.classificationLabel
import app.nanalu.presentation.components.durationText
import app.nanalu.presentation.components.formatDayMonth
import app.nanalu.presentation.components.formatInstantInDay
import app.nanalu.presentation.components.formatLongDate

@Composable
fun HistoryRoute(
    viewModel: HistoryViewModel,
    onOpenEpisode: (String) -> Unit,
    onAddEpisode: () -> Unit,
    onRegisterChild: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        state = state,
        onPreviousDay = viewModel::previousDay,
        onNextDay = viewModel::nextDay,
        onToday = viewModel::goToToday,
        onOpenEpisode = onOpenEpisode,
        onAddEpisode = onAddEpisode,
        onRegisterChild = onRegisterChild,
    )
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onToday: () -> Unit,
    onOpenEpisode: (String) -> Unit,
    onAddEpisode: () -> Unit,
    onRegisterChild: () -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.nav_history), style = MaterialTheme.typography.headlineSmall)
                DayNavigator(state, onPreviousDay, onNextDay, onToday)
                when {
                    state.isLoading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    state.loadFailed -> Text(
                        stringResource(R.string.history_error),
                        color = MaterialTheme.colorScheme.error,
                    )
                    !state.hasChild -> NoChild(onRegisterChild)
                    else -> {
                        DayCard(state)
                        if (state.episodes.isEmpty()) {
                            Text(
                                stringResource(R.string.history_day_empty),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            state.episodes.forEach { EpisodeRow(it, state.selectedDate, onOpenEpisode) }
                        }
                        WeekCard(state)
                    }
                }
                Spacer(Modifier.height(88.dp))
            }
            if (state.hasChild) {
                ExtendedFloatingActionButton(
                    onClick = onAddEpisode,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.history_add)) },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DayNavigator(state: HistoryUiState, onPrevious: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.history_previous_day))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatLongDate(state.selectedDate), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (state.isToday) Text(stringResource(R.string.history_today), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        IconButton(onClick = onNext, enabled = !state.isToday) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.history_next_day))
        }
        if (!state.isToday) TextButton(onClick = onToday) { Text(stringResource(R.string.history_go_today)) }
    }
}

@Composable
private fun NoChild(onRegisterChild: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.history_no_child), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onRegisterChild) { Text(stringResource(R.string.action_register_child)) }
    }
}

@Composable
private fun DayCard(state: HistoryUiState) {
    val day = state.day ?: return
    val context = LocalContext.current
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!day.hasData) {
                Text(stringResource(R.string.history_day_no_data), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(
                    if (day.totalSleep.isZero) {
                        stringResource(R.string.today_no_completed)
                    } else {
                        stringResource(R.string.history_day_total, durationText(context, day.totalSleep))
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(stringResource(R.string.today_naps, day.daytimeCount), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.today_episodes, day.episodeCount), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EpisodeRow(item: EpisodeItem, day: java.time.LocalDate, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val format = LocalTimeFormat.current
    val open = stringResource(R.string.history_open_episode)
    val start = formatInstantInDay(item.startedAt, day, format)
    val end = item.endedAt?.let { formatInstantInDay(it, day, format) }
    Surface(
        Modifier.fillMaxWidth().clickable(onClickLabel = open) { onOpen(item.id) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (end != null) stringResource(R.string.history_range, start, end) else stringResource(R.string.history_range_active, start),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                item.duration?.let { durationText(context, it) } ?: stringResource(R.string.history_in_progress),
                style = MaterialTheme.typography.bodyMedium,
            )
            val origin = if (item.entryMode == SleepEntryMode.RETROACTIVE) stringResource(R.string.entry_retro_short) else stringResource(R.string.entry_live_short)
            Text(
                classificationLabel(item.classification) + " · " + origin,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (item.status == SleepEpisodeStatus.ACTIVE) {
                Text(stringResource(R.string.history_active_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun WeekCard(state: HistoryUiState) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.history_week_title), style = MaterialTheme.typography.titleMedium)
            state.week.forEach { day ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatDayMonth(day.date), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (!day.hasData) {
                            stringResource(R.string.history_week_no_data)
                        } else if (day.totalSleep.isZero) {
                            stringResource(R.string.history_week_no_completed)
                        } else {
                            durationText(context, day.totalSleep)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                stringResource(R.string.history_week_coverage, state.week.count { it.hasData }, state.week.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
