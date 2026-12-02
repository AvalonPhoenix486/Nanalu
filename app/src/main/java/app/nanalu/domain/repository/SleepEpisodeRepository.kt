package app.nanalu.domain.repository

import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.WakeConfirmation
import java.time.Instant
import kotlinx.coroutines.flow.Flow

sealed interface StartSleepResult {
    data class Started(val episode: SleepEpisode) : StartSleepResult

    /** Já existe um episódio ativo para a criança; nada foi criado. */
    data class AlreadyActive(val episode: SleepEpisode) : StartSleepResult

    data object ChildNotFound : StartSleepResult
}

sealed interface CompleteSleepResult {
    data class Completed(val episode: SleepEpisode) : CompleteSleepResult

    data object NotFound : CompleteSleepResult

    /** O episódio existe, mas não está ativo (já foi concluído). Nada foi alterado. */
    data object NotActive : CompleteSleepResult

    /** O término informado não é posterior ao início. O episódio continua ativo. */
    data object InvalidEndTime : CompleteSleepResult
}

/** Falhas de armazenamento são propagadas como exceção; resultados esperados são valores. */
interface SleepEpisodeRepository {
    /** Emite o episódio ativo da criança, ou null. */
    fun observeActiveEpisode(childId: String): Flow<SleepEpisode?>

    /**
     * Cria um episódio ativo (MANUAL, LIVE, UNCLASSIFIED). [startedAt] é o instante da ação do responsável;
     * o momento de criação do registro é obtido separadamente.
     */
    suspend fun start(childId: String, startedAt: Instant): StartSleepResult

    /** [endedAt] é o instante da ação do responsável. [wakeConfirmation] não altera esse horário. */
    suspend fun complete(episodeId: String, endedAt: Instant, wakeConfirmation: WakeConfirmation): CompleteSleepResult
}
