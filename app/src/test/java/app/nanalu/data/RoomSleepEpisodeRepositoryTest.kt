package app.nanalu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nanalu.data.local.NanaluDatabase
import app.nanalu.data.local.entity.ChildProfileEntity
import app.nanalu.data.repository.RoomSleepEpisodeRepository
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.CompleteSleepResult
import app.nanalu.domain.repository.StartSleepResult
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Room real (SQLite) em JVM via Robolectric. Cobre as regras do marco 1 do registro de sono. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RoomSleepEpisodeRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: NanaluDatabase
    private lateinit var repo: RoomSleepEpisodeRepository
    private var now = 10_000_000L
    private var nextId = 0
    private val t0 = Instant.parse("2026-11-27T22:30:00Z")

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, NanaluDatabase::class.java).allowMainThreadQueries().build()
        repo = newRepo(db)
        insertChild("c1")
    }

    @After fun tearDown() = db.close()

    private fun newRepo(database: NanaluDatabase) =
        RoomSleepEpisodeRepository(database.sleepEpisodeDao(), nowMillis = { now }, newId = { "ep-${++nextId}" })

    private fun insertChild(id: String, database: NanaluDatabase = db) = runBlocking {
        database.childProfileDao().insert(ChildProfileEntity(id, null, 20_000L, 1L, 1L))
    }

    private suspend fun startOk(childId: String = "c1", at: Instant = t0): SleepEpisode =
        (repo.start(childId, at) as StartSleepResult.Started).episode

    @Test fun startCreatesActiveManualLiveUnclassifiedEpisode() = runBlocking {
        val episode = startOk()
        assertEquals("c1", episode.childId)
        assertEquals(SleepEpisodeStatus.ACTIVE, episode.status)
        assertEquals(SleepSource.MANUAL, episode.source)
        assertEquals(SleepEntryMode.LIVE, episode.entryMode)
        assertEquals(SleepClassification.UNCLASSIFIED, episode.classification)
        assertNull(episode.endedAt)
        assertNull(episode.wakeConfirmedAtEnd)
        assertNull(episode.duration)
        // O instante do acontecimento é o informado; a criação do registro é um momento distinto.
        assertEquals(t0, episode.startedAt)
        assertEquals(Instant.ofEpochMilli(now), episode.createdAt)
        assertNotEquals(episode.startedAt, episode.createdAt)
        assertEquals(episode.createdAt, episode.updatedAt)
    }

    @Test fun activeEpisodeIsRecoveredByNewQueryAndByNewRepository() = runBlocking {
        val started = startOk()
        assertEquals(started, repo.observeActiveEpisode("c1").first())
        assertEquals(started, newRepo(db).observeActiveEpisode("c1").first())
    }

    @Test fun secondStartReturnsTheExistingActiveEpisodeAndCreatesNothing() = runBlocking {
        val first = startOk()
        val second = repo.start("c1", t0.plusSeconds(600))
        assertTrue(second is StartSleepResult.AlreadyActive)
        assertEquals(first.id, (second as StartSleepResult.AlreadyActive).episode.id)
        assertEquals(t0, second.episode.startedAt)
        assertEquals(1, db.sleepEpisodeDao().observeByChild("c1").first().size)
    }

    @Test fun concurrentStartsCreateExactlyOneActiveEpisode() = runBlocking {
        val results = (1..8).map { i -> async(Dispatchers.IO) { repo.start("c1", t0.plusSeconds(i.toLong())) } }.awaitAll()
        assertEquals(1, results.count { it is StartSleepResult.Started })
        assertEquals(7, results.count { it is StartSleepResult.AlreadyActive })
        assertEquals(1, db.sleepEpisodeDao().observeByChild("c1").first().size)
    }

    @Test fun startForUnknownChildIsRejectedAndNothingIsStored() = runBlocking {
        assertEquals(StartSleepResult.ChildNotFound, repo.start("inexistente", t0))
        assertEquals(0, db.sleepEpisodeDao().observeByChild("inexistente").first().size)
    }

    @Test fun completeSetsEndKeepsStartAndComputesDuration() = runBlocking {
        val started = startOk()
        now += 5_000
        val end = t0.plus(Duration.ofMinutes(90))
        val result = repo.complete(started.id, end, WakeConfirmation.YES) as CompleteSleepResult.Completed
        val done = result.episode

        assertEquals(SleepEpisodeStatus.COMPLETED, done.status)
        assertEquals(end, done.endedAt)
        assertEquals(Duration.ofMinutes(90), done.duration)
        assertEquals(t0, done.startedAt)
        assertEquals(started.createdAt, done.createdAt)
        assertEquals(Instant.ofEpochMilli(now), done.updatedAt)
        assertNotEquals(done.createdAt, done.updatedAt)
        assertEquals(SleepSource.MANUAL, done.source)
        assertEquals(SleepEntryMode.LIVE, done.entryMode)
        assertEquals(SleepClassification.UNCLASSIFIED, done.classification)
        assertNull(repo.observeActiveEpisode("c1").first())
    }

    @Test fun wakeConfirmationIsStoredInTheThreeStatesWithoutChangingTheEnd() = runBlocking {
        val expected = mapOf(WakeConfirmation.YES to true, WakeConfirmation.NO to false, WakeConfirmation.UNKNOWN to null)
        var start = t0
        for ((confirmation, stored) in expected) {
            val started = startOk(at = start)
            val end = start.plusSeconds(3_600)
            repo.complete(started.id, end, confirmation)
            val saved = db.sleepEpisodeDao().getById(started.id)!!
            assertEquals(stored, saved.wakeConfirmedAtEnd)
            assertEquals(end.toEpochMilli(), saved.endedAtEpochMs)
            start = end.plusSeconds(600)
        }
    }

    @Test fun endBeforeOrEqualToStartIsRejectedAndEpisodeStaysActive() = runBlocking {
        val started = startOk()
        assertEquals(CompleteSleepResult.InvalidEndTime, repo.complete(started.id, t0.minusSeconds(60), WakeConfirmation.YES))
        assertEquals(CompleteSleepResult.InvalidEndTime, repo.complete(started.id, t0, WakeConfirmation.YES))
        val saved = db.sleepEpisodeDao().getById(started.id)!!
        assertEquals(SleepEpisodeStatus.ACTIVE, saved.status)
        assertNull(saved.endedAtEpochMs)
        assertNull(saved.wakeConfirmedAtEnd)
    }

    @Test fun completeUnknownEpisodeReportsNotFound() = runBlocking {
        assertEquals(CompleteSleepResult.NotFound, repo.complete("inexistente", t0, WakeConfirmation.YES))
    }

    @Test fun completingTwiceDoesNotOverwriteTheFirstCompletion() = runBlocking {
        val started = startOk()
        val end = t0.plusSeconds(3_600)
        repo.complete(started.id, end, WakeConfirmation.YES)
        assertEquals(CompleteSleepResult.NotActive, repo.complete(started.id, end.plusSeconds(600), WakeConfirmation.NO))
        val saved = db.sleepEpisodeDao().getById(started.id)!!
        assertEquals(end.toEpochMilli(), saved.endedAtEpochMs)
        assertEquals(true, saved.wakeConfirmedAtEnd)
    }

    @Test fun canStartAgainAfterCompleting() = runBlocking {
        val first = startOk()
        repo.complete(first.id, t0.plusSeconds(3_600), WakeConfirmation.UNKNOWN)
        val second = repo.start("c1", t0.plusSeconds(7_200))
        assertTrue(second is StartSleepResult.Started)
        assertNotEquals(first.id, (second as StartSleepResult.Started).episode.id)
        assertEquals(2, db.sleepEpisodeDao().observeByChild("c1").first().size)
    }

    @Test fun episodesOfDifferentChildrenAreNotMixed() = runBlocking {
        insertChild("c2")
        val a = startOk("c1", t0)
        val b = startOk("c2", t0.plusSeconds(60))
        assertEquals(a.id, repo.observeActiveEpisode("c1").first()!!.id)
        assertEquals(b.id, repo.observeActiveEpisode("c2").first()!!.id)

        repo.complete(a.id, t0.plusSeconds(3_600), WakeConfirmation.YES)

        assertNull(repo.observeActiveEpisode("c1").first())
        assertEquals(b.id, repo.observeActiveEpisode("c2").first()!!.id)
        assertEquals(1, db.sleepEpisodeDao().observeByChild("c1").first().size)
        assertEquals(1, db.sleepEpisodeDao().observeByChild("c2").first().size)
        // Completar o episódio de uma criança com o id de outra não é possível: o id identifica um único episódio.
        assertNotNull(db.sleepEpisodeDao().getActive("c2"))
    }

    @Test fun activeEpisodeSurvivesClosingAndReopeningTheDatabaseFile() = runBlocking {
        val name = "sleep-persistence-test.db"
        context.deleteDatabase(name)
        try {
            var fileDb = NanaluDatabase.create(context, name)
            insertChild("c9", fileDb)
            val started = (RoomSleepEpisodeRepository(fileDb.sleepEpisodeDao(), nowMillis = { now }, newId = { "persist-1" })
                .start("c9", t0) as StartSleepResult.Started).episode
            fileDb.close()

            fileDb = NanaluDatabase.create(context, name)
            val recovered = RoomSleepEpisodeRepository(fileDb.sleepEpisodeDao()).observeActiveEpisode("c9").first()
            assertEquals(started, recovered)
            assertFalse(recovered == null)
            fileDb.close()
        } finally {
            context.deleteDatabase(name)
        }
    }
}
