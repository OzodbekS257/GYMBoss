package com.bossgym.app.ui.workout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.bossgym.app.BossGymApplication
import com.bossgym.app.R
import com.bossgym.app.databinding.FragmentNewExerciseBinding
import com.bossgym.app.databinding.ItemSetInputBinding
import com.bossgym.app.utils.ViewModelFactory
import com.bossgym.app.viewmodels.NewExerciseUiState
import com.bossgym.app.viewmodels.NewExerciseViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Экран 2 — «Новое упражнение».
 *
 * Полноценная форма упражнения: выбор из справочника, время отдыха,
 * заметка и таблица подходов. Открывается и для создания нового
 * упражнения в тренировке, и для редактирования уже добавленного.
 */
class NewExerciseFragment : Fragment() {

    private var _binding: FragmentNewExerciseBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val viewModel: NewExerciseViewModel by viewModels {
        ViewModelFactory(requireActivity().application as BossGymApplication)
    }

    /** Сколько строк подходов нарисовано сейчас — пересобираем только при изменении числа. */
    private var renderedSetCount = -1
    private var renderedCatalogSize = -1

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNewExerciseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val args = requireArguments()
        viewModel.start(
            workoutId = args.getLong(ARG_WORKOUT_ID),
            preselectedExerciseId = args.getLong(ARG_EXERCISE_ID, -1).takeIf { it != -1L },
            editWorkoutExerciseId = args.getLong(ARG_WORKOUT_EXERCISE_ID, -1).takeIf { it != -1L }
        )

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.etNote.doAfterTextChanged { viewModel.onNoteChanged(it?.toString().orEmpty()) }
        binding.btnAddSet.setOnClickListener { viewModel.onAddSet() }
        binding.btnSave.setOnClickListener { viewModel.onSaveClicked() }
        setupRestPresets()

        observeViewModel()
    }

    private fun setupRestPresets() {
        val options = listOf(
            binding.optionRest30 to 30,
            binding.optionRest60 to 60,
            binding.optionRest90 to 90,
            binding.optionRest120 to 120
        )
        options.forEach { (view, seconds) ->
            view.setOnClickListener { viewModel.onRestSecondsSelected(seconds) }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: NewExerciseUiState) {
        binding.loadingIndicator.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.scrollContent.visibility = if (state.isLoading) View.INVISIBLE else View.VISIBLE
        binding.tvScreenTitle.text = getString(
            if (state.isEditMode) R.string.new_exercise_title_edit else R.string.new_exercise_title_create
        ).uppercase()

        if (state.isLoading) return

        renderCatalogDropdown(state)
        renderRestPresets(state.restSeconds)
        renderSets(state.sets)
        binding.btnSave.isEnabled = !state.isSaving

        state.errorMessage?.let { code ->
            showSnackbar(errorText(code))
            viewModel.onErrorShown()
        }

        if (state.isSaved) {
            showSnackbar(getString(R.string.new_exercise_saved))
            findNavController().navigateUp()
        }
    }

    /** Раскрывающийся список справочника упражнений (ExposedDropdownMenu). */
    private fun renderCatalogDropdown(state: NewExerciseUiState) {
        if (renderedCatalogSize != state.catalog.size) {
            val names = state.catalog.map { it.name }
            val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, names)
            binding.actvExercise.setAdapter(adapter)
            binding.actvExercise.setOnItemClickListener { _, _, position, _ ->
                viewModel.onExerciseSelected(state.catalog[position])
            }
            renderedCatalogSize = state.catalog.size
        }
        val currentText = state.selectedExercise?.name.orEmpty()
        if (binding.actvExercise.text?.toString() != currentText) {
            binding.actvExercise.setText(currentText, false)
        }
        // Смена упражнения для уже существующей записи усложнила бы модель
        // данных без практической пользы — в режиме редактирования выбор заблокирован.
        binding.actvExercise.isEnabled = !state.isEditMode
    }

    private fun renderRestPresets(selectedSeconds: Int) {
        val options = listOf(
            binding.optionRest30 to 30,
            binding.optionRest60 to 60,
            binding.optionRest90 to 90,
            binding.optionRest120 to 120
        )
        options.forEach { (view, seconds) ->
            val isSelected = seconds == selectedSeconds
            view.isSelected = isSelected
            view.setBackgroundResource(if (isSelected) R.drawable.bg_pill_button_selected else R.drawable.bg_pill_button)
            view.setTextColor(resources.getColor(if (isSelected) R.color.text_primary else R.color.text_secondary, null))
        }
    }

    /** Перестраивает таблицу подходов только когда меняется число строк — иначе слетал бы ввод. */
    private fun renderSets(sets: List<com.bossgym.app.viewmodels.SetInput>) {
        if (renderedSetCount != sets.size) {
            binding.containerSets.removeAllViews()
            sets.forEachIndexed { index, set -> binding.containerSets.addView(buildSetRow(index, set)) }
            renderedSetCount = sets.size
        }
    }

    private fun buildSetRow(index: Int, set: com.bossgym.app.viewmodels.SetInput): View {
        val rowBinding = ItemSetInputBinding.inflate(layoutInflater, binding.containerSets, false)
        rowBinding.tvSetNumber.text = String.format("%02d", index + 1)
        rowBinding.etWeight.setText(set.weight)
        rowBinding.etReps.setText(set.reps)
        rowBinding.etWeight.doAfterTextChanged { viewModel.onSetWeightChanged(index, it?.toString().orEmpty()) }
        rowBinding.etReps.doAfterTextChanged { viewModel.onSetRepsChanged(index, it?.toString().orEmpty()) }
        rowBinding.btnRemoveSet.setOnClickListener { viewModel.onRemoveSet(index) }
        return rowBinding.root
    }

    private fun errorText(code: String): String = when (code) {
        NewExerciseViewModel.ERROR_PICK_EXERCISE -> getString(R.string.new_exercise_error_pick_exercise)
        NewExerciseViewModel.ERROR_EMPTY_SETS -> getString(R.string.new_exercise_error_sets)
        NewExerciseViewModel.ERROR_WEIGHT -> getString(R.string.new_exercise_error_weight)
        NewExerciseViewModel.ERROR_REPS -> getString(R.string.new_exercise_error_reps)
        else -> code
    }

    private fun showSnackbar(text: String) {
        Snackbar.make(binding.root, text, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.containerSets.removeAllViews()
        _binding = null
    }

    companion object {
        private const val ARG_WORKOUT_ID = "workout_id"
        private const val ARG_EXERCISE_ID = "exercise_id"
        private const val ARG_WORKOUT_EXERCISE_ID = "workout_exercise_id"

        /** Создание нового упражнения в тренировке — упражнение уже выбрано в справочнике. */
        fun argsForCreate(workoutId: Long, exerciseId: Long): Bundle = bundleOf(
            ARG_WORKOUT_ID to workoutId,
            ARG_EXERCISE_ID to exerciseId
        )

        /** Редактирование уже добавленного упражнения тренировки. */
        fun argsForEdit(workoutId: Long, workoutExerciseId: Long): Bundle = bundleOf(
            ARG_WORKOUT_ID to workoutId,
            ARG_WORKOUT_EXERCISE_ID to workoutExerciseId
        )
    }
}
