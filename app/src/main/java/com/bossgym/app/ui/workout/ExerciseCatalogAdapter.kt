package com.bossgym.app.ui.workout

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bossgym.app.databinding.ItemExerciseCatalogBinding
import com.bossgym.app.viewmodels.CatalogItem

/** Адаптер справочника упражнений в окне «Добавить упражнение». */
class ExerciseCatalogAdapter(
    private val onItemClick: (CatalogItem) -> Unit
) : ListAdapter<CatalogItem, ExerciseCatalogAdapter.CatalogViewHolder>(DIFF_CALLBACK) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CatalogViewHolder {
        val binding = ItemExerciseCatalogBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CatalogViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CatalogViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class CatalogViewHolder(
        private val binding: ItemExerciseCatalogBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        init {
            binding.cardCatalogItem.setOnClickListener {
                val position = bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) onItemClick(getItem(position))
            }
        }

        fun bind(item: CatalogItem) = with(binding) {
            tvCatalogName.text = item.exercise.name
            tvCatalogGroup.text = buildString {
                append(item.exercise.muscleGroupName)
                append(" · ")
                append(item.exercise.defaultSets)
                append(" подх. × ")
                append(item.exercise.defaultReps)
            }

            // Уже добавленное упражнение помечено, повторно оно не добавится.
            val added = item.isAlreadyAdded
            tvCatalogState.visibility = if (added) View.VISIBLE else View.GONE
            ivCatalogAdd.visibility = if (added) View.GONE else View.VISIBLE
            root.alpha = if (added) DIMMED_ALPHA else 1f
        }
    }

    private companion object {

        const val DIMMED_ALPHA = 0.55f

        val DIFF_CALLBACK = object : DiffUtil.ItemCallback<CatalogItem>() {

            override fun areItemsTheSame(oldItem: CatalogItem, newItem: CatalogItem): Boolean =
                oldItem.exercise.id == newItem.exercise.id

            override fun areContentsTheSame(oldItem: CatalogItem, newItem: CatalogItem): Boolean =
                oldItem == newItem
        }
    }
}
