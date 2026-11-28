package app.nanalu.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import app.nanalu.data.local.dao.ChildProfileDao
import app.nanalu.data.local.dao.SleepEpisodeDao
import app.nanalu.data.local.entity.ChildProfileEntity
import app.nanalu.data.local.entity.SleepEpisodeEntity

@Database(
    entities = [ChildProfileEntity::class, SleepEpisodeEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class NanaluDatabase : RoomDatabase() {
    abstract fun childProfileDao(): ChildProfileDao
    abstract fun sleepEpisodeDao(): SleepEpisodeDao

    companion object {
        const val NAME = "nanalu.db"

        /**
         * Banco no armazenamento privado do app. Nunca usar destrutive migration: dados não podem sumir.
         * O nome é parametrizável apenas para testes.
         */
        fun create(context: Context, name: String = NAME): NanaluDatabase =
            Room.databaseBuilder(context.applicationContext, NanaluDatabase::class.java, name)
                .addMigrations(MIGRATION_1_2)
                .addCallback(StorageHardeningCallback)
                .build()
    }
}
