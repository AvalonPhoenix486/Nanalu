package app.nanalu

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.CompleteSleepResult
import app.nanalu.domain.repository.SaveEpisodeResult
import app.nanalu.domain.sleep.EpisodeInputValidator
import app.nanalu.domain.sleep.EpisodeOverlap
import app.nanalu.domain.time.TimeInterval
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
class FakeSleepEpisodeRepository(private val nowProvider: () -> Instant = { Instant.now() }) : SleepEpisodeRepository {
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

    override fun observeEpisodes(childId: String, from: Instant, to: Instant): Flow<List<SleepEpisode>> =
        episodes.map { list ->
            list.filter { e ->
                e.childId == childId && e.status != SleepEpisodeStatus.INVALID && e.startedAt.isBefore(to) &&
                    (e.endedAt == null || e.endedAt.isAfter(from))
            }.sortedBy { it.startedAt }
        }

    override suspend fun getEpisode(id: String): SleepEpisode? = episodes.value.firstOrNull { it.id == id }

    override suspend fun createRetroactive(
        childId: String,
        startedAt: Instant,
        endedAt: Instant,
        classification: SleepClassification,
        wakeConfirmation: WakeConfirmation,
    ): SaveEpisodeResult {
        failure?.let { throw it }
        val now = nowProvider()
        EpisodeInputValidator.validate(startedAt, endedAt, now)?.let { return SaveEpisodeResult.InvalidTimes(it) }
        if (childMissing) return SaveEpisodeResult.ChildNotFound
        val conflicts = EpisodeOverlap.conflicts(TimeInterval(startedAt, endedAt), episodes.value.filter { it.childId == childId }, now)
        if (conflicts.isNotEmpty()) return SaveEpisodeResult.Overlap(conflicts)
        val episode = SleepEpisode(
            id = "r${episodes.value.size + 1}", childId = childId, startedAt = startedAt, endedAt = endedAt,
            wakeConfirmedAtEnd = wakeConfirmation.value, status = SleepEpisodeStatus.COMPLETED, classification = classification,
            source = SleepSource.MANUAL, entryMode = SleepEntryMode.RETROACTIVE, createdAt = now, updatedAt = now,
        )
        episodes.value = episodes.value + episode
        return SaveEpisodeResult.Saved(episode)
    }

    override suspend fun updateEpisode(
        id: String,
        startedAt: Instant,
        endedAt: Instant?,
        classification: SleepClassification,
        wakeConfirmation: WakeConfirmation,
    ): SaveEpisodeResult {
        failure?.let { throw it }
        val existing = episodes.value.firstOrNull { it.id == id } ?: return SaveEpisodeResult.NotFound
        val now = nowProvider()
        val active = existing.status == SleepEpisodeStatus.ACTIVE
        val end = if (active) null else endedAt
        EpisodeInputValidator.validate(startedAt, end, now)?.let { return SaveEpisodeResult.InvalidTimes(it) }
        val window = TimeInterval(startedAt, end ?: now.takeIf { it.isAfter(startedAt) } ?: startedAt.plusMillis(1))
        val conflicts = EpisodeOverlap.conflicts(window, episodes.value.filter { it.childId == existing.childId }, now, ignoreId = id)
        if (conflicts.isNotEmpty()) return SaveEpisodeResult.Overlap(conflicts)
        val updated = existing.copy(
            startedAt = startedAt, endedAt = end, classification = classification,
            wakeConfirmedAtEnd = if (active) null else wakeConfirmation.value, updatedAt = now,
        )
        episodes.value = episodes.value.map { if (it.id == id) updated else it }
        return SaveEpisodeResult.Saved(updated)
    }

    override suspend fun deleteEpisode(id: String): Boolean {
        failure?.let { throw it }
        val existed = episodes.value.any { it.id == id }
        episodes.value = episodes.value.filterNot { it.id == id }
        return existed
    }
}

/** Relógio de teste que o teste pode avançar. */
class TestClock(var current: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId?): Clock = this
    override fun instant(): Instant = current
}
