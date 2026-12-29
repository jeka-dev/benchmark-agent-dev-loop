package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** The row below the cities, present only when the edition hides some of them. */
class GetPaidVersionAdapter : RecyclerView.Adapter<GetPaidVersionAdapter.Holder>() {

    class Holder(view: View) : RecyclerView.ViewHolder(view)

    var isShown = false
        set(value) {
            if (field == value) return
            field = value
            if (value) notifyItemInserted(0) else notifyItemRemoved(0)
        }

    override fun getItemCount() = if (isShown) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_get_paid_version, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit
}
