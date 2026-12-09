package com.example.smartcard.ui.workspace

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.smartcard.MainActivity
import com.example.smartcard.R
import com.example.smartcard.domain.model.RoleMigrationPolicy
import com.example.smartcard.ui.common.LiveUiText
import com.example.smartcard.ui.common.AppDialogs
import kotlinx.coroutines.launch

/** Shared Views for the five workspace pages; repositories own all business data. */
object LiveWorkspaceBinding {
    fun bind(fragment: Fragment, view: View, route: String) {
        val host = fragment.requireActivity() as MainActivity
        val model = host.workspaceModel
        val page = when (route) {
            "work" -> WorkspacePage.WORK
            "project_overview" -> WorkspacePage.PROJECT
            "card_hub" -> WorkspacePage.CARD
            "more" -> WorkspacePage.ACCOUNT
            else -> WorkspacePage.HOME
        }
        val adapter = WorkspaceAdapter { action ->
            val state = model.state.value
            val sections = state.session?.account?.let { WorkspaceContent.sections(page, it, state.selected?.id) }.orEmpty()
            if (sections.any { action in it.actions }) host.navigate(action.route, action.filter?.let {
                Bundle().apply { putString("request_filter", it) }
            })
        }
        val list = view.findViewById<RecyclerView>(R.id.workspace_actions)
        list.adapter = adapter
        view.findViewById<View>(R.id.workspace_refresh).setOnClickListener { model.refresh() }
        view.findViewById<View>(R.id.workspace_logout).apply {
            isVisible = page == WorkspacePage.ACCOUNT
            setOnClickListener {
                val session = model.state.value.session
                AppDialogs.confirm(fragment, R.string.modal_logout_title, fragment.getString(R.string.modal_logout_body), R.string.live_logout, destructive = true) {
                    if (model.state.value.session == session) model.logout()
                }
            }
        }
        view.findViewById<View>(R.id.workspace_password_pending).isVisible = false
        view.findViewById<TextView>(R.id.workspace_intro).setText(when (page) {
            WorkspacePage.HOME -> R.string.work_home_intro
            WorkspacePage.WORK -> R.string.work_intro
            WorkspacePage.PROJECT -> R.string.work_project_intro
            WorkspacePage.CARD -> R.string.work_card_intro
            WorkspacePage.ACCOUNT -> R.string.work_account_intro
        })
        fragment.viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) { if(page in setOf(WorkspacePage.HOME,WorkspacePage.WORK))model.loadSummary() }
            override fun onDestroy(owner: LifecycleOwner) { list.adapter = null }
        })
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            fragment.viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { model.state.collect { state ->
                val account = state.session?.account
                val sections = account?.let { WorkspaceContent.sections(page, it, state.selected?.id) }.orEmpty()
                adapter.submitList(sections.flatMap { section -> listOf(WorkspaceRow("header:${section.title}", section.title)) +
                    section.actions.map { action -> WorkspaceRow("${section.title}:${action.route}:${action.filter}", action.title, action) } })
                view.findViewById<TextView>(R.id.workspace_summary).apply {
                    isVisible=page in setOf(WorkspacePage.HOME,WorkspacePage.WORK) && state.selected!=null
                    text=when {
                        state.summaryLoading -> fragment.getString(R.string.backend_summary_loading)
                        state.summaryError!=null -> fragment.getString(R.string.backend_summary_error,LiveUiText.error(context,state.summaryError))
                        state.summary!=null -> {
                            val counts=state.summary
                            val roles=account?.roles(state.selected!!.id).orEmpty()
                            buildList {
                                if(com.example.smartcard.domain.model.ProjectRole.APPROVER in roles) add(fragment.getString(R.string.backend_summary_pending,counts.assignedPending))
                                if(com.example.smartcard.domain.model.ProjectRole.DEVELOPER in roles) {
                                    add(fragment.getString(R.string.backend_summary_own,counts.ownRequests.values.sum()))
                                    counts.ownRequests.forEach { (status,count) -> add(fragment.getString(R.string.backend_summary_status,com.example.smartcard.ui.releases.ReleaseText.status(context,status),count)) }
                                }
                                add(fragment.getString(R.string.backend_summary_jobs,counts.started,counts.unknown))
                                if(com.example.smartcard.domain.model.ProjectRole.APPROVER in roles) add(fragment.getString(R.string.backend_summary_warnings,counts.keyWarnings,counts.pinWarnings))
                            }.joinToString("\n")
                        }
                        else -> ""
                    }
                }
                view.findViewById<TextView>(R.id.workspace_account).text = account?.username.orEmpty()
                view.findViewById<TextView>(R.id.workspace_project).text = state.selected?.name ?: fragment.getString(R.string.work_no_project)
                view.findViewById<TextView>(R.id.workspace_roles).text = account?.let {
                    state.selected?.let { project -> LiveUiText.roles(fragment.requireContext(), it, project.id) }
                        ?: fragment.getString(R.string.work_choose_project)
                }.orEmpty()
                view.findViewById<TextView>(R.id.workspace_compatibility).apply {
                    isVisible = account != null && state.selected != null && RoleMigrationPolicy.legacyRoles(account, state.selected.id).isNotEmpty()
                }
                view.findViewById<TextView>(R.id.workspace_error).apply {
                    isVisible = state.error != null
                    text = state.error?.let { LiveUiText.error(context, it) }.orEmpty()
                }
                view.findViewById<View>(R.id.workspace_empty).isVisible = sections.isEmpty() && !state.loading
                view.findViewById<View>(R.id.workspace_loading).isVisible = state.loading
                view.findViewById<View>(R.id.workspace_refresh).isEnabled = !state.loading
            } }
        }
    }
}

private data class WorkspaceRow(val key: String, val title: Int, val action: WorkspaceAction? = null)
private class WorkspaceAdapter(private val click: (WorkspaceAction) -> Unit) : ListAdapter<WorkspaceRow, WorkspaceAdapter.Holder>(object : DiffUtil.ItemCallback<WorkspaceRow>() {
    override fun areItemsTheSame(old: WorkspaceRow, new: WorkspaceRow) = old.key == new.key
    override fun areContentsTheSame(old: WorkspaceRow, new: WorkspaceRow) = old == new
}) {
    class Holder(view: View) : RecyclerView.ViewHolder(view)
    override fun getItemViewType(position: Int) = if (getItem(position).action == null) 0 else 1
    override fun onCreateViewHolder(parent: ViewGroup, type: Int) = Holder(LayoutInflater.from(parent.context).inflate(
        if (type == 0) R.layout.item_workspace_section else R.layout.item_workspace_action, parent, false))
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        androidx.core.view.ViewCompat.setAccessibilityHeading(holder.itemView, row.action == null)
        holder.itemView.findViewById<TextView>(R.id.workspace_row_title).setText(row.title)
        row.action?.let { action ->
            holder.itemView.id = when (action.route) {
                "requests" -> R.id.workspace_requests
                "artifacts" -> R.id.workspace_artifacts
                "quota" -> R.id.workspace_quota
                "deployments" -> R.id.workspace_deployments
                "projects" -> R.id.workspace_projects
                else -> View.NO_ID
            }
            holder.itemView.tag = "workspace:${action.route}:${action.filter.orEmpty()}"
            holder.itemView.findViewById<TextView>(R.id.workspace_row_body).apply {
                isVisible = action.body != 0
                if (action.body != 0) setText(action.body)
            }
            holder.itemView.setOnClickListener { click(action) }
        }
    }
}
