package com.bossgym.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bossgym.app.BossGymApplication
import com.bossgym.app.R
import com.bossgym.app.data.settings.AppTheme
import com.bossgym.app.data.settings.WeightUnit
import com.bossgym.app.databinding.FragmentProfileBinding
import com.bossgym.app.utils.Formatters
import com.bossgym.app.utils.PdfExporter
import com.bossgym.app.utils.ViewModelFactory
import com.bossgym.app.viewmodels.ProfileUiState
import com.bossgym.app.viewmodels.ProfileViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Экран 5 — «Профиль».
 *
 * Показывает статистику зала и настройки на DataStore: таймер отдыха по
 * умолчанию, автозапуск, звук, единицы веса и тема оформления (неделя 10).
 * Выбор темы применяется сразу — см. [BossGymApplication].
 */
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val viewModel: ProfileViewModel by viewModels {
        ViewModelFactory(requireActivity().application as BossGymApplication)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rowEditName.setOnClickListener { showEditNameDialog() }
        setupRestPresets()
        setupUnitToggle()
        setupThemeToggle()

        binding.switchAutoTimer.setOnCheckedChangeListener { button, isChecked ->
            if (button.isPressed) viewModel.onAutoTimerToggled(isChecked)
        }
        binding.switchSound.setOnCheckedChangeListener { button, isChecked ->
            if (button.isPressed) viewModel.onSoundToggled(isChecked)
        }
        binding.btnExportPdf.setOnClickListener { exportDiary() }

        observeViewModel()
    }

    private fun setupRestPresets() {
        listOf(binding.optionRest60 to 60, binding.optionRest90 to 90, binding.optionRest120 to 120)
            .forEach { (view, seconds) -> view.setOnClickListener { viewModel.onRestSecondsSelected(seconds) } }
    }

    private fun setupUnitToggle() {
        binding.optionUnitKg.setOnClickListener { viewModel.onWeightUnitSelected(WeightUnit.KG) }
        binding.optionUnitLb.setOnClickListener { viewModel.onWeightUnitSelected(WeightUnit.LB) }
    }

    private fun setupThemeToggle() {
        binding.optionThemeDark.setOnClickListener { viewModel.onThemeSelected(AppTheme.DARK) }
        binding.optionThemeLight.setOnClickListener { viewModel.onThemeSelected(AppTheme.LIGHT) }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: ProfileUiState) {
        if (state.isLoading) return

        binding.tvUserName.text = state.settings.userName
        binding.tvAvatarLetter.text = state.settings.userName.trim().firstOrNull()?.uppercase() ?: "?"
        binding.tvMemberSince.text = getString(R.string.profile_member_since, state.settings.memberSinceYear)

        setTile(binding.tileYears, R.string.profile_stat_years, getString(R.string.profile_stat_years_value, formatYears(state.yearsInGym)), R.color.text_primary)
        setTile(binding.tileWorkouts, R.string.profile_stat_workouts, state.totalWorkouts.toString(), R.color.accent)
        setTile(binding.tileWeight, R.string.profile_stat_weight, getString(R.string.exercise_weight_kg, Formatters.formatWeight(state.avgWorkingWeight)), R.color.success)
        setTile(binding.tileAvgTime, R.string.profile_stat_avg_time, getString(R.string.progress_stat_avg_workout_value, state.avgWorkoutMinutes), R.color.text_primary)

        renderPillGroup(
            listOf(binding.optionRest60 to 60, binding.optionRest90 to 90, binding.optionRest120 to 120),
            state.settings.defaultRestSeconds
        )
        renderPillGroup(
            listOf(binding.optionUnitKg to WeightUnit.KG, binding.optionUnitLb to WeightUnit.LB),
            state.settings.weightUnit
        )
        renderPillGroup(
            listOf(binding.optionThemeDark to AppTheme.DARK, binding.optionThemeLight to AppTheme.LIGHT),
            state.settings.theme
        )

        binding.switchAutoTimer.isChecked = state.settings.autoTimerEnabled
        binding.switchSound.isChecked = state.settings.soundEnabled
    }

    private fun <T> renderPillGroup(options: List<Pair<TextView, T>>, selected: T) {
        options.forEach { (view, value) ->
            val isSelected = value == selected
            view.setBackgroundResource(if (isSelected) R.drawable.bg_pill_button_selected else R.drawable.bg_pill_button)
            view.setTextColor(resources.getColor(if (isSelected) R.color.on_accent else R.color.text_secondary, null))
        }
    }

    private fun setTile(tile: com.bossgym.app.databinding.ItemStatTileBinding, labelRes: Int, value: String, colorRes: Int) {
        tile.tvTileLabel.setText(labelRes)
        tile.tvTileValue.text = value
        tile.tvTileValue.setTextColor(resources.getColor(colorRes, null))
        tile.tvTileCaption.visibility = View.GONE
    }

    private fun formatYears(years: Double): String = String.format(java.util.Locale("ru"), "%.1f", years)

    private fun showEditNameDialog() {
        val input = EditText(requireContext()).apply {
            setText(viewModel.uiState.value.settings.userName)
            setPadding(48, 32, 48, 32)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.profile_edit_name)
            .setView(input)
            .setNegativeButton(R.string.dialog_cancel, null)
            .setPositiveButton(R.string.dialog_save) { _, _ -> viewModel.onUserNameChanged(input.text.toString()) }
            .show()
    }

    private fun exportDiary() {
        viewLifecycleOwner.lifecycleScope.launch {
            val state = viewModel.uiState.value
            if (!state.hasFinishedWorkouts) {
                showSnackbar(getString(R.string.profile_export_empty))
                return@launch
            }
            runCatching {
                val repository = (requireActivity().application as BossGymApplication).workoutRepository
                val allWorkouts = repository.observeAllWorkouts().first()
                val uri = PdfExporter.exportWorkouts(requireContext(), allWorkouts)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(shareIntent, getString(R.string.profile_export_pdf)))
                showSnackbar(getString(R.string.profile_export_success, "bossgym_diary.pdf"))
            }.onFailure {
                showSnackbar("Не удалось создать PDF: ${it.message ?: ""}")
            }
        }
    }

    private fun showSnackbar(text: String) {
        Snackbar.make(binding.root, text, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
