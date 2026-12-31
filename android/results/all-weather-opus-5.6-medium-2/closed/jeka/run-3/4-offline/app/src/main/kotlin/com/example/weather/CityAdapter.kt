package com.example.weather

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CityAdapter : RecyclerView.Adapter<CityAdapter.Holder>() {

    private var cities = emptyList<City>()

    @SuppressLint("NotifyDataSetChanged") // The whole list is replaced
    fun show(newCities: List<City>) {
        if (newCities == cities) return
        cities = newCities
        notifyDataSetChanged()
    }

    override fun getItemCount() = cities.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_city, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val city = cities[position]
        holder.name.text = city.name
        holder.temperature.text = city.temperatureText()
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.name)
        val temperature: TextView = view.findViewById(R.id.temperature)
    }
}
