package com.bossgym.app.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Упражнение из справочника: «Жим лёжа», «Отжимания на брусьях» и т. д.
 *
 * Справочник не привязан к конкретной тренировке: одно и то же упражнение
 * попадает во многие тренировки через связующую таблицу
 * [WorkoutExerciseEntity].
 */
@Entity(
    tableName = "exercises",
    foreignKeys = [
        ForeignKey(
            entity = MuscleGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["muscle_group_id"],
            // Удаление группы мышц удаляет и её упражнения — осиротевших
            // строк в справочнике не остаётся.
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("muscle_group_id"), Index(value = ["name"], unique = true)]
)
data class ExerciseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Название упражнения. */
    val name: String,

    /** Группа мышц, к которой относится упражнение. */
    @ColumnInfo(name = "muscle_group_id")
    val muscleGroupId: Long,

    /**
     * Упражнение с собственным весом (брусья, подтягивания). Для таких
     * упражнений вес снаряда не показывается.
     */
    @ColumnInfo(name = "is_bodyweight")
    val isBodyweight: Boolean = false,

    /** Сколько подходов подставлять при добавлении в тренировку. */
    @ColumnInfo(name = "default_sets")
    val defaultSets: Int = 3,

    /** Сколько повторений подставлять в каждый подход. */
    @ColumnInfo(name = "default_reps")
    val defaultReps: Int = 10,

    /** Упражнение добавлено пользователем, а не пришло из начального набора. */
    @ColumnInfo(name = "is_custom")
    val isCustom: Boolean = false
)
