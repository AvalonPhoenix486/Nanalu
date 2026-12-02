package app.nanalu.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import app.nanalu.data.local.entity.SleepEpisodeEntity
import app.nanalu.domain.model.SleepEpisodeStatus
import app.nanalu.domain.sleep.SleepEpisodeRules
import java.time.Instant
import kotlinx.coroutines.flow.Flow

enum class StartOutcome { STARTED, ALREADY_ACTIVE, CHILD_NOT_FOUND }

enum class CompleteOutcome { COMPLETED, NOT_FOUND, NOT_ACTIVE, INVALID_END }

@Dao
abstract class SleepEpisodeDao {
    @Insert
    abstract suspend fun insert(episode: SleepEpisodeEntity)

    @Query("SELECT * FROM sleep_episode WHERE childId = :childId ORDER BY startedAtEpochMs DESC")
    abstract fun observeByChild(childId: String): Flow<List<SleepEpisodeEntity>>

    @Query("DELETE FROM sleep_episode WHERE id = :id")
    abstract suspend fun deleteById(id: String)

    @Query("SELECT * FROM sleep_episode WHERE childId = :childId AND status = 'ACTIVE' LIMIT 1")
    abstract fun observeActive(childId: String): Flow<SleepEpisodeEntity?>

    @Query("SELECT * FROM sleep_episode WHERE childId = :childId AND status = 'ACTIVE' LIMIT 1")
    abstract suspend fun getActive(childId: String): SleepEpisodeEntity?

    @Query("SELECT * FROM sleep_episode WHERE id = :id")
    abstract suspend fun getById(id: String): SleepEpisodeEntity?

    @Query("SELECT COUNT(*) FROM child_profile WHERE id = :id")
    abstract suspend fun childExists(id: String): Int

    /** Não toca em source, entryMode, classification, startedAt nem createdAt. */
    @Query(
        "UPDATE sleep_episode SET endedAtEpochMs = :endedAt, wakeConfirmedAtEnd = :wake, " +
            "status = 'COMPLETED', updatedAtEpochMs = :updatedAt WHERE id = :id AND status = 'ACTIVE'",
    )
    abstract suspend fun markCompleted(id: String, endedAt: Long, wake: Boolean?, updatedAt: Long): Int

    /**
     * Verificação e inserção na mesma transação: o SQLite serializa transações de escrita, então nunca existem
     * dois episódios ativos para a mesma criança. (O esquema não tem índice único parcial; a garantia é desta
     * transação, único ponto de criação de episódios ativos.)
     */
    @Transaction
    open suspend fun startIfNoActive(episode: SleepEpisodeEntity): StartOutcome {
        if (childExists(episode.childId) == 0) return StartOutcome.CHILD_NOT_FOUND
        if (getActive(episode.childId) != null) return StartOutcome.ALREADY_ACTIVE
        insert(episode)
        return StartOutcome.STARTED
    }

    @Transaction
    open suspend fun completeActive(id: String, endedAtEpochMs: Long, wake: Boolean?, updatedAtEpochMs: Long): CompleteOutcome {
        val episode = getById(id) ?: return CompleteOutcome.NOT_FOUND
        if (episode.status != SleepEpisodeStatus.ACTIVE) return CompleteOutcome.NOT_ACTIVE
        val valid = SleepEpisodeRules.isEndAfterStart(
            Instant.ofEpochMilli(episode.startedAtEpochMs),
            Instant.ofEpochMilli(endedAtEpochMs),
        )
        if (!valid) return CompleteOutcome.INVALID_END
        return if (markCompleted(id, endedAtEpochMs, wake, updatedAtEpochMs) > 0) CompleteOutcome.COMPLETED else CompleteOutcome.NOT_ACTIVE
    }
}
