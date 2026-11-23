package com.bossgym.app.data.repository

import com.bossgym.app.data.database.DatabaseSeeder
import com.bossgym.app.data.database.dao.ExerciseDao
import com.bossgym.app.data.database.dao.WorkoutDao
import com.bossgym.app.data.database.entity.ExerciseSetEntity
import com.bossgym.app.data.database.entity.WorkoutEntity
import com.bossgym.app.data.database.entity.WorkoutExerciseEntity
import com.bossgym.app.data.database.relation.WorkoutExerciseWithDetails
import com.bossgym.app.data.database.relation.WorkoutWithExercises
import com.bossgym.app.data.model.Exercise
import com.bossgym.app.data.model.ExerciseSet
import com.bossgym.app.data.model.Workout
import com.bossgym.app.data.model.WorkoutExercise
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Единая точка доступа к данным для слоя представления.
 *
 * ViewModel не знает ни про Room, ни про сущности базы: репозиторий отдаёт
 * доменные модели ([Workout], [Exercise]) и прячет запросы внутри.
 */
class WorkoutRepository(
    private val workoutDao: WorkoutDao,
    private val exerciseDao: ExerciseDao,
    private val seeder: DatabaseSeeder
) {

    /**
     * Наполнение базы запускается один раз, даже если экраны обратятся к
     * репозиторию одновременно.
     */
    private val seedMutex = Mutex()

    /** Гарантирует, что справочник упражнений заполнен. */
    suspend fun ensureSeeded() {
        seedMutex.withLock { seeder.seed() }
    }

    /** Тренировка за указанный день. `null`, если тренировки ещё нет. */
    fun observeWorkout(date: LocalDate): Flow<Workout?> =
        workoutDao.observeWorkoutByDate(date).map { it?.toDomain() }

    /** Справочник упражнений для окна выбора. */
    fun observeCatalog(): Flow<List<Exercise>> =
        exerciseDao.observeCatalog().map { list ->
            list.map { row ->
                Exercise(
                    id = row.exercise.id,
                    name = row.exercise.name,
                    muscleGroupId = row.muscleGroup.id,
                    muscleGroupName = row.muscleGroup.name,
                    isBodyweight = row.exercise.isBodyweight,
                    defaultSets = row.exercise.defaultSets,
                    defaultReps = row.exercise.defaultReps
                )
            }
        }

    /** Упражнения, уже добавленные в тренировку: в списке выбора они отмечены. */
    fun observeExerciseIdsInWorkout(workoutId: Long): Flow<List<Long>> =
        workoutDao.observeExerciseIdsInWorkout(workoutId)

    /**
     * Находит тренировку на указанный день или создаёт новую.
     *
     * Вызывается при открытии главного экрана, чтобы пользователю всегда
     * было куда добавлять упражнения.
     */
    suspend fun getOrCreateWorkout(date: LocalDate, title: String): Long {
        workoutDao.findWorkoutByDate(date)?.let { return it.id }
        val newId = workoutDao.insertWorkout(
            WorkoutEntity(
                title = title,
                date = date,
                startedAt = System.currentTimeMillis()
            )
        )
        // -1 означает, что строку на эту дату успел вставить кто-то ещё:
        // дата тренировки защищена уникальным индексом.
        return if (newId != -1L) newId else workoutDao.findWorkoutByDate(date)!!.id
    }

    /**
     * Добавляет упражнение в тренировку и сразу создаёт для него подходы.
     *
     * Вес подставляется из прошлых тренировок: повторно вводить одно и то же
     * число пользователю не нужно.
     */
    suspend fun addExerciseToWorkout(
        workoutId: Long,
        exercise: Exercise,
        setsCount: Int = exercise.defaultSets,
        reps: Int = exercise.defaultReps,
        weight: Double? = null
    ): Long {
        val position = workoutDao.nextPosition(workoutId)
        val workoutExerciseId = workoutDao.insertWorkoutExercise(
            WorkoutExerciseEntity(
                workoutId = workoutId,
                exerciseId = exercise.id,
                position = position
            )
        )
        val resolvedWeight = when {
            exercise.isBodyweight -> 0.0
            weight != null -> weight
            else -> workoutDao.findLastWeight(exercise.id) ?: 0.0
        }
        val sets = (1..setsCount).map { number ->
            ExerciseSetEntity(
                workoutExerciseId = workoutExerciseId,
                setNumber = number,
                weight = resolvedWeight,
                reps = reps
            )
        }
        workoutDao.insertSets(sets)
        return workoutExerciseId
    }

    /** Закрывает следующий невыполненный подход. Возвращает `false`, если все закрыты. */
    suspend fun completeNextSet(workoutExerciseId: Long): Boolean {
        val pending = workoutDao.findFirstPendingSet(workoutExerciseId) ?: return false
        workoutDao.updateSetDone(pending.id, isDone = true)
        return true
    }

    /** Отменяет последний выполненный подход. Возвращает `false`, если таких нет. */
    suspend fun undoLastSet(workoutExerciseId: Long): Boolean {
        val lastDone = workoutDao.findLastDoneSet(workoutExerciseId) ?: return false
        workoutDao.updateSetDone(lastDone.id, isDone = false)
        return true
    }

    /**
     * Отмечает конкретный подход выполненным или снимает отметку.
     *
     * В отличие от [completeNextSet], используется на экране упражнения,
     * где пользователь видит все подходы сразу и может отметить любой.
     */
    suspend fun setDone(setId: Long, isDone: Boolean) {
        workoutDao.updateSetDone(setId, isDone)
    }

    /** Отмечает упражнение выполненным целиком или снимает отметку. */
    suspend fun setExerciseCompleted(workoutExerciseId: Long, isCompleted: Boolean) {
        workoutDao.updateAllSetsDone(workoutExerciseId, isCompleted)
    }

    /** Удаляет упражнение из тренировки вместе с подходами (ON DELETE CASCADE). */
    suspend fun removeExerciseFromWorkout(workoutExerciseId: Long) {
        workoutDao.deleteWorkoutExerciseById(workoutExerciseId)
    }

    /** Переименовывает тренировку — например, «Грудь + трицепс». */
    suspend fun renameWorkout(workoutId: Long, title: String) {
        workoutDao.renameWorkout(workoutId, title)
    }

    /** Отмечает тренировку завершённой — экран «Тренировка завершена». */
    suspend fun finishWorkout(workoutId: Long) {
        workoutDao.finishWorkout(workoutId, System.currentTimeMillis())
    }

    /** Тренировка по идентификатору — разовое чтение для экрана итогов. */
    suspend fun getWorkout(workoutId: Long): Workout? =
        workoutDao.findWorkoutById(workoutId)?.toDomain()

    /** Все тренировки — источник для статистики и истории. */
    fun observeAllWorkouts(): Flow<List<Workout>> =
        workoutDao.observeAllWorkouts().map { list -> list.map { it.toDomain() } }

    /** Живая подписка на упражнение тренировки — экран «Упражнение» и таймер. */
    fun observeWorkoutExercise(workoutExerciseId: Long): Flow<WorkoutExercise?> =
        workoutDao.observeWorkoutExerciseWithDetails(workoutExerciseId).map { it?.toDomain() }

    /** Личный рекорд по упражнению — максимальный вес за всё время. */
    fun observeBestWeight(exerciseId: Long): Flow<Double?> = workoutDao.observeBestWeight(exerciseId)

    /**
     * Создаёт новое упражнение в тренировке с заданными подходами либо
     * обновляет уже существующее (экран «Новое упражнение», недели 5–6).
     *
     * При редактировании старые подходы удаляются и заменяются новыми —
     * это проще и надёжнее, чем сверять построчно, а количество подходов
     * у одного упражнения тренировки невелико.
     */
    suspend fun saveExerciseConfiguration(
        workoutId: Long,
        workoutExerciseId: Long?,
        exercise: Exercise,
        restSeconds: Int,
        note: String?,
        sets: List<Pair<Double, Int>>
    ): Long {
        val cleanNote = note?.trim().takeUnless { it.isNullOrEmpty() }
        val id = if (workoutExerciseId != null) {
            workoutDao.updateExerciseSettings(workoutExerciseId, restSeconds, cleanNote)
            workoutDao.deleteSetsForWorkoutExercise(workoutExerciseId)
            workoutExerciseId
        } else {
            val position = workoutDao.nextPosition(workoutId)
            workoutDao.insertWorkoutExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = exercise.id,
                    position = position,
                    restSeconds = restSeconds,
                    note = cleanNote
                )
            )
        }
        val setEntities = sets.mapIndexed { index, (weight, reps) ->
            ExerciseSetEntity(
                workoutExerciseId = id,
                setNumber = index + 1,
                weight = if (exercise.isBodyweight) 0.0 else weight,
                reps = reps
            )
        }
        workoutDao.insertSets(setEntities)
        return id
    }

    /** Упражнение тренировки со всеми подходами — предзаполнение формы редактирования. */
    suspend fun getWorkoutExerciseDetails(workoutExerciseId: Long): WorkoutExercise? =
        workoutDao.findWorkoutExerciseWithDetails(workoutExerciseId)?.toDomain()

    // ---------- Преобразование сущностей базы в доменные модели ----------

    private fun WorkoutWithExercises.toDomain(): Workout = Workout(
        id = workout.id,
        title = workout.title,
        date = workout.date,
        isFinished = workout.isFinished,
        startedAtMillis = workout.startedAt,
        finishedAtMillis = workout.finishedAt,
        exercises = exercises
            .sortedBy { it.workoutExercise.position }
            .map { it.toDomain() }
    )

    private fun WorkoutExerciseWithDetails.toDomain(): WorkoutExercise = WorkoutExercise(
        id = workoutExercise.id,
        exerciseId = exercise.id,
        name = exercise.name,
        isBodyweight = exercise.isBodyweight,
        position = workoutExercise.position,
        restSeconds = workoutExercise.restSeconds,
        note = workoutExercise.note,
        sets = sets.sortedBy { it.setNumber }.map { set ->
            ExerciseSet(
                id = set.id,
                setNumber = set.setNumber,
                weight = set.weight,
                reps = set.reps,
                isDone = set.isDone
            )
        }
    )
}
