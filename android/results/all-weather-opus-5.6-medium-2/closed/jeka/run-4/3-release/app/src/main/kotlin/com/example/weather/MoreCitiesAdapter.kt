package com.example.weather

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.weather.databinding.ItemMoreCitiesBinding

/** The text below the cities, when the edition doesn't show all of them. */
class MoreCitiesAdapter : RecyclerView.Adapter<MoreCitiesAdapter.Holder>() {

    class Holder(binding: ItemMoreCitiesBinding) : RecyclerView.ViewHolder(binding.root)

    var isVisible = false
        set(value) {
            if (field == value) return
            field = value
            if (value) notifyItemInserted(0) else notifyItemRemoved(0)
        }

    override fun getItemCount() = if (isVisible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemMoreCitiesBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit
}
