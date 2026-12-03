package com.bossgym.app.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.bossgym.app.BossGymApplication
import com.bossgym.app.R
import com.bossgym.app.data.model.Workout
import com.bossgym.app.databinding.FragmentHistoryBinding
import com.bossgym.app.utils.Formatters
import com.bossgym.app.utils.ViewModelFactory
import com.bossgym.app.viewmodels.HistoryUiState
import com.bossgym.app.viewmodels.HistoryViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

/**
 * Экран «История тренировок».
 *
 * Поиск по названию поверх уже сохранённых тренировок (неделя 11) —
 * тот же приём, что и в справочнике упражнений, но на других данных.
 */
class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val viewModel: HistoryViewModel by viewModels {
        ViewModelFactory(requireActivity().application as BossGymApplication)
    }

    private lateinit var adapter: HistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.etSearch.doAfterTextChanged { viewModel.onQueryChanged(it?.toString().orEmpty()) }

        adapter = HistoryAdapter(onItemClicked = ::showSummaryDialog)
        binding.rvHistory.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: HistoryUiState) {
        adapter.submitList(state.workouts)
        binding.tvEmpty.visibility = if (!state.isLoading && state.workouts.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Краткая карточка тренировки — детальный просмотр без перехода на другой экран. */
    private fun showSummaryDialog(workout: Workout) {
        val lines = workout.exercises.joinToString("\n") { exercise ->
            "• ${exercise.name}: ${Formatters.formatSetsScheme(exercise.totalSets, exercise.repsScheme)}"
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(workout.title)
            .setMessage("${Formatters.formatFullDate(workout.date)}\n\n$lines")
            .setPositiveButton(R.string.finish_close, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.rvHistory.adapter = null
        _binding = null
    }
}
