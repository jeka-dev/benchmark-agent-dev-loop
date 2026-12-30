package com.example.weather

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.weather.databinding.ItemCityBinding

class CitiesAdapter : RecyclerView.Adapter<CitiesAdapter.CityHolder>() {

    class CityHolder(val binding: ItemCityBinding) : RecyclerView.ViewHolder(binding.root)

    private var cities: List<City> = emptyList()

    @SuppressLint("NotifyDataSetChanged") // The whole list is replaced by each request
    fun show(cities: List<City>) {
        if (cities == this.cities) return
        this.cities = cities
        notifyDataSetChanged()
    }

    override fun getItemCount() = cities.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        CityHolder(ItemCityBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: CityHolder, position: Int) {
        val city = cities[position]
        holder.binding.name.text = city.name
        holder.binding.temperature.text = city.temperatureText()
    }
}
