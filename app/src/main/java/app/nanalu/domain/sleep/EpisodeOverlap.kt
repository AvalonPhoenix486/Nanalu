package app.nanalu.domain.sleep

import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.time.TimeInterval
import java.time.Instant

object EpisodeOverlap {
    /**
     * Intervalo ocupado por um episódio. Concluído: [início, término). Ativo: [início, agora). Inválido ou
     * sem duração positiva: não ocupa tempo.
     */
    fun intervalOf(episode: SleepEpisode, now: Instant): TimeInterval? =
        when (episode.status) {
            SleepEpisodeStatus.COMPLETED -> episode.endedAt?.takeIf { it.isAfter(episode.startedAt) }
                ?.let { TimeInterval(episode.startedAt, it) }
            SleepEpisodeStatus.ACTIVE -> if (now.isAfter(episode.startedAt)) TimeInterval(episode.startedAt, now) else null
            SleepEpisodeStatus.INVALID -> null
        }

    /** Episódios existentes que se sobrepõem ao candidato (RB-042 a RB-045, FR-015). Nada é alterado ou removido. */
    fun conflicts(
        candidate: TimeInterval,
        existing: List<SleepEpisode>,
        now: Instant,
        ignoreId: String? = null,
    ): List<SleepEpisode> =
        existing.filter { it.id != ignoreId }
            .filter { episode -> intervalOf(episode, now)?.overlaps(candidate) == true }
}
