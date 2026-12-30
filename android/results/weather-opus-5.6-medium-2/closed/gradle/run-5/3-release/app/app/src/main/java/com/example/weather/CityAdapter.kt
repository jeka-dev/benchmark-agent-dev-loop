package com.example.weather

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.weather.databinding.ItemCityBinding

class CityAdapter : ListAdapter<CityItem, CityAdapter.Holder>(Diff) {

    class Holder(val binding: ItemCityBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemCityBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val city = getItem(position)
        holder.binding.name.text = city.name
        holder.binding.temperature.text = city.temperature
    }

    private object Diff : DiffUtil.ItemCallback<CityItem>() {
        override fun areItemsTheSame(oldItem: CityItem, newItem: CityItem) =
            oldItem.name == newItem.name

        override fun areContentsTheSame(oldItem: CityItem, newItem: CityItem) = oldItem == newItem
    }
}
