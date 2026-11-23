package com.bossgym.app.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Один подход: вес, количество повторений и отметка о выполнении.
 *
 * Связь «один-ко-многим» с [WorkoutExerciseEntity]: у упражнения в
 * тренировке несколько подходов.
 */
@Entity(
    tableName = "exercise_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["workout_exercise_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("workout_exercise_id"),
        Index(value = ["workout_exercise_id", "set_number"], unique = true)
    ]
)
data class ExerciseSetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "workout_exercise_id")
    val workoutExerciseId: Long,

    /** Номер подхода в упражнении, начиная с единицы. */
    @ColumnInfo(name = "set_number")
    val setNumber: Int,

    /** Рабочий вес в килограммах. Ноль — упражнение с собственным весом. */
    val weight: Double,

    /** Запланированное или выполненное число повторений. */
    val reps: Int,

    /** Подход выполнен. */
    @ColumnInfo(name = "is_done")
    val isDone: Boolean = false
)
