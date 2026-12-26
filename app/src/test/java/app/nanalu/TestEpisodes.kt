package app.nanalu

import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import java.time.Instant

/** Fábrica de episódios para testes. Sem término e sem status explícito, o episódio é ativo. */
fun testEpisode(
    start: String,
    end: String?,
    id: String = "e-$start",
    classification: SleepClassification = SleepClassification.UNCLASSIFIED,
    wake: Boolean? = null,
    status: SleepEpisodeStatus = if (end == null) SleepEpisodeStatus.ACTIVE else SleepEpisodeStatus.COMPLETED,
    entryMode: SleepEntryMode = SleepEntryMode.LIVE,
    source: SleepSource = SleepSource.MANUAL,
    childId: String = "id-1",
) = SleepEpisode(
    id = id,
    childId = childId,
    startedAt = Instant.parse(start),
    endedAt = end?.let { Instant.parse(it) },
    wakeConfirmedAtEnd = wake,
    status = status,
    classification = classification,
    source = source,
    entryMode = entryMode,
    createdAt = Instant.EPOCH,
    updatedAt = Instant.EPOCH,
)
