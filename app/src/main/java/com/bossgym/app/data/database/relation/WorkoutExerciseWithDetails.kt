package com.bossgym.app.data.database.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.bossgym.app.data.database.entity.ExerciseEntity
import com.bossgym.app.data.database.entity.ExerciseSetEntity
import com.bossgym.app.data.database.entity.WorkoutExerciseEntity

/**
 * Строка связующей таблицы вместе с упражнением из справочника и всеми
 * подходами. Room собирает такой объект одним запросом с `@Transaction`.
 */
data class WorkoutExerciseWithDetails(
    @Embedded
    val workoutExercise: WorkoutExerciseEntity,

    @Relation(parentColumn = "exercise_id", entityColumn = "id")
    val exercise: ExerciseEntity,

    @Relation(parentColumn = "id", entityColumn = "workout_exercise_id")
    val sets: List<ExerciseSetEntity>
)
