package com.bossgym.app.ui.workout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.bossgym.app.BossGymApplication
import com.bossgym.app.R
import com.bossgym.app.data.model.Workout
import com.bossgym.app.data.model.WorkoutExercise
import com.bossgym.app.databinding.DialogRenameWorkoutBinding
import com.bossgym.app.databinding.FragmentWorkoutBinding
import com.bossgym.app.utils.Formatters
import com.bossgym.app.utils.ViewModelFactory
import com.bossgym.app.viewmodels.WorkoutMessage
import com.bossgym.app.viewmodels.WorkoutUiState
import com.bossgym.app.viewmodels.WorkoutViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Экран 1 — «Тренировка».
 *
 * Показывает тренировку текущего дня: прогресс выполнения, список упражнений
 * с подходами и кнопку добавления. Все данные приходят из [WorkoutViewModel],
 * фрагмент только рисует состояние и передаёт нажатия обратно.
 */
class WorkoutFragment : Fragment() {

    private var _binding: FragmentWorkoutBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val viewModel: WorkoutViewModel by viewModels {
        ViewModelFactory(requireActivity().application as BossGymApplication)
    }

    private lateinit var adapter: WorkoutExerciseAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWorkoutBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupList()
        setupClickListeners()
        observeViewModel()
    }

    private fun setupList() {
        adapter = WorkoutExerciseAdapter(
            // Нажатие на строку засчитывает очередной подход.
            onExerciseClick = { exercise ->
                viewModel.onExerciseClicked(exercise.id, exercise.name)
            },
            // Нажатие на кружок закрывает или открывает упражнение целиком.
            onCheckClick = { exercise ->
                viewModel.onExerciseCheckClicked(exercise.id, exercise.isCompleted, exercise.name)
            },
            // Долгое нажатие — меню действий: открыть, изменить, удалить.
            onExerciseLongClick = ::showExerciseActionsDialog
        )
        binding.rvExercises.adapter = adapter
    }

    private fun setupClickListeners() {
        binding.btnAddExercise.setOnClickListener {
            val workoutId = viewModel.workoutId
            if (workoutId == null) {
                showSnackbar(getString(R.string.workout_empty_title))
                return@setOnClickListener
            }
            AddExerciseBottomSheet.newInstance(workoutId)
                .show(childFragmentManager, AddExerciseBottomSheet.TAG)
        }

        // Экран выбора упражнения возвращает результат вместо прямого
        // добавления — дальше пользователь настраивает подходы (неделя 6).
        childFragmentManager.setFragmentResultListener(
            AddExerciseBottomSheet.RESULT_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            val workoutId = viewModel.workoutId ?: return@setFragmentResultListener
            val exerciseId = bundle.getLong(AddExerciseBottomSheet.RESULT_EXERCISE_ID)
            findNavController().navigate(
                R.id.newExerciseFragment,
                NewExerciseFragment.argsForCreate(workoutId, exerciseId)
            )
        }

        // Название тренировки меняется долгим нажатием на заголовок.
        binding.tvWorkoutTitle.setOnLongClickListener {
            showRenameDialog()
            true
        }

    }

    /** Подписки на состояние и разовые сообщения. */
    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            // repeatOnLifecycle останавливает сбор, пока экран не виден:
            // фоновая подписка на базу не тратит батарею.
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect(::render)
                }
                launch {
                    viewModel.messages.collect(::showMessage)
                }
            }
        }
    }

    private fun render(state: WorkoutUiState) {
        binding.tvDateLabel.text = getString(
            R.string.workout_today_prefix,
            Formatters.formatDayAndMonth(state.date)
        ).uppercase()

        binding.loadingIndicator.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.emptyState.visibility = if (state.isEmpty) View.VISIBLE else View.GONE

        state.errorMessage?.let(::showSnackbar)

        val workout = state.workout
        if (workout == null) {
            binding.tvWorkoutTitle.text = getString(R.string.app_name)
            adapter.submitList(emptyList())
            return
        }

        binding.tvWorkoutTitle.text = workout.title.uppercase()
        renderProgress(workout)
        adapter.submitList(workout.exercises)
    }

    /** Карточка выполнения тренировки: кольцо, счётчик и подпись. */
    private fun renderProgress(workout: Workout) {
        val counter = getString(
            R.string.workout_progress_counter,
            workout.completedExercises,
            workout.totalExercises
        )
        binding.tvProgressCounter.text = counter
        binding.tvExercisesCounter.text = counter

        binding.progressRing.setProgressCompat(workout.progressPercent, true)
        binding.progressBarLine.setProgressCompat(workout.progressPercent, true)

        binding.tvProgressSubtitle.text = if (workout.remainingExercises == 0) {
            getString(R.string.workout_progress_done)
        } else {
            getString(
                R.string.workout_progress_remaining,
                workout.remainingExercises,
                Formatters.plural(
                    count = workout.remainingExercises,
                    one = "упражнение",
                    few = "упражнения",
                    many = "упражнений"
                )
            )
        }
    }

    /** Долгое нажатие на упражнение: открыть, изменить настройки или удалить. */
    private fun showExerciseActionsDialog(exercise: WorkoutExercise) {
        val workoutId = viewModel.workoutId ?: return
        val actions = arrayOf(
            getString(R.string.exercise_row_actions_open),
            getString(R.string.exercise_row_actions_edit),
            getString(R.string.exercise_row_actions_delete)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(exercise.name)
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> findNavController().navigate(
                        R.id.exerciseDetailFragment,
                        ExerciseDetailFragment.args(workoutId, exercise.id)
                    )
                    1 -> findNavController().navigate(
                        R.id.newExerciseFragment,
                        NewExerciseFragment.argsForEdit(workoutId, exercise.id)
                    )
                    2 -> showDeleteDialog(exercise)
                }
            }
            .show()
    }

    /** Подтверждение удаления: случайное долгое нажатие не стирает данные. */
    private fun showDeleteDialog(exercise: WorkoutExercise) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_delete_title)
            .setMessage(getString(R.string.dialog_delete_message, exercise.name))
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.dialog_delete_confirm) { _, _ ->
                viewModel.onExerciseDeleteConfirmed(exercise.id, exercise.name)
            }
            .show()
    }

    /** Диалог переименования тренировки. */
    private fun showRenameDialog() {
        val dialogBinding = DialogRenameWorkoutBinding.inflate(layoutInflater)
        dialogBinding.etWorkoutTitle.setText(viewModel.uiState.value.workout?.title.orEmpty())

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.workout_rename_title)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.dialog_save) { _, _ ->
                viewModel.onWorkoutRenamed(dialogBinding.etWorkoutTitle.text.toString())
            }
            .show()
    }

    private fun showMessage(message: WorkoutMessage) {
        val snackbar = Snackbar.make(binding.root, message.text, Snackbar.LENGTH_SHORT)
            .setAnchorView(binding.btnAddExercise)
        val action = message.action
        if (message.actionLabel != null && action != null) {
            snackbar.setAction(message.actionLabel) { action() }
        }
        snackbar.show()
    }

    private fun showSnackbar(text: String) {
        Snackbar.make(binding.root, text, Snackbar.LENGTH_SHORT)
            .setAnchorView(binding.btnAddExercise)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // RecyclerView держит ссылку на адаптер, адаптер — на View фрагмента.
        binding.rvExercises.adapter = null
        _binding = null
    }
}
