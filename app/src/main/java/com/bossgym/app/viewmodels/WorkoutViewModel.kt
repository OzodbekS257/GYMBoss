package com.bossgym.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossgym.app.data.model.Workout
import com.bossgym.app.data.repository.WorkoutRepository
import java.time.LocalDate
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Состояние главного экрана «Тренировка».
 *
 * Экран рисует именно это состояние и ничего не вычисляет сам.
 */
data class WorkoutUiState(
    val isLoading: Boolean = true,
    val date: LocalDate = LocalDate.now(),
    val workout: Workout? = null,
    val errorMessage: String? = null
) {
    /** Упражнений в тренировке нет — показываем пустое состояние. */
    val isEmpty: Boolean get() = !isLoading && (workout?.exercises.isNullOrEmpty())
}

/** Одноразовое сообщение экрану: Snackbar с необязательной отменой. */
data class WorkoutMessage(
    val text: String,
    val actionLabel: String? = null,
    val action: (() -> Unit)? = null
)

/**
 * ViewModel главного экрана.
 *
 * Держит тренировку текущего дня, пересчитывает прогресс и выполняет все
 * действия пользователя через репозиторий. Работа с базой идёт в
 * [viewModelScope]: интерфейс не блокируется, а при повороте экрана
 * состояние не теряется.
 */
class WorkoutViewModel(private val repository: WorkoutRepository) : ViewModel() {

    private val today: LocalDate = LocalDate.now()

    private val _uiState = MutableStateFlow(WorkoutUiState(date = today))
    val uiState: StateFlow<WorkoutUiState> = _uiState.asStateFlow()

    /** Канал сообщений: Snackbar показывается один раз, а не после поворота. */
    private val messageChannel = Channel<WorkoutMessage>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    /** Идентификатор текущей тренировки — нужен окну добавления упражнения. */
    val workoutId: Long? get() = _uiState.value.workout?.id

    init {
        prepareWorkout()
        observeWorkout()
    }

    /** Заполняет справочник при первом запуске и заводит тренировку на сегодня. */
    private fun prepareWorkout() {
        viewModelScope.launch {
            runCatching {
                repository.ensureSeeded()
                repository.getOrCreateWorkout(today, DEFAULT_TITLE)
            }.onFailure { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error.readableMessage()) }
            }
        }
    }

    /** Подписка на тренировку: Room сам присылает обновления после изменений. */
    private fun observeWorkout() {
        viewModelScope.launch {
            repository.observeWorkout(today)
                .catch { error ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = error.readableMessage()) }
                }
                .collectLatest { workout ->
                    _uiState.update {
                        it.copy(
                            // Пока тренировка не создана, экран остаётся в
                            // состоянии загрузки, а не мигает пустым списком.
                            isLoading = workout == null,
                            workout = workout,
                            errorMessage = null
                        )
                    }
                }
        }
    }

    /**
     * Нажатие на строку упражнения: закрывает очередной подход.
     *
     * Когда закрыт последний подход, упражнение считается выполненным.
     */
    fun onExerciseClicked(workoutExerciseId: Long, exerciseName: String) {
        launchSafely {
            val completed = repository.completeNextSet(workoutExerciseId)
            if (!completed) {
                sendMessage(WorkoutMessage("«$exerciseName» — все подходы уже закрыты"))
                return@launchSafely
            }
            sendMessage(
                WorkoutMessage(
                    text = "Подход засчитан: $exerciseName",
                    actionLabel = "Отменить",
                    action = { undoLastSet(workoutExerciseId) }
                )
            )
        }
    }

    /** Нажатие на кружок слева: отметить упражнение выполненным целиком. */
    fun onExerciseCheckClicked(workoutExerciseId: Long, isCompletedNow: Boolean, exerciseName: String) {
        launchSafely {
            repository.setExerciseCompleted(workoutExerciseId, isCompleted = !isCompletedNow)
            val text = if (isCompletedNow) {
                "Отметка снята: $exerciseName"
            } else {
                "Упражнение выполнено: $exerciseName"
            }
            sendMessage(text)
        }
    }

    /** Отмена последнего засчитанного подхода. */
    private fun undoLastSet(workoutExerciseId: Long) {
        launchSafely { repository.undoLastSet(workoutExerciseId) }
    }

    /** Удаление упражнения из тренировки (после подтверждения в диалоге). */
    fun onExerciseDeleteConfirmed(workoutExerciseId: Long, exerciseName: String) {
        launchSafely {
            repository.removeExerciseFromWorkout(workoutExerciseId)
            sendMessage("Упражнение удалено: $exerciseName")
        }
    }

    /** Переименование тренировки с экрана (диалог «Название тренировки»). */
    fun onWorkoutRenamed(title: String) {
        val id = workoutId ?: return
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            sendMessage("Название не может быть пустым")
            return
        }
        launchSafely { repository.renameWorkout(id, trimmed) }
    }

    /** Общая обёртка: ошибка базы превращается в сообщение, а не в краш. */
    private fun launchSafely(block: suspend () -> Unit) {
        viewModelScope.launch {
            runCatching { block() }
                .onFailure { error -> sendMessage(error.readableMessage()) }
        }
    }

    private fun sendMessage(text: String) = sendMessage(WorkoutMessage(text))

    private fun sendMessage(message: WorkoutMessage) {
        messageChannel.trySend(message)
    }

    private fun Throwable.readableMessage(): String =
        "Не удалось выполнить операцию: ${message ?: this::class.java.simpleName}"

    private companion object {
        /** Название тренировки по умолчанию, пока пользователь его не задал. */
        const val DEFAULT_TITLE = "Тренировка дня"
    }
}
