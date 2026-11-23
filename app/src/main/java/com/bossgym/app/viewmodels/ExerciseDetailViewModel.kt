package com.bossgym.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossgym.app.data.model.ExerciseSet
import com.bossgym.app.data.model.WorkoutExercise
import com.bossgym.app.data.repository.WorkoutRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Состояние круглого таймера отдыха между подходами. */
data class TimerState(
    val totalSeconds: Int = 90,
    val secondsLeft: Int = 90,
    val isRunning: Boolean = false
) {
    val progressPercent: Int
        get() = if (totalSeconds == 0) 0 else (secondsLeft * 100) / totalSeconds
}

/** Состояние экрана «Упражнение». */
data class ExerciseDetailUiState(
    val isLoading: Boolean = true,
    val workoutExercise: WorkoutExercise? = null,
    val bestWeight: Double? = null,
    val timer: TimerState = TimerState(),
    val isDeleted: Boolean = false
)

/**
 * ViewModel экрана 3 — «Упражнение».
 *
 * Показывает подходы конкретного упражнения тренировки вместе с личным
 * рекордом и держит круговой таймер отдыха — изюминку проекта (неделя 7–8):
 * обратный отсчёт переживает поворот экрана, потому что живёт в
 * [viewModelScope], а не в `CountDownTimer` фрагмента.
 */
class ExerciseDetailViewModel(private val repository: WorkoutRepository) : ViewModel() {

    private var workoutExerciseId: Long = 0

    private val _timer = MutableStateFlow(TimerState())
    private var timerJob: Job? = null

    private val _isDeleted = MutableStateFlow(false)

    private val messageChannel = Channel<String>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<ExerciseDetailUiState> by lazy {
        combine(
            repository.observeWorkoutExercise(workoutExerciseId),
            bestWeightFlow(),
            _timer,
            _isDeleted
        ) { exercise, best, timer, deleted ->
            ExerciseDetailUiState(
                isLoading = false,
                workoutExercise = exercise,
                bestWeight = best,
                timer = timer,
                isDeleted = deleted
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ExerciseDetailUiState())
    }

    private var lastKnownBest: Double? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun bestWeightFlow() = repository.observeWorkoutExercise(workoutExerciseId)
        .flatMapLatest { exercise ->
            if (exercise == null) flowOf(null) else repository.observeBestWeight(exercise.exerciseId)
        }

    fun start(workoutExerciseId: Long) {
        this.workoutExerciseId = workoutExerciseId
        viewModelScope.launch {
            val details = repository.getWorkoutExerciseDetails(workoutExerciseId)
            val rest = details?.restSeconds ?: 90
            _timer.value = TimerState(totalSeconds = rest, secondsLeft = rest)
        }
        // Отслеживаем рост рекорда, чтобы поздравить пользователя (неделя 8).
        viewModelScope.launch {
            bestWeightFlow().collect { best ->
                if (best != null && lastKnownBest != null && best > (lastKnownBest ?: 0.0)) {
                    messageChannel.trySend("Новый личный рекорд: ${formatWeight(best)} кг!")
                }
                lastKnownBest = best
            }
        }
    }

    /** Отмечает подход выполненным или снимает отметку — тап по строке таблицы. */
    fun onSetToggled(set: ExerciseSet) {
        viewModelScope.launch {
            repository.setDone(set.id, !set.isDone)
            if (!set.isDone) {
                // Подход только что закрыт — самое время отдохнуть.
                resetTimer()
                startTimer()
            }
        }
    }

    fun onStartPauseClicked() {
        if (_timer.value.isRunning) pauseTimer() else startTimer()
    }

    fun onResetClicked() {
        resetTimer()
    }

    private fun startTimer() {
        if (_timer.value.secondsLeft <= 0) resetTimer()
        _timer.update { it.copy(isRunning = true) }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_timer.value.secondsLeft > 0 && _timer.value.isRunning) {
                delay(1_000)
                _timer.update { it.copy(secondsLeft = (it.secondsLeft - 1).coerceAtLeast(0)) }
            }
            if (_timer.value.secondsLeft == 0) {
                _timer.update { it.copy(isRunning = false) }
                messageChannel.trySend(TIMER_FINISHED)
            }
        }
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        _timer.update { it.copy(isRunning = false) }
    }

    private fun resetTimer() {
        timerJob?.cancel()
        _timer.update { it.copy(secondsLeft = it.totalSeconds, isRunning = false) }
    }

    fun onDeleteConfirmed() {
        viewModelScope.launch {
            repository.removeExerciseFromWorkout(workoutExerciseId)
            _isDeleted.value = true
        }
    }

    private fun formatWeight(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    companion object {
        /** Специальное значение сообщения: экран проигрывает звук окончания отдыха. */
        const val TIMER_FINISHED = "__timer_finished__"
    }
}
