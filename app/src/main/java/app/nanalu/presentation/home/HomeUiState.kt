package app.nanalu.presentation.home

import app.nanalu.domain.age.Age
import app.nanalu.domain.estimation.NapEstimate
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.stats.DaySummary
import java.time.Duration
import java.time.Instant

data class ChildSummary(val id: String, val name: String?, val age: Age?)

/** Episódio ativo, para exibição. A duração em andamento é calculada pela tela a partir do início. */
data class ActiveSleep(val id: String, val startedAt: Instant)

/** Último episódio concluído, para o painel (FR-017). */
data class LastEpisode(val startedAt: Instant, val endedAt: Instant, val duration: Duration, val classification: SleepClassification)

enum class SleepActionError { SAVE_FAILED, CHILD_NOT_FOUND, INVALID_END_TIME, NOT_ACTIVE }

data class HomeUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    val child: ChildSummary? = null,
    val activeSleep: ActiveSleep? = null,
    /** Há uma gravação em andamento (evita toques repetidos). */
    val isWorking: Boolean = false,
    /** Instante em que o responsável tocou em "Finalizar sono"; não nulo enquanto a confirmação de despertar está aberta. */
    val pendingEnd: Instant? = null,
    val sleepError: SleepActionError? = null,
    /** Resumo do dia local atual; null sem perfil ou durante o carregamento. */
    val today: DaySummary? = null,
    val lastEpisode: LastEpisode? = null,
    val napEstimate: NapEstimate? = null,
)

sealed interface HomeEvent {
    data class SleepCompleted(val duration: Duration?) : HomeEvent
}
