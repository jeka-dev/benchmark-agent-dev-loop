package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class CityAdapter : ListAdapter<City, CityAdapter.CityHolder>(SameCity) {

    class CityHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(R.id.name)
        private val temperature: TextView = view.findViewById(R.id.temperature)

        fun bind(city: City) {
            name.text = city.name
            temperature.text = city.temperatureText
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        CityHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_city, parent, false))

    override fun onBindViewHolder(holder: CityHolder, position: Int) = holder.bind(getItem(position))

    private object SameCity : DiffUtil.ItemCallback<City>() {
        override fun areItemsTheSame(oldItem: City, newItem: City) = oldItem.name == newItem.name
        override fun areContentsTheSame(oldItem: City, newItem: City) = oldItem == newItem
    }
}
