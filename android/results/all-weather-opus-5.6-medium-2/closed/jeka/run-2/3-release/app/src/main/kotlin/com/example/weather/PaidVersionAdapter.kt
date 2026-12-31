package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** The text below the cities, inviting to get the paid version. It scrolls with them. */
class PaidVersionAdapter : RecyclerView.Adapter<PaidVersionAdapter.TextHolder>() {

    class TextHolder(view: View) : RecyclerView.ViewHolder(view)

    var isShown = false
        set(value) {
            if (field == value) return
            field = value
            if (value) notifyItemInserted(0) else notifyItemRemoved(0)
        }

    override fun getItemCount() = if (isShown) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        TextHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_paid_version, parent, false))

    override fun onBindViewHolder(holder: TextHolder, position: Int) = Unit
}
