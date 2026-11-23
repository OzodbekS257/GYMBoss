package com.bossgym.app.ui.workout

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bossgym.app.R
import com.bossgym.app.data.model.WorkoutExercise
import com.bossgym.app.databinding.ItemWorkoutExerciseBinding
import com.bossgym.app.utils.Formatters

/**
 * Адаптер списка упражнений тренировки.
 *
 * [ListAdapter] сам считает разницу между списками через [DiffUtil], поэтому
 * после отметки подхода перерисовывается одна строка, а не весь список.
 */
class WorkoutExerciseAdapter(
    private val onExerciseClick: (WorkoutExercise) -> Unit,
    private val onCheckClick: (WorkoutExercise) -> Unit,
    private val onExerciseLongClick: (WorkoutExercise) -> Unit
) : ListAdapter<WorkoutExercise, WorkoutExerciseAdapter.ExerciseViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ExerciseViewHolder {
        val binding = ItemWorkoutExerciseBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ExerciseViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ExerciseViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ExerciseViewHolder(
        private val binding: ItemWorkoutExerciseBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.cardExercise.setOnClickListener {
                itemAt(bindingAdapterPosition)?.let(onExerciseClick)
            }
            binding.cardExercise.setOnLongClickListener {
                val item = itemAt(bindingAdapterPosition) ?: return@setOnLongClickListener false
                onExerciseLongClick(item)
                true
            }
            binding.ivCheck.setOnClickListener {
                itemAt(bindingAdapterPosition)?.let(onCheckClick)
            }
        }

        fun bind(item: WorkoutExercise) = with(binding) {
            val context = root.context

            tvName.text = item.name
            tvScheme.text = context.getString(
                R.string.exercise_scheme,
                item.totalSets,
                item.repsScheme
            )
            tvSetsProgress.text = context.getString(
                R.string.exercise_sets_progress,
                item.doneSets,
                item.totalSets
            )

            // Вес: для упражнений с собственным весом показываем подпись.
            tvWeight.text = if (item.isBodyweight || item.workingWeight <= 0.0) {
                context.getString(R.string.exercise_bodyweight)
            } else {
                context.getString(
                    R.string.exercise_weight_kg,
                    Formatters.formatWeight(item.workingWeight)
                )
            }

            // Полоса прогресса по закрытым подходам.
            progressSets.max = MAX_PROGRESS
            val percent = if (item.totalSets == 0) {
                0
            } else {
                item.doneSets * MAX_PROGRESS / item.totalSets
            }
            progressSets.setProgressCompat(percent, true)

            applyCompletionStyle(item)
        }

        /** Выполненное упражнение отмечается зелёной галочкой и бледнеет. */
        private fun applyCompletionStyle(item: WorkoutExercise) = with(binding) {
            val context = root.context
            if (item.isCompleted) {
                ivCheck.setBackgroundResource(R.drawable.bg_check_done)
                ivCheck.setImageResource(R.drawable.ic_check)
                tvName.setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                progressSets.setIndicatorColor(ContextCompat.getColor(context, R.color.success))
            } else {
                ivCheck.setBackgroundResource(R.drawable.bg_check_pending)
                ivCheck.setImageDrawable(null)
                tvName.setTextColor(ContextCompat.getColor(context, R.color.text_primary))
                progressSets.setIndicatorColor(ContextCompat.getColor(context, R.color.accent))
            }
        }

        /** Защита от нажатия во время анимации, когда позиции уже нет. */
        private fun itemAt(position: Int): WorkoutExercise? =
            if (position == RecyclerView.NO_POSITION) null else getItem(position)
    }

    private companion object {

        /** Шкала индикатора: работаем в процентах. */
        const val MAX_PROGRESS = 100

        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<WorkoutExercise>() {

            override fun areItemsTheSame(oldItem: WorkoutExercise, newItem: WorkoutExercise): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: WorkoutExercise, newItem: WorkoutExercise): Boolean =
                oldItem == newItem
        }
    }
}
