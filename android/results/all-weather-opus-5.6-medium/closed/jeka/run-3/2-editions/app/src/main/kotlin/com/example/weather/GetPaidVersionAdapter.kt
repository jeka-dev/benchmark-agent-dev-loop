package com.example.weather

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.weather.databinding.ItemGetPaidVersionBinding

/** The text below the cities: a single row, or none. */
class GetPaidVersionAdapter : RecyclerView.Adapter<GetPaidVersionAdapter.TextHolder>() {

    class TextHolder(binding: ItemGetPaidVersionBinding) : RecyclerView.ViewHolder(binding.root)

    private var visible = false

    fun show(visible: Boolean) {
        if (visible == this.visible) return
        this.visible = visible
        if (visible) notifyItemInserted(0) else notifyItemRemoved(0)
    }

    override fun getItemCount() = if (visible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        TextHolder(ItemGetPaidVersionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: TextHolder, position: Int) = Unit
}
