package app.nanalu.domain.estimation

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import app.nanalu.domain.stats.SleepStatistics
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

object EstimationParameters {
    /**
     * Janela histórica de 7 dias: hipótese experimental inicial (ESTIMATION_VALIDATION_PLAN §3), NÃO é um
     * limite científico. Os critérios mínimos (intervalos, dias distintos, dispersão) e o método de
     * construção da janela estão PENDENTES e não foram inventados.
     */
    const val HISTORY_WINDOW_DAYS = 7
}

enum class NapContext { FIRST_NAP_OF_DAY, BETWEEN_NAPS }

/** Intervalo observado entre um despertar confirmado e o início da soneca seguinte. */
data class WakeInterval(
    val context: NapContext,
    val wakeAt: Instant,
    val nextStartAt: Instant,
    val previousEpisodeId: String,
    val nextEpisodeId: String,
    val nextIsRetroactive: Boolean,
) {
    val duration: Duration get() = Duration.between(wakeAt, nextStartAt)
}

data class NapAssessment(
    val windowDays: Int,
    val eligibleIntervals: Int,
    val firstNapIntervals: Int,
    val betweenNapsIntervals: Int,
    val distinctDays: Int,
)

/**
 * Estado da estimativa. Enquanto o método estatístico e seus critérios mínimos não forem definidos e
 * validados, o único estado produzido é [MethodNotValidated]: nenhuma janela é calculada ou exibida.
 */
sealed interface NapEstimate {
    val assessment: NapAssessment

    data class MethodNotValidated(override val assessment: NapAssessment) : NapEstimate
}

object NapEstimator {
    /**
     * Elegibilidade (SLEEP_CALCULATION_SPEC, "Elegibilidade dos registros para estimativas"): episódio anterior
     * concluído e válido com `wakeConfirmedAtEnd = true`; seguinte concluído e válido; ambos manuais; sequência
     * consecutiva e sem sobreposição; contexto identificável pela classificação. Contextos nunca são misturados.
     * Episódios UNCLASSIFIED não permitem identificar o contexto e ficam de fora. O tratamento de registros
     * retroativos é PENDENTE: [WakeInterval.nextIsRetroactive] só sinaliza, sem filtrar.
     */
    fun eligibleIntervals(episodes: List<SleepEpisode>): List<WakeInterval> {
        val ordered = SleepStatistics.completed(episodes).map { it.first }.sortedBy { it.startedAt }
        val result = mutableListOf<WakeInterval>()
        for (i in 0 until ordered.size - 1) {
            val previous = ordered[i]
            val next = ordered[i + 1]
            val previousEnd = previous.endedAt ?: continue
            if (previous.wakeConfirmedAtEnd != true) continue
            if (previous.source != SleepSource.MANUAL || next.source != SleepSource.MANUAL) continue
            if (!next.startedAt.isAfter(previousEnd)) continue
            val activeBetween = episodes.any {
                it.status == SleepEpisodeStatus.ACTIVE && it.startedAt.isAfter(previousEnd) && it.startedAt.isBefore(next.startedAt)
            }
            if (activeBetween) continue
            val context = when {
                previous.classification == SleepClassification.NIGHTTIME && next.classification == SleepClassification.DAYTIME ->
                    NapContext.FIRST_NAP_OF_DAY
                previous.classification == SleepClassification.DAYTIME && next.classification == SleepClassification.DAYTIME ->
                    NapContext.BETWEEN_NAPS
                else -> continue
            }
            result += WakeInterval(
                context = context,
                wakeAt = previousEnd,
                nextStartAt = next.startedAt,
                previousEpisodeId = previous.id,
                nextEpisodeId = next.id,
                nextIsRetroactive = next.entryMode == SleepEntryMode.RETROACTIVE,
            )
        }
        return result
    }

    fun assess(episodes: List<SleepEpisode>, zone: ZoneId): NapAssessment {
        val intervals = eligibleIntervals(episodes)
        return NapAssessment(
            windowDays = EstimationParameters.HISTORY_WINDOW_DAYS,
            eligibleIntervals = intervals.size,
            firstNapIntervals = intervals.count { it.context == NapContext.FIRST_NAP_OF_DAY },
            betweenNapsIntervals = intervals.count { it.context == NapContext.BETWEEN_NAPS },
            distinctDays = intervals.map { it.nextStartAt.atZone(zone).toLocalDate() }.distinct().size,
        )
    }

    fun estimate(episodes: List<SleepEpisode>, zone: ZoneId): NapEstimate =
        NapEstimate.MethodNotValidated(assess(episodes, zone))
}
