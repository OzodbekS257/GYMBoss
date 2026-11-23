package com.bossgym.app

import android.app.Application
import com.bossgym.app.data.database.AppDatabase
import com.bossgym.app.data.database.DatabaseSeeder
import com.bossgym.app.data.repository.WorkoutRepository

/**
 * Класс приложения: держит базу данных и репозиторий.
 *
 * Отдельной библиотеки внедрения зависимостей в учебном проекте нет, поэтому
 * оба объекта создаются здесь один раз и живут вместе с процессом.
 */
class BossGymApplication : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    val workoutRepository: WorkoutRepository by lazy {
        WorkoutRepository(
            workoutDao = database.workoutDao(),
            exerciseDao = database.exerciseDao(),
            seeder = DatabaseSeeder(database)
        )
    }
}
