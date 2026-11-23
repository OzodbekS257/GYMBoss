package com.bossgym.app.data.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты подсчёта прогресса: именно эти числа показывает карточка
 * «Выполнение тренировки» на главном экране.
 */
class WorkoutProgressTest {

    @Test
    fun `упражнение выполнено когда закрыты все подходы`() {
        val exercise = exercise(id = 1, weights = listOf(85.0, 85.0), doneCount = 2)

        assertTrue(exercise.isCompleted)
        assertFalse(exercise.isInProgress)
        assertEquals(2, exercise.doneSets)
    }

    @Test
    fun `частично закрытое упражнение считается начатым`() {
        val exercise = exercise(id = 1, weights = listOf(85.0, 85.0, 85.0), doneCount = 1)

        assertFalse(exercise.isCompleted)
        assertTrue(exercise.isInProgress)
    }

    @Test
    fun `рабочий вес это максимум по подходам`() {
        val exercise = exercise(id = 1, weights = listOf(80.0, 85.0, 82.5), doneCount = 0)

        assertEquals(85.0, exercise.workingWeight, 0.001)
    }

    @Test
    fun `схема повторений собирается через дробь`() {
        val exercise = exercise(id = 1, weights = listOf(85.0, 85.0, 85.0), reps = listOf(12, 10, 8))

        assertEquals("12/10/8", exercise.repsScheme)
    }

    @Test
    fun `тоннаж считается только по закрытым подходам`() {
        val exercise = exercise(
            id = 1,
            weights = listOf(80.0, 80.0),
            reps = listOf(10, 10),
            doneCount = 1
        )

        assertEquals(800.0, exercise.completedVolume, 0.001)
    }

    @Test
    fun `прогресс тренировки считается по выполненным упражнениям`() {
        val workout = Workout(
            id = 1,
            title = "Грудь + трицепс",
            date = LocalDate.of(2025, 9, 8),
            isFinished = false,
            exercises = listOf(
                exercise(id = 1, weights = listOf(85.0, 85.0), doneCount = 2),
                exercise(id = 2, weights = listOf(32.0, 32.0), doneCount = 0),
                exercise(id = 3, weights = listOf(18.0, 18.0), doneCount = 1),
                exercise(id = 4, weights = listOf(35.0, 35.0), doneCount = 0)
            )
        )

        assertEquals(1, workout.completedExercises)
        assertEquals(3, workout.remainingExercises)
        assertEquals(25, workout.progressPercent)
    }

    @Test
    fun `пустая тренировка не делит на ноль`() {
        val workout = Workout(
            id = 1,
            title = "Новая тренировка",
            date = LocalDate.now(),
            isFinished = false,
            exercises = emptyList()
        )

        assertEquals(0, workout.progressPercent)
        assertEquals(0, workout.remainingExercises)
    }

    @Test
    fun `общий тоннаж тренировки складывается из упражнений`() {
        val workout = Workout(
            id = 1,
            title = "Грудь + трицепс",
            date = LocalDate.of(2025, 9, 8),
            isFinished = true,
            exercises = listOf(
                exercise(id = 1, weights = listOf(80.0, 80.0), reps = listOf(10, 10), doneCount = 2),
                exercise(id = 2, weights = listOf(20.0, 20.0), reps = listOf(12, 12), doneCount = 2)
            ),
            startedAtMillis = 0L,
            finishedAtMillis = 60 * 60 * 1000L
        )

        assertEquals(2080.0, workout.totalVolume, 0.001)
        assertEquals(4, workout.doneSets)
    }

    private fun exercise(
        id: Long,
        weights: List<Double>,
        reps: List<Int> = List(weights.size) { 10 },
        doneCount: Int = 0
    ): WorkoutExercise = WorkoutExercise(
        id = id,
        exerciseId = id,
        name = "Упражнение $id",
        isBodyweight = false,
        position = id.toInt(),
        restSeconds = 90,
        note = null,
        sets = weights.mapIndexed { index, weight ->
            ExerciseSet(
                id = id * 100 + index,
                setNumber = index + 1,
                weight = weight,
                reps = reps[index],
                isDone = index < doneCount
            )
        }
    )
}
