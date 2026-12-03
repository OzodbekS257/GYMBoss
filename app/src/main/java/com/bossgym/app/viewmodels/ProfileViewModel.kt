package com.bossgym.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossgym.app.data.model.Workout
import com.bossgym.app.data.repository.WorkoutRepository
import com.bossgym.app.data.settings.AppTheme
import com.bossgym.app.data.settings.SettingsRepository
import com.bossgym.app.data.settings.UserSettings
import com.bossgym.app.data.settings.WeightUnit
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Состояние экрана «Профиль». */
data class ProfileUiState(
    val isLoading: Boolean = true,
    val settings: UserSettings = UserSettings(),
    val yearsInGym: Double = 0.0,
    val totalWorkouts: Int = 0,
    val avgWorkingWeight: Double = 0.0,
    val avgWorkoutMinutes: Int = 0,
    val hasFinishedWorkouts: Boolean = false
)

/**
 * ViewModel экрана 5 — «Профиль».
 *
 * Совмещает две независимые витрины данных: статистику зала (из тех же
 * тренировок, что и экран «Прогресс») и настройки пользователя на
 * DataStore ([SettingsRepository]) — единицы веса, тема, таймер и звук.
 */
class ProfileViewModel(
    private val repository: WorkoutRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.observeAllWorkouts(),
        settingsRepository.settings
    ) { workouts, settings ->
        buildState(workouts, settings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ProfileUiState())

    init {
        // Год начала занятий фиксируется один раз — при первом запуске.
        viewModelScope.launch { settingsRepository.ensureMemberSinceYear(LocalDate.now().year) }
    }

    private fun buildState(workouts: List<Workout>, settings: UserSettings): ProfileUiState {
        val years = ChronoUnit.DAYS.between(
            LocalDate.of(settings.memberSinceYear, 1, 1),
            LocalDate.now()
        ).coerceAtLeast(0) / 365.0

        val bestWeightsPerWorkout = workouts.mapNotNull { workout ->
            workout.exercises.flatMap { it.sets }.filter { it.isDone }.maxOfOrNull { it.weight }
        }
        val avgWeight = if (bestWeightsPerWorkout.isEmpty()) 0.0 else bestWeightsPerWorkout.average()

        val durations = workouts.mapNotNull { workout ->
            val started = workout.startedAtMillis
            val finished = workout.finishedAtMillis
            if (started != null && finished != null && finished > started) (finished - started) / 60_000 else null
        }
        val avgMinutes = if (durations.isEmpty()) 0 else (durations.sum() / durations.size).toInt()

        return ProfileUiState(
            isLoading = false,
            settings = settings,
            yearsInGym = years,
            totalWorkouts = workouts.size,
            avgWorkingWeight = avgWeight,
            avgWorkoutMinutes = avgMinutes,
            hasFinishedWorkouts = workouts.any { it.isFinished }
        )
    }

    fun onUserNameChanged(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { settingsRepository.setUserName(trimmed) }
    }

    fun onRestSecondsSelected(seconds: Int) {
        viewModelScope.launch { settingsRepository.setDefaultRestSeconds(seconds) }
    }

    fun onAutoTimerToggled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoTimerEnabled(enabled) }
    }

    fun onSoundToggled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSoundEnabled(enabled) }
    }

    fun onWeightUnitSelected(unit: WeightUnit) {
        viewModelScope.launch { settingsRepository.setWeightUnit(unit) }
    }

    fun onThemeSelected(theme: AppTheme) {
        viewModelScope.launch { settingsRepository.setTheme(theme) }
    }
}
