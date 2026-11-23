package com.bossgym.app.data.database.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.bossgym.app.data.database.entity.WorkoutEntity
import com.bossgym.app.data.database.entity.WorkoutExerciseEntity

/** Тренировка вместе со всеми своими упражнениями и их подходами. */
data class WorkoutWithExercises(
    @Embedded
    val workout: WorkoutEntity,

    @Relation(
        entity = WorkoutExerciseEntity::class,
        parentColumn = "id",
        entityColumn = "workout_id"
    )
    val exercises: List<WorkoutExerciseWithDetails>
)
