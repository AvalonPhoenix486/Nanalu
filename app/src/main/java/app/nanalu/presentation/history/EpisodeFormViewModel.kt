package app.nanalu.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.ChildProfileRepository
import app.nanalu.domain.repository.SaveEpisodeResult
import app.nanalu.domain.repository.SleepEpisodeRepository
import app.nanalu.domain.sleep.EpisodeInputError
import app.nanalu.domain.sleep.EpisodeInputValidator
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EpisodeFormError { START_MISSING, END_MISSING, END_NOT_AFTER_START, START_IN_FUTURE, END_IN_FUTURE }

enum class EpisodeSaveError { FAILED, NOT_FOUND, CHILD_NOT_FOUND }

data class ConflictItem(val startedAt: Instant, val endedAt: Instant?)

data class EpisodeFormUiState(
    val isEditing: Boolean,
    val isLoading: Boolean,
    val loadFailed: Boolean = false,
    val notFound: Boolean = false,
    val noProfile: Boolean = false,
    /** Episódio ainda em andamento: só início e classificação podem ser corrigidos. */
    val isActiveEpisode: Boolean = false,
    val entryMode: SleepEntryMode? = null,
    val startDate: LocalDate? = null,
    val startTime: LocalTime? = null,
    val endDate: LocalDate? = null,
    val endTime: LocalTime? = null,
    val classification: SleepClassification = SleepClassification.UNCLASSIFIED,
    val wake: WakeConfirmation = WakeConfirmation.UNKNOWN,
    val fieldError: EpisodeFormError? = null,
    val conflicts: List<ConflictItem> = emptyList(),
    val isSaving: Boolean = false,
    val saveError: EpisodeSaveError? = null,
    val saved: Boolean = false,
    val isDirty: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val isDeleting: Boolean = false,
    val deleted: Boolean = false,
) {
    val canEdit: Boolean get() = !isLoading && !loadFailed && !notFound && !noProfile
}

/** Registro retroativo (episodeId = null) ou edição/exclusão de um episódio existente. */
class EpisodeFormViewModel(
    private val profiles: ChildProfileRepository,
    private val sleep: SleepEpisodeRepository,
    private val episodeId: String?,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: ZoneId = clock.zone,
) : ViewModel() {

    private data class Fields(
        val startDate: LocalDate?, val startTime: LocalTime?, val endDate: LocalDate?, val endTime: LocalTime?,
        val classification: SleepClassification, val wake: WakeConfirmation,
    )

    private val isEditing = episodeId != null
    private val _uiState = MutableStateFlow(EpisodeFormUiState(isEditing = isEditing, isLoading = true))
    val uiState: StateFlow<EpisodeFormUiState> = _uiState.asStateFlow()

    private var childId: String? = null
    private var initial = Fields(null, null, null, null, SleepClassification.UNCLASSIFIED, WakeConfirmation.UNKNOWN)
    private var endDateTouched = false

    init {
        viewModelScope.launch {
            try {
                if (episodeId == null) {
                    val profile = profiles.observeProfile().first()
                    if (profile == null) {
                        _uiState.update { it.copy(isLoading = false, noProfile = true) }
                    } else {
                        childId = profile.id
                        val today = LocalDate.now(clock)
                        initial = initial.copy(startDate = today, endDate = today)
                        _uiState.update { it.copy(isLoading = false, startDate = today, endDate = today) }
                    }
                } else {
                    val episode = sleep.getEpisode(episodeId)
                    if (episode == null) {
                        _uiState.update { it.copy(isLoading = false, notFound = true) }
                    } else {
                        childId = episode.childId
                        val start = episode.startedAt.atZone(zone)
                        val end = episode.endedAt?.atZone(zone)
                        val wake = when (episode.wakeConfirmedAtEnd) {
                            true -> WakeConfirmation.YES
                            false -> WakeConfirmation.NO
                            null -> WakeConfirmation.UNKNOWN
                        }
                        initial = Fields(start.toLocalDate(), start.toLocalTime(), end?.toLocalDate(), end?.toLocalTime(), episode.classification, wake)
                        endDateTouched = true
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isActiveEpisode = episode.status == SleepEpisodeStatus.ACTIVE,
                                entryMode = episode.entryMode,
                                startDate = initial.startDate, startTime = initial.startTime,
                                endDate = initial.endDate, endTime = initial.endTime,
                                classification = initial.classification, wake = initial.wake,
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, loadFailed = true) }
            }
        }
    }

    fun onStartDate(value: LocalDate) = edit {
        it.copy(startDate = value, endDate = if (endDateTouched) it.endDate else value)
    }

    fun onStartTime(value: LocalTime) = edit { it.copy(startTime = value) }

    fun onEndDate(value: LocalDate) {
        endDateTouched = true
        edit { it.copy(endDate = value) }
    }

    fun onEndTime(value: LocalTime) = edit { it.copy(endTime = value) }

    fun onClassification(value: SleepClassification) = edit { it.copy(classification = value) }

    fun onWake(value: WakeConfirmation) = edit { it.copy(wake = value) }

    private fun edit(change: (EpisodeFormUiState) -> EpisodeFormUiState) {
        _uiState.update { current ->
            if (!current.canEdit || current.isSaving || current.isDeleting) return@update current
            val next = change(current).copy(fieldError = null, conflicts = emptyList(), saveError = null)
            next.copy(isDirty = fieldsOf(next) != initial)
        }
    }

    private fun fieldsOf(s: EpisodeFormUiState) =
        Fields(s.startDate, s.startTime, s.endDate, s.endTime, s.classification, s.wake)

    private fun instant(date: LocalDate?, time: LocalTime?): Instant? =
        if (date == null || time == null) null else ZonedDateTime.of(date, time, zone).toInstant()

    fun save() {
        val state = _uiState.value
        if (!state.canEdit || state.isSaving || state.isDeleting || state.saved) return
        val start = instant(state.startDate, state.startTime)
        val end = if (state.isActiveEpisode) null else instant(state.endDate, state.endTime)
        val missing = when {
            start == null -> EpisodeFormError.START_MISSING
            !state.isActiveEpisode && end == null -> EpisodeFormError.END_MISSING
            else -> null
        }
        if (missing != null || start == null) {
            _uiState.update { it.copy(fieldError = missing) }
            return
        }
        EpisodeInputValidator.validate(start, end, clock.instant())?.let { error ->
            _uiState.update { it.copy(fieldError = error.toFormError()) }
            return
        }
        val id = childId ?: return
        _uiState.update { it.copy(isSaving = true, saveError = null, fieldError = null, conflicts = emptyList()) }
        viewModelScope.launch {
            try {
                val result = if (episodeId == null) {
                    sleep.createRetroactive(id, start, requireNotNull(end), state.classification, state.wake)
                } else {
                    sleep.updateEpisode(episodeId, start, end, state.classification, state.wake)
                }
                _uiState.update { applyResult(it, result) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, saveError = EpisodeSaveError.FAILED) }
            }
        }
    }

    private fun applyResult(state: EpisodeFormUiState, result: SaveEpisodeResult): EpisodeFormUiState = when (result) {
        is SaveEpisodeResult.Saved -> state.copy(isSaving = false, saved = true)
        is SaveEpisodeResult.Overlap -> state.copy(isSaving = false, conflicts = result.conflicts.map { ConflictItem(it.startedAt, it.endedAt) })
        is SaveEpisodeResult.InvalidTimes -> state.copy(isSaving = false, fieldError = result.error.toFormError())
        SaveEpisodeResult.NotFound -> state.copy(isSaving = false, saveError = EpisodeSaveError.NOT_FOUND)
        SaveEpisodeResult.ChildNotFound -> state.copy(isSaving = false, saveError = EpisodeSaveError.CHILD_NOT_FOUND)
    }

    private fun EpisodeInputError.toFormError() = when (this) {
        EpisodeInputError.END_NOT_AFTER_START -> EpisodeFormError.END_NOT_AFTER_START
        EpisodeInputError.START_IN_FUTURE -> EpisodeFormError.START_IN_FUTURE
        EpisodeInputError.END_IN_FUTURE -> EpisodeFormError.END_IN_FUTURE
    }

    fun requestDelete() {
        if (isEditing && _uiState.value.canEdit) _uiState.update { it.copy(showDeleteConfirmation = true) }
    }

    fun dismissDelete() {
        if (!_uiState.value.isDeleting) _uiState.update { it.copy(showDeleteConfirmation = false) }
    }

    fun confirmDelete() {
        val id = episodeId ?: return
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(isDeleting = true, saveError = null) }
        viewModelScope.launch {
            try {
                sleep.deleteEpisode(id)
                _uiState.update { it.copy(isDeleting = false, showDeleteConfirmation = false, deleted = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isDeleting = false, showDeleteConfirmation = false, saveError = EpisodeSaveError.FAILED) }
            }
        }
    }
}
