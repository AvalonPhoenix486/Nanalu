package app.nanalu.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nanalu.data.local.NanaluDatabase
import app.nanalu.data.local.entity.ChildProfileEntity
import app.nanalu.data.repository.RoomSleepEpisodeRepository
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.WakeConfirmation
import app.nanalu.domain.repository.CompleteSleepResult
import app.nanalu.domain.repository.StartSleepResult
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exige aparelho ou emulador. Fecha e reabre o banco em arquivo (SQLite real do Android): simula o
 * ciclo "fechar e reabrir o aplicativo" no nível do armazenamento. Não simula morte do processo.
 */
@RunWith(AndroidJUnit4::class)
class SleepEpisodePersistenceInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "sleep-persistence-instrumented.db"
    private val start = Instant.parse("2026-11-27T22:30:00Z")

    @Before fun setUp() {
        context.deleteDatabase(name)
    }

    @After fun tearDown() {
        context.deleteDatabase(name)
    }

    @Test fun activeEpisodeIsFoundAfterReopeningAndCanBeCompleted() = runBlocking {
        var db = NanaluDatabase.create(context, name)
        db.childProfileDao().insert(ChildProfileEntity("c1", null, 20_000L, 1L, 1L))
        val started = RoomSleepEpisodeRepository(db.sleepEpisodeDao()).start("c1", start)
        assertTrue(started is StartSleepResult.Started)
        db.close()

        db = NanaluDatabase.create(context, name)
        val repo = RoomSleepEpisodeRepository(db.sleepEpisodeDao())
        val active = repo.observeActiveEpisode("c1").first()
        assertNotNull(active)
        assertEquals(SleepEpisodeStatus.ACTIVE, active!!.status)
        assertEquals(start, active.startedAt)

        val end = start.plus(Duration.ofMinutes(75))
        val done = (repo.complete(active.id, end, WakeConfirmation.UNKNOWN) as CompleteSleepResult.Completed).episode
        assertEquals(Duration.ofMinutes(75), done.duration)
        assertEquals(null, done.wakeConfirmedAtEnd)
        db.close()
    }
}
