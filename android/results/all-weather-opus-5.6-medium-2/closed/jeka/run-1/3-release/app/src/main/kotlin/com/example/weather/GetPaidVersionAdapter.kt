package com.example.weather

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** The text below the cities, when the edition doesn't show all of them. */
class GetPaidVersionAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private var visible = false

    fun show(visible: Boolean) {
        if (visible == this.visible) return
        this.visible = visible
        if (visible) notifyItemInserted(0) else notifyItemRemoved(0)
    }

    override fun getItemCount() = if (visible) 1 else 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return object : RecyclerView.ViewHolder(inflater.inflate(R.layout.item_get_paid_version, parent, false)) {}
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
}
