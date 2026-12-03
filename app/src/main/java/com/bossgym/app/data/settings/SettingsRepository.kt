package com.bossgym.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Единственный DataStore приложения — файл `settings.preferences_pb`. */
private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** Единицы измерения рабочего веса. */
enum class WeightUnit { KG, LB }

/** Тема оформления: палитры лежат в `values/colors.xml` (светлая) и `values-night/colors.xml` (тёмная). */
enum class AppTheme { DARK, LIGHT }

/** Настройки экрана «Профиль», подставляемые по умолчанию до первого сохранения. */
data class UserSettings(
    val userName: String = "Спортсмен BOSSGYM",
    val defaultRestSeconds: Int = 90,
    val autoTimerEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val theme: AppTheme = AppTheme.DARK,
    val memberSinceYear: Int = java.time.LocalDate.now().year
)

/**
 * Настройки пользователя (неделя 10).
 *
 * DataStore хранит пары «ключ — значение» в файле на диске и отдаёт их
 * потоком: экран подписывается один раз и получает новое значение сразу
 * после сохранения — обычная база данных здесь была бы избыточна.
 */
class SettingsRepository(private val context: Context) {

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            userName = prefs[KEY_USER_NAME] ?: UserSettings().userName,
            defaultRestSeconds = prefs[KEY_REST_SECONDS] ?: UserSettings().defaultRestSeconds,
            autoTimerEnabled = prefs[KEY_AUTO_TIMER] ?: UserSettings().autoTimerEnabled,
            soundEnabled = prefs[KEY_SOUND] ?: UserSettings().soundEnabled,
            weightUnit = (prefs[KEY_WEIGHT_UNIT] ?: WeightUnit.KG.name).let(WeightUnit::valueOf),
            theme = (prefs[KEY_THEME] ?: AppTheme.DARK.name).let(AppTheme::valueOf),
            memberSinceYear = prefs[KEY_MEMBER_SINCE] ?: UserSettings().memberSinceYear
        )
    }

    suspend fun setUserName(name: String) = update { it[KEY_USER_NAME] = name }

    suspend fun setDefaultRestSeconds(seconds: Int) = update { it[KEY_REST_SECONDS] = seconds }

    suspend fun setAutoTimerEnabled(enabled: Boolean) = update { it[KEY_AUTO_TIMER] = enabled }

    suspend fun setSoundEnabled(enabled: Boolean) = update { it[KEY_SOUND] = enabled }

    suspend fun setWeightUnit(unit: WeightUnit) = update { it[KEY_WEIGHT_UNIT] = unit.name }

    suspend fun setTheme(theme: AppTheme) = update { it[KEY_THEME] = theme.name }

    /** Год, когда пользователь пришёл в зал — используется, только если ещё не задан. */
    suspend fun ensureMemberSinceYear(year: Int) = update { prefs ->
        if (KEY_MEMBER_SINCE !in prefs) prefs[KEY_MEMBER_SINCE] = year
    }

    private suspend fun update(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(transform)
    }

    private companion object {
        val KEY_USER_NAME = stringPreferencesKey("user_name")
        val KEY_REST_SECONDS = intPreferencesKey("default_rest_seconds")
        val KEY_AUTO_TIMER = booleanPreferencesKey("auto_timer_enabled")
        val KEY_SOUND = booleanPreferencesKey("sound_enabled")
        val KEY_WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_MEMBER_SINCE = intPreferencesKey("member_since_year")
    }
}
