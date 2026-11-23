package com.bossgym.app.data.database

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bossgym.app.data.database.entity.ExerciseEntity
import com.bossgym.app.data.database.entity.ExerciseSetEntity
import com.bossgym.app.data.database.entity.MuscleGroupEntity
import com.bossgym.app.data.database.entity.WorkoutEntity
import com.bossgym.app.data.database.entity.WorkoutExerciseEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Тесты базы данных: связи, каскадное удаление и запросы главного экрана. */
@RunWith(AndroidJUnit4::class)
class WorkoutDaoTest {

    private lateinit var database: AppDatabase

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun `тренировка читается вместе с упражнениями и подходами`() = runTest {
        val workoutId = seedWorkout()

        val workout = database.workoutDao()
            .observeWorkoutByDate(LocalDate.of(2025, 9, 8))
            .first()

        assertNotNull(workout)
        assertEquals(workoutId, workout!!.workout.id)
        assertEquals(1, workout.exercises.size)
        assertEquals(3, workout.exercises.first().sets.size)
        assertEquals("Жим лёжа", workout.exercises.first().exercise.name)
    }

    @Test
    fun `удаление упражнения удаляет его подходы`() = runTest {
        seedWorkout()
        val dao = database.workoutDao()
        val workout = dao.observeWorkoutByDate(LocalDate.of(2025, 9, 8)).first()
        val workoutExerciseId = workout!!.exercises.first().workoutExercise.id

        dao.deleteWorkoutExerciseById(workoutExerciseId)

        val updated = dao.observeWorkoutByDate(LocalDate.of(2025, 9, 8)).first()
        assertTrue(updated!!.exercises.isEmpty())
    }

    @Test
    fun `отметка всех подходов закрывает упражнение`() = runTest {
        seedWorkout()
        val dao = database.workoutDao()
        val workoutExerciseId = dao.observeWorkoutByDate(LocalDate.of(2025, 9, 8))
            .first()!!.exercises.first().workoutExercise.id

        dao.updateAllSetsDone(workoutExerciseId, isDone = true)

        val sets = dao.observeWorkoutByDate(LocalDate.of(2025, 9, 8))
            .first()!!.exercises.first().sets
        assertTrue(sets.all { it.isDone })
    }

    /** Тренировка с одним упражнением и тремя подходами. */
    private suspend fun seedWorkout(): Long {
        val exerciseDao = database.exerciseDao()
        val workoutDao = database.workoutDao()

        val groupId = exerciseDao.insertMuscleGroups(
            listOf(MuscleGroupEntity(name = "Грудь", colorHex = "#FF7A1A"))
        ).first()
        val exerciseId = exerciseDao.insertExercise(
            ExerciseEntity(name = "Жим лёжа", muscleGroupId = groupId)
        )
        val workoutId = workoutDao.insertWorkout(
            WorkoutEntity(title = "Грудь + трицепс", date = LocalDate.of(2025, 9, 8))
        )
        val workoutExerciseId = workoutDao.insertWorkoutExercise(
            WorkoutExerciseEntity(workoutId = workoutId, exerciseId = exerciseId, position = 0)
        )
        workoutDao.insertSets(
            (1..3).map { number ->
                ExerciseSetEntity(
                    workoutExerciseId = workoutExerciseId,
                    setNumber = number,
                    weight = 85.0,
                    reps = 10
                )
            }
        )
        return workoutId
    }
}
