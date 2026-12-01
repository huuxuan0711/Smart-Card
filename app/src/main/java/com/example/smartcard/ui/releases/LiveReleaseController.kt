package com.example.smartcard.ui.releases

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import androidx.recyclerview.widget.RecyclerView
import com.example.smartcard.*
import com.example.smartcard.domain.model.*
import com.example.smartcard.ui.common.LiveUiText
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.*
import kotlinx.coroutines.launch

class LiveReleaseController(private val fragment: Fragment, private val route: String) {
    companion object {
        val routes = setOf("requests", "request_form", "request_detail", "artifacts", "upload")
        fun layout(route: String) = when (route) {
            "requests", "artifacts" -> R.layout.view_live_release_list
            "request_form" -> R.layout.view_live_release_form
            "request_detail" -> R.layout.view_live_release_detail
            else -> R.layout.view_live_release_upload
        }
    }
    private var model: ReleaseFeatureViewModel? = null
    private val picker = if (route == "upload") fragment.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model?.selectUpload(uri)
    } else null
    private val host get() = fragment.requireActivity() as MainActivity
    fun bind(view: View) {
        val container = (host.application as ReleasePassApplication).container
        val vm = ViewModelProvider(fragment, container.releaseFactory(route, fragment.arguments?.getString("request_id")))[ReleaseFeatureViewModel::class.java]
        model = vm
        view.findViewById<View>(R.id.release_retry).setOnClickListener { vm.reload() }
        val adapter = if (route in setOf("requests", "artifacts")) bindList(view, vm) else null
        if (route == "request_form") bindForm(view, vm)
        if (route == "request_detail") bindDetail(view, vm)
        if (route == "upload") {
            view.findViewById<View>(R.id.upload_choose).setOnClickListener { picker?.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "application/zip")) }
            view.findViewById<View>(R.id.upload_submit).setOnClickListener { vm.upload() }
        }
        fragment.viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                if (route in setOf("requests", "artifacts", "request_detail") && !vm.state.value.loading) vm.refresh()
            }
            override fun onDestroy(owner: LifecycleOwner) { view.findViewById<RecyclerView>(R.id.release_list)?.adapter = null }
        })
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            fragment.viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect { state ->
                view.findViewById<View>(R.id.release_loading).isVisible = state.loading || state.busy
                view.findViewById<TextView>(R.id.release_error).apply {
                    isVisible = state.error != null || state.catalog?.frozen == true
                    text = when {
                        state.uncertain -> fragment.getString(R.string.live_uncertain)
                        state.conflict -> fragment.getString(R.string.live_revision_conflict)
                        route == "upload" && state.error?.code == "VALIDATION_ERROR" -> fragment.getString(R.string.live_invalid_apk)
                        state.error != null -> LiveUiText.error(context, state.error) + (state.error.correlationId?.let { "\n" + fragment.getString(R.string.live_correlation, it) } ?: "")
                        state.catalog?.frozen == true -> fragment.getString(R.string.live_project_frozen)
                        else -> ""
                    }
                }
                view.findViewById<MaterialButton>(R.id.release_retry).apply {
                    isEnabled = !state.busy && !state.loading
                    isVisible = route in setOf("requests", "artifacts", "request_detail") || state.uncertain || state.conflict ||
                        route == "request_form" && state.error != null && state.catalog == null
                    setText(if (state.uncertain) R.string.live_retry_operation else R.string.live_reload)
                }
                when (route) {
                    "requests", "artifacts" -> renderList(view, vm, state, adapter!!)
                    "request_form" -> renderForm(view, state)
                    "request_detail" -> renderDetail(view, state)
                    "upload" -> renderUpload(view, state)
                }
                state.savedId?.let { id -> vm.consumedNavigation(); host.showSavedRelease(id) }
            } }
        }
    }
    private fun bindList(view: View, vm: ReleaseFeatureViewModel): ReleaseRowAdapter {
        val adapter = ReleaseRowAdapter { id ->
            if (route == "requests") host.navigate("request_detail", Bundle().apply { putString("request_id", id) })
            else vm.state.value.artifacts.find { it.id == id }?.let { apk ->
                MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(apk.packageName)
                    .setMessage(ReleaseText.artifact(fragment.requireContext(), apk) + "\n\n" + apk.certificateSha256 + "\n" + apk.permissions.joinToString("\n"))
                    .setNegativeButton(R.string.picker_cancel, null).setPositiveButton(R.string.backend_download) { _, _ -> com.example.smartcard.ui.backend.LiveBackendToolsController.open(host,BackendTool.ARTIFACTS,apk.id) }.show()
            }
        }
        view.findViewById<RecyclerView>(R.id.release_list).adapter = adapter
        view.findViewById<TextInputEditText>(R.id.release_search).apply {
            setText(vm.state.value.query)
            doAfterTextChanged { vm.query(it.toString()) }
            (parent.parent as? TextInputLayout)?.setHint(if (route == "requests") R.string.live_search_releases else R.string.live_search_artifacts)
        }
        view.findViewById<View>(R.id.release_filters).isVisible = route == "requests"
        for ((id, filter) in listOf(R.id.release_filter_all to "all", R.id.release_filter_mine to "mine", R.id.release_filter_pending to "pending")) {
            view.findViewById<MaterialButton>(id).apply { isCheckable = true; setOnClickListener { vm.filter(filter) } }
        }
        view.findViewById<MaterialButton>(R.id.release_create).apply {
            setText(if (route == "requests") R.string.live_new_request else R.string.live_upload_apk)
            setOnClickListener { host.navigate(if (route == "requests") "request_form" else "upload") }
        }
        return adapter
    }
    private fun renderList(view: View, vm: ReleaseFeatureViewModel, s: ReleaseScreenState, adapter: ReleaseRowAdapter) {
        val rows = if (route == "requests") s.visibleRequests.map { row ->
            val apk = s.artifacts.find { it.id == row.artifactId }
            ReleaseRow(row.id, apk?.let { "${it.packageName} · ${it.versionName}" } ?: row.releaseId,
                listOf(ReleaseText.status(view.context, row.status), row.releaseId, if (row.action == "ROLLBACK") fragment.getString(R.string.deploy_live_rollback_badge) else "", row.reason).filter { it.isNotEmpty() }.joinToString("\n"))
        } else s.visibleArtifacts.map { ReleaseRow(it.id, "${it.packageName} · ${it.versionName} (${it.versionCode})", it.sha256) }
        adapter.submitList(rows)
        view.findViewById<View>(R.id.release_list).isVisible = !s.loading && s.error == null
        view.findViewById<TextView>(R.id.release_empty).apply {
            isVisible = rows.isEmpty() && !s.loading && s.error == null
            setText(if (s.query.isNotBlank() || s.filter != "all") R.string.live_no_matches else if (route == "requests") R.string.live_requests_empty else R.string.live_artifacts_empty)
        }
        view.findViewById<View>(R.id.release_create).apply { isVisible = s.developer; isEnabled = !s.loading && !s.busy }
        for ((id, filter) in listOf(R.id.release_filter_all to "all", R.id.release_filter_mine to "mine", R.id.release_filter_pending to "pending")) {
            view.findViewById<MaterialButton>(id).isChecked = s.filter == filter
        }
    }
    private fun bindForm(view: View, vm: ReleaseFeatureViewModel) {
        fun open(kind: String) {
            if (!vm.state.value.editable || fragment.childFragmentManager.findFragmentByTag("live-picker") != null) return
            LiveReleasePicker.create(kind, vm.state.value).show(fragment.childFragmentManager, "live-picker")
        }
        view.findViewById<View>(R.id.form_artifact).setOnClickListener { open("artifact") }
        view.findViewById<View>(R.id.form_approvers).setOnClickListener { open("approvers") }
        for ((field, input, kind) in listOf(Triple(R.id.form_environment, R.id.form_environment_input, "environment"), Triple(R.id.form_device, R.id.form_device_input, "device"))) {
            view.findViewById<View>(field).setOnClickListener { open(kind) }
            view.findViewById<TextInputLayout>(input).setEndIconOnClickListener { open(kind) }
        }
        view.findViewById<TextInputEditText>(R.id.form_reason).apply {
            setText(vm.state.value.draft.reason)
            filters = arrayOf(android.text.InputFilter.LengthFilter(4096))
            doAfterTextChanged { vm.reason(it.toString()) }
        }
        view.findViewById<View>(R.id.form_submit).isVisible = false
        view.findViewById<View>(R.id.form_selection_error).isVisible = false
        view.findViewById<View>(R.id.form_save).setOnClickListener { vm.save() }
    }
    private fun renderForm(view: View, s: ReleaseScreenState) {
        val c = s.catalog; val d = s.draft
        val apk = c?.artifacts?.find { it.id == d.artifact }
        view.findViewById<TextView>(R.id.form_artifact_title).text = apk?.packageName ?: fragment.getString(R.string.form_artifact_empty)
        view.findViewById<TextView>(R.id.form_artifact_sub).text = apk?.let { "${it.versionName} (${it.versionCode})\n${it.sha256}" } ?: fragment.getString(R.string.form_artifact_empty_sub)
        view.findViewById<TextView>(R.id.form_environment).text = c?.environments?.find { it.id == d.environment }?.name.orEmpty()
        view.findViewById<TextView>(R.id.form_device).text = c?.devices?.find { it.id == d.device }?.name.orEmpty()
        view.findViewById<TextView>(R.id.form_policy).text = c?.requiredApprovals?.get(d.environment)?.let { fragment.getString(R.string.form_policy_count, it) } ?: fragment.getString(R.string.form_policy_unselected)
        view.findViewById<TextView>(R.id.form_approvers_sub).text = fragment.getString(R.string.form_approvers_count, d.approvers.size, c?.requiredApprovals?.get(d.environment) ?: 0)
        view.findViewById<TextView>(R.id.form_approver_names).apply {
            isVisible = d.approvers.isNotEmpty()
            text = d.approvers.joinToString("\n") { id -> c?.members?.find { it.id == id }?.let { it.displayName ?: it.username } ?: id }
        }
        view.findViewById<TextInputEditText>(R.id.form_reason).apply {
            if (text.toString() != d.reason) setText(d.reason)
            isEnabled = s.editable
        }
        for (id in listOf(R.id.form_artifact, R.id.form_environment_input, R.id.form_device_input, R.id.form_approvers)) {
            view.findViewById<View>(id).isEnabled = s.editable && (id !in setOf(R.id.form_device_input, R.id.form_approvers) || d.environment != null)
        }
        view.findViewById<TextInputLayout>(R.id.form_reason_input).error = if (s.error?.code == "FORM_REASON" ||
            s.error?.fieldErrors?.keys?.any { it.endsWith("reason") } == true) fragment.getString(R.string.live_reason_required) else null
        view.findViewById<View>(R.id.form_save).isEnabled = s.editable
    }
    private fun bindDetail(view: View, vm: ReleaseFeatureViewModel) {
        view.findViewById<View>(R.id.detail_prepare_deployment).setOnClickListener {
            vm.state.value.detail?.let { row -> host.navigate("prepare", Bundle().apply { putString("request_id", row.id) }) }
        }
        for ((id, route) in listOf(R.id.detail_compare to "comparison", R.id.detail_approve to "comparison", R.id.detail_verify to "verification",
            R.id.detail_group to "approval_group", R.id.detail_approval_revoke to "approval_group")) {
            view.findViewById<View>(id).setOnClickListener {
                vm.state.value.detail?.let { row -> host.navigate(route, Bundle().apply { putString("request_id", row.id) }) }
            }
        }
        view.findViewById<View>(R.id.detail_edit).setOnClickListener {
            vm.state.value.detail?.let { row -> host.navigate("request_form", Bundle().apply { putString("request_id", row.id) }) }
        }
        for ((id, action) in listOf(R.id.detail_submit to "submit", R.id.detail_withdraw to "withdraw", R.id.detail_reject to "reject", R.id.detail_resubmit to "resubmit")) {
            view.findViewById<TextView>(id).setOnClickListener { button ->
                val row = vm.state.value.detail ?: return@setOnClickListener
                if (vm.state.value.uncertain) { vm.reload(); return@setOnClickListener }
                if (action == "reject") {
                    val input = fragment.layoutInflater.inflate(R.layout.dialog_release_reason, null) as TextInputLayout
                    val dialog = MaterialAlertDialogBuilder(fragment.requireContext()).setTitle((button as TextView).text)
                        .setView(input).setNegativeButton(R.string.picker_cancel, null).setPositiveButton(R.string.picker_apply, null).create()
                    dialog.setOnShowListener { dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val reason = input.editText!!.text.toString().trim()
                        if (reason.isBlank() || reason.length > 4096) input.error = fragment.getString(R.string.live_reason_required)
                        else { dialog.dismiss(); vm.act(action, reason) }
                    } }; dialog.show()
                } else MaterialAlertDialogBuilder(fragment.requireContext()).setTitle((button as TextView).text)
                    .setMessage(fragment.getString(R.string.live_confirm_action, row.releaseId))
                    .setNegativeButton(R.string.picker_cancel, null).setPositiveButton(R.string.picker_apply) { _, _ -> vm.act(action) }.show()
            }
        }
    }
    private fun renderDetail(view: View, s: ReleaseScreenState) {
        val row = s.detail
        view.findViewById<View>(R.id.release_detail_content).isVisible = row != null && s.catalog != null && !s.loading
        if (row == null) return
        val c = s.catalog; val apk = c?.artifacts?.find { it.id == row.artifactId }
        fun set(id: Int, value: String) { view.findViewById<TextView>(id).text = value }
        set(R.id.detail_status, ReleaseText.status(view.context, row.status))
        set(R.id.detail_app, apk?.packageName ?: row.artifactId)
        set(R.id.detail_version, apk?.let { "${it.versionName} (${it.versionCode})" }.orEmpty())
        set(R.id.detail_revision, fragment.getString(R.string.live_request_revision, row.releaseId, row.revision))
        set(R.id.detail_target, fragment.getString(R.string.live_release_target, c?.environments?.find { it.id == row.environmentId }?.name ?: row.environmentId, c?.devices?.find { it.id == row.deviceId }?.let { "${it.name} · ${it.serial}" } ?: row.deviceId))
        fun name(id: String) = c?.members?.find { it.id == id }?.let { it.displayName ?: it.username } ?: id
        set(R.id.detail_requester, fragment.getString(R.string.live_release_people, name(row.requesterId), row.approverIds.joinToString { name(it) }))
        set(R.id.detail_reason, if (row.action == "ROLLBACK") fragment.getString(R.string.deploy_live_rollback_request, row.targetDeploymentId ?: "—", row.baseDeploymentId ?: "—", row.reason) else row.reason)
        set(R.id.detail_hash, apk?.sha256.orEmpty())
        set(R.id.detail_review_progress, if (row.requiredCount == null) fragment.getString(R.string.live_group_not_started)
            else fragment.getString(R.string.live_group_progress, row.signedCount ?: 0, row.requiredCount,
                fragment.getString(if (row.effective == true) R.string.live_group_effective else R.string.live_group_ineffective)))
        val account = s.account ?: return
        view.findViewById<View>(R.id.detail_prepare_deployment).apply {
            isVisible = account.hasRole(row.projectId, ProjectRole.OPERATOR) && row.status == "APPROVED"
            isEnabled = !s.busy && !s.loading && c?.frozen == false
        }
        view.findViewById<View>(R.id.detail_approve).apply {
            isVisible = SigningRules.assigned(row, account) && row.status in setOf("PENDING_APPROVAL", "PARTIALLY_APPROVED") && account.id !in row.signedApproverIds
            isEnabled = !s.busy && !row.invalidated && c?.frozen == false
        }
        view.findViewById<View>(R.id.detail_approval_revoke).isVisible = SigningRules.assigned(row, account) && account.id in row.signedApproverIds
        val actions = mapOf(R.id.detail_edit to ReleaseActions.editable(row, account),
            R.id.detail_submit to ReleaseActions.submittable(row, account), R.id.detail_withdraw to ReleaseActions.withdrawable(row, account),
            R.id.detail_reject to ReleaseActions.rejectable(row, account), R.id.detail_resubmit to ReleaseActions.resubmittable(row, account))
        actions.forEach { (id, allowed) -> view.findViewById<View>(id).apply {
            isVisible = allowed
            isEnabled = !s.busy && !s.conflict && !s.uncertain && (id !in setOf(R.id.detail_submit, R.id.detail_resubmit) || c?.frozen == false)
        } }
    }
    private fun renderUpload(view: View, s: ReleaseScreenState) {
        view.findViewById<TextView>(R.id.upload_file_name).text = s.upload?.name ?: fragment.getString(R.string.flow_no_file)
        view.findViewById<TextView>(R.id.upload_file_size).text = s.upload?.let { fragment.getString(R.string.live_file_metadata, it.name, it.size, it.sha256) }.orEmpty()
        view.findViewById<TextView>(R.id.upload_file_state).setText(when {
            s.busy -> R.string.live_upload_busy
            s.uploaded != null -> R.string.live_upload_done
            else -> R.string.flow_file_not_uploaded
        })
        view.findViewById<View>(R.id.upload_choose).isEnabled = s.developer && !s.busy && !s.uncertain
        view.findViewById<View>(R.id.upload_submit).isEnabled = s.developer && !s.busy && !s.loading && !s.uncertain && s.upload != null && s.uploaded == null
    }
}
