package com.bossgym.app.ui.workout

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.setFragmentResult
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bossgym.app.BossGymApplication
import com.bossgym.app.R
import com.bossgym.app.databinding.BottomSheetAddExerciseBinding
import com.bossgym.app.utils.ViewModelFactory
import com.bossgym.app.viewmodels.AddExerciseViewModel
import com.bossgym.app.viewmodels.CatalogItem
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Окно выбора упражнения из справочника.
 *
 * Выбор упражнения не добавляет его в тренировку напрямую — управление
 * передаётся экрану «Новое упражнение» ([NewExerciseFragment]), где
 * задаются время отдыха, заметка и подходы.
 */
class AddExerciseBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetAddExerciseBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val viewModel: AddExerciseViewModel by viewModels {
        ViewModelFactory(requireActivity().application as BossGymApplication)
    }

    private lateinit var adapter: ExerciseCatalogAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = BottomSheetAddExerciseBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.setWorkoutId(requireArguments().getLong(ARG_WORKOUT_ID))

        adapter = ExerciseCatalogAdapter(::onCatalogItemClicked)
        binding.rvCatalog.adapter = adapter

        binding.etSearch.doAfterTextChanged { text ->
            viewModel.onQueryChanged(text?.toString().orEmpty())
        }

        observeViewModel()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.items.collect { items ->
                        adapter.submitList(items)
                        binding.tvCatalogEmpty.visibility =
                            if (items.isEmpty()) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.muscleGroups.collect(::renderMuscleGroupChips)
                }
            }
        }
    }

    /** Чипы групп мышц: «Все» плюс по чипу на каждую группу из справочника. */
    private fun renderMuscleGroupChips(groups: List<String>) {
        val chipGroup = binding.chipGroupMuscles
        // Список групп приходит из базы один раз, лишние перерисовки не нужны.
        if (chipGroup.childCount == groups.size + 1) return

        chipGroup.removeAllViews()
        chipGroup.addView(createChip(getString(R.string.add_exercise_all_groups), null, checked = true))
        groups.forEach { group -> chipGroup.addView(createChip(group, group, checked = false)) }
    }

    private fun createChip(label: String, group: String?, checked: Boolean): Chip {
        val chip = Chip(requireContext(), null, com.google.android.material.R.attr.chipStyle).apply {
            text = label
            isCheckable = true
            isChecked = checked
            setChipBackgroundColorResource(R.color.chip_container)
            setTextColor(resources.getColorStateList(R.color.chip_label, context.theme))
            setChipStrokeColorResource(R.color.chip_stroke)
            chipStrokeWidth = resources.displayMetrics.density
            isCheckedIconVisible = false
        }
        chip.setOnClickListener {
            if (chip.isChecked) viewModel.onGroupSelected(group)
        }
        return chip
    }

    /**
     * Выбор упражнения из справочника не добавляет его сразу со значениями
     * по умолчанию, а открывает экран «Новое упражнение»: там задаются
     * время отдыха, заметка и подходы (неделя 6).
     */
    private fun onCatalogItemClicked(item: CatalogItem) {
        if (item.isAlreadyAdded) {
            showSnackbar(getString(R.string.add_exercise_already_in_workout, item.exercise.name))
            return
        }
        setFragmentResult(RESULT_KEY, bundleOf(RESULT_EXERCISE_ID to item.exercise.id))
        dismiss()
    }

    private fun showSnackbar(text: String) {
        Snackbar.make(binding.root, text, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.rvCatalog.adapter = null
        _binding = null
    }

    companion object {

        const val TAG = "AddExerciseBottomSheet"

        /** Ключ результата: id выбранного упражнения передаётся вызывающему фрагменту. */
        const val RESULT_KEY = "add_exercise_result"
        const val RESULT_EXERCISE_ID = "exercise_id"

        private const val ARG_WORKOUT_ID = "workout_id"

        fun newInstance(workoutId: Long): AddExerciseBottomSheet =
            AddExerciseBottomSheet().apply {
                arguments = bundleOf(ARG_WORKOUT_ID to workoutId)
            }
    }
}
