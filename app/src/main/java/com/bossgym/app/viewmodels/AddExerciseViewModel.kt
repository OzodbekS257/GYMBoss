package com.bossgym.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossgym.app.data.model.Exercise
import com.bossgym.app.data.repository.WorkoutRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Строка списка выбора упражнения. */
data class CatalogItem(
    val exercise: Exercise,
    /** Упражнение уже добавлено в текущую тренировку — повторно не добавляем. */
    val isAlreadyAdded: Boolean
)

/**
 * ViewModel окна «Добавить упражнение».
 *
 * Показывает справочник, фильтрует его по строке поиска и группе мышц
 * и добавляет выбранное упражнение в тренировку.
 */
class AddExerciseViewModel(private val repository: WorkoutRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val selectedGroup = MutableStateFlow<String?>(null)
    private val workoutId = MutableStateFlow<Long?>(null)

    /** Упражнения, уже добавленные в текущую тренировку. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val addedExerciseIds: Flow<Set<Long>> = workoutId.flatMapLatest { id ->
        if (id == null) {
            flowOf(emptySet())
        } else {
            repository.observeExerciseIdsInWorkout(id).map { it.toSet() }
        }
    }

    /** Названия групп мышц для чипов фильтра. */
    val muscleGroups: StateFlow<List<String>> = repository.observeCatalog()
        .map { catalog -> catalog.map { it.muscleGroupName }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Справочник после применения поиска и фильтра по группе мышц. */
    val items: StateFlow<List<CatalogItem>> = combine(
        repository.observeCatalog(),
        query,
        selectedGroup,
        addedExerciseIds
    ) { catalog, text, group, addedIds ->
        catalog
            .filter { exercise ->
                val matchesText = text.isBlank() ||
                    exercise.name.contains(text.trim(), ignoreCase = true)
                val matchesGroup = group == null || exercise.muscleGroupName == group
                matchesText && matchesGroup
            }
            .map { CatalogItem(exercise = it, isAlreadyAdded = it.id in addedIds) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /** Экран сообщает, в какую тренировку добавлять упражнения. */
    fun setWorkoutId(id: Long) {
        workoutId.value = id
    }

    fun onQueryChanged(text: String) {
        query.value = text
    }

    /** `null` — фильтр по группе мышц снят. */
    fun onGroupSelected(group: String?) {
        selectedGroup.value = group
    }

    /** Добавляет упражнение в тренировку. Ошибку разбирает вызывающий экран. */
    suspend fun addExercise(exercise: Exercise): Result<Unit> {
        val id = workoutId.value
            ?: return Result.failure(IllegalStateException("Тренировка ещё не создана"))
        return runCatching { repository.addExerciseToWorkout(id, exercise) }.map { }
    }

    private companion object {
        /** Сколько держать подписку на базу после ухода с экрана. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
