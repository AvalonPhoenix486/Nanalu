package app.nanalu.presentation.history

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nanalu.R
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.settings.TimeFormat
import app.nanalu.presentation.components.LocalTimeFormat
import app.nanalu.presentation.components.classificationLabel
import app.nanalu.presentation.components.formatInstantInDay
import app.nanalu.presentation.components.formatLocalTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun EpisodeFormRoute(
    viewModel: EpisodeFormViewModel,
    onClose: () -> Unit,
    onSaved: (wasEditing: Boolean) -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onSaved(state.isEditing) }
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }
    EpisodeFormScreen(
        state = state,
        onStartDate = viewModel::onStartDate,
        onStartTime = viewModel::onStartTime,
        onEndDate = viewModel::onEndDate,
        onEndTime = viewModel::onEndTime,
        onClassification = viewModel::onClassification,
        onWake = viewModel::onWake,
        onSave = viewModel::save,
        onRequestDelete = viewModel::requestDelete,
        onDismissDelete = viewModel::dismissDelete,
        onConfirmDelete = viewModel::confirmDelete,
        onClose = onClose,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpisodeFormScreen(
    state: EpisodeFormUiState,
    onStartDate: (LocalDate) -> Unit,
    onStartTime: (LocalTime) -> Unit,
    onEndDate: (LocalDate) -> Unit,
    onEndTime: (LocalTime) -> Unit,
    onClassification: (SleepClassification) -> Unit,
    onWake: (WakeConfirmation) -> Unit,
    onSave: () -> Unit,
    onRequestDelete: () -> Unit,
    onDismissDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onClose: () -> Unit,
) {
    var showDiscard by remember { mutableStateOf(false) }
    val requestClose = { if (state.isDirty && !state.isSaving) showDiscard = true else onClose() }
    BackHandler(onBack = requestClose)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isEditing) R.string.episode_title_edit else R.string.episode_title_create)) },
                navigationIcon = {
                    IconButton(onClick = requestClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).imePadding()) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.loadFailed -> Message(stringResource(R.string.episode_load_failed))
                state.notFound -> Message(stringResource(R.string.episode_not_found))
                state.noProfile -> Message(stringResource(R.string.history_no_child))
                else -> FormBody(state, onStartDate, onStartTime, onEndDate, onEndTime, onClassification, onWake, onSave, onRequestDelete)
            }
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_body)) },
            confirmButton = { TextButton(onClick = { showDiscard = false; onClose() }) { Text(stringResource(R.string.discard_confirm)) } },
            dismissButton = { TextButton(onClick = { showDiscard = false }) { Text(stringResource(R.string.discard_keep)) } },
        )
    }
    if (state.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.episode_delete_title)) },
            text = { Text(stringResource(R.string.episode_delete_body)) },
            confirmButton = {
                TextButton(onClick = onConfirmDelete, enabled = !state.isDeleting) {
                    Text(stringResource(if (state.isDeleting) R.string.delete_deleting else R.string.delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = onDismissDelete, enabled = !state.isDeleting) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun Message(text: String) = Text(text, Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge)

@Composable
private fun FormBody(
    state: EpisodeFormUiState,
    onStartDate: (LocalDate) -> Unit,
    onStartTime: (LocalTime) -> Unit,
    onEndDate: (LocalDate) -> Unit,
    onEndTime: (LocalTime) -> Unit,
    onClassification: (SleepClassification) -> Unit,
    onWake: (WakeConfirmation) -> Unit,
    onSave: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        state.entryMode?.let {
            Text(
                stringResource(if (it == SleepEntryMode.RETROACTIVE) R.string.entry_retro_long else R.string.entry_live_long),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.isActiveEpisode) {
            Text(stringResource(R.string.episode_active_hint), style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(R.string.episode_start_section), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField(stringResource(R.string.episode_date), state.startDate, Modifier.weight(1.4f), onStartDate)
            TimeField(stringResource(R.string.episode_time), state.startTime, Modifier.weight(1f), onStartTime)
        }
        if (!state.isActiveEpisode) {
            Text(stringResource(R.string.episode_end_section), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField(stringResource(R.string.episode_date), state.endDate, Modifier.weight(1.4f), onEndDate)
                TimeField(stringResource(R.string.episode_time), state.endTime, Modifier.weight(1f), onEndTime)
            }
        }
        state.fieldError?.let {
            Text(stringResource(fieldErrorRes(it)), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        if (state.conflicts.isNotEmpty()) ConflictsCard(state)

        Text(stringResource(R.string.episode_classification), style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SleepClassification.entries.forEach {
                FilterChip(selected = state.classification == it, onClick = { onClassification(it) }, label = { Text(classificationLabel(it)) })
            }
        }
        Text(stringResource(R.string.episode_classification_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (!state.isActiveEpisode) {
            Text(stringResource(R.string.episode_wake_question), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    WakeConfirmation.YES to R.string.wake_yes,
                    WakeConfirmation.NO to R.string.wake_no,
                    WakeConfirmation.UNKNOWN to R.string.wake_unknown,
                ).forEach { (value, label) ->
                    FilterChip(selected = state.wake == value, onClick = { onWake(value) }, label = { Text(stringResource(label)) })
                }
            }
        }

        state.saveError?.let {
            Text(
                stringResource(
                    when (it) {
                        EpisodeSaveError.FAILED -> R.string.save_error_failed
                        EpisodeSaveError.NOT_FOUND -> R.string.episode_not_found
                        EpisodeSaveError.CHILD_NOT_FOUND -> R.string.sleep_error_child_missing
                    },
                ),
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(onClick = onSave, enabled = !state.isSaving && !state.isDeleting, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(if (state.isSaving) R.string.action_saving else R.string.action_save))
        }
        if (state.isEditing) {
            OutlinedButton(onClick = onRequestDelete, enabled = !state.isSaving && !state.isDeleting, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.episode_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun fieldErrorRes(error: EpisodeFormError): Int = when (error) {
    EpisodeFormError.START_MISSING -> R.string.episode_error_start_missing
    EpisodeFormError.END_MISSING -> R.string.episode_error_end_missing
    EpisodeFormError.END_NOT_AFTER_START -> R.string.episode_error_end_before_start
    EpisodeFormError.START_IN_FUTURE -> R.string.episode_error_start_future
    EpisodeFormError.END_IN_FUTURE -> R.string.episode_error_end_future
}

@Composable
private fun ConflictsCard(state: EpisodeFormUiState) {
    val format = LocalTimeFormat.current
    val day = state.startDate ?: LocalDate.now()
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.episode_overlap_title), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
            state.conflicts.forEach { c ->
                val start = formatInstantInDay(c.startedAt, day, format)
                Text(
                    c.endedAt?.let { stringResource(R.string.history_range, start, formatInstantInDay(it, day, format)) }
                        ?: stringResource(R.string.history_range_active, start),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: LocalDate?, modifier: Modifier, onPick: (LocalDate) -> Unit) {
    var show by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    Box(modifier) {
        OutlinedTextField(
            value = value?.let { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(it) }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable(onClickLabel = label) { show = true })
    }
    if (show) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = value?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    override fun isSelectableYear(year: Int) = year <= today.year
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    show = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = pickerState) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeField(label: String, value: LocalTime?, modifier: Modifier, onPick: (LocalTime) -> Unit) {
    var show by remember { mutableStateOf(false) }
    val preference = LocalTimeFormat.current
    val context = LocalContext.current
    Box(modifier) {
        OutlinedTextField(
            value = value?.let { formatLocalTime(it, preference) }.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable(onClickLabel = label) { show = true })
    }
    if (show) {
        val is24 = when (preference) {
            TimeFormat.H24 -> true
            TimeFormat.H12 -> false
            TimeFormat.SYSTEM -> DateFormat.is24HourFormat(context)
        }
        val pickerState = rememberTimePickerState(initialHour = value?.hour ?: 12, initialMinute = value?.minute ?: 0, is24Hour = is24)
        AlertDialog(
            onDismissRequest = { show = false },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = { onPick(LocalTime.of(pickerState.hour, pickerState.minute)); show = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
