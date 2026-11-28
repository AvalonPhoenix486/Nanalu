package app.nanalu.domain.repository

import app.nanalu.domain.model.ChildProfile
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

enum class CreateProfileResult { CREATED, ALREADY_EXISTS }

enum class DeleteProfileResult { DELETED, NOT_FOUND }

/** Falhas de armazenamento são propagadas como exceção; resultados esperados são valores. */
interface ChildProfileRepository {
    /** Emite o perfil cadastrado, ou null quando não há nenhum. */
    fun observeProfile(): Flow<ChildProfile?>

    /** O MVP acompanha uma única criança: não cria se já existir um perfil. */
    suspend fun create(name: String?, birthDate: LocalDate): CreateProfileResult

    /** Retorna false se o perfil não existe. Preserva createdAt. */
    suspend fun update(id: String, name: String?, birthDate: LocalDate): Boolean

    /**
     * Remove o perfil e, por cascata, seus episódios. NOT_FOUND quando nenhum perfil foi removido.
     * A limpeza complementar do armazenamento é best-effort e não altera o resultado.
     */
    suspend fun delete(id: String): DeleteProfileResult
}
