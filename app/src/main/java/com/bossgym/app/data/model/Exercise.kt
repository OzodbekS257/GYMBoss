package com.bossgym.app.data.model

/** Упражнение из справочника в слое представления. */
data class Exercise(
    val id: Long,
    val name: String,
    val muscleGroupId: Long,
    val muscleGroupName: String,
    val isBodyweight: Boolean,
    val defaultSets: Int,
    val defaultReps: Int
)
