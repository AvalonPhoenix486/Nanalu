package app.nanalu.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nanalu.data.local.NanaluDatabase
import app.nanalu.data.local.RoomStorageCleaner
import app.nanalu.data.repository.RoomChildProfileRepository
import app.nanalu.domain.repository.DeleteProfileResult
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exige aparelho ou emulador. Verifica, com o SQLite real do Android, que secure_delete está ativo
 * na conexão de escrita e que o texto removido não permanece no banco nem no WAL. Não prova
 * eliminação física em memória flash.
 */
@RunWith(AndroidJUnit4::class)
class StorageCleanupInstrumentedTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "cleanup-instrumented.db"
    private lateinit var db: NanaluDatabase

    @Before fun setUp() {
        context.deleteDatabase(name)
        db = NanaluDatabase.create(context, name)
    }

    @After fun tearDown() {
        db.close()
        context.deleteDatabase(name)
    }

    private fun contains(file: File) = file.exists() && String(file.readBytes(), Charsets.ISO_8859_1).contains(SENTINEL)

    @Test fun secureDeleteIsOnAndDeletedNameIsGone() = runBlocking {
        // A transação fixa a conexão de escrita usada pelo callback, sem consultar outra conexão do pool WAL.
        val secure = db.openHelper.writableDatabase.run {
            beginTransaction()
            try {
                query("PRAGMA secure_delete").use { it.moveToFirst(); it.getInt(0) }
                    .also { setTransactionSuccessful() }
            } finally {
                endTransaction()
            }
        }
        assertEquals(1, secure)

        val cleaner = RoomStorageCleaner(db)
        val repo = RoomChildProfileRepository(db.childProfileDao(), cleanup = { cleaner.purgeAfterDeletion() })
        repo.create(SENTINEL, LocalDate.of(2026, 8, 15))
        val id = repo.observeProfile().first()!!.id
        val dbFile = context.getDatabasePath(name)
        val wal = File(dbFile.path + "-wal")
        assertTrue(contains(dbFile) || contains(wal))

        assertEquals(DeleteProfileResult.DELETED, repo.delete(id))

        assertFalse(contains(dbFile))
        assertFalse(contains(wal))
        assertTrue(!wal.exists() || wal.length() == 0L)
    }

    private companion object {
        const val SENTINEL = "SentinelaNomeXyz987"
    }
}
