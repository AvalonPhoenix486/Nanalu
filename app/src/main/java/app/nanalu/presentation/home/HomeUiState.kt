package app.nanalu.presentation.home

import app.nanalu.domain.age.Age
import java.time.Duration
import java.time.Instant

data class ChildSummary(val id: String, val name: String?, val age: Age?)

/** Episódio ativo, para exibição. A duração em andamento é calculada pela tela a partir do início. */
data class ActiveSleep(val id: String, val startedAt: Instant)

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
)

sealed interface HomeEvent {
    data class SleepCompleted(val duration: Duration?) : HomeEvent
}
