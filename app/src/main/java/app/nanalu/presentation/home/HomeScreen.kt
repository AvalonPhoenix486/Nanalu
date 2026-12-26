package app.nanalu.presentation.home

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nanalu.R
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.presentation.components.ageText
import app.nanalu.presentation.components.durationText
import app.nanalu.presentation.components.LocalTimeFormat
import app.nanalu.presentation.components.classificationLabel
import app.nanalu.presentation.components.formatTime
import app.nanalu.presentation.components.rememberDayPeriod
import app.nanalu.presentation.components.rememberNow
import app.nanalu.presentation.luli.DayPeriod
import app.nanalu.presentation.luli.LuliMoon
import app.nanalu.presentation.luli.SkyBackdrop
import app.nanalu.presentation.luli.SkyPalette
import app.nanalu.presentation.luli.skyPalette
import java.time.Duration

class SleepActions(
    val onStart: () -> Unit,
    val onRequestEnd: () -> Unit,
    val onDismissEnd: () -> Unit,
    val onConfirmEnd: (WakeConfirmation) -> Unit,
)

@Composable
fun HomeRoute(viewModel: HomeViewModel, onCreateProfile: () -> Unit, onMessage: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val period by rememberDayPeriod()
    val now by rememberNow()
    LaunchedEffect(now) { viewModel.refreshToday() }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.SleepCompleted -> onMessage(
                    event.duration?.let { context.getString(R.string.message_sleep_completed, durationText(context, it)) }
                        ?: context.getString(R.string.message_sleep_completed_no_duration),
                )
            }
        }
    }
    HomeScreen(
        state = state,
        period = period,
        onCreateProfile = onCreateProfile,
        sleepActions = SleepActions(
            onStart = viewModel::startSleep,
            onRequestEnd = viewModel::requestEndSleep,
            onDismissEnd = viewModel::dismissEndSleep,
            onConfirmEnd = viewModel::confirmEndSleep,
        ),
    )
}

@Composable
fun HomeScreen(state: HomeUiState, period: DayPeriod, onCreateProfile: () -> Unit, sleepActions: SleepActions) {
    val palette = skyPalette(period)
    StatusBarIcons(lightIcons = palette.isDark)

    Box(Modifier.fillMaxSize()) {
        SkyBackdrop(period, palette)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(
                    when (period) {
                        DayPeriod.NIGHT -> R.string.greeting_night
                        DayPeriod.DAWN -> R.string.greeting_dawn
                        DayPeriod.DAY -> R.string.greeting_day
                    },
                ),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onSky,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.home_tagline),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif),
                color = palette.onSkyMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            LuliMoon(period, palette)
            Spacer(Modifier.height(16.dp))
            StatusCard(state, palette, onCreateProfile)
            if (state.child != null && !state.isLoading && !state.loadFailed) {
                Spacer(Modifier.height(12.dp))
                SleepCard(state, palette, sleepActions)
                Spacer(Modifier.height(12.dp))
                TodayCard(state, palette)
                Spacer(Modifier.height(12.dp))
                NapEstimateCard(state, palette)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.home_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = palette.onSkyMuted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    state.pendingEnd?.let { endedAt ->
        EndSleepDialog(state, endedAt, sleepActions)
    }
}

@Composable
private fun StatusCard(state: HomeUiState, palette: SkyPalette, onCreateProfile: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = palette.card) {
        Column(
            Modifier.padding(20.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(Modifier.size(24.dp), color = palette.onSky, strokeWidth = 2.dp)
                    Text(stringResource(R.string.home_loading), color = palette.onSkyMuted)
                }
                state.loadFailed -> CardText(
                    stringResource(R.string.home_error_title), stringResource(R.string.home_error_body), palette,
                )
                state.child == null -> {
                    CardText(stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body), palette)
                    Button(onClick = onCreateProfile) { Text(stringResource(R.string.action_register_child)) }
                }
                else -> CardText(
                    state.child.name ?: stringResource(R.string.home_profile_fallback_title),
                    state.child.age?.let { ageText(it) },
                    palette,
                )
            }
        }
    }
}

@Composable
private fun SleepCard(state: HomeUiState, palette: SkyPalette, actions: SleepActions) {
    val active = state.activeSleep
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = palette.card) {
        Column(
            Modifier.padding(20.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (active == null) {
                CardText(stringResource(R.string.sleep_card_title_idle), stringResource(R.string.sleep_card_hint_idle), palette)
                Spacer(Modifier.height(6.dp))
                Button(onClick = actions.onStart, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_start_sleep))
                }
            } else {
                val now by rememberNow()
                val context = LocalContext.current
                val elapsed = Duration.between(active.startedAt, now)
                CardText(stringResource(R.string.sleep_card_title_active), null, palette)
                Text(
                    stringResource(R.string.sleep_started_at, formatTime(active.startedAt, LocalTimeFormat.current)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onSky,
                )
                // Relógio do aparelho alterado para antes do início: não exibe uma duração negativa.
                if (!elapsed.isNegative) {
                    Text(
                        stringResource(R.string.sleep_elapsed, durationText(context, elapsed)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSkyMuted,
                    )
                }
                Text(
                    stringResource(R.string.sleep_manual_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSkyMuted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = actions.onRequestEnd, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_end_sleep))
                }
            }
            if (state.pendingEnd == null) {
                state.sleepError?.let { SleepErrorText(it, palette) }
            }
        }
    }
}

@Composable
private fun EndSleepDialog(state: HomeUiState, endedAt: java.time.Instant, actions: SleepActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissEnd,
        title = { Text(stringResource(R.string.end_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.end_dialog_question, formatTime(endedAt, LocalTimeFormat.current)), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.end_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = { actions.onConfirmEnd(WakeConfirmation.YES) },
                    enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.wake_yes)) }
                OutlinedButton(
                    onClick = { actions.onConfirmEnd(WakeConfirmation.NO) },
                    enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.wake_no)) }
                OutlinedButton(
                    onClick = { actions.onConfirmEnd(WakeConfirmation.UNKNOWN) },
                    enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.wake_unknown)) }
                state.sleepError?.let { error ->
                    Text(
                        stringResource(errorRes(error)),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = actions.onDismissEnd, enabled = !state.isWorking) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

private fun errorRes(error: SleepActionError): Int = when (error) {
    SleepActionError.SAVE_FAILED -> R.string.sleep_error_save
    SleepActionError.CHILD_NOT_FOUND -> R.string.sleep_error_child_missing
    SleepActionError.INVALID_END_TIME -> R.string.sleep_error_invalid_end
    SleepActionError.NOT_ACTIVE -> R.string.sleep_error_not_active
}

@Composable
private fun SleepErrorText(error: SleepActionError, palette: SkyPalette) {
    Text(
        stringResource(errorRes(error)),
        style = MaterialTheme.typography.bodySmall,
        color = palette.onSky,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun CardText(title: String, body: String?, palette: SkyPalette) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = palette.onSky, textAlign = TextAlign.Center)
    if (body != null) {
        Text(body, style = MaterialTheme.typography.bodyMedium, color = palette.onSkyMuted, textAlign = TextAlign.Center)
    }
}

/** Ajusta os ícones da barra de status ao céu desta tela e restaura o padrão do sistema ao sair. */
@Composable
private fun StatusBarIcons(lightIcons: Boolean) {
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    DisposableEffect(lightIcons, systemDark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = !lightIcons
        onDispose { controller?.isAppearanceLightStatusBars = !systemDark }
    }
}

@Composable
private fun TodayCard(state: HomeUiState, palette: SkyPalette) {
    val today = state.today ?: return
    val context = LocalContext.current
    val format = LocalTimeFormat.current
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = palette.card) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.today_title), style = MaterialTheme.typography.titleMedium, color = palette.onSky)
            if (!today.hasData && state.lastEpisode == null) {
                Text(stringResource(R.string.today_none), color = palette.onSkyMuted, style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    if (today.totalSleep.isZero) {
                        stringResource(R.string.today_no_completed)
                    } else {
                        stringResource(R.string.today_total, durationText(context, today.totalSleep))
                    },
                    color = palette.onSky,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(stringResource(R.string.today_naps, today.daytimeCount), color = palette.onSkyMuted, style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.today_episodes, today.episodeCount), color = palette.onSkyMuted, style = MaterialTheme.typography.bodyMedium)
            }
            state.lastEpisode?.let {
                Text(
                    stringResource(
                        R.string.today_last,
                        formatTime(it.startedAt, format),
                        formatTime(it.endedAt, format),
                        durationText(context, it.duration),
                        classificationLabel(it.classification),
                    ),
                    color = palette.onSkyMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (today.hasActiveEpisode) {
                Text(stringResource(R.string.today_active), color = palette.onSkyMuted, style = MaterialTheme.typography.bodySmall)
            }
            Text(stringResource(R.string.today_note), color = palette.onSkyMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NapEstimateCard(state: HomeUiState, palette: SkyPalette) {
    val estimate = state.napEstimate ?: return
    val assessment = estimate.assessment
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = palette.card) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.nap_title), style = MaterialTheme.typography.titleMedium, color = palette.onSky)
            Text(stringResource(R.string.nap_unavailable), color = palette.onSkyMuted, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(R.string.nap_assessment, assessment.windowDays, assessment.eligibleIntervals, assessment.distinctDays),
                color = palette.onSkyMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

