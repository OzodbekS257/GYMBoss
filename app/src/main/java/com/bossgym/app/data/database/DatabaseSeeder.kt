package com.bossgym.app.data.database

import com.bossgym.app.data.database.dao.ExerciseDao
import com.bossgym.app.data.database.entity.ExerciseEntity
import com.bossgym.app.data.database.entity.ExerciseSetEntity
import com.bossgym.app.data.database.entity.MuscleGroupEntity
import com.bossgym.app.data.database.entity.WorkoutEntity
import com.bossgym.app.data.database.entity.WorkoutExerciseEntity
import java.time.LocalDate

/**
 * Первичное наполнение базы.
 *
 * Пустой экран при первом запуске ничего не объясняет пользователю, поэтому
 * приложение заводит справочник упражнений и тренировку на сегодняшний день.
 */
class DatabaseSeeder(private val database: AppDatabase) {

    suspend fun seed() {
        val exerciseDao = database.exerciseDao()
        if (exerciseDao.countExercises() > 0) return

        val groupIds = insertMuscleGroups(exerciseDao)
        insertCatalog(exerciseDao, groupIds)
        insertTodayWorkout()
    }

    /** Группы мышц справочника. Возвращает карту «название → id». */
    private suspend fun insertMuscleGroups(
        exerciseDao: ExerciseDao
    ): Map<String, Long> {
        val groups = listOf(
            MuscleGroupEntity(name = "Грудь", colorHex = "#FF7A1A"),
            MuscleGroupEntity(name = "Спина", colorHex = "#2F8FFF"),
            MuscleGroupEntity(name = "Ноги", colorHex = "#8B5CF6"),
            MuscleGroupEntity(name = "Плечи", colorHex = "#FFC53D"),
            MuscleGroupEntity(name = "Бицепс", colorHex = "#3DD16C"),
            MuscleGroupEntity(name = "Трицепс", colorHex = "#FF5252"),
            MuscleGroupEntity(name = "Пресс", colorHex = "#00C2B2")
        )
        val ids = exerciseDao.insertMuscleGroups(groups)
        return groups.map { it.name }.zip(ids).toMap()
    }

    /** Базовый набор упражнений по группам мышц. */
    private suspend fun insertCatalog(
        exerciseDao: ExerciseDao,
        groupIds: Map<String, Long>
    ) {
        fun group(name: String): Long = groupIds.getValue(name)

        val exercises = listOf(
            // Грудь
            ExerciseEntity(name = "Жим лёжа", muscleGroupId = group("Грудь"), defaultSets = 4, defaultReps = 10),
            ExerciseEntity(name = "Жим гантелей", muscleGroupId = group("Грудь"), defaultSets = 3, defaultReps = 10),
            ExerciseEntity(name = "Разводка гантелей", muscleGroupId = group("Грудь"), defaultSets = 3, defaultReps = 12),
            ExerciseEntity(name = "Жим в наклоне", muscleGroupId = group("Грудь"), defaultSets = 3, defaultReps = 10),
            ExerciseEntity(name = "Сведение в кроссовере", muscleGroupId = group("Грудь"), defaultSets = 3, defaultReps = 15),
            // Трицепс
            ExerciseEntity(name = "Французский жим", muscleGroupId = group("Трицепс"), defaultSets = 3, defaultReps = 12),
            ExerciseEntity(
                name = "Отжимания на брусьях",
                muscleGroupId = group("Трицепс"),
                isBodyweight = true,
                defaultSets = 3,
                defaultReps = 12
            ),
            ExerciseEntity(name = "Разгибания на блоке", muscleGroupId = group("Трицепс"), defaultSets = 3, defaultReps = 15),
            ExerciseEntity(name = "Жим узким хватом", muscleGroupId = group("Трицепс"), defaultSets = 3, defaultReps = 10),
            // Спина
            ExerciseEntity(name = "Становая тяга", muscleGroupId = group("Спина"), defaultSets = 4, defaultReps = 8),
            ExerciseEntity(name = "Тяга штанги в наклоне", muscleGroupId = group("Спина"), defaultSets = 4, defaultReps = 10),
            ExerciseEntity(name = "Тяга верхнего блока", muscleGroupId = group("Спина"), defaultSets = 3, defaultReps = 12),
            ExerciseEntity(
                name = "Подтягивания",
                muscleGroupId = group("Спина"),
                isBodyweight = true,
                defaultSets = 4,
                defaultReps = 8
            ),
            // Ноги
            ExerciseEntity(name = "Приседания со штангой", muscleGroupId = group("Ноги"), defaultSets = 4, defaultReps = 10),
            ExerciseEntity(name = "Жим ногами", muscleGroupId = group("Ноги"), defaultSets = 4, defaultReps = 12),
            ExerciseEntity(name = "Выпады с гантелями", muscleGroupId = group("Ноги"), defaultSets = 3, defaultReps = 12),
            ExerciseEntity(name = "Разгибания ног", muscleGroupId = group("Ноги"), defaultSets = 3, defaultReps = 15),
            // Плечи
            ExerciseEntity(name = "Жим стоя", muscleGroupId = group("Плечи"), defaultSets = 4, defaultReps = 10),
            ExerciseEntity(name = "Махи гантелями в стороны", muscleGroupId = group("Плечи"), defaultSets = 3, defaultReps = 15),
            ExerciseEntity(name = "Тяга к подбородку", muscleGroupId = group("Плечи"), defaultSets = 3, defaultReps = 12),
            // Бицепс
            ExerciseEntity(name = "Подъём штанги на бицепс", muscleGroupId = group("Бицепс"), defaultSets = 4, defaultReps = 10),
            ExerciseEntity(name = "Молотки с гантелями", muscleGroupId = group("Бицепс"), defaultSets = 3, defaultReps = 12),
            ExerciseEntity(name = "Сгибания на скамье Скотта", muscleGroupId = group("Бицепс"), defaultSets = 3, defaultReps = 12),
            // Пресс
            ExerciseEntity(
                name = "Скручивания",
                muscleGroupId = group("Пресс"),
                isBodyweight = true,
                defaultSets = 3,
                defaultReps = 20
            ),
            ExerciseEntity(
                name = "Планка",
                muscleGroupId = group("Пресс"),
                isBodyweight = true,
                defaultSets = 3,
                defaultReps = 60
            ),
            ExerciseEntity(
                name = "Подъём ног в висе",
                muscleGroupId = group("Пресс"),
                isBodyweight = true,
                defaultSets = 3,
                defaultReps = 15
            )
        )
        exerciseDao.insertExercises(exercises)
    }

    /** Тренировка «Грудь + трицепс» на сегодня — с ней открывается приложение. */
    private suspend fun insertTodayWorkout() {
        val workoutDao = database.workoutDao()
        val exerciseDao = database.exerciseDao()
        val today = LocalDate.now()
        if (workoutDao.findWorkoutByDate(today) != null) return

        val workoutId = workoutDao.insertWorkout(
            WorkoutEntity(
                title = "Грудь + трицепс",
                date = today,
                startedAt = System.currentTimeMillis()
            )
        )
        if (workoutId == -1L) return

        // Тройки: упражнение, вес, схема повторений, сколько подходов закрыто.
        val plan = listOf(
            SeedExercise("Жим лёжа", 85.0, listOf(12, 10, 8, 8), doneSets = 3),
            SeedExercise("Жим гантелей", 32.0, listOf(12, 10, 8), doneSets = 0),
            SeedExercise("Разводка гантелей", 18.0, listOf(15, 12, 10), doneSets = 3),
            SeedExercise("Французский жим", 35.0, listOf(12, 10, 8), doneSets = 0),
            SeedExercise("Отжимания на брусьях", 0.0, listOf(12, 10, 8), doneSets = 0),
            SeedExercise("Разгибания на блоке", 30.0, listOf(15, 12, 10), doneSets = 0)
        )

        plan.forEachIndexed { index, item ->
            val exercise = exerciseDao.findExerciseByName(item.name) ?: return@forEachIndexed
            val workoutExerciseId = workoutDao.insertWorkoutExercise(
                WorkoutExerciseEntity(
                    workoutId = workoutId,
                    exerciseId = exercise.id,
                    position = index,
                    restSeconds = 90
                )
            )
            val sets = item.reps.mapIndexed { setIndex, reps ->
                ExerciseSetEntity(
                    workoutExerciseId = workoutExerciseId,
                    setNumber = setIndex + 1,
                    weight = item.weight,
                    reps = reps,
                    isDone = setIndex < item.doneSets
                )
            }
            workoutDao.insertSets(sets)
        }
    }

    private data class SeedExercise(
        val name: String,
        val weight: Double,
        val reps: List<Int>,
        val doneSets: Int
    )
}
