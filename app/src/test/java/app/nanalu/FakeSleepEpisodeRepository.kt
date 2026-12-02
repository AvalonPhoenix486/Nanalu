package app.nanalu

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.CompleteSleepResult
import app.nanalu.domain.repository.SleepEpisodeRepository
import app.nanalu.domain.repository.StartSleepResult
import app.nanalu.domain.sleep.SleepEpisodeRules
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Fake em memória com as mesmas regras do repositório real (um ativo por criança, término após início). */
class FakeSleepEpisodeRepository : SleepEpisodeRepository {
    val episodes = MutableStateFlow<List<SleepEpisode>>(emptyList())
    var failure: Exception? = null
    var childMissing = false
    var startCalls = 0
    var completeCalls = 0
    var lastEndedAt: Instant? = null
    var lastConfirmation: WakeConfirmation? = null

    override fun observeActiveEpisode(childId: String): Flow<SleepEpisode?> =
        episodes.map { list -> list.firstOrNull { it.childId == childId && it.status == SleepEpisodeStatus.ACTIVE } }

    override suspend fun start(childId: String, startedAt: Instant): StartSleepResult {
        startCalls++
        failure?.let { throw it }
        if (childMissing) return StartSleepResult.ChildNotFound
        episodes.value.firstOrNull { it.childId == childId && it.status == SleepEpisodeStatus.ACTIVE }
            ?.let { return StartSleepResult.AlreadyActive(it) }
        val episode = SleepEpisode(
            id = "s${episodes.value.size + 1}", childId = childId, startedAt = startedAt, endedAt = null,
            wakeConfirmedAtEnd = null, status = SleepEpisodeStatus.ACTIVE, classification = SleepClassification.UNCLASSIFIED,
            source = SleepSource.MANUAL, entryMode = SleepEntryMode.LIVE, createdAt = startedAt, updatedAt = startedAt,
        )
        episodes.value = episodes.value + episode
        return StartSleepResult.Started(episode)
    }

    override suspend fun complete(episodeId: String, endedAt: Instant, wakeConfirmation: WakeConfirmation): CompleteSleepResult {
        completeCalls++
        lastEndedAt = endedAt
        lastConfirmation = wakeConfirmation
        failure?.let { throw it }
        val episode = episodes.value.firstOrNull { it.id == episodeId } ?: return CompleteSleepResult.NotFound
        if (episode.status != SleepEpisodeStatus.ACTIVE) return CompleteSleepResult.NotActive
        if (!SleepEpisodeRules.isEndAfterStart(episode.startedAt, endedAt)) return CompleteSleepResult.InvalidEndTime
        val done = episode.copy(
            endedAt = endedAt, wakeConfirmedAtEnd = wakeConfirmation.value,
            status = SleepEpisodeStatus.COMPLETED, updatedAt = endedAt,
        )
        episodes.value = episodes.value.map { if (it.id == episodeId) done else it }
        return CompleteSleepResult.Completed(done)
    }
}

/** Relógio de teste que o teste pode avançar. */
class TestClock(var current: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = current
}
