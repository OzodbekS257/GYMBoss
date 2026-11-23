package com.bossgym.app.ui.workout

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.getSystemService
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.bossgym.app.BossGymApplication
import com.bossgym.app.R
import com.bossgym.app.data.model.WorkoutExercise
import com.bossgym.app.databinding.FragmentExerciseDetailBinding
import com.bossgym.app.utils.Formatters
import com.bossgym.app.utils.ViewModelFactory
import com.bossgym.app.viewmodels.ExerciseDetailUiState
import com.bossgym.app.viewmodels.ExerciseDetailViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Экран 3 — «Упражнение».
 *
 * Показывает подходы, личный рекорд и круговой таймер отдыха. Экран
 * открывается долгим нажатием на упражнение главного экрана.
 */
class ExerciseDetailFragment : Fragment() {

    private var _binding: FragmentExerciseDetailBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val viewModel: ExerciseDetailViewModel by viewModels {
        ViewModelFactory(requireActivity().application as BossGymApplication)
    }

    private lateinit var setsAdapter: ExerciseSetStatusAdapter
    private var workoutId: Long = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExerciseDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        workoutId = requireArguments().getLong(ARG_WORKOUT_ID)
        val workoutExerciseId = requireArguments().getLong(ARG_WORKOUT_EXERCISE_ID)
        viewModel.start(workoutExerciseId)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnEdit.setOnClickListener {
            findNavController().navigate(
                R.id.newExerciseFragment,
                NewExerciseFragment.argsForEdit(workoutId, workoutExerciseId)
            )
        }
        binding.btnDelete.setOnClickListener { showDeleteDialog() }
        binding.btnTimerAction.setOnClickListener { viewModel.onStartPauseClicked() }
        binding.btnShowRecord.setOnClickListener { showRecordDialog() }

        setsAdapter = ExerciseSetStatusAdapter(
            isBodyweight = false,
            onSetClicked = viewModel::onSetToggled
        )
        binding.rvSets.adapter = setsAdapter

        observeViewModel()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.messages.collect(::handleMessage) }
            }
        }
    }

    private fun render(state: ExerciseDetailUiState) {
        if (state.isDeleted) {
            findNavController().navigateUp()
            return
        }
        val exercise = state.workoutExercise ?: return
        binding.tvExerciseName.text = exercise.name.uppercase()

        renderStats(exercise, state.bestWeight)
        renderTimer(state.timer)

        setsAdapter.isBodyweight = exercise.isBodyweight
        setsAdapter.submitList(exercise.sets)
    }

    private fun renderStats(exercise: WorkoutExercise, bestWeight: Double?) {
        val weightText = if (exercise.isBodyweight) {
            getString(R.string.exercise_bodyweight)
        } else {
            getString(R.string.exercise_weight_kg, Formatters.formatWeight(exercise.workingWeight))
        }
        setTile(binding.tileCurrentWeight, R.string.exercise_detail_current_weight, weightText, R.color.text_primary)

        val bestText = if (exercise.isBodyweight || bestWeight == null) {
            weightText
        } else {
            getString(R.string.exercise_weight_kg, Formatters.formatWeight(bestWeight))
        }
        setTile(binding.tileBestWeight, R.string.exercise_detail_best_weight, bestText, R.color.accent)

        setTile(
            binding.tileSetsCount,
            R.string.exercise_detail_sets_count,
            exercise.doneSets.toString(),
            R.color.text_primary
        )
        val totalReps = exercise.sets.filter { it.isDone }.sumOf { it.reps }
        setTile(binding.tileRepsCount, R.string.exercise_detail_reps_count, totalReps.toString(), R.color.success)

        binding.tvTotalVolume.text = getString(
            R.string.exercise_detail_volume_kg,
            Formatters.formatWeight(exercise.completedVolume)
        )
    }

    private fun setTile(tile: com.bossgym.app.databinding.ItemStatTileBinding, labelRes: Int, value: String, colorRes: Int) {
        tile.tvTileLabel.setText(labelRes)
        tile.tvTileValue.text = value
        tile.tvTileValue.setTextColor(resources.getColor(colorRes, null))
    }

    private fun renderTimer(timer: com.bossgym.app.viewmodels.TimerState) {
        val minutes = timer.secondsLeft / 60
        val seconds = timer.secondsLeft % 60
        binding.tvTimerValue.text = String.format("%02d:%02d", minutes, seconds)
        binding.timerRing.setProgressCompat(timer.progressPercent, true)
        binding.btnTimerAction.text = if (timer.isRunning) {
            getString(R.string.exercise_detail_pause_timer)
        } else {
            getString(R.string.exercise_detail_start_timer, timer.totalSeconds)
        }
    }

    private fun handleMessage(message: String) {
        if (message == ExerciseDetailViewModel.TIMER_FINISHED) {
            playTimerSound()
            showSnackbar(getString(R.string.exercise_detail_pause_timer))
        } else {
            showSnackbar(message)
        }
    }

    /** Звуковое и вибрационное уведомление об окончании отдыха — без аудиофайла в ресурсах. */
    private fun playTimerSound() {
        runCatching {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100).apply {
                startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
            }
        }
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requireContext().getSystemService<VibratorManager>()?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            requireContext().getSystemService<Vibrator>()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun showRecordDialog() {
        val best = viewModel.uiState.value.bestWeight
        val name = viewModel.uiState.value.workoutExercise?.name.orEmpty()
        val message = if (best == null) {
            getString(R.string.exercise_detail_record_empty)
        } else {
            getString(R.string.exercise_detail_record_message, name, Formatters.formatWeight(best))
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.exercise_detail_record_title)
            .setMessage(message)
            .setPositiveButton(R.string.finish_close, null)
            .show()
    }

    private fun showDeleteDialog() {
        val name = viewModel.uiState.value.workoutExercise?.name.orEmpty()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.dialog_delete_title)
            .setMessage(getString(R.string.dialog_delete_message, name))
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.dialog_delete_confirm) { _, _ -> viewModel.onDeleteConfirmed() }
            .show()
    }

    private fun showSnackbar(text: String) {
        Snackbar.make(binding.root, text, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.rvSets.adapter = null
        _binding = null
    }

    companion object {
        private const val ARG_WORKOUT_ID = "workout_id"
        private const val ARG_WORKOUT_EXERCISE_ID = "workout_exercise_id"

        fun args(workoutId: Long, workoutExerciseId: Long): Bundle = bundleOf(
            ARG_WORKOUT_ID to workoutId,
            ARG_WORKOUT_EXERCISE_ID to workoutExerciseId
        )
    }
}
