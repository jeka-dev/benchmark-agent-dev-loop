package com.example.weather

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** The row below the cities, present only when some of them are not shown. */
class GetPaidVersionAdapter : RecyclerView.Adapter<GetPaidVersionAdapter.Holder>() {

    private var visible = false

    fun show(newVisible: Boolean) {
        if (newVisible == visible) return
        visible = newVisible
        if (visible) notifyItemInserted(0) else notifyItemRemoved(0)
    }

    override fun getItemCount() = if (visible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_get_paid_version, parent, false)
    )

    override fun onBindViewHolder(holder: Holder, position: Int) = Unit

    class Holder(view: View) : RecyclerView.ViewHolder(view)
}
