package app.nanalu.presentation.stats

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nanalu.R
import app.nanalu.presentation.components.durationText

@Composable
fun StatsRoute(viewModel: StatsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(state, viewModel::selectPeriod)
}

@Composable
fun StatsScreen(state: StatsUiState, onSelectPeriod: (Int) -> Unit) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.nav_stats), style = MaterialTheme.typography.headlineSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsPeriods.forEach { days ->
                    FilterChip(
                        selected = state.periodDays == days,
                        onClick = { onSelectPeriod(days) },
                        label = { Text(stringResource(R.string.stats_period_days, days)) },
                    )
                }
            }
            val stats = state.stats
            when {
                state.isLoading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                state.loadFailed -> Text(stringResource(R.string.history_error), color = MaterialTheme.colorScheme.error)
                !state.hasChild -> Text(stringResource(R.string.history_no_child), color = MaterialTheme.colorScheme.onSurfaceVariant)
                stats == null || stats.daysWithData == 0 -> Text(stringResource(R.string.stats_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> {
                    StatCard(stringResource(R.string.stats_coverage_title)) {
                        Text(stringResource(R.string.stats_coverage, stats.daysWithData, stats.days.size), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.stats_coverage_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatCard(stringResource(R.string.stats_episodes_title)) {
                        Text(stringResource(R.string.stats_episode_count, stats.completedEpisodeCount), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stats.averageEpisodeDuration?.let { stringResource(R.string.stats_average_episode, durationText(context, it), stats.completedEpisodeCount) }
                                ?: stringResource(R.string.stats_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    StatCard(stringResource(R.string.stats_daily_title)) {
                        Text(
                            stats.averageDailySleep?.let { stringResource(R.string.stats_average_daily, durationText(context, it), stats.daysWithSleep) }
                                ?: stringResource(R.string.stats_unavailable),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(stringResource(R.string.stats_daily_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatCard(stringResource(R.string.stats_distribution_title)) {
                        Text(stringResource(R.string.stats_daytime_total, durationText(context, stats.daytimeTotal)), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.stats_nighttime_total, durationText(context, stats.nighttimeTotal)), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.stats_unclassified_total, durationText(context, stats.unclassifiedTotal)), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.stats_distribution_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatCard(title: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
