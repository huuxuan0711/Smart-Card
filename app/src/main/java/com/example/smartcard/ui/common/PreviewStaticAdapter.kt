package com.example.smartcard.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/** A header/footer section in the same scrolling viewport as the data rows. */
internal class PreviewStaticAdapter(
    val layout: Int,
    private val bind: (View) -> Unit
) : RecyclerView.Adapter<PreviewStaticAdapter.Holder>() {
    override fun getItemCount() = 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context).inflate(layout, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) = bind(holder.itemView)

    class Holder(view: View) : RecyclerView.ViewHolder(view)
}
