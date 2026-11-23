package com.bossgym.app.ui.workout

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bossgym.app.R
import com.bossgym.app.data.model.ExerciseSet
import com.bossgym.app.databinding.ItemSetStatusBinding
import com.bossgym.app.utils.Formatters

/**
 * Список подходов на экране «Упражнение».
 *
 * В отличие от [WorkoutExerciseAdapter], здесь виден каждый подход сразу —
 * пользователь ставит и снимает отметку на любой строке, а не только на
 * следующей по очереди.
 */
class ExerciseSetStatusAdapter(
    isBodyweight: Boolean,
    private val onSetClicked: (ExerciseSet) -> Unit
) : ListAdapter<ExerciseSet, ExerciseSetStatusAdapter.ViewHolder>(DIFF_CALLBACK) {

    /** Обновляется при каждой перерисовке — упражнение экрана не меняется, но так безопаснее. */
    var isBodyweight: Boolean = isBodyweight
        set(value) {
            if (field != value) {
                field = value
                notifyItemRangeChanged(0, itemCount)
            }
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSetStatusBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), isBodyweight, onSetClicked)
    }

    class ViewHolder(private val binding: ItemSetStatusBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(set: ExerciseSet, isBodyweight: Boolean, onClick: (ExerciseSet) -> Unit) {
            val context = binding.root.context
            binding.tvSetNumber.text = String.format("%02d", set.setNumber)
            binding.tvSetWeight.text = if (isBodyweight) {
                context.getString(R.string.exercise_bodyweight)
            } else {
                context.getString(R.string.exercise_weight_kg, Formatters.formatWeight(set.weight))
            }
            binding.tvSetReps.text = set.reps.toString()

            binding.root.setBackgroundResource(
                if (set.isDone) R.drawable.bg_set_row_done else R.drawable.bg_set_row
            )
            binding.ivSetStatus.setBackgroundResource(
                if (set.isDone) R.drawable.bg_check_done else R.drawable.bg_check_pending
            )
            binding.ivSetStatus.visibility = if (set.isDone) android.view.View.VISIBLE else android.view.View.INVISIBLE

            binding.root.setOnClickListener { onClick(set) }
        }
    }

    private companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<ExerciseSet>() {
            override fun areItemsTheSame(oldItem: ExerciseSet, newItem: ExerciseSet) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: ExerciseSet, newItem: ExerciseSet) = oldItem == newItem
        }
    }
}
