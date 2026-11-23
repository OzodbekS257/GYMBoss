package com.bossgym.app.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Связующая таблица «тренировка ↔ упражнение».
 *
 * Реализует связь «многие-ко-многим»: одна тренировка включает много
 * упражнений, одно упражнение встречается во многих тренировках. Кроме двух
 * внешних ключей строка хранит данные самой связи — порядок в списке, время
 * отдыха и заметку.
 */
@Entity(
    tableName = "workout_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workout_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exercise_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("workout_id"),
        Index("exercise_id"),
        // Одно и то же упражнение не добавляется в тренировку дважды.
        Index(value = ["workout_id", "exercise_id"], unique = true)
    ]
)
data class WorkoutExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "workout_id")
    val workoutId: Long,

    @ColumnInfo(name = "exercise_id")
    val exerciseId: Long,

    /** Порядковый номер упражнения в тренировке, начиная с нуля. */
    val position: Int,

    /** Время отдыха между подходами в секундах (экран таймера, неделя 8). */
    @ColumnInfo(name = "rest_seconds")
    val restSeconds: Int = 90,

    /** Необязательная заметка к упражнению. */
    val note: String? = null
)
