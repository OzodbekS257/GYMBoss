package com.bossgym.app.data.model

/** Подход в слое представления. */
data class ExerciseSet(
    val id: Long,
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
    val isDone: Boolean
)
