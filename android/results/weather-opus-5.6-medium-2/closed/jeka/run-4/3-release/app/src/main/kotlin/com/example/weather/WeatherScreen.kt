package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Shows a [WeatherState] in the views of `activity_main`. */
class WeatherScreen(root: View, onRefresh: () -> Unit) {

    private val noConnection: View = root.findViewById(R.id.no_connection)
    private val cities = CityAdapter()
    private val paidVersion = PaidVersionAdapter()

    init {
        root.findViewById<RecyclerView>(R.id.cities).let {
            it.layoutManager = LinearLayoutManager(root.context)
            it.adapter = ConcatAdapter(cities, paidVersion)
        }
        root.findViewById<View>(R.id.refresh).setOnClickListener { onRefresh() }
    }

    fun show(state: WeatherState) {
        noConnection.visibility = if (state.noConnection) View.VISIBLE else View.GONE
        cities.show(state.cities)
        paidVersion.show(state.hasMoreCities)
    }
}

private class CityAdapter : RecyclerView.Adapter<CityAdapter.Holder>() {

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.name)
        val temperature: TextView = view.findViewById(R.id.temperature)
    }

    private var cities = emptyList<City>()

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
        holder.temperature.text = city.temperatureText
    }
}

/** The text below the cities: a single row, or none. */
private class PaidVersionAdapter : RecyclerView.Adapter<PaidVersionAdapter.Holder>() {

    class Holder(view: View) : RecyclerView.ViewHolder(view)

    private var visible = false

    fun show(newVisible: Boolean) {
        if (newVisible == visible) return
        visible = newVisible
        notifyDataSetChanged()
    }

    override fun getItemCount() = if (visible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_paid_version, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit
}
