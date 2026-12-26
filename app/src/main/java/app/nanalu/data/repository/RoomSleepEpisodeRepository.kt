package app.nanalu.data.repository

import app.nanalu.data.local.dao.CompleteOutcome
import app.nanalu.data.local.dao.RetroOutcome
import app.nanalu.data.local.dao.UpdateOutcome
import app.nanalu.data.local.dao.SleepEpisodeDao
import app.nanalu.data.local.dao.StartOutcome
import app.nanalu.data.local.entity.SleepEpisodeEntity
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.CompleteSleepResult
import app.nanalu.domain.repository.SaveEpisodeResult
import app.nanalu.domain.sleep.EpisodeInputError
import app.nanalu.domain.sleep.EpisodeInputValidator
import app.nanalu.domain.repository.SleepEpisodeRepository
import app.nanalu.domain.repository.StartSleepResult
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomSleepEpisodeRepository(
    private val dao: SleepEpisodeDao,
    /** Momento da gravação (createdAt/updatedAt). Distinto do instante do acontecimento. */
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : SleepEpisodeRepository {

    override fun observeActiveEpisode(childId: String): Flow<SleepEpisode?> =
        dao.observeActive(childId).map { it?.toDomain() }

    override suspend fun start(childId: String, startedAt: Instant): StartSleepResult {
        val now = nowMillis()
        val entity = SleepEpisodeEntity(
            id = newId(),
            childId = childId,
            startedAtEpochMs = startedAt.toEpochMilli(),
            endedAtEpochMs = null,
            wakeConfirmedAtEnd = null,
            status = SleepEpisodeStatus.ACTIVE,
            classification = SleepClassification.UNCLASSIFIED,
            source = SleepSource.MANUAL,
            entryMode = SleepEntryMode.LIVE,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        return when (dao.startIfNoActive(entity)) {
            StartOutcome.STARTED -> StartSleepResult.Started(entity.toDomain())
            StartOutcome.CHILD_NOT_FOUND -> StartSleepResult.ChildNotFound
            StartOutcome.ALREADY_ACTIVE -> {
                val active = checkNotNull(dao.getActive(childId)) { "Episódio ativo não encontrado" }
                StartSleepResult.AlreadyActive(active.toDomain())
            }
        }
    }

    override suspend fun complete(
        episodeId: String,
        endedAt: Instant,
        wakeConfirmation: WakeConfirmation,
    ): CompleteSleepResult =
        when (dao.completeActive(episodeId, endedAt.toEpochMilli(), wakeConfirmation.value, nowMillis())) {
            CompleteOutcome.COMPLETED -> {
                val saved = checkNotNull(dao.getById(episodeId)) { "Episódio concluído não encontrado" }
                CompleteSleepResult.Completed(saved.toDomain())
            }
            CompleteOutcome.NOT_FOUND -> CompleteSleepResult.NotFound
            CompleteOutcome.NOT_ACTIVE -> CompleteSleepResult.NotActive
            CompleteOutcome.INVALID_END -> CompleteSleepResult.InvalidEndTime
        }

    override fun observeEpisodes(childId: String, from: Instant, to: Instant): Flow<List<SleepEpisode>> =
        dao.observeInRange(childId, from.toEpochMilli(), to.toEpochMilli()).map { list -> list.map { it.toDomain() } }

    override suspend fun getEpisode(id: String): SleepEpisode? = dao.getById(id)?.toDomain()

    override suspend fun createRetroactive(
        childId: String,
        startedAt: Instant,
        endedAt: Instant,
        classification: SleepClassification,
        wakeConfirmation: WakeConfirmation,
    ): SaveEpisodeResult {
        val nowMs = nowMillis()
        EpisodeInputValidator.validate(startedAt, endedAt, Instant.ofEpochMilli(nowMs))?.let {
            return SaveEpisodeResult.InvalidTimes(it)
        }
        val entity = SleepEpisodeEntity(
            id = newId(),
            childId = childId,
            startedAtEpochMs = startedAt.toEpochMilli(),
            endedAtEpochMs = endedAt.toEpochMilli(),
            wakeConfirmedAtEnd = wakeConfirmation.value,
            status = SleepEpisodeStatus.COMPLETED,
            classification = classification,
            source = SleepSource.MANUAL,
            entryMode = SleepEntryMode.RETROACTIVE,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs,
        )
        return when (dao.insertRetroactive(entity)) {
            RetroOutcome.INSERTED -> SaveEpisodeResult.Saved(entity.toDomain())
            RetroOutcome.CHILD_NOT_FOUND -> SaveEpisodeResult.ChildNotFound
            RetroOutcome.OVERLAP -> SaveEpisodeResult.Overlap(
                dao.findOverlapping(childId, entity.startedAtEpochMs, entity.endedAtEpochMs!!).map { it.toDomain() },
            )
        }
    }

    override suspend fun updateEpisode(
        id: String,
        startedAt: Instant,
        endedAt: Instant?,
        classification: SleepClassification,
        wakeConfirmation: WakeConfirmation,
    ): SaveEpisodeResult {
        val existing = dao.getById(id) ?: return SaveEpisodeResult.NotFound
        val nowMs = nowMillis()
        val now = Instant.ofEpochMilli(nowMs)
        val active = existing.status == SleepEpisodeStatus.ACTIVE
        val end = if (active) null else endedAt
        if (!active && end == null) return SaveEpisodeResult.InvalidTimes(EpisodeInputError.END_NOT_AFTER_START)
        EpisodeInputValidator.validate(startedAt, end, now)?.let { return SaveEpisodeResult.InvalidTimes(it) }
        val wake = if (active) null else wakeConfirmation.value
        val windowEnd = (end ?: now).toEpochMilli()
        return when (
            dao.updateEpisode(id, startedAt.toEpochMilli(), end?.toEpochMilli(), wake, classification, windowEnd, nowMs)
        ) {
            UpdateOutcome.UPDATED -> dao.getById(id)?.let { SaveEpisodeResult.Saved(it.toDomain()) } ?: SaveEpisodeResult.NotFound
            UpdateOutcome.NOT_FOUND -> SaveEpisodeResult.NotFound
            UpdateOutcome.OVERLAP -> SaveEpisodeResult.Overlap(
                dao.findOverlapping(existing.childId, startedAt.toEpochMilli(), windowEnd).filter { it.id != id }.map { it.toDomain() },
            )
        }
    }

    override suspend fun deleteEpisode(id: String): Boolean = dao.deleteEpisode(id) > 0
}

internal fun SleepEpisodeEntity.toDomain() = SleepEpisode(
    id = id,
    childId = childId,
    startedAt = Instant.ofEpochMilli(startedAtEpochMs),
    endedAt = endedAtEpochMs?.let { Instant.ofEpochMilli(it) },
    wakeConfirmedAtEnd = wakeConfirmedAtEnd,
    status = status,
    classification = classification,
    source = source,
    entryMode = entryMode,
    createdAt = Instant.ofEpochMilli(createdAtEpochMs),
    updatedAt = Instant.ofEpochMilli(updatedAtEpochMs),
)
