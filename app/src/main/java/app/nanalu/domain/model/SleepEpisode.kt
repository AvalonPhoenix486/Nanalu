package app.nanalu.domain.model

import java.time.Duration
import java.time.Instant

/**
 * Episódio de sono. [startedAt] e [endedAt] são os instantes dos acontecimentos informados pelo responsável;
 * [createdAt] e [updatedAt] são os momentos em que o registro foi gravado e modificado. A duração é sempre
 * derivada dos instantes e nunca armazenada.
 */
data class SleepEpisode(
    val id: String,
    val childId: String,
    val startedAt: Instant,
    val endedAt: Instant?,
    val wakeConfirmedAtEnd: Boolean?,
    val status: SleepEpisodeStatus,
    val classification: SleepClassification,
    val source: SleepSource,
    val entryMode: SleepEntryMode,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    /** Duração do episódio concluído; null para episódios ativos ou sem término. */
    val duration: Duration?
        get() = if (status == SleepEpisodeStatus.COMPLETED && endedAt != null) Duration.between(startedAt, endedAt) else null
}

/**
 * Resposta do responsável à pergunta "você viu a criança acordar exatamente nesse horário?".
 * Não altera o horário de término. Representa um relato, não uma medição.
 */
enum class WakeConfirmation(val value: Boolean?) {
    YES(true),
    NO(false),
    UNKNOWN(null),
}
