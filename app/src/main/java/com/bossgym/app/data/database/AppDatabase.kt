package com.bossgym.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.bossgym.app.data.database.dao.ExerciseDao
import com.bossgym.app.data.database.dao.WorkoutDao
import com.bossgym.app.data.database.entity.ExerciseEntity
import com.bossgym.app.data.database.entity.ExerciseSetEntity
import com.bossgym.app.data.database.entity.MuscleGroupEntity
import com.bossgym.app.data.database.entity.WorkoutEntity
import com.bossgym.app.data.database.entity.WorkoutExerciseEntity

/**
 * База данных приложения.
 *
 * Пять таблиц: три основные ([MuscleGroupEntity], [ExerciseEntity],
 * [WorkoutEntity]), связующая [WorkoutExerciseEntity] для связи
 * «многие-ко-многим» и [ExerciseSetEntity] с подходами.
 */
@Database(
    entities = [
        MuscleGroupEntity::class,
        ExerciseEntity::class,
        WorkoutEntity::class,
        WorkoutExerciseEntity::class,
        ExerciseSetEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun workoutDao(): WorkoutDao

    abstract fun exerciseDao(): ExerciseDao

    companion object {

        private const val DATABASE_NAME = "bossgym.db"

        @Volatile
        private var instance: AppDatabase? = null

        /** Единственный экземпляр базы на всё приложение. */
        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
    }
}
