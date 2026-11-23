package com.bossgym.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossgym.app.data.model.Exercise
import com.bossgym.app.data.repository.WorkoutRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Один подход в форме редактирования: значения хранятся строками — так, как их вводит пользователь. */
data class SetInput(val weight: String, val reps: String)

/** Состояние экрана «Новое упражнение» / «Изменить упражнение». */
data class NewExerciseUiState(
    val isLoading: Boolean = true,
    val isEditMode: Boolean = false,
    val catalog: List<Exercise> = emptyList(),
    val selectedExercise: Exercise? = null,
    val restSeconds: Int = 90,
    val note: String = "",
    val sets: List<SetInput> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val isSaved: Boolean = false
)

/**
 * ViewModel полноценной формы упражнения: выбор из справочника, время
 * отдыха, заметка и редактируемая таблица подходов (вес × повторения).
 *
 * Используется и для создания нового упражнения в тренировке, и для
 * редактирования уже добавленного — режим определяется наличием
 * [workoutExerciseId].
 */
class NewExerciseViewModel(private val repository: WorkoutRepository) : ViewModel() {

    private var workoutId: Long = 0
    private var workoutExerciseId: Long? = null

    private val _uiState = MutableStateFlow(NewExerciseUiState())
    val uiState: StateFlow<NewExerciseUiState> = _uiState.asStateFlow()

    /**
     * Готовит экран.
     *
     * @param preselectedExerciseId упражнение, выбранное в справочнике перед переходом сюда.
     * @param editWorkoutExerciseId `null` — создание нового упражнения, иначе — редактирование.
     */
    fun start(workoutId: Long, preselectedExerciseId: Long?, editWorkoutExerciseId: Long?) {
        this.workoutId = workoutId
        this.workoutExerciseId = editWorkoutExerciseId
        viewModelScope.launch {
            val catalog = repository.observeCatalog().first()
            if (editWorkoutExerciseId != null) {
                val details = repository.getWorkoutExerciseDetails(editWorkoutExerciseId)
                val exercise = catalog.find { it.id == details?.exerciseId }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isEditMode = true,
                        catalog = catalog,
                        selectedExercise = exercise,
                        restSeconds = details?.restSeconds ?: 90,
                        note = details?.note.orEmpty(),
                        sets = details?.sets?.map { s ->
                            SetInput(weight = formatInput(s.weight), reps = s.reps.toString())
                        } ?: listOf(SetInput("", "10"))
                    )
                }
            } else {
                val preselected = catalog.find { it.id == preselectedExerciseId }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isEditMode = false,
                        catalog = catalog,
                        selectedExercise = preselected,
                        sets = defaultSets(preselected)
                    )
                }
            }
        }
    }

    private fun defaultSets(exercise: Exercise?): List<SetInput> {
        val count = exercise?.defaultSets ?: 3
        val reps = exercise?.defaultReps ?: 10
        return List(count) { SetInput(weight = "", reps = reps.toString()) }
    }

    fun onExerciseSelected(exercise: Exercise) {
        _uiState.update { state ->
            // Пересобирать подходы имеет смысл только пока пользователь ничего не ввёл.
            val shouldReset = state.sets.all { it.weight.isBlank() }
            state.copy(
                selectedExercise = exercise,
                sets = if (shouldReset) defaultSets(exercise) else state.sets
            )
        }
    }

    fun onRestSecondsSelected(seconds: Int) {
        _uiState.update { it.copy(restSeconds = seconds) }
    }

    fun onNoteChanged(note: String) {
        _uiState.update { it.copy(note = note) }
    }

    fun onSetWeightChanged(index: Int, weight: String) {
        updateSet(index) { it.copy(weight = weight) }
    }

    fun onSetRepsChanged(index: Int, reps: String) {
        updateSet(index) { it.copy(reps = reps) }
    }

    private fun updateSet(index: Int, transform: (SetInput) -> SetInput) {
        _uiState.update { state ->
            val sets = state.sets.toMutableList()
            if (index in sets.indices) sets[index] = transform(sets[index])
            state.copy(sets = sets)
        }
    }

    /** Добавляет подход с теми же значениями, что и последний — обычно их не нужно менять. */
    fun onAddSet() {
        _uiState.update { state ->
            val last = state.sets.lastOrNull()
            state.copy(sets = state.sets + (last ?: SetInput("", "10")))
        }
    }

    fun onRemoveSet(index: Int) {
        _uiState.update { state ->
            if (state.sets.size <= 1) return@update state
            state.copy(sets = state.sets.filterIndexed { i, _ -> i != index })
        }
    }

    /** Проверяет форму и сохраняет упражнение. */
    fun onSaveClicked() {
        val state = _uiState.value
        val exercise = state.selectedExercise
        if (exercise == null) {
            _uiState.update { it.copy(errorMessage = ERROR_PICK_EXERCISE) }
            return
        }
        if (state.sets.isEmpty()) {
            _uiState.update { it.copy(errorMessage = ERROR_EMPTY_SETS) }
            return
        }
        val parsedSets = mutableListOf<Pair<Double, Int>>()
        for (set in state.sets) {
            val weight = set.weight.replace(',', '.').trim().ifEmpty { "0" }.toDoubleOrNull()
            val reps = set.reps.trim().toIntOrNull()
            if (weight == null || weight < 0) {
                _uiState.update { it.copy(errorMessage = ERROR_WEIGHT) }
                return
            }
            if (reps == null || reps <= 0) {
                _uiState.update { it.copy(errorMessage = ERROR_REPS) }
                return
            }
            parsedSets += weight to reps
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                repository.saveExerciseConfiguration(
                    workoutId = workoutId,
                    workoutExerciseId = workoutExerciseId,
                    exercise = exercise,
                    restSeconds = state.restSeconds,
                    note = state.note,
                    sets = parsedSets
                )
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = "Не удалось сохранить: ${error.message ?: ""}")
                }
            }
        }
    }

    fun onErrorShown() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun formatInput(value: Double): String =
        if (value == 0.0) "" else if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    companion object {
        const val ERROR_PICK_EXERCISE = "pick_exercise"
        const val ERROR_EMPTY_SETS = "empty_sets"
        const val ERROR_WEIGHT = "weight"
        const val ERROR_REPS = "reps"

        /** Пресеты времени отдыха, как на экране таймера. */
        val REST_PRESETS = listOf(30, 60, 90, 120)
    }
}
