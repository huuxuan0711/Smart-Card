package com.example.smartcard.ui.workspace

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import com.example.smartcard.MainActivity
import com.example.smartcard.R
import com.example.smartcard.ui.common.LiveUiText
import com.example.smartcard.ui.common.AppDialogs
import com.example.smartcard.core.permissions.RoleUiPolicy
import com.example.smartcard.core.permissions.WorkspaceFeature
import kotlinx.coroutines.launch

/** Rendering only; account/project loading remains inside ViewModel and repositories. */
object LiveWorkspaceBinding {
    fun bind(fragment: Fragment, view: View) {
        val host = fragment.requireActivity() as MainActivity
        val model = host.workspaceModel
        view.findViewById<View>(R.id.workspace_flow_guide)?.apply {
            isVisible = fragment is com.example.smartcard.ui.more.MoreFragment
            setOnClickListener { host.navigate("flow_guide") }
        }
        view.findViewById<View>(R.id.workspace_tools)?.setOnClickListener { com.example.smartcard.ui.backend.LiveBackendToolsController.open(host) }
        view.findViewById<View>(R.id.workspace_admin)?.setOnClickListener { host.navigate("admin") }
        view.findViewById<View>(R.id.workspace_profile)?.setOnClickListener { host.navigate("profile") }
        view.findViewById<View>(R.id.workspace_receipts)?.setOnClickListener { host.navigate("archives") }
        view.findViewById<View>(R.id.workspace_recovery)?.setOnClickListener { host.navigate("recovery") }
        view.findViewById<View>(R.id.workspace_connection)?.setOnClickListener { host.navigate("connection") }
        view.findViewById<View>(R.id.workspace_projects)?.setOnClickListener { host.navigate("projects") }
        view.findViewById<View>(R.id.workspace_refresh)?.setOnClickListener { model.refresh() }
        view.findViewById<View>(R.id.workspace_logout)?.setOnClickListener {
            val session = model.state.value.session
            AppDialogs.confirm(fragment, R.string.modal_logout_title, fragment.getString(R.string.modal_logout_body), R.string.live_logout, destructive = true) {
                if (model.state.value.session == session) model.logout()
            }
        }
        view.findViewById<View>(R.id.workspace_artifacts)?.setOnClickListener { host.navigate("artifacts") }
        view.findViewById<View>(R.id.workspace_requests)?.setOnClickListener { host.navigate("requests") }
        view.findViewById<View>(R.id.workspace_deployments)?.setOnClickListener { host.navigate("deployments") }
        view.findViewById<View>(R.id.workspace_history)?.setOnClickListener { host.navigate("history") }
        view.findViewById<View>(R.id.workspace_quota)?.setOnClickListener { host.navigate("quota") }
        view.findViewById<View>(R.id.workspace_quota_admin)?.setOnClickListener { host.navigate("quota_grants") }
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            fragment.viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { model.state.collect { state ->
                val features = RoleUiPolicy.workspace(state.session?.account, state.selected?.id)
                val items = mapOf(
                    R.id.workspace_tools to WorkspaceFeature.TOOLS, R.id.workspace_admin to WorkspaceFeature.ADMIN,
                    R.id.workspace_profile to WorkspaceFeature.PROFILE, R.id.workspace_receipts to WorkspaceFeature.RECEIPTS,
                    R.id.workspace_recovery to WorkspaceFeature.RECOVERY, R.id.workspace_connection to WorkspaceFeature.CONNECTION,
                    R.id.workspace_deployments to WorkspaceFeature.DEPLOYMENTS, R.id.workspace_history to WorkspaceFeature.HISTORY,
                    R.id.workspace_quota to WorkspaceFeature.QUOTA, R.id.workspace_quota_admin to WorkspaceFeature.GRANTS,
                    R.id.workspace_artifacts to WorkspaceFeature.ARTIFACTS, R.id.workspace_requests to WorkspaceFeature.REQUESTS,
                    R.id.workspace_projects to WorkspaceFeature.PROJECTS)
                items.forEach { (id, feature) -> view.findViewById<View>(id)?.isVisible = feature in features }
                view.findViewById<View>(R.id.workspace_flow_guide)?.isVisible = fragment is com.example.smartcard.ui.more.MoreFragment && WorkspaceFeature.GUIDE in features
                view.findViewById<TextView>(R.id.workspace_account)?.text = state.session?.account?.username.orEmpty()
                view.findViewById<TextView>(R.id.workspace_project)?.text = state.selected?.name.orEmpty()
                view.findViewById<TextView>(R.id.workspace_roles)?.text = state.session?.account?.let { account ->
                    state.selected?.let { LiveUiText.roles(fragment.requireContext(), account, it.id) }
                }.orEmpty()
                view.findViewById<TextView>(R.id.workspace_error)?.apply {
                    isVisible = state.error != null
                    text = state.error?.let { LiveUiText.error(context, it) }.orEmpty()
                }
                view.findViewById<View>(R.id.workspace_refresh)?.isEnabled = !state.loading
            } }
        }
    }
}
