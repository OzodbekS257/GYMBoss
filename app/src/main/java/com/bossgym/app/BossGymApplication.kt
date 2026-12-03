package com.bossgym.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.bossgym.app.data.database.AppDatabase
import com.bossgym.app.data.database.DatabaseSeeder
import com.bossgym.app.data.repository.WorkoutRepository
import com.bossgym.app.data.settings.AppTheme
import com.bossgym.app.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * Класс приложения: держит базу данных, репозиторий и настройки.
 *
 * Отдельной библиотеки внедрения зависимостей в учебном проекте нет, поэтому
 * все объекты создаются здесь один раз и живут вместе с процессом.
 */
class BossGymApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }

    val workoutRepository: WorkoutRepository by lazy {
        WorkoutRepository(
            workoutDao = database.workoutDao(),
            exerciseDao = database.exerciseDao(),
            seeder = DatabaseSeeder(database)
        )
    }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }

    override fun onCreate() {
        super.onCreate()

        // Тему нужно выставить до создания первой Activity, иначе на старте
        // мелькнёт не тот вариант. Одно чтение маленького файла настроек
        // допустимо — так делают, чтобы избежать вспышки.
        val savedTheme = runCatching { runBlocking { settingsRepository.settings.first().theme } }
            .getOrDefault(AppTheme.DARK)
        applyTheme(savedTheme)

        // Дальше следим за выбором в профиле: смена режима сама пересоздаёт
        // открытые экраны, поэтому ничего перерисовывать вручную не нужно.
        appScope.launch {
            settingsRepository.settings
                .map { it.theme }
                .distinctUntilChanged()
                .collect(::applyTheme)
        }
    }

    private fun applyTheme(theme: AppTheme) {
        AppCompatDelegate.setDefaultNightMode(
            when (theme) {
                AppTheme.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                AppTheme.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            }
        )
    }
}
