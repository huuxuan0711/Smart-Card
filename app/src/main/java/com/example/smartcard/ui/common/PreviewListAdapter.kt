package com.example.smartcard.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.smartcard.R
import kotlin.math.roundToInt

/** Reuses item XMLs and updates changed data without rebuilding the whole page. */
internal class PreviewListAdapter(private val navigate: (PreviewListItem) -> Unit) :
    ListAdapter<PreviewListItem, PreviewListAdapter.Holder>(Diff) {

    init {
        stateRestorationPolicy = StateRestorationPolicy.PREVENT_WHEN_EMPTY
    }

    override fun getItemViewType(position: Int): Int = getItem(position).kind.layout

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(LayoutInflater.from(parent.context).inflate(viewType, parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = getItem(position)
        val root = holder.itemView
        val grouped = item.kind == PreviewListItem.Kind.ROW || item.kind == PreviewListItem.Kind.APPROVER
        root.tag = item.key
        root.setPadding(root.dp(item.padding), root.dp(if (grouped) item.topPadding else item.padding),
            root.dp(item.padding), root.dp(if (grouped) item.bottomPadding else item.padding))
        if (grouped) {
            root.setBackgroundResource(when {
                itemCount == 1 -> R.drawable.bg_surface
                position == 0 -> R.drawable.bg_list_top
                position == itemCount - 1 -> R.drawable.bg_list_bottom
                else -> R.drawable.bg_list_middle
            })
        }
        root.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            bottomMargin = root.dp(if (!grouped || position == itemCount - 1) 14 else 0)
        }
        holder.row?.apply {
            setPadding(0, root.dp(if (grouped) 0 else item.topPadding), 0, root.dp(if (grouped) 0 else item.bottomPadding))
            updateLayoutParams<LinearLayout.LayoutParams> {
                topMargin = root.dp(if (item.kind == PreviewListItem.Kind.REQUEST && item.status != 0) item.badgeGap else 0)
            }
        }
        holder.title.setText(item.title)
        holder.subtitle.bindText(item.subtitle)
        holder.detail?.apply {
            setTextAppearance(if (item.detailMono) R.style.Text_ReleasePass_Mono else R.style.Text_ReleasePass_Caption)
            bindText(item.detail)
        }
        holder.meta?.bindText(item.meta)
        holder.status?.apply {
            bindText(item.status)
            setTextColor(ContextCompat.getColor(context, item.tone.color))
            setBackgroundResource(item.tone.background)
        }
        holder.iconContainer?.isVisible = item.icon != 0
        holder.icon?.apply {
            if (item.icon == 0) setImageDrawable(null) else setImageResource(item.icon)
        }
        holder.chevron?.isVisible = item.route != null
        root.setOnClickListener(if (item.route == null) null else View.OnClickListener { navigate(item) })
        root.isClickable = item.route != null
        root.isFocusable = item.route != null
    }

    override fun onCurrentListChanged(previousList: MutableList<PreviewListItem>, currentList: MutableList<PreviewListItem>) {
        super.onCurrentListChanged(previousList, currentList)
        // First/last row backgrounds also change when a neighbour is inserted or removed.
        val boundaries = listOfNotNull(previousList.firstOrNull()?.key, previousList.lastOrNull()?.key)
        val positions = mutableSetOf(0, currentList.lastIndex)
        boundaries.forEach { key -> positions += currentList.indexOfFirst { it.key == key } }
        positions.filter { it in currentList.indices }.forEach { notifyItemChanged(it, "group_boundary") }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.list_item_title)
        val subtitle: TextView = view.findViewById(R.id.list_item_subtitle)
        val status: TextView? = view.findViewById(R.id.list_item_status)
        val detail: TextView? = view.findViewById(R.id.list_item_detail)
        val meta: TextView? = view.findViewById(R.id.list_item_meta)
        val iconContainer: View? = view.findViewById(R.id.list_item_icon_container)
        val icon: ImageView? = view.findViewById(R.id.list_item_icon)
        val chevron: View? = view.findViewById(R.id.list_item_chevron)
        val row: View? = view.findViewById(R.id.list_item_row)
    }

    private object Diff : DiffUtil.ItemCallback<PreviewListItem>() {
        override fun areItemsTheSame(old: PreviewListItem, new: PreviewListItem) = old.key == new.key
        override fun areContentsTheSame(old: PreviewListItem, new: PreviewListItem) = old == new
    }

    private fun TextView.bindText(resource: Int) {
        isVisible = resource != 0
        if (resource == 0) text = "" else setText(resource)
    }

    private fun View.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
}
