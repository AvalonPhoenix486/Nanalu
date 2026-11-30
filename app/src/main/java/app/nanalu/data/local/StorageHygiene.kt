package app.nanalu.data.local

import android.util.Log
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAG = "NanaluStorage"

/**
 * secure_delete: o SQLite zera o conteúdo removido ou sobrescrito nas páginas do banco, inclusive páginas
 * liberadas. A configuração vale por conexão. A transação mantém a operação na conexão de escrita do Room,
 * evitando que o PRAGMA seja executado em uma conexão de leitura do pool WAL.
 * Falha aqui não pode impedir a abertura do banco; é registrada sem dados pessoais.
 */
internal fun enableSecureDelete(db: SupportSQLiteDatabase) {
    try {
        db.beginTransaction()
        try {
            db.query("PRAGMA secure_delete = ON").use { it.moveToFirst() }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    } catch (e: Exception) {
        Log.w(TAG, "secure_delete não pôde ser ativado: ${e.javaClass.simpleName}")
    }
}

internal object StorageHardeningCallback : RoomDatabase.Callback() {
    override fun onOpen(db: SupportSQLiteDatabase) = enableSecureDelete(db)
}

/**
 * Limpeza complementar após a exclusão lógica. Usa a mesma conexão do Room (o banco permanece aberto):
 * nenhum arquivo é fechado, trocado ou apagado. `wal_checkpoint(TRUNCATE)` incorpora o WAL ao arquivo
 * principal e o trunca, descartando cópias antigas de páginas. Não executa VACUUM (ver SECURITY_SPEC §23).
 *
 * Nunca lança: retorna true se o checkpoint concluiu, false se foi bloqueado ou falhou.
 * Não garante eliminação física irrecuperável em memória flash.
 */
class RoomStorageCleaner(
    private val database: RoomDatabase,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val retryDelayMs: Long = 200L,
    private val log: (String) -> Unit = { Log.w(TAG, it) },
) {
    suspend fun purgeAfterDeletion(): Boolean = withContext(dispatcher) {
        try {
            val sqlite = database.openHelper.writableDatabase
            repeat(MAX_ATTEMPTS) { attempt ->
                // Resultado: (busy, páginas no log, páginas copiadas). busy = 0 indica conclusão.
                val busy = sqlite.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
                    if (c.moveToFirst()) c.getInt(0) else 0
                }
                if (busy == 0) return@withContext true
                if (attempt < MAX_ATTEMPTS - 1) delay(retryDelayMs)
            }
            log("Limpeza pós-exclusão incompleta: checkpoint bloqueado")
            false
        } catch (e: Exception) {
            log("Limpeza pós-exclusão falhou: ${e.javaClass.simpleName}")
            false
        }
    }

    private companion object {
        const val MAX_ATTEMPTS = 2
    }
}
