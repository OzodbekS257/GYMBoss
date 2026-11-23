package com.bossgym.app.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bossgym.app.data.model.Workout
import com.bossgym.app.data.repository.WorkoutRepository
import com.bossgym.app.utils.Formatters
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Какую величину показывает график прогресса. */
enum class ProgressMetric { WEIGHT, REPS, VOLUME }

/** Одна точка графика — одна тренировка. */
data class ChartPoint(
    val date: LocalDate,
    val label: String,
    val weight: Double,
    val reps: Int,
    val volume: Double
)

/** Личный рекорд по одному упражнению — строка списка на экране «Прогресс». */
data class ExerciseRecord(val exerciseName: String, val bestWeight: Double)

/** Состояние экрана «Прогресс». */
data class ProgressUiState(
    val isLoading: Boolean = true,
    val isEmpty: Boolean = true,
    val totalWorkouts: Int = 0,
    val workoutsThisWeek: Int = 0,
    val totalVolumeTons: Double = 0.0,
    val bestExerciseName: String? = null,
    val bestExerciseWeight: Double = 0.0,
    val avgWorkoutMinutes: Int = 0,
    val chartPoints: List<ChartPoint> = emptyList(),
    val selectedMetric: ProgressMetric = ProgressMetric.WEIGHT,
    val weekActivity: Map<DayOfWeek, Boolean> = emptyMap(),
    val records: List<ExerciseRecord> = emptyList()
)

/**
 * ViewModel экрана 4 — «Прогресс».
 *
 * Ничего не хранит отдельно: вся статистика, график и личные рекорды
 * пересчитываются из потока тренировок [WorkoutRepository.observeAllWorkouts],
 * поэтому экран всегда показывает актуальные данные.
 */
class ProgressViewModel(private val repository: WorkoutRepository) : ViewModel() {

    private val selectedMetric = MutableStateFlow(ProgressMetric.WEIGHT)

    val uiState: StateFlow<ProgressUiState> = combine(
        repository.observeAllWorkouts(),
        selectedMetric
    ) { workouts, metric ->
        buildState(workouts, metric)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), ProgressUiState())

    fun onMetricSelected(metric: ProgressMetric) {
        selectedMetric.value = metric
    }

    private fun buildState(workouts: List<Workout>, metric: ProgressMetric): ProgressUiState {
        if (workouts.isEmpty()) return ProgressUiState(isLoading = false, isEmpty = true)

        val today = LocalDate.now()
        val monday = today.with(DayOfWeek.MONDAY)
        val workoutsThisWeek = workouts.count { it.date >= monday && it.date <= today }

        val totalVolume = workouts.sumOf { it.totalVolume }

        // Личный рекорд по каждому упражнению — максимум веса среди выполненных подходов.
        val recordsMap = LinkedHashMap<String, Double>()
        workouts.forEach { workout ->
            workout.exercises.forEach { exercise ->
                val best = exercise.sets.filter { it.isDone }.maxOfOrNull { it.weight } ?: return@forEach
                if (best > (recordsMap[exercise.name] ?: 0.0)) recordsMap[exercise.name] = best
            }
        }
        val records = recordsMap.entries
            .map { ExerciseRecord(it.key, it.value) }
            .sortedByDescending { it.bestWeight }

        val bestOverall = records.maxByOrNull { it.bestWeight }

        val durations = workouts.mapNotNull { workout ->
            val started = workout.startedAtMillis
            val finished = workout.finishedAtMillis
            if (started != null && finished != null && finished > started) (finished - started) / 60_000 else null
        }
        val avgMinutes = if (durations.isEmpty()) 0 else (durations.sum() / durations.size).toInt()

        // График строится по последним тренировкам — от старой к новой, слева направо.
        val chartPoints = workouts
            .sortedBy { it.date }
            .takeLast(MAX_CHART_POINTS)
            .map { workout ->
                val weight = workout.exercises
                    .flatMap { it.sets }
                    .filter { it.isDone }
                    .maxOfOrNull { it.weight } ?: 0.0
                val reps = workout.exercises.flatMap { it.sets }.filter { it.isDone }.sumOf { it.reps }
                ChartPoint(
                    date = workout.date,
                    label = Formatters.formatDayAndMonth(workout.date),
                    weight = weight,
                    reps = reps,
                    volume = workout.totalVolume
                )
            }

        val weekActivity = DayOfWeek.entries.associateWith { day ->
            val date = monday.plusDays((day.value - 1).toLong())
            workouts.any { it.date == date }
        }

        return ProgressUiState(
            isLoading = false,
            isEmpty = false,
            totalWorkouts = workouts.size,
            workoutsThisWeek = workoutsThisWeek,
            totalVolumeTons = totalVolume / 1000.0,
            bestExerciseName = bestOverall?.exerciseName,
            bestExerciseWeight = bestOverall?.bestWeight ?: 0.0,
            avgWorkoutMinutes = avgMinutes,
            chartPoints = chartPoints,
            selectedMetric = metric,
            weekActivity = weekActivity,
            records = records.take(MAX_RECORDS)
        )
    }

    private companion object {
        const val MAX_CHART_POINTS = 8
        const val MAX_RECORDS = 6
    }
}
