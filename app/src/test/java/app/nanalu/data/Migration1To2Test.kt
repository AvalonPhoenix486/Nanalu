package app.nanalu.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.nanalu.data.local.NanaluDatabase
import app.nanalu.data.local.entity.SleepEpisodeEntity
import app.nanalu.domain.model.SleepClassification
import app.nanalu.domain.model.SleepEntryMode
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.model.SleepSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Cria um banco na versão 1 e o abre com o Room v2 e a migração real.
 *
 * O DDL da v1 foi escrito à mão a partir das entidades da v1 (ChildProfileEntity e SleepEpisodeEntity, sem
 * alterações de esquema até a v2). O schema da v1 nunca foi exportado pelo Room (a opção de exportação estava
 * incorreta), então este DDL NÃO é equivalente comprovado a um arquivo gerado pelo Room. Conferência manual:
 * - child_profile: id TEXT PK NOT NULL; name TEXT; birthDateEpochDay, createdAtEpochMs, updatedAtEpochMs INTEGER NOT NULL.
 * - sleep_episode: id TEXT PK; childId TEXT NOT NULL; startedAtEpochMs INTEGER NOT NULL; endedAtEpochMs INTEGER;
 *   wakeConfirmedAtEnd INTEGER (Boolean?); status, classification, source TEXT NOT NULL; createdAtEpochMs,
 *   updatedAtEpochMs INTEGER NOT NULL.
 * - Chave estrangeira childId -> child_profile(id) ON DELETE CASCADE.
 * - Índice index_sleep_episode_childId_startedAtEpochMs em (childId, startedAtEpochMs).
 * Ao abrir, o Room valida o esquema final (colunas, chave estrangeira e índices) contra as entidades v2; uma
 * divergência relevante no DDL da v1 que sobrevivesse à migração faria o teste falhar.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class Migration1To2Test {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "migration-test.db"

    @After fun tearDown() {
        context.deleteDatabase(name)
    }

    private fun createV1Database() {
        context.deleteDatabase(name)
        val helper = object : SQLiteOpenHelper(context, name, null, 1) {
            override fun onCreate(db: SQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `child_profile` (`id` TEXT NOT NULL, `name` TEXT, " +
                        "`birthDateEpochDay` INTEGER NOT NULL, `createdAtEpochMs` INTEGER NOT NULL, " +
                        "`updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sleep_episode` (`id` TEXT NOT NULL, `childId` TEXT NOT NULL, " +
                        "`startedAtEpochMs` INTEGER NOT NULL, `endedAtEpochMs` INTEGER, `wakeConfirmedAtEnd` INTEGER, " +
                        "`status` TEXT NOT NULL, `classification` TEXT NOT NULL, `source` TEXT NOT NULL, " +
                        "`createdAtEpochMs` INTEGER NOT NULL, `updatedAtEpochMs` INTEGER NOT NULL, PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`childId`) REFERENCES `child_profile`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sleep_episode_childId_startedAtEpochMs` " +
                        "ON `sleep_episode` (`childId`, `startedAtEpochMs`)",
                )
            }

            override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        helper.writableDatabase.use { db ->
            db.execSQL("INSERT INTO child_profile VALUES ('c1', 'Luna', 20680, 1000, 1000)")
            db.execSQL("INSERT INTO sleep_episode VALUES ('e1','c1',5000,9000,1,'COMPLETED','DAYTIME','MANUAL',5000,9000)")
            db.execSQL("INSERT INTO sleep_episode VALUES ('e2','c1',20000,NULL,NULL,'ACTIVE','UNCLASSIFIED','MANUAL',20000,20000)")
        }
        helper.close()
    }

    @Test fun existingRowsArePreservedAndReceiveLiveEntryMode() = runBlocking {
        createV1Database()
        val db = NanaluDatabase.create(context, name)
        try {
            val profile = db.childProfileDao().observeFirst().first()
            assertNotNull(profile)
            assertEquals("Luna", profile!!.name)
            assertEquals(20680L, profile.birthDateEpochDay)

            val episodes = db.sleepEpisodeDao().observeByChild("c1").first().associateBy { it.id }
            assertEquals(2, episodes.size)
            val e1 = episodes.getValue("e1")
            assertEquals(5000L, e1.startedAtEpochMs)
            assertEquals(9000L, e1.endedAtEpochMs)
            assertEquals(true, e1.wakeConfirmedAtEnd)
            assertEquals(SleepEpisodeStatus.COMPLETED, e1.status)
            assertEquals(SleepClassification.DAYTIME, e1.classification)
            assertEquals(SleepSource.MANUAL, e1.source)
            assertEquals(SleepEntryMode.LIVE, e1.entryMode)
            val e2 = episodes.getValue("e2")
            assertNull(e2.endedAtEpochMs)
            assertNull(e2.wakeConfirmedAtEnd)
            assertEquals(SleepEntryMode.LIVE, e2.entryMode)
        } finally {
            db.close()
        }
    }

    @Test fun migratedColumnIsNotNullWithLiveDefault() = runBlocking {
        createV1Database()
        val db = NanaluDatabase.create(context, name)
        try {
            val (notNull, default) = db.openHelper.writableDatabase.query("PRAGMA table_info(sleep_episode)").use { c ->
                var result: Pair<Int, String?>? = null
                while (c.moveToNext()) {
                    if (c.getString(c.getColumnIndexOrThrow("name")) == "entryMode") {
                        result = c.getInt(c.getColumnIndexOrThrow("notnull")) to c.getString(c.getColumnIndexOrThrow("dflt_value"))
                    }
                }
                requireNotNull(result)
            }
            assertEquals(1, notNull)
            assertEquals("'LIVE'", default)
        } finally {
            db.close()
        }
    }

    @Test fun newRowsKeepTheirEntryModeAndCascadeStillWorks() = runBlocking {
        createV1Database()
        val db = NanaluDatabase.create(context, name)
        try {
            db.sleepEpisodeDao().insert(
                SleepEpisodeEntity(
                    id = "e3", childId = "c1", startedAtEpochMs = 30_000L, endedAtEpochMs = 40_000L,
                    wakeConfirmedAtEnd = false, status = SleepEpisodeStatus.COMPLETED,
                    classification = SleepClassification.NIGHTTIME, source = SleepSource.MANUAL,
                    entryMode = SleepEntryMode.RETROACTIVE, createdAtEpochMs = 50_000L, updatedAtEpochMs = 50_000L,
                ),
            )
            val e3 = db.sleepEpisodeDao().observeByChild("c1").first().first { it.id == "e3" }
            assertEquals(SleepEntryMode.RETROACTIVE, e3.entryMode)

            db.childProfileDao().deleteById("c1")
            assertEquals(0, db.sleepEpisodeDao().observeByChild("c1").first().size)
        } finally {
            db.close()
        }
    }
}
