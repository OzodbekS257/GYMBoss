package com.bossgym.app.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * Тренировка за конкретный день: «Грудь + трицепс» 8 сентября.
 *
 * Одна тренировка содержит много упражнений — связь «один-ко-многим»
 * с [WorkoutExerciseEntity].
 */
@Entity(
    tableName = "workouts",
    // Одна тренировка на день: повторная вставка той же даты отклоняется.
    indices = [Index(value = ["date"], unique = true)]
)
data class WorkoutEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Заголовок тренировки — обычно перечисление групп мышц. */
    val title: String,

    /** Дата тренировки. Хранится числом дней от 1970-01-01 (см. Converters). */
    val date: LocalDate,

    /** Тренировка завершена пользователем на экране «Готово!». */
    @ColumnInfo(name = "is_finished")
    val isFinished: Boolean = false,

    /** Момент старта в миллисекундах — нужен для подсчёта длительности. */
    @ColumnInfo(name = "started_at")
    val startedAt: Long? = null,

    /** Момент завершения в миллисекундах. */
    @ColumnInfo(name = "finished_at")
    val finishedAt: Long? = null
)
