package app.nanalu.domain.repository

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.sleep.EpisodeInputError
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

sealed interface SaveEpisodeResult {
    data class Saved(val episode: SleepEpisode) : SaveEpisodeResult

    /** Sobreposição com episódios existentes (listados). Nada foi gravado e nenhum registro foi alterado. */
    data class Overlap(val conflicts: List<SleepEpisode>) : SaveEpisodeResult

    data class InvalidTimes(val error: EpisodeInputError) : SaveEpisodeResult

    data object NotFound : SaveEpisodeResult

    data object ChildNotFound : SaveEpisodeResult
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

    /** Episódios que ocupam algum instante de [from, to): concluídos, e o ativo quando existir. */
    fun observeEpisodes(childId: String, from: Instant, to: Instant): Flow<List<SleepEpisode>>

    suspend fun getEpisode(id: String): SleepEpisode?

    /** Registro retroativo (`RETROACTIVE`, `MANUAL`). Rejeita horários inválidos, futuros ou sobrepostos. */
    suspend fun createRetroactive(
        childId: String,
        startedAt: Instant,
        endedAt: Instant,
        classification: SleepClassification,
        wakeConfirmation: WakeConfirmation,
    ): SaveEpisodeResult

    /**
     * Corrige horários, classificação e confirmação de despertar. Nunca altera origem, modalidade de entrada,
     * criação nem estado. Para episódio ativo, [endedAt] e a confirmação são ignorados.
     */
    suspend fun updateEpisode(
        id: String,
        startedAt: Instant,
        endedAt: Instant?,
        classification: SleepClassification,
        wakeConfirmation: WakeConfirmation,
    ): SaveEpisodeResult

    /** Exclusão efetiva. Retorna false se o episódio não existia. */
    suspend fun deleteEpisode(id: String): Boolean
}

