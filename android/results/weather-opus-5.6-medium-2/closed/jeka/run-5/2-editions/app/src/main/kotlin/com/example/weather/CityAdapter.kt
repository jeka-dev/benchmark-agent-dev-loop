package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.AsyncDifferConfig
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView

class CityAdapter : ListAdapter<City, CityAdapter.CityHolder>(
    // The list is short: no need of a background thread, which would update it after the text below it.
    AsyncDifferConfig.Builder(CityDiff).setBackgroundThreadExecutor(Runnable::run).build()
) {

    class CityHolder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.name)
        val temperature: TextView = view.findViewById(R.id.temperature)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        CityHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_city, parent, false))

    override fun onBindViewHolder(holder: CityHolder, position: Int) {
        val city = getItem(position)
        holder.name.text = city.name
        holder.temperature.text = city.temperatureText
    }

    private object CityDiff : DiffUtil.ItemCallback<City>() {
        override fun areItemsTheSame(oldItem: City, newItem: City) = oldItem.name == newItem.name
        override fun areContentsTheSame(oldItem: City, newItem: City) = oldItem == newItem
    }
}
