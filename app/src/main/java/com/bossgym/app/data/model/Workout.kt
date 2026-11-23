package com.bossgym.app.data.model

import java.time.LocalDate

/** Тренировка со всеми упражнениями и подходами. */
data class Workout(
    val id: Long,
    val title: String,
    val date: LocalDate,
    val isFinished: Boolean,
    val exercises: List<WorkoutExercise>,
    val startedAtMillis: Long? = null,
    val finishedAtMillis: Long? = null
) {

    /** Число выполненных упражнений. */
    val completedExercises: Int get() = exercises.count { it.isCompleted }

    /** Всего упражнений в тренировке. */
    val totalExercises: Int get() = exercises.size

    /** Сколько упражнений осталось закрыть. */
    val remainingExercises: Int get() = totalExercises - completedExercises

    /** Прогресс тренировки в процентах — для кольцевого индикатора. */
    val progressPercent: Int
        get() = if (totalExercises == 0) 0 else completedExercises * 100 / totalExercises

    /** Общий тоннаж выполненных подходов, кг. */
    val totalVolume: Double get() = exercises.sumOf { it.completedVolume }

    /** Сколько подходов закрыто за тренировку — используется на итоговом экране. */
    val doneSets: Int get() = exercises.sumOf { it.doneSets }
}
