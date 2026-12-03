package com.bossgym.app.utils

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.bossgym.app.BossGymApplication
import com.bossgym.app.viewmodels.AddExerciseViewModel
import com.bossgym.app.viewmodels.ExerciseDetailViewModel
import com.bossgym.app.viewmodels.NewExerciseViewModel
import com.bossgym.app.viewmodels.ProfileViewModel
import com.bossgym.app.viewmodels.ProgressViewModel
import com.bossgym.app.viewmodels.WorkoutViewModel

/**
 * Фабрика ViewModel: передаёт репозиторий в конструктор.
 *
 * Стандартная фабрика умеет создавать только ViewModel без аргументов.
 */
class ViewModelFactory(private val application: BossGymApplication) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val repository = application.workoutRepository
        return when {
            modelClass.isAssignableFrom(WorkoutViewModel::class.java) ->
                WorkoutViewModel(repository) as T

            modelClass.isAssignableFrom(AddExerciseViewModel::class.java) ->
                AddExerciseViewModel(repository) as T

            modelClass.isAssignableFrom(NewExerciseViewModel::class.java) ->
                NewExerciseViewModel(repository) as T

            modelClass.isAssignableFrom(ExerciseDetailViewModel::class.java) ->
                ExerciseDetailViewModel(repository) as T

            modelClass.isAssignableFrom(ProgressViewModel::class.java) ->
                ProgressViewModel(repository) as T

            modelClass.isAssignableFrom(ProfileViewModel::class.java) ->
                ProfileViewModel(repository, application.settingsRepository) as T

            else -> throw IllegalArgumentException("Неизвестный класс ViewModel: ${modelClass.name}")
        }
    }
}
