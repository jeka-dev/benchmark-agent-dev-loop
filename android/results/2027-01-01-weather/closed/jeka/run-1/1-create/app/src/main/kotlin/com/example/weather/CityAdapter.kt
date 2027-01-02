package com.example.weather

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CityAdapter : RecyclerView.Adapter<CityAdapter.CityHolder>() {

    private var cities: List<City> = emptyList()

    @SuppressLint("NotifyDataSetChanged") // The whole list is replaced by each request
    fun show(cities: List<City>) {
        if (cities == this.cities) return
        this.cities = cities
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = cities.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CityHolder =
        CityHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_city, parent, false))

    override fun onBindViewHolder(holder: CityHolder, position: Int) {
        val city = cities[position]
        holder.name.text = city.name
        holder.temperature.text = city.temperatureLabel
    }

    class CityHolder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.name)
        val temperature: TextView = view.findViewById(R.id.temperature)
    }
}
