package com.bossgym.app.data.model

/**
 * Упражнение внутри тренировки — строка списка на главном экране.
 *
 * Модель уже посчитала всё, что показывает карточка, поэтому адаптеру
 * не нужно ничего вычислять во время прокрутки.
 */
data class WorkoutExercise(
    val id: Long,
    val exerciseId: Long,
    val name: String,
    val isBodyweight: Boolean,
    val position: Int,
    val restSeconds: Int,
    val note: String?,
    val sets: List<ExerciseSet>
) {

    /** Сколько подходов выполнено. */
    val doneSets: Int get() = sets.count { it.isDone }

    /** Сколько подходов запланировано. */
    val totalSets: Int get() = sets.size

    /** Упражнение считается выполненным, когда закрыты все подходы. */
    val isCompleted: Boolean get() = totalSets > 0 && doneSets == totalSets

    /** Упражнение начато, но не закончено — карточка подсвечивается. */
    val isInProgress: Boolean get() = doneSets in 1 until totalSets

    /** Рабочий вес: максимум по подходам. Ноль — работа с собственным весом. */
    val workingWeight: Double get() = sets.maxOfOrNull { it.weight } ?: 0.0

    /** Схема повторений вида «12/10/8». */
    val repsScheme: String get() = sets.joinToString("/") { it.reps.toString() }

    /** Тоннаж упражнения: сумма «вес × повторения» по выполненным подходам. */
    val completedVolume: Double
        get() = sets.filter { it.isDone }.sumOf { it.weight * it.reps }
}
