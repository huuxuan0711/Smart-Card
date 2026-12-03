package com.example.smartcard.ui.guide

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.example.smartcard.MainActivity
import com.example.smartcard.R
import com.example.smartcard.ReleasePassApplication
import com.example.smartcard.ui.common.LiveUiText
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.launch

class FlowGuideFragment : Fragment(R.layout.fragment_flow_guide) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val container = (requireActivity().application as ReleasePassApplication).container
        val vm = ViewModelProvider(this, container.flowGuideFactory)[FlowGuideViewModel::class.java]
        val pager = view.findViewById<ViewPager2>(R.id.flow_guide_pager)
        val previous = view.findViewById<View>(R.id.flow_guide_previous)
        val next = view.findViewById<TextView>(R.id.flow_guide_next)
        val progress = view.findViewById<LinearProgressIndicator>(R.id.flow_guide_progress)
        val adapter = Pages(vm.state.value.pages)
        pager.adapter = adapter
        pager.offscreenPageLimit = 1
        pager.setCurrentItem(vm.state.value.index, false)
        var rendering = false
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                if (!rendering && position == pager.currentItem) adapter.rows.getOrNull(position)?.let { vm.select(it.section) }
            }
        }
        pager.registerOnPageChangeCallback(callback)
        previous.setOnClickListener { vm.move(-1) }
        next.setOnClickListener {
            if (vm.state.value.index == vm.state.value.pages.lastIndex) close() else vm.move(1)
        }
        view.findViewById<View>(R.id.flow_guide_close).setOnClickListener { close() }
        viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) { pager.unregisterOnPageChangeCallback(callback); pager.adapter = null }
        })
        viewLifecycleOwner.lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect { ui ->
            rendering = true
            val changed = adapter.update(ui.pages)
            val position = ui.index
            if (pager.currentItem != position) pager.setCurrentItem(position, !changed)
            progress.max = ui.pages.size
            previous.isEnabled = position > 0
            previous.alpha = if (previous.isEnabled) 1f else .45f
            next.setText(if (position == ui.pages.lastIndex) R.string.flow_guide_done else R.string.flow_guide_next)
            val label = getString(R.string.flow_guide_position, position + 1, ui.pages.size)
            view.findViewById<TextView>(R.id.flow_guide_position).text = label
            progress.contentDescription = label
            progress.setProgressCompat(position + 1, false)
            val account = ui.account
            view.findViewById<TextView>(R.id.flow_guide_audience).text = when {
                account == null -> getString(R.string.flow_public_audience)
                ui.projectId != null -> getString(R.string.flow_current_audience, LiveUiText.roles(requireContext(), account, ui.projectId))
                account.isAdmin -> getString(R.string.flow_current_audience, getString(R.string.live_admin))
                else -> getString(R.string.flow_choose_project_audience)
            }
            rendering = false
        } } }
    }
    private fun close() {
        if (findNavController().popBackStack()) return
        val host = requireActivity() as MainActivity
        val container = (host.application as ReleasePassApplication).container
        when {
            container.auth.state.value.session == null -> host.navigate("login")
            container.projects.state.value.selected == null -> host.navigate("projects")
            else -> host.openHome()
        }
    }
    private class Pages(initial: List<FlowPage>) : RecyclerView.Adapter<Pages.Holder>() {
        var rows: List<FlowPage> = initial
            private set
        init { setHasStableIds(true) }
        override fun getItemId(position: Int) = rows[position].section.ordinal.toLong()
        fun update(next: List<FlowPage>): Boolean {
            if (rows == next) return false
            rows = next; notifyDataSetChanged(); return true
        }
        class Holder(view: View) : RecyclerView.ViewHolder(view)
        override fun getItemCount() = rows.size
        override fun onCreateViewHolder(parent: ViewGroup, type: Int) = Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_flow_guide_page, parent, false))
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val page = rows[position]
            holder.itemView.apply {
                findViewById<ImageView>(R.id.flow_page_icon).setImageResource(page.icon)
                findViewById<TextView>(R.id.flow_page_roles).setText(page.roles)
                findViewById<TextView>(R.id.flow_page_title).apply { setText(page.title); ViewCompat.setAccessibilityHeading(this, true) }
                findViewById<TextView>(R.id.flow_page_summary).setText(page.summary)
                findViewById<TextView>(R.id.flow_page_result).setText(page.result)
                findViewById<RecyclerView>(R.id.flow_page_steps).adapter = Steps(page.steps)
                scrollTo(0, 0)
            }
        }
        override fun onViewRecycled(holder: Holder) { holder.itemView.findViewById<RecyclerView>(R.id.flow_page_steps).adapter = null }
    }
    private class Steps(private val rows: List<FlowStep>) : RecyclerView.Adapter<Steps.Holder>() {
        class Holder(view: View) : RecyclerView.ViewHolder(view)
        override fun getItemCount() = rows.size
        override fun onCreateViewHolder(parent: ViewGroup, type: Int) = Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_flow_guide_step, parent, false))
        override fun onBindViewHolder(holder: Holder, position: Int) {
            val step = rows[position]
            holder.itemView.findViewById<ImageView>(R.id.flow_step_icon).setImageResource(step.icon)
            holder.itemView.findViewById<TextView>(R.id.flow_step_title).apply { setText(step.title); ViewCompat.setAccessibilityHeading(this, true) }
            holder.itemView.findViewById<TextView>(R.id.flow_step_body).setText(step.body)
        }
    }
}
