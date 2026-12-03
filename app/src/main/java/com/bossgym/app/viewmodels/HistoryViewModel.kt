package com.bossgym.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossgym.app.data.model.Workout
import com.bossgym.app.data.repository.WorkoutRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Состояние экрана «История тренировок». */
data class HistoryUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val workouts: List<Workout> = emptyList()
)

/**
 * ViewModel экрана «История тренировок» (неделя 11).
 *
 * Демонстрирует поиск по уже сохранённым данным: список тренировок,
 * отфильтрованный по названию без учёта регистра, — той же природы,
 * что и поиск по каталогу упражнений на экране добавления.
 */
class HistoryViewModel(repository: WorkoutRepository) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<HistoryUiState> = combine(repository.observeAllWorkouts(), query) { workouts, q ->
        val filtered = if (q.isBlank()) {
            workouts
        } else {
            workouts.filter { it.title.contains(q, ignoreCase = true) }
        }
        HistoryUiState(
            isLoading = false,
            query = q,
            workouts = filtered.sortedByDescending { it.date }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), HistoryUiState())

    fun onQueryChanged(text: String) {
        query.value = text
    }
}
