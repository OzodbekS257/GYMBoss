package com.bossgym.app.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.bossgym.app.data.database.entity.ExerciseEntity
import com.bossgym.app.data.database.entity.MuscleGroupEntity
import com.bossgym.app.data.database.relation.ExerciseWithGroup
import kotlinx.coroutines.flow.Flow

/** Запросы к справочнику упражнений и групп мышц. */
@Dao
interface ExerciseDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMuscleGroups(groups: List<MuscleGroupEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>): List<Long>

    @Insert
    suspend fun insertExercise(exercise: ExerciseEntity): Long

    @Query("SELECT * FROM muscle_groups ORDER BY name")
    fun observeMuscleGroups(): Flow<List<MuscleGroupEntity>>

    /** Весь справочник упражнений вместе с группами мышц. */
    @Transaction
    @Query("SELECT * FROM exercises ORDER BY name")
    fun observeCatalog(): Flow<List<ExerciseWithGroup>>

    @Query("SELECT COUNT(*) FROM exercises")
    suspend fun countExercises(): Int

    @Query("SELECT * FROM exercises WHERE name = :name LIMIT 1")
    suspend fun findExerciseByName(name: String): ExerciseEntity?
}
