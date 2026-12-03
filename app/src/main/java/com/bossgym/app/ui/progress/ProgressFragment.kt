package com.bossgym.app.ui.progress

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.bossgym.app.BossGymApplication
import com.bossgym.app.R
import com.bossgym.app.databinding.FragmentProgressBinding
import com.bossgym.app.databinding.ItemRecordRowBinding
import com.bossgym.app.utils.Formatters
import com.bossgym.app.utils.ViewModelFactory
import com.bossgym.app.viewmodels.ChartPoint
import com.bossgym.app.viewmodels.ExerciseRecord
import com.bossgym.app.viewmodels.ProgressMetric
import com.bossgym.app.viewmodels.ProgressUiState
import com.bossgym.app.viewmodels.ProgressViewModel
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Экран 4 — «Прогресс».
 *
 * Статистика, график и личные рекорды считаются из реальных тренировок
 * пользователя ([ProgressViewModel]) — экран только рисует готовое
 * состояние и график MPAndroidChart (недели 8–9).
 */
class ProgressFragment : Fragment() {

    private var _binding: FragmentProgressBinding? = null
    private val binding get() = requireNotNull(_binding)

    private val viewModel: ProgressViewModel by viewModels {
        ViewModelFactory(requireActivity().application as BossGymApplication)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProgressBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupChart()
        setupMetricToggle()
        binding.btnHistory.setOnClickListener {
            findNavController().navigate(R.id.historyFragment)
        }
        observeViewModel()
    }

    private fun setupChart() {
        val chart = binding.lineChart
        chart.description.isEnabled = false
        chart.legend.isEnabled = false
        chart.setTouchEnabled(false)
        chart.setDrawGridBackground(false)
        chart.axisRight.isEnabled = false
        chart.setNoDataText("")
        chart.setExtraOffsets(0f, 4f, 0f, 4f)

        chart.axisLeft.apply {
            setDrawGridLines(true)
            gridColor = resources.getColor(R.color.divider, null)
            textColor = resources.getColor(R.color.text_secondary, null)
            axisMinimum = 0f
        }
        chart.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            setDrawGridLines(false)
            textColor = resources.getColor(R.color.text_secondary, null)
            granularity = 1f
        }
    }

    private fun setupMetricToggle() {
        val options = listOf(
            binding.optionMetricWeight to ProgressMetric.WEIGHT,
            binding.optionMetricReps to ProgressMetric.REPS,
            binding.optionMetricVolume to ProgressMetric.VOLUME
        )
        options.forEach { (view, metric) ->
            view.setOnClickListener { viewModel.onMetricSelected(metric) }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun render(state: ProgressUiState) {
        binding.emptyState.visibility = if (state.isEmpty) View.VISIBLE else View.GONE
        binding.scrollContent.visibility = if (state.isEmpty) View.INVISIBLE else View.VISIBLE
        if (state.isEmpty) return

        renderTiles(state)
        renderMetricToggle(state.selectedMetric)
        renderChart(state.chartPoints, state.selectedMetric)
        renderWeekActivity(state.weekActivity)
        renderRecords(state.records)
    }

    private fun renderTiles(state: ProgressUiState) {
        setTile(
            binding.tileWorkouts,
            R.string.progress_stat_workouts,
            state.totalWorkouts.toString(),
            R.color.accent,
            getString(R.string.progress_stat_volume_delta, state.workoutsThisWeek)
        )
        setTile(
            binding.tileVolume,
            R.string.progress_stat_volume,
            getString(R.string.progress_stat_volume_value, Formatters.formatWeight(state.totalVolumeTons)),
            R.color.text_primary,
            getString(R.string.progress_total_volume_row)
        )
        setTile(
            binding.tileBestResult,
            R.string.progress_stat_best_result,
            if (state.bestExerciseName != null) {
                getString(R.string.exercise_weight_kg, Formatters.formatWeight(state.bestExerciseWeight))
            } else {
                "—"
            },
            R.color.accent,
            state.bestExerciseName
        )
        setTile(
            binding.tileAvgWorkout,
            R.string.progress_stat_avg_workout,
            getString(R.string.progress_stat_avg_workout_value, state.avgWorkoutMinutes),
            R.color.success,
            null
        )
    }

    private fun setTile(tile: com.bossgym.app.databinding.ItemStatTileBinding, labelRes: Int, value: String, colorRes: Int, caption: String?) {
        tile.tvTileLabel.setText(labelRes)
        tile.tvTileValue.text = value
        tile.tvTileValue.setTextColor(resources.getColor(colorRes, null))
        if (caption.isNullOrBlank()) {
            tile.tvTileCaption.visibility = View.GONE
        } else {
            tile.tvTileCaption.visibility = View.VISIBLE
            tile.tvTileCaption.text = caption
        }
    }

    private fun renderMetricToggle(selected: ProgressMetric) {
        val options = listOf(
            binding.optionMetricWeight to ProgressMetric.WEIGHT,
            binding.optionMetricReps to ProgressMetric.REPS,
            binding.optionMetricVolume to ProgressMetric.VOLUME
        )
        options.forEach { (view, metric) ->
            val isSelected = metric == selected
            view.setBackgroundResource(if (isSelected) R.drawable.bg_pill_button_selected else R.drawable.bg_pill_button)
            view.setTextColor(resources.getColor(if (isSelected) R.color.on_accent else R.color.text_secondary, null))
        }
    }

    private fun renderChart(points: List<ChartPoint>, metric: ProgressMetric) {
        if (points.isEmpty()) {
            binding.lineChart.clear()
            return
        }
        val entries = points.mapIndexed { index, point ->
            val value = when (metric) {
                ProgressMetric.WEIGHT -> point.weight
                ProgressMetric.REPS -> point.reps.toDouble()
                ProgressMetric.VOLUME -> point.volume
            }
            Entry(index.toFloat(), value.toFloat())
        }
        val dataSet = LineDataSet(entries, "").apply {
            color = Color.parseColor("#FF7A1A")
            setCircleColor(Color.parseColor("#FF7A1A"))
            circleRadius = 4f
            lineWidth = 2.5f
            setDrawValues(false)
            setDrawFilled(true)
            fillColor = Color.parseColor("#FF7A1A")
            fillAlpha = 40
            mode = LineDataSet.Mode.CUBIC_BEZIER
        }
        binding.lineChart.xAxis.valueFormatter = IndexAxisValueFormatter(points.map { it.label })
        binding.lineChart.data = LineData(dataSet)
        binding.lineChart.invalidate()
    }

    /** Кружки Пн–Вс: заливка акцентом на дни, когда была тренировка. */
    private fun renderWeekActivity(activity: Map<DayOfWeek, Boolean>) {
        val row = binding.rowWeekActivity
        row.removeAllViews()
        DayOfWeek.entries.forEach { day ->
            val isActive = activity[day] == true
            row.addView(buildDayCell(day, isActive))
        }
    }

    private fun buildDayCell(day: DayOfWeek, isActive: Boolean): View {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = if (day != DayOfWeek.SUNDAY) resources.getDimensionPixelSize(R.dimen.spacing_xs) else 0
            }
        }
        val circleSize = resources.getDimensionPixelSize(R.dimen.exercise_check_size) * 2
        val circle = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(circleSize, circleSize)
            gravity = android.view.Gravity.CENTER
            setBackgroundResource(if (isActive) R.drawable.bg_check_done else R.drawable.bg_check_pending)
            if (isActive) {
                text = "✓"
                setTextColor(Color.WHITE)
            }
        }
        val label = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = resources.getDimensionPixelSize(R.dimen.spacing_xs) }
            text = day.getDisplayName(TextStyle.SHORT, Locale("ru")).replaceFirstChar { it.uppercase() }
            setTextColor(resources.getColor(R.color.text_secondary, null))
            textSize = 11f
        }
        container.addView(circle)
        container.addView(label)
        return container
    }

    private fun renderRecords(records: List<ExerciseRecord>) {
        binding.containerRecords.removeAllViews()
        records.forEach { record ->
            val row = ItemRecordRowBinding.inflate(layoutInflater, binding.containerRecords, false)
            row.tvRecordName.text = record.exerciseName
            row.tvRecordWeight.text = getString(R.string.exercise_weight_kg, Formatters.formatWeight(record.bestWeight))
            binding.containerRecords.addView(row.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding.lineChart.clear()
        _binding = null
    }
}
