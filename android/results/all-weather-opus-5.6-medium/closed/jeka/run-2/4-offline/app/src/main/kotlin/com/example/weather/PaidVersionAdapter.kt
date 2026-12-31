package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** The last line of the list, that tells the paid version shows more cities. */
class PaidVersionAdapter : RecyclerView.Adapter<PaidVersionAdapter.Holder>() {

    class Holder(view: View) : RecyclerView.ViewHolder(view)

    var isShown = false
        set(value) {
            if (field == value) return
            field = value
            if (value) notifyItemInserted(0) else notifyItemRemoved(0)
        }

    override fun getItemCount() = if (isShown) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_paid_version, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit
}
