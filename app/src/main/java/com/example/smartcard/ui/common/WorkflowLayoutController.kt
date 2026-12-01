package com.example.smartcard.ui.common

import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.example.smartcard.MainActivity
import com.example.smartcard.R
import com.example.smartcard.ui.requests.RequestPickerBottomSheet
import com.example.smartcard.ui.requests.RequestPreviewData
import com.example.smartcard.ui.requests.RequestPreviewData.Picker
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.math.BigInteger

/** Binds layout states and local selections. No command here performs a server/card mutation. */
internal class WorkflowLayoutController(private val fragment: Fragment, private val route: String) {
    private var state = Bundle()
    private val host get() = fragment.requireActivity() as MainActivity
    private val args get() = fragment.arguments
    private val filePicker = fragment.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val root = fragment.view
        if (uri != null && root != null) {
            var name = uri.lastPathSegment.orEmpty()
            var size: Long? = null
            fragment.requireContext().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) {
                    name = it.getString(0)
                    if (!it.isNull(1)) size = it.getLong(1)
                }
            }
            state.putString("file_name", name)
            state.putString("file_size", size?.toString())
            val limit = if (route == "photo") 32_768L else 104_857_600L
            state.putBoolean("file_valid", size == null || size!! <= limit)
            bindFile(root)
            if (size != null && size!! > limit) showStatus(root, R.string.flow_not_sent,
                if (route == "photo") R.string.flow_photo_too_large else R.string.flow_file_too_large)
        }
    }

    fun restore(saved: Bundle?) { if (saved?.getBundle("workflow_layout") != null) state = Bundle(saved.getBundle("workflow_layout")!!) }
    fun save(out: Bundle) { out.putBundle("workflow_layout", state) }

    fun attach() {
        fragment.childFragmentManager.setFragmentResultListener(RequestPickerBottomSheet.RESULT, fragment.viewLifecycleOwner) { _, result ->
            val field = state.getString("picker_field") ?: return@setFragmentResultListener
            val values = result.getStringArrayList(RequestPickerBottomSheet.SELECTED).orEmpty()
            state.putStringArrayList(field, ArrayList(values))
            if (field == "grant_owner") state.remove("grant_card")
            fragment.view?.let(::bind)
        }
        fragment.childFragmentManager.setFragmentResultListener(WorkflowActionSheet.RESULT, fragment.viewLifecycleOwner) { _, result ->
            if (result.getString("kind") == "connection") {
                state.putString("backend", result.getString("backend"))
                state.putString("bridge", result.getString("bridge"))
                fragment.view?.let(::bind)
            }
        }
    }

    fun bind(root: View) {
        click(root, R.id.workflow_status_retry) { host.navigate("connection") }
        when (route) {
            "comparison" -> comparison(root)
            "sign" -> signing(root)
            "approval_group" -> group(root)
            "verification" -> verification(root)
            "prepare" -> prepare(root)
            "deployment_detail" -> deployment(root)
            "rollback" -> rollback(root)
            "card" -> {
                click(root, R.id.card_connect) { showStatus(root, R.string.flow_connection_needed, R.string.flow_connection_needed_body) }
                click(root, R.id.card_authenticate) { host.navigate("card_auth") }
            }
            "card_auth" -> click(root, R.id.auth_verify) {
                if (validPin(root, R.id.auth_pin)) {
                    root.findViewById<TextView>(R.id.auth_pin).text = ""
                    showStatus(root, R.string.flow_connection_needed, R.string.flow_auth_status)
                }
            }
            "card_detail" -> cardDetail(root)
            "profile" -> {
                click(root, R.id.profile_save) { showStatus(root, R.string.flow_not_sent, R.string.flow_not_available) }
                click(root, R.id.profile_sync) { showStatus(root, R.string.flow_connection_needed, R.string.flow_connection_needed_body) }
            }
            "photo", "upload" -> bindFile(root)
            "quota_claim" -> claim(root)
            "quota_grants" -> click(root, R.id.grants_create) { host.navigate("admin_grant") }
            "receipts" -> click(root, R.id.receipts_archive) { sheet("archive", R.string.flow_archive_confirm) }
            "quota" -> if (args?.getBoolean("pending_reconciliation") == true)
                text(root, R.id.quota_pending_state, R.string.flow_quota_pending)
            "connection" -> {
                root.findViewById<TextView>(R.id.connection_backend_label)?.text = state.getString("backend") ?: fragment.getString(R.string.connection_backend_label)
                root.findViewById<TextView>(R.id.connection_bridge_label)?.text = state.getString("bridge") ?: fragment.getString(R.string.connection_bridge_label)
                click(root, R.id.connection_edit) { sheet("connection") }
                click(root, R.id.connection_check) { showStatus(root, R.string.flow_connection_check_failed, R.string.flow_error_body) }
            }
            "policy" -> click(root, R.id.policy_edit) { sheet("policy") }
            "release_control" -> control(root)
            "members" -> click(root, R.id.members_add) { sheet("member") }
            "admin" -> click(root, R.id.admin_workspace_setup) { sheet("setup") }
            "admin_cards" -> click(root, R.id.admin_card_revoke) { host.navigate("card_detail") }
            "admin_grant" -> grant(root)
            "enrollment" -> enrollment(root)
            "more" -> click(root, R.id.more_work_entry) { sheet("work") }
        }
    }

    private fun comparison(root: View) {
        val request = RequestPreviewData.request(WorkflowContext.requestId(args))
        text(root, R.id.compare_context, request.code)
        text(root, R.id.compare_revision, request.code)
        text(root, R.id.compare_new, request.version)
        if (WorkflowContext.requestId(args) == "request_two") text(root, R.id.compare_base, R.string.picker_apk_240)
        if (args?.getBoolean("no_baseline") == true) text(root, R.id.compare_base, R.string.flow_no_baseline)
        if (args?.getBoolean("no_baseline") == true) text(root, R.id.compare_warning, R.string.flow_no_baseline_body)
        if (args?.getBoolean("policy_blocked") == true) text(root, R.id.compare_warning, R.string.flow_compare_blocked)
        root.findViewById<View>(R.id.comparison_continue)?.apply {
            isEnabled = args?.getBoolean("policy_blocked") != true && args?.getBoolean("frozen") != true
            alpha = if (isEnabled) 1f else .45f
        }
    }

    private fun signing(root: View) {
        val revoke = args?.getString(WorkflowContext.DECISION) == "revoke"
        val request = RequestPreviewData.request(WorkflowContext.requestId(args))
        root.findViewById<TextView>(R.id.sign_app)?.text = fragment.getString(R.string.flow_app_version,
            fragment.getString(R.string.detail_app), fragment.getString(request.version))
        if (WorkflowContext.requestId(args) == "request_two") text(root, R.id.sign_baseline, R.string.picker_apk_240)
        text(root, R.id.sign_revision, request.code)
        text(root, R.id.sign_hash, request.hash)
        text(root, R.id.sign_action, if (revoke) R.string.flow_sign_revoke_action else R.string.sign_action)
        text(root, R.id.sign_cost, if (revoke) R.string.flow_revoke_cost else R.string.sign_cost)
        text(root, R.id.sign_ack, if (revoke) R.string.flow_sign_ack_revoke else R.string.sign_ack)
        text(root, R.id.sign_connect, if (revoke) R.string.flow_sign_revoke else R.string.flow_sign_submit)
        root.findViewById<View>(R.id.sign_revoke_section)?.isVisible = revoke
        val connected = args?.getBoolean("card_connected") == true
        text(root, R.id.sign_card_state, if (connected) R.string.flow_reader_connected else R.string.card_state)
        root.findViewById<View>(R.id.sign_pin_input)?.isEnabled = connected
        root.findViewById<View>(R.id.sign_card_connect)?.isVisible = !connected
        click(root, R.id.sign_card_connect) { showStatus(root, R.string.flow_connection_needed, R.string.flow_connection_needed_body) }
        if (args?.getBoolean("quota_empty") == true && !revoke)
            showStatus(root, R.string.flow_zero_quota, R.string.flow_zero_quota_body)
        root.findViewById<View>(R.id.sign_connect)?.apply {
            isEnabled = connected && (revoke || (args?.getBoolean("quota_empty") != true && args?.getBoolean("frozen") != true && args?.getBoolean("policy_blocked") != true))
            alpha = if (isEnabled) 1f else .45f
        }
        bindInput(root, R.id.sign_revoke_reason, "revoke_reason")
        val ack = root.findViewById<MaterialCheckBox>(R.id.sign_ack)
        ack?.apply {
            setOnCheckedChangeListener(null)
            isChecked = state.getBoolean("sign_ack")
            setOnCheckedChangeListener { _, checked -> state.putBoolean("sign_ack", checked) }
        }
        click(root, R.id.sign_connect) {
            when {
                ack?.isChecked != true -> showStatus(root, R.string.flow_not_sent, R.string.sign_ack_required)
                revoke && input(root, R.id.sign_revoke_reason).isBlank() -> fieldError(root, R.id.sign_revoke_reason, R.string.reason_required)
                !validPin(root, R.id.sign_pin) -> Unit
                else -> {
                    root.findViewById<TextView>(R.id.sign_pin).text = ""
                    showStatus(root, R.string.flow_sign_waiting, R.string.flow_sign_unavailable)
                }
            }
        }
    }

    private fun group(root: View) {
        val request = RequestPreviewData.request(WorkflowContext.requestId(args))
        root.findViewById<TextView>(R.id.group_count)?.text = fragment.getString(R.string.flow_group_count, request.signed, 2)
        text(root, R.id.group_status, if (request.signed == 2) R.string.flow_group_ready else R.string.flow_group_waiting)
        text(root, R.id.group_review, if (request.canRevoke) R.string.detail_revoke else R.string.group_review)
        root.findViewById<View>(R.id.group_review)?.isVisible = request.canSign || request.canRevoke
        click(root, R.id.group_review) {
            host.navigate("sign", Bundle(args ?: Bundle()).apply {
                if (request.canRevoke) putString(WorkflowContext.DECISION, "revoke")
            })
        }
    }

    private fun verification(root: View) {
        val request = RequestPreviewData.request(WorkflowContext.requestId(args))
        text(root, R.id.verify_quorum_sub, request.progress)
        if (request.signed > 0) text(root, R.id.verify_signature_sub, R.string.flow_verified)
        // Quorum is not sufficient to infer can_deploy: file/expiry checks remain independent.
        text(root, R.id.verify_result_body, if (request.signed == 2) R.string.flow_deploy_ready else R.string.verify_result_body)
    }

    private fun prepare(root: View) {
        selector(root, R.id.prepare_runner, Picker.RUNNER, "prepare_runner")
        val request = RequestPreviewData.request(args?.getString(WorkflowContext.REQUEST) ?: "request_three")
        val ready = request.canPrepare
        text(root, R.id.prepare_readiness, if (ready) R.string.flow_deploy_ready else R.string.detail_waiting_approval)
        text(root, R.id.prepare_app, request.version); text(root, R.id.prepare_group, request.progress)
        root.findViewById<MaterialCheckBox>(R.id.prepare_ack)?.apply {
            setOnCheckedChangeListener(null); isChecked = state.getBoolean("prepare_ack")
            setOnCheckedChangeListener { _, checked -> state.putBoolean("prepare_ack", checked) }
        }
        root.findViewById<View>(R.id.prepare_run)?.apply { isEnabled = ready; alpha = if (ready) 1f else .45f }
        click(root, R.id.prepare_run) {
            when {
                chosen("prepare_runner").isEmpty() -> fieldError(root, R.id.prepare_runner, R.string.flow_runner_required)
                !state.getBoolean("prepare_ack") -> showStatus(root, R.string.flow_not_sent, R.string.flow_deploy_ack_required)
                else -> showStatus(root, R.string.flow_not_sent, R.string.flow_not_available)
            }
        }
    }

    private fun deployment(root: View) {
        val job = WorkflowSamples.job(args?.getString(WorkflowContext.DEPLOYMENT))
        text(root, R.id.job_status, job.status); text(root, R.id.job_state_description, job.body)
        val tone = when (job.state) {
            WorkflowSamples.JobState.SUCCEEDED -> PreviewListItem.Tone.TEAL
            WorkflowSamples.JobState.FAILED -> PreviewListItem.Tone.RED
            WorkflowSamples.JobState.CANCELLED -> PreviewListItem.Tone.NEUTRAL
            WorkflowSamples.JobState.STARTED -> PreviewListItem.Tone.VIOLET
            else -> PreviewListItem.Tone.AMBER
        }
        badge(root, R.id.job_status, tone)
        root.findViewById<TextView>(R.id.job_id)?.text = job.code
        text(root, R.id.job_observed, if (job.state == WorkflowSamples.JobState.SUCCEEDED) R.string.job_version else R.string.flow_not_observed)
        text(root, R.id.job_install_sub, when (job.state) {
            WorkflowSamples.JobState.SUCCEEDED -> R.string.job_install_sub
            WorkflowSamples.JobState.STARTED -> R.string.flow_job_started
            WorkflowSamples.JobState.FAILED -> R.string.flow_job_failed
            else -> R.string.flow_not_observed
        })
        text(root, R.id.job_verify_sub, if (job.state == WorkflowSamples.JobState.SUCCEEDED) R.string.job_verify_sub else R.string.flow_not_observed)
        val running = job.state == WorkflowSamples.JobState.STARTED || job.state == WorkflowSamples.JobState.UNKNOWN
        root.findViewById<View>(R.id.job_run)?.isVisible = job.state == WorkflowSamples.JobState.PREPARED
        root.findViewById<View>(R.id.job_reconcile)?.isVisible = running
        root.findViewById<View>(R.id.job_mark_unknown)?.isVisible = running
        root.findViewById<View>(R.id.job_rollback)?.isVisible = job.state == WorkflowSamples.JobState.SUCCEEDED
        click(root, R.id.job_run) { showStatus(root, R.string.flow_not_sent, R.string.flow_not_available) }
        click(root, R.id.job_reconcile) { showStatus(root, R.string.flow_connection_check_failed, R.string.flow_error_body) }
        click(root, R.id.job_mark_unknown) { sheet("reason", R.string.flow_job_mark_unknown) }
        click(root, R.id.job_rollback) { host.navigate("rollback", WorkflowContext.bundle(WorkflowContext.DEPLOYMENT, "job_success")) }
    }

    private fun rollback(root: View) {
        if (chosen("rollback_target").isEmpty() && args?.getString(WorkflowContext.DEPLOYMENT) == "job_success")
            state.putStringArrayList("rollback_target", arrayListOf("job_success"))
        selectedText(root, R.id.rollback_target, "rollback_target", RequestPreviewData.rollbackTargets)
        if (chosen("rollback_target").isEmpty()) text(root, R.id.rollback_target, R.string.flow_rollback_choose)
        click(root, R.id.rollback_choose_target) { choose(Picker.ROLLBACK, "rollback_target") }
        click(root, R.id.rollback_approvers) { choose(Picker.APPROVERS, "rollback_approvers", "production", 2) }
        root.findViewById<TextView>(R.id.rollback_names)?.text = RequestPreviewData.approvers.filter { it.id in chosen("rollback_approvers") }
            .joinToString("\n") { fragment.getString(it.title) }
        root.findViewById<TextView>(R.id.rollback_approvers_sub)?.text = fragment.getString(R.string.form_approvers_count, chosen("rollback_approvers").size, 2)
        bindInput(root, R.id.rollback_reason, "rollback_reason")
        click(root, R.id.rollback_submit) {
            when {
                chosen("rollback_target").isEmpty() -> showStatus(root, R.string.flow_not_sent, R.string.flow_rollback_choose)
                chosen("rollback_approvers").size != 2 -> showStatus(root, R.string.flow_not_sent, R.string.form_select_approvers)
                input(root, R.id.rollback_reason).isBlank() -> fieldError(root, R.id.rollback_reason, R.string.reason_required)
                else -> showStatus(root, R.string.flow_not_sent, R.string.flow_not_available)
            }
        }
    }

    private fun cardDetail(root: View) {
        val revoked = args?.getString(WorkflowContext.CARD) == "card_old"
        text(root, R.id.registry_card_state, if (revoked) R.string.registry_revoked else R.string.registry_active)
        badge(root, R.id.registry_card_state, if (revoked) PreviewListItem.Tone.RED else PreviewListItem.Tone.TEAL)
        text(root, R.id.registry_card_id, if (revoked) R.string.registry_old_title else R.string.profile_card)
        text(root, R.id.registry_revoke_sync, if (revoked) R.string.flow_revoke_not_synced else R.string.flow_revoke_not_required)
        root.findViewById<View>(R.id.registry_revoke)?.isVisible = !revoked
        root.findViewById<View>(R.id.registry_sync_revoke)?.isVisible = revoked
        click(root, R.id.registry_revoke) { sheet("reason", R.string.admin_card_revoke) }
        click(root, R.id.registry_sync_revoke) { showStatus(root, R.string.flow_connection_needed, R.string.flow_connection_needed_body) }
        click(root, R.id.registry_policy) { sheet("card_policy") }
    }

    private fun claim(root: View) {
        val grant = args?.getString(WorkflowContext.GRANT)
        val admin = args?.getBoolean("admin_mode") == true
        val closed = grant == "grant_accepted" || grant == "grant_expired"
        val accepted = grant == "grant_accepted"
        val expired = grant == "grant_expired"
        val status = when { accepted -> R.string.flow_grant_accepted; expired -> R.string.flow_grant_expired; else -> R.string.flow_grant_pending }
        text(root, R.id.claim_state, status)
        badge(root, R.id.claim_state, if (accepted) PreviewListItem.Tone.TEAL else if (expired) PreviewListItem.Tone.NEUTRAL else PreviewListItem.Tone.AMBER)
        text(root, R.id.claim_card, when { accepted -> R.string.flow_card_nam; expired -> R.string.flow_card_mai; else -> R.string.flow_card_linh })
        text(root, R.id.claim_amount, when { accepted -> R.string.flow_grant_amount_ten; expired -> R.string.flow_grant_amount_five; else -> R.string.claim_amount })
        text(root, R.id.claim_operation_id, when { accepted -> R.string.flow_quota_accepted_code; expired -> R.string.flow_quota_expired_code; else -> R.string.flow_quota_grant_code })
        text(root, R.id.claim_operation_state, when (grant) {
            "grant_accepted" -> R.string.flow_grant_accepted
            "grant_expired" -> R.string.flow_grant_expired
            else -> R.string.flow_claim_pending
        })
        root.findViewById<View>(R.id.claim_connect)?.isVisible = !admin && !closed
        root.findViewById<View>(R.id.claim_pin_input)?.isVisible = !admin && !closed
        root.findViewById<View>(R.id.claim_ack)?.isVisible = !admin && !closed
        root.findViewById<View>(R.id.claim_cancel_grant)?.isVisible = admin && !closed
        click(root, R.id.claim_cancel_grant) { sheet("reason", R.string.flow_cancel_grant) }
        click(root, R.id.claim_connect) {
            if (root.findViewById<MaterialCheckBox>(R.id.claim_ack)?.isChecked != true)
                showStatus(root, R.string.flow_not_sent, R.string.sign_ack_required)
            else if (validPin(root, R.id.claim_pin)) {
                root.findViewById<TextView>(R.id.claim_pin).text = ""
                showStatus(root, R.string.flow_connection_needed, R.string.flow_connection_needed_body)
            }
        }
        if (args?.getBoolean("pending_reconciliation") == true) {
            text(root, R.id.claim_operation_state, R.string.flow_quota_pending)
            root.findViewById<View>(R.id.claim_connect)?.isEnabled = false
        }
    }

    private fun grant(root: View) {
        selector(root, R.id.grant_owner, Picker.OWNER, "grant_owner")
        selector(root, R.id.grant_card, Picker.CARD, "grant_card", chosen("grant_owner").firstOrNull())
        root.findViewById<View>(R.id.grant_card)?.isEnabled = chosen("grant_owner").isNotEmpty()
        for ((id, key) in listOf(R.id.grant_amount to "grant_amount", R.id.grant_reason to "grant_reason", R.id.grant_expiry to "grant_expiry")) bindInput(root, id, key)
        click(root, R.id.grant_create) {
            when {
                chosen("grant_card").isEmpty() -> showStatus(root, R.string.flow_not_sent, R.string.flow_owner_required)
                !positive(input(root, R.id.grant_amount)) -> fieldError(root, R.id.grant_amount, R.string.flow_number_invalid)
                input(root, R.id.grant_reason).isBlank() -> fieldError(root, R.id.grant_reason, R.string.reason_required)
                input(root, R.id.grant_expiry).isBlank() -> fieldError(root, R.id.grant_expiry, R.string.flow_value_required)
                else -> showStatus(root, R.string.flow_not_sent, R.string.flow_not_available)
            }
        }
    }

    private fun enrollment(root: View) {
        selector(root, R.id.enroll_owner, Picker.OWNER, "enroll_owner")
        selectedText(root, R.id.enroll_name, "enroll_owner", RequestPreviewData.owners)
        for (id in listOf(R.id.enroll_employee, R.id.enroll_name, R.id.enroll_department, R.id.enroll_email)) root.findViewById<View>(id)?.isEnabled = false
        if (!state.containsKey("enroll_key_days")) state.putString("enroll_key_days", "365")
        if (!state.containsKey("enroll_pin_days")) state.putString("enroll_pin_days", "180")
        bindInput(root, R.id.enroll_key_days, "enroll_key_days"); bindInput(root, R.id.enroll_pin_days, "enroll_pin_days")
        click(root, R.id.enroll_prepare) {
            val valid = listOf(R.id.enroll_key_days, R.id.enroll_pin_days).all { input(root, it).toIntOrNull() in 1..365 }
            when {
                chosen("enroll_owner").isEmpty() -> showStatus(root, R.string.flow_not_sent, R.string.flow_owner_required)
                !valid -> showStatus(root, R.string.flow_not_sent, R.string.flow_days_invalid)
                else -> showStatus(root, R.string.flow_connection_needed, R.string.flow_connection_needed_body)
            }
        }
    }

    private fun control(root: View) {
        val frozen = args?.getBoolean("frozen") == true
        text(root, R.id.control_state, if (frozen) R.string.flow_project_frozen else R.string.control_state)
        root.findViewById<View>(R.id.control_freeze)?.isVisible = !frozen
        root.findViewById<View>(R.id.control_unfreeze_action)?.isVisible = frozen
        click(root, R.id.control_freeze) { sheet("reason", R.string.control_freeze) }
        click(root, R.id.control_unfreeze_action) { sheet("reason", R.string.flow_unfreeze) }
    }

    private fun bindFile(root: View) {
        val photo = route == "photo"
        val name = state.getString("file_name")
        root.findViewById<TextView>(if (photo) R.id.photo_file else R.id.upload_file_name)?.apply {
            text = name ?: fragment.getString(if (photo) R.string.flow_no_photo else R.string.flow_no_file)
        }
        text(root, if (photo) R.id.photo_state else R.id.upload_file_state,
            if (name != null) { if (photo) R.string.flow_photo_selected else R.string.flow_file_selected }
            else { if (photo) R.string.flow_photo_not_saved else R.string.flow_file_not_uploaded })
        if (!photo) root.findViewById<TextView>(R.id.upload_file_size)?.text = state.getString("file_size")?.let {
            fragment.getString(R.string.flow_file_size, it)
        } ?: fragment.getString(R.string.flow_file_size_empty)
        click(root, if (photo) R.id.photo_choose else R.id.upload_choose) { filePicker.launch(if (photo) arrayOf("image/jpeg", "image/png") else arrayOf("application/vnd.android.package-archive", "application/octet-stream")) }
        click(root, R.id.photo_remove) {
            state.remove("file_name"); state.remove("file_size")
            root.findViewById<View>(R.id.workflow_status)?.isVisible = false
            bindFile(root)
        }
        click(root, if (photo) R.id.photo_save else R.id.upload_submit) {
            showStatus(root, R.string.flow_not_sent, when {
                name == null -> if (photo) R.string.flow_no_photo else R.string.flow_no_file
                !state.getBoolean("file_valid", true) -> if (photo) R.string.flow_photo_too_large else R.string.flow_file_too_large
                else -> R.string.flow_not_available
            })
        }
    }

    fun updateHeader() {
        if (route == "sign" && args?.getString(WorkflowContext.DECISION) == "revoke")
            fragment.requireActivity().findViewById<TextView>(R.id.page_title).setText(R.string.flow_sign_revoke)
        if (route in WorkflowContext.requestRoutes) {
            val request = RequestPreviewData.request(if (route == "prepare") args?.getString(WorkflowContext.REQUEST) ?: "request_three" else WorkflowContext.requestId(args))
            fragment.requireActivity().findViewById<TextView>(R.id.page_subtitle).apply {
                text = fragment.getString(request.code); isVisible = true
            }
        }
        if (route == "deployment_detail") fragment.requireActivity().findViewById<TextView>(R.id.page_subtitle).apply {
            text = WorkflowSamples.job(args?.getString(WorkflowContext.DEPLOYMENT)).code; isVisible = true
        }
    }

    private fun selector(root: View, id: Int, picker: Picker, key: String, context: String? = null) {
        selectedText(root, id, key, RequestPreviewData.options(picker, context))
        click(root, id) { choose(picker, key, context) }
        val field = root.findViewById<View>(id)
        (field?.parent?.parent as? TextInputLayout)?.setEndIconOnClickListener { choose(picker, key, context) }
    }
    private fun selectedText(root: View, id: Int, key: String, options: List<RequestPreviewData.Option>) {
        val option = options.find { it.id == chosen(key).firstOrNull() }
        root.findViewById<TextView>(id)?.text = option?.let { fragment.getString(it.title) }.orEmpty()
    }
    private fun chosen(key: String) = state.getStringArrayList(key).orEmpty()
    private fun choose(picker: Picker, field: String, context: String? = null, count: Int = 1) {
        if (picker == Picker.CARD && context == null) return
        if (fragment.childFragmentManager.findFragmentByTag(RequestPickerBottomSheet.TAG) != null) return
        state.putString("picker_field", field)
        RequestPickerBottomSheet.create(picker, chosen(field), context, count).show(fragment.childFragmentManager, RequestPickerBottomSheet.TAG)
    }
    private fun bindInput(root: View, id: Int, key: String) {
        root.findViewById<TextInputEditText>(id)?.apply {
            if (getTag(R.id.workflow_binding) == true) return@apply
            setText(state.getString(key).orEmpty()); setTag(R.id.workflow_binding, true)
            doAfterTextChanged { state.putString(key, it.toString()) }
        }
    }
    private fun validPin(root: View, id: Int): Boolean {
        if (Regex("[0-9]{6,12}").matches(input(root, id))) return true
        fieldError(root, id, R.string.pin_invalid_length); return false
    }
    private fun input(root: View, id: Int) = root.findViewById<TextView>(id)?.text?.toString().orEmpty().trim()
    private fun fieldError(root: View, id: Int, message: Int) { root.findViewById<TextView>(id)?.apply { error = fragment.getString(message); requestFocus() } }
    private fun positive(value: String) = runCatching { value.matches(Regex("[0-9]+")) && BigInteger(value) > BigInteger.ZERO }.getOrDefault(false)
    private fun click(root: View, id: Int, action: () -> Unit) { root.findViewById<View>(id)?.setOnClickListener { action() } }
    private fun text(root: View, id: Int, value: Int) { root.findViewById<TextView>(id)?.setText(value) }
    private fun badge(root: View, id: Int, tone: PreviewListItem.Tone) {
        root.findViewById<TextView>(id)?.apply { setBackgroundResource(tone.background); setTextColor(ContextCompat.getColor(context, tone.color)) }
    }
    private fun sheet(kind: String, title: Int = R.string.flow_confirm_action) {
        if (fragment.childFragmentManager.findFragmentByTag(WorkflowActionSheet.TAG) == null)
            WorkflowActionSheet.create(kind, title).show(fragment.childFragmentManager, WorkflowActionSheet.TAG)
    }
    private fun showStatus(root: View, title: Int, body: Int) {
        val panel = root.findViewById<View>(R.id.workflow_status)
        if (panel == null) MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(title).setMessage(body).setPositiveButton(R.string.action_understood, null).show()
        else {
            panel.isVisible = true
            text(root, R.id.workflow_status_title, title); text(root, R.id.workflow_status_body, body)
            root.findViewById<View>(R.id.workflow_status_retry)?.isVisible = title == R.string.flow_connection_needed || title == R.string.flow_connection_check_failed
            panel.post { if (panel.isAttachedToWindow) panel.requestRectangleOnScreen(android.graphics.Rect(0, 0, panel.width, panel.height), false) }
        }
    }
}
