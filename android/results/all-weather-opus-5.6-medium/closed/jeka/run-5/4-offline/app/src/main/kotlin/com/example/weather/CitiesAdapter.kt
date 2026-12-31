package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class CitiesAdapter : ListAdapter<City, CitiesAdapter.CityViewHolder>(CityDiff) {

    class CityViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(R.id.city_name)
        private val temperature: TextView = view.findViewById(R.id.city_temperature)

        fun bind(city: City) {
            name.text = city.name
            temperature.text = city.roundedTemperature
                ?.let { itemView.context.getString(R.string.temperature, it.toString()) }
                ?: itemView.context.getString(R.string.unknown_temperature)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        CityViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_city, parent, false))

    override fun onBindViewHolder(holder: CityViewHolder, position: Int) = holder.bind(getItem(position))

    private object CityDiff : DiffUtil.ItemCallback<City>() {
        override fun areItemsTheSame(oldItem: City, newItem: City) = oldItem.name == newItem.name
        override fun areContentsTheSame(oldItem: City, newItem: City) = oldItem == newItem
    }
}
