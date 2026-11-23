package com.bossgym.app.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.bossgym.app.data.database.entity.ExerciseSetEntity
import com.bossgym.app.data.database.entity.WorkoutEntity
import com.bossgym.app.data.database.entity.WorkoutExerciseEntity
import com.bossgym.app.data.database.relation.WorkoutExerciseWithDetails
import com.bossgym.app.data.database.relation.WorkoutWithExercises
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/**
 * Запросы к тренировкам, их упражнениям и подходам.
 *
 * Чтение отдаётся через [Flow]: Room сам присылает новый список после любой
 * записи в затронутые таблицы, поэтому экран не нужно обновлять вручную.
 */
@Dao
interface WorkoutDao {

    // ---------- Тренировка ----------

    /** Тренировка за указанный день вместе с упражнениями и подходами. */
    @Transaction
    @Query("SELECT * FROM workouts WHERE date = :date LIMIT 1")
    fun observeWorkoutByDate(date: LocalDate): Flow<WorkoutWithExercises?>

    /** Тренировка по идентификатору — для экрана упражнения и итогов. */
    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :workoutId")
    fun observeWorkoutById(workoutId: Long): Flow<WorkoutWithExercises?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :workoutId")
    suspend fun findWorkoutById(workoutId: Long): WorkoutWithExercises?

    /** Все тренировки с упражнениями — источник данных для экрана «Прогресс». */
    @Transaction
    @Query("SELECT * FROM workouts ORDER BY date DESC")
    fun observeAllWorkouts(): Flow<List<WorkoutWithExercises>>

    @Query("UPDATE workouts SET is_finished = 1, finished_at = :finishedAt WHERE id = :workoutId")
    suspend fun finishWorkout(workoutId: Long, finishedAt: Long)

    @Query("SELECT * FROM workouts WHERE date = :date LIMIT 1")
    suspend fun findWorkoutByDate(date: LocalDate): WorkoutEntity?

    /**
     * Вставляет тренировку. При конфликте по уникальной дате возвращает -1,
     * и вызывающий код перечитывает уже существующую строку.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWorkout(workout: WorkoutEntity): Long

    @Update
    suspend fun updateWorkout(workout: WorkoutEntity)

    @Query("UPDATE workouts SET title = :title WHERE id = :workoutId")
    suspend fun renameWorkout(workoutId: Long, title: String)

    // ---------- Упражнения тренировки ----------

    @Insert
    suspend fun insertWorkoutExercise(workoutExercise: WorkoutExerciseEntity): Long

    @Delete
    suspend fun deleteWorkoutExercise(workoutExercise: WorkoutExerciseEntity)

    @Query("DELETE FROM workout_exercises WHERE id = :workoutExerciseId")
    suspend fun deleteWorkoutExerciseById(workoutExerciseId: Long)

    @Query("SELECT * FROM workout_exercises WHERE id = :workoutExerciseId")
    suspend fun findWorkoutExercise(workoutExerciseId: Long): WorkoutExerciseEntity?

    /** Упражнение тренировки со всеми подходами — экран редактирования и детали. */
    @Transaction
    @Query("SELECT * FROM workout_exercises WHERE id = :workoutExerciseId")
    suspend fun findWorkoutExerciseWithDetails(workoutExerciseId: Long): WorkoutExerciseWithDetails?

    /** Живая подписка на упражнение тренировки — экран «Упражнение» и таймер. */
    @Transaction
    @Query("SELECT * FROM workout_exercises WHERE id = :workoutExerciseId")
    fun observeWorkoutExerciseWithDetails(workoutExerciseId: Long): Flow<WorkoutExerciseWithDetails?>

    /** Меняет время отдыха и заметку у уже добавленного упражнения (редактирование). */
    @Query("UPDATE workout_exercises SET rest_seconds = :restSeconds, note = :note WHERE id = :workoutExerciseId")
    suspend fun updateExerciseSettings(workoutExerciseId: Long, restSeconds: Int, note: String?)

    /** Номер для нового упражнения: следующий за последним в тренировке. */
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM workout_exercises WHERE workout_id = :workoutId")
    suspend fun nextPosition(workoutId: Long): Int

    /** Идентификаторы упражнений, уже добавленных в тренировку. */
    @Query("SELECT exercise_id FROM workout_exercises WHERE workout_id = :workoutId")
    fun observeExerciseIdsInWorkout(workoutId: Long): Flow<List<Long>>

    @Query("UPDATE workout_exercises SET position = :position WHERE id = :workoutExerciseId")
    suspend fun updatePosition(workoutExerciseId: Long, position: Int)

    // ---------- Подходы ----------

    @Insert
    suspend fun insertSets(sets: List<ExerciseSetEntity>)

    /** Полностью заменяет подходы упражнения — используется при редактировании. */
    @Query("DELETE FROM exercise_sets WHERE workout_exercise_id = :workoutExerciseId")
    suspend fun deleteSetsForWorkoutExercise(workoutExerciseId: Long)

    @Query("UPDATE exercise_sets SET is_done = :isDone WHERE id = :setId")
    suspend fun updateSetDone(setId: Long, isDone: Boolean)

    @Query("UPDATE exercise_sets SET is_done = :isDone WHERE workout_exercise_id = :workoutExerciseId")
    suspend fun updateAllSetsDone(workoutExerciseId: Long, isDone: Boolean)

    @Query(
        """
        SELECT * FROM exercise_sets
        WHERE workout_exercise_id = :workoutExerciseId AND is_done = 0
        ORDER BY set_number LIMIT 1
        """
    )
    suspend fun findFirstPendingSet(workoutExerciseId: Long): ExerciseSetEntity?

    @Query(
        """
        SELECT * FROM exercise_sets
        WHERE workout_exercise_id = :workoutExerciseId AND is_done = 1
        ORDER BY set_number DESC LIMIT 1
        """
    )
    suspend fun findLastDoneSet(workoutExerciseId: Long): ExerciseSetEntity?

    /**
     * Последний рабочий вес упражнения в предыдущих тренировках.
     *
     * Подставляется при добавлении упражнения, чтобы не вводить вес заново.
     */
    @Query(
        """
        SELECT s.weight FROM exercise_sets AS s
        INNER JOIN workout_exercises AS we ON we.id = s.workout_exercise_id
        INNER JOIN workouts AS w ON w.id = we.workout_id
        WHERE we.exercise_id = :exerciseId AND s.weight > 0
        ORDER BY w.date DESC, s.weight DESC
        LIMIT 1
        """
    )
    suspend fun findLastWeight(exerciseId: Long): Double?

    /**
     * Личный рекорд по упражнению — максимальный вес среди выполненных
     * подходов за всё время. Подписка нужна экрану упражнения и таймеру:
     * рекорд обновляется сразу, как только закрыт более тяжёлый подход.
     */
    @Query(
        """
        SELECT MAX(s.weight) FROM exercise_sets AS s
        INNER JOIN workout_exercises AS we ON we.id = s.workout_exercise_id
        WHERE we.exercise_id = :exerciseId AND s.is_done = 1
        """
    )
    fun observeBestWeight(exerciseId: Long): Flow<Double?>
}
