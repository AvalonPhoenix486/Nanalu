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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Banco em arquivo, SQLite nativo do host via Robolectric. Valida a lógica de limpeza (secure_delete +
 * checkpoint TRUNCATE) e a ausência do texto removido nos arquivos. Não valida o SQLite de um aparelho
 * real nem armazenamento flash: isso fica com o teste instrumentado equivalente.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class StorageCleanupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "cleanup-test.db"
    private lateinit var db: NanaluDatabase

    @Before fun setUp() {
        context.deleteDatabase(name)
        db = NanaluDatabase.create(context, name)
    }

    @After fun tearDown() {
        db.close()
        context.deleteDatabase(name)
    }

    private fun containsSentinel(file: File) =
        file.exists() && String(file.readBytes(), Charsets.ISO_8859_1).contains(SENTINEL)

    private fun dbFile() = context.getDatabasePath(name)
    private fun walFile() = File(dbFile().path + "-wal")

    @Test fun secureDeleteIsEnabledWhenDatabaseOpens() {
        val value = db.openHelper.writableDatabase.run {
            beginTransaction()
            try {
                query("PRAGMA secure_delete").use {
                    it.moveToFirst()
                    it.getInt(0)
                }.also { setTransactionSuccessful() }
            } finally {
                endTransaction()
            }
        }
        assertEquals(1, value)
    }

    @Test fun deletedNameLeavesNoTraceInDatabaseOrWalAndWalIsTruncated() = runBlocking {
        val cleaner = RoomStorageCleaner(db)
        val repo = RoomChildProfileRepository(db.childProfileDao(), cleanup = { cleaner.purgeAfterDeletion() })
        repo.create(SENTINEL, LocalDate.of(2026, 8, 15))
        val id = repo.observeProfile().first()!!.id

        // Sanidade: antes da exclusão o texto está em algum dos arquivos, então o teste consegue detectá-lo.
        assertTrue(containsSentinel(dbFile()) || containsSentinel(walFile()))

        assertEquals(DeleteProfileResult.DELETED, repo.delete(id))

        assertNull(repo.observeProfile().first())
        assertFalse(containsSentinel(dbFile()))
        assertFalse(containsSentinel(walFile()))
        assertTrue(!walFile().exists() || walFile().length() == 0L)
    }

    @Test fun purgeCompletesAndDoesNotCloseTheDatabase() = runBlocking {
        assertTrue(RoomStorageCleaner(db).purgeAfterDeletion())
        assertTrue(db.isOpen)
        // Continua utilizável depois da limpeza.
        assertEquals(0, db.childProfileDao().count())
    }

    private companion object {
        const val SENTINEL = "SentinelaNomeXyz987"
    }
}
