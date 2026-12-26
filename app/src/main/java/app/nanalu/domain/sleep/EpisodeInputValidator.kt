package app.nanalu.domain.sleep

import java.time.Instant

enum class EpisodeInputError { END_NOT_AFTER_START, START_IN_FUTURE, END_IN_FUTURE }

/** Validação dos horários informados pelo responsável (FR-008, FL-005): coerência e nada no futuro. */
object EpisodeInputValidator {
    fun validate(start: Instant, end: Instant?, now: Instant): EpisodeInputError? = when {
        start.isAfter(now) -> EpisodeInputError.START_IN_FUTURE
        end != null && !end.isAfter(start) -> EpisodeInputError.END_NOT_AFTER_START
        end != null && end.isAfter(now) -> EpisodeInputError.END_IN_FUTURE
        else -> null
    }
}
