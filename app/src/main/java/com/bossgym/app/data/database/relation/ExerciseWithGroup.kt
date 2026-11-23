package com.bossgym.app.data.database.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.bossgym.app.data.database.entity.ExerciseEntity
import com.bossgym.app.data.database.entity.MuscleGroupEntity

/** Упражнение справочника вместе с его группой мышц. */
data class ExerciseWithGroup(
    @Embedded
    val exercise: ExerciseEntity,

    @Relation(parentColumn = "muscle_group_id", entityColumn = "id")
    val muscleGroup: MuscleGroupEntity
)
