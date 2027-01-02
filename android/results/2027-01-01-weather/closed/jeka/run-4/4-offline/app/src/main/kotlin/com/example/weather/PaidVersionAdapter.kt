package com.example.weather

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.weather.databinding.ItemPaidVersionBinding

/** The text below the cities, when some of them are only in the paid version. */
class PaidVersionAdapter : RecyclerView.Adapter<PaidVersionAdapter.Holder>() {

    class Holder(binding: ItemPaidVersionBinding) : RecyclerView.ViewHolder(binding.root)

    var visible = false
        set(value) {
            if (field == value) return
            field = value
            if (value) notifyItemInserted(0) else notifyItemRemoved(0)
        }

    override fun getItemCount() = if (visible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemPaidVersionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit
}
