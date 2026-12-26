package app.nanalu.presentation.content

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.nanalu.domain.age.AgeCalculator
import app.nanalu.domain.repository.ChildProfileRepository
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Idade da criança em meses completos, para destacar conteúdos da faixa etária. Null sem perfil. */
class ContentViewModel(
    profiles: ChildProfileRepository,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    val ageMonths: StateFlow<Int?> = profiles.observeProfile()
        .map { profile -> profile?.let { AgeCalculator.calculate(it.birthDate, LocalDate.now(clock))?.totalMonths } }
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
