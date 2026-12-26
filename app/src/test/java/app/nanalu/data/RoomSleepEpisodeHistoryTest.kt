package app.nanalu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.nanalu.data.local.NanaluDatabase
import app.nanalu.data.local.entity.ChildProfileEntity
import app.nanalu.data.repository.RoomSleepEpisodeRepository
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.SaveEpisodeResult
import app.nanalu.domain.repository.StartSleepResult
import app.nanalu.domain.sleep.EpisodeInputError
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Registro retroativo, consulta por período, edição e exclusão sobre Room real (JVM via Robolectric). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoomSleepEpisodeHistoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: NanaluDatabase
    private lateinit var repo: RoomSleepEpisodeRepository
    private var now = Instant.parse("2026-11-27T20:00:00Z").toEpochMilli()
    private var nextId = 0

    private fun t(s: String) = Instant.parse(s)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, NanaluDatabase::class.java).allowMainThreadQueries().build()
        repo = RoomSleepEpisodeRepository(db.sleepEpisodeDao(), nowMillis = { now }, newId = { "ep-${++nextId}" })
        runBlocking { db.childProfileDao().insert(ChildProfileEntity("c1", null, 20_000L, 1L, 1L)) }
    }

    @After fun tearDown() = db.close()

    private suspend fun retro(start: String, end: String, c: SleepClassification = SleepClassification.UNCLASSIFIED) =
        repo.createRetroactive("c1", t(start), t(end), c, WakeConfirmation.UNKNOWN)

    private suspend fun saved(result: SaveEpisodeResult) = (result as SaveEpisodeResult.Saved).episode

    @Test fun retroactiveEpisodeIsSavedAsManualRetroactiveCompleted() = runBlocking {
        val e = saved(repo.createRetroactive("c1", t("2026-11-27T10:00:00Z"), t("2026-11-27T11:30:00Z"), SleepClassification.DAYTIME, WakeConfirmation.YES))
        assertEquals(SleepEntryMode.RETROACTIVE, e.entryMode)
        assertEquals(SleepSource.MANUAL, e.source)
        assertEquals(SleepEpisodeStatus.COMPLETED, e.status)
        assertEquals(SleepClassification.DAYTIME, e.classification)
        assertEquals(true, e.wakeConfirmedAtEnd)
        assertEquals(t("2026-11-27T10:00:00Z"), e.startedAt)
        assertEquals(t("2026-11-27T11:30:00Z"), e.endedAt)
        // O acontecimento e o momento do lançamento são distintos.
        assertEquals(Instant.ofEpochMilli(now), e.createdAt)
        assertEquals(e.createdAt, e.updatedAt)
    }

    @Test fun overlapIsRejectedWithTheConflictsAndNothingIsStored() = runBlocking {
        saved(retro("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z"))
        val result = retro("2026-11-27T10:30:00Z", "2026-11-27T11:30:00Z")
        assertTrue(result is SaveEpisodeResult.Overlap)
        assertEquals(1, (result as SaveEpisodeResult.Overlap).conflicts.size)
        assertEquals(1, db.sleepEpisodeDao().observeByChild("c1").first().size)
    }

    @Test fun adjacentEpisodesAreAllowed() = runBlocking {
        saved(retro("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z"))
        saved(retro("2026-11-27T11:00:00Z", "2026-11-27T12:00:00Z"))
        saved(retro("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z"))
        assertEquals(3, db.sleepEpisodeDao().observeByChild("c1").first().size)
    }

    @Test fun activeEpisodeBlocksOverlapFromItsStartOn() = runBlocking {
        repo.start("c1", t("2026-11-27T18:00:00Z"))
        assertTrue(retro("2026-11-27T17:00:00Z", "2026-11-27T18:30:00Z") is SaveEpisodeResult.Overlap)
        saved(retro("2026-11-27T16:00:00Z", "2026-11-27T18:00:00Z"))
        Unit
    }

    @Test fun invalidTimesAreRejected() = runBlocking {
        assertEquals(SaveEpisodeResult.InvalidTimes(EpisodeInputError.END_NOT_AFTER_START), retro("2026-11-27T11:00:00Z", "2026-11-27T10:00:00Z"))
        assertEquals(SaveEpisodeResult.InvalidTimes(EpisodeInputError.END_NOT_AFTER_START), retro("2026-11-27T10:00:00Z", "2026-11-27T10:00:00Z"))
        assertEquals(SaveEpisodeResult.InvalidTimes(EpisodeInputError.END_IN_FUTURE), retro("2026-11-27T19:00:00Z", "2026-11-27T21:00:00Z"))
        assertEquals(SaveEpisodeResult.InvalidTimes(EpisodeInputError.START_IN_FUTURE), retro("2026-11-27T21:00:00Z", "2026-11-27T22:00:00Z"))
        assertEquals(0, db.sleepEpisodeDao().observeByChild("c1").first().size)
    }

    @Test fun unknownChildIsRejected() = runBlocking {
        val r = repo.createRetroactive("nope", t("2026-11-27T10:00:00Z"), t("2026-11-27T11:00:00Z"), SleepClassification.UNCLASSIFIED, WakeConfirmation.UNKNOWN)
        assertEquals(SaveEpisodeResult.ChildNotFound, r)
    }

    @Test fun observeEpisodesReturnsOnlyEpisodesOccupyingTheWindowIncludingOvernightAndActive() = runBlocking {
        saved(retro("2026-11-25T10:00:00Z", "2026-11-25T11:00:00Z")) // fora
        val night = saved(retro("2026-11-26T22:30:00Z", "2026-11-27T06:30:00Z")) // atravessa a meia-noite
        val day = saved(retro("2026-11-27T10:00:00Z", "2026-11-27T11:00:00Z"))
        repo.start("c1", t("2026-11-27T19:00:00Z"))
        val ids = repo.observeEpisodes("c1", t("2026-11-27T00:00:00Z"), t("2026-11-28T00:00:00Z")).first().map { it.id }
        assertTrue(ids.containsAll(listOf(night.id, day.id)))
        assertEquals(3, ids.size)
        // O episódio ativo continua aparecendo em janelas posteriores ao seu início.
        val later = repo.observeEpisodes("c1", t("2026-11-28T00:00:00Z"), t("2026-11-29T00:00:00Z")).first()
        assertEquals(1, later.size)
        assertEquals(SleepEpisodeStatus.ACTIVE, later.single().status)
    }

    @Test fun updateChangesTheFieldsAndPreservesOriginCreationAndMode() = runBlocking {
        val live = (repo.start("c1", t("2026-11-27T10:00:00Z")) as StartSleepResult.Started).episode
        repo.complete(live.id, t("2026-11-27T11:00:00Z"), WakeConfirmation.NO)
        now += 60_000
        val updated = saved(repo.updateEpisode(live.id, t("2026-11-27T09:50:00Z"), t("2026-11-27T11:10:00Z"), SleepClassification.NIGHTTIME, WakeConfirmation.YES))
        assertEquals(t("2026-11-27T09:50:00Z"), updated.startedAt)
        assertEquals(t("2026-11-27T11:10:00Z"), updated.endedAt)
        assertEquals(SleepClassification.NIGHTTIME, updated.classification)
        assertEquals(true, updated.wakeConfirmedAtEnd)
        assertEquals(SleepEntryMode.LIVE, updated.entryMode)
        assertEquals(SleepSource.MANUAL, updated.source)
        assertEquals(SleepEpisodeStatus.COMPLETED, updated.status)
        assertEquals(live.createdAt, updated.createdAt)
        assertEquals(Instant.ofEpochMilli(now), updated.updatedAt)
    }

    @Test fun editingAnEpisodeDoesNotConflictWithItselfButConflictsWithOthers() = runBlocking {
        val a = saved(retro("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z"))
        saved(retro("2026-11-27T11:00:00Z", "2026-11-27T12:00:00Z"))
        assertTrue(repo.updateEpisode(a.id, a.startedAt, t("2026-11-27T10:30:00Z"), a.classification, WakeConfirmation.UNKNOWN) is SaveEpisodeResult.Saved)
        val clash = repo.updateEpisode(a.id, a.startedAt, t("2026-11-27T11:30:00Z"), a.classification, WakeConfirmation.UNKNOWN)
        assertTrue(clash is SaveEpisodeResult.Overlap)
        assertEquals(t("2026-11-27T10:30:00Z"), repo.getEpisode(a.id)!!.endedAt)
    }

    @Test fun activeEpisodeUpdateIgnoresEndAndConfirmation() = runBlocking {
        val live = (repo.start("c1", t("2026-11-27T18:00:00Z")) as StartSleepResult.Started).episode
        val result = saved(repo.updateEpisode(live.id, t("2026-11-27T17:30:00Z"), t("2026-11-27T19:00:00Z"), SleepClassification.DAYTIME, WakeConfirmation.YES))
        assertEquals(SleepEpisodeStatus.ACTIVE, result.status)
        assertNull(result.endedAt)
        assertNull(result.wakeConfirmedAtEnd)
        assertEquals(t("2026-11-27T17:30:00Z"), result.startedAt)
        assertEquals(SleepClassification.DAYTIME, result.classification)
        assertEquals(live.id, repo.observeActiveEpisode("c1").first()!!.id)
    }

    @Test fun updateRejectsInvalidTimesAndUnknownEpisode() = runBlocking {
        val a = saved(retro("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z"))
        assertEquals(
            SaveEpisodeResult.InvalidTimes(EpisodeInputError.END_NOT_AFTER_START),
            repo.updateEpisode(a.id, t("2026-11-27T10:00:00Z"), t("2026-11-27T09:00:00Z"), a.classification, WakeConfirmation.UNKNOWN),
        )
        assertEquals(a.startedAt, repo.getEpisode(a.id)!!.startedAt)
        assertEquals(
            SaveEpisodeResult.NotFound,
            repo.updateEpisode("nope", t("2026-11-27T09:00:00Z"), t("2026-11-27T10:00:00Z"), SleepClassification.UNCLASSIFIED, WakeConfirmation.UNKNOWN),
        )
    }

    @Test fun deleteRemovesTheEpisodeAndTheWindowQueryReflectsIt() = runBlocking {
        val a = saved(retro("2026-11-27T09:00:00Z", "2026-11-27T10:00:00Z"))
        val window = repo.observeEpisodes("c1", t("2026-11-27T00:00:00Z"), t("2026-11-28T00:00:00Z"))
        assertEquals(1, window.first().size)
        assertTrue(repo.deleteEpisode(a.id))
        assertTrue(window.first().isEmpty())
        assertFalse(repo.deleteEpisode(a.id))
        assertNull(repo.getEpisode(a.id))
    }

    @Test fun deletingAnActiveEpisodeAllowsStartingANewOne() = runBlocking {
        val live = (repo.start("c1", t("2026-11-27T18:00:00Z")) as StartSleepResult.Started).episode
        assertTrue(repo.deleteEpisode(live.id))
        assertTrue(repo.start("c1", t("2026-11-27T19:00:00Z")) is StartSleepResult.Started)
    }
}
