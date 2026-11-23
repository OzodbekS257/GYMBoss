package com.bossgym.app.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Группа мышц: «Грудь», «Спина», «Ноги» и так далее.
 *
 * Справочник верхнего уровня. Одна группа мышц содержит много упражнений —
 * связь «один-ко-многим» с таблицей [ExerciseEntity].
 */
@Entity(tableName = "muscle_groups")
data class MuscleGroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Название группы мышц. Уникально — дубликаты в справочнике не нужны. */
    val name: String,

    /** Цвет метки в интерфейсе в формате #RRGGBB. */
    @ColumnInfo(name = "color_hex")
    val colorHex: String
)
