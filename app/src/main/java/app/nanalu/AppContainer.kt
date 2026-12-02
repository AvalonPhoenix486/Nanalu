package app.nanalu

import android.content.Context
import app.nanalu.data.local.NanaluDatabase
import app.nanalu.data.local.RoomStorageCleaner
import app.nanalu.data.repository.RoomChildProfileRepository
import app.nanalu.data.repository.RoomSleepEpisodeRepository
import app.nanalu.domain.repository.ChildProfileRepository
import app.nanalu.domain.repository.SleepEpisodeRepository

/** Injeção manual de dependências: suficiente para o MVP (sem framework de DI). */
class AppContainer(context: Context) {
    private val database: NanaluDatabase by lazy { NanaluDatabase.create(context) }

    val childProfileRepository: ChildProfileRepository by lazy {
        val cleaner = RoomStorageCleaner(database)
        RoomChildProfileRepository(database.childProfileDao(), cleanup = { cleaner.purgeAfterDeletion() })
    }

    val sleepEpisodeRepository: SleepEpisodeRepository by lazy {
        RoomSleepEpisodeRepository(database.sleepEpisodeDao())
    }
}
