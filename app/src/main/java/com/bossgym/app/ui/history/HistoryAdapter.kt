package com.bossgym.app.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bossgym.app.R
import com.bossgym.app.data.model.Workout
import com.bossgym.app.databinding.ItemHistoryWorkoutBinding
import com.bossgym.app.utils.Formatters

/** Список тренировок в истории — только просмотр, тап открывает краткую сводку. */
class HistoryAdapter(
    private val onItemClicked: (Workout) -> Unit
) : ListAdapter<Workout, HistoryAdapter.ViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemHistoryWorkoutBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), onItemClicked)
    }

    class ViewHolder(private val binding: ItemHistoryWorkoutBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(workout: Workout, onClick: (Workout) -> Unit) {
            binding.tvHistoryTitle.text = workout.title
            binding.tvHistoryDate.text = Formatters.formatFullDate(workout.date)
            binding.tvHistorySubtitle.text = binding.root.context.getString(
                R.string.history_item_subtitle,
                workout.totalExercises.toString(),
                Formatters.formatWeight(workout.totalVolume)
            )
            binding.root.setOnClickListener { onClick(workout) }
        }
    }

    private companion object {
        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<Workout>() {
            override fun areItemsTheSame(oldItem: Workout, newItem: Workout) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Workout, newItem: Workout) = oldItem == newItem
        }
    }
}
