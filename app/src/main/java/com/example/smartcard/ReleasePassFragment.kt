package com.example.smartcard

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.smartcard.ui.common.PreviewListAdapter
import com.example.smartcard.ui.common.PreviewListItem
import com.example.smartcard.ui.common.PreviewStaticAdapter
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.example.smartcard.ui.common.WorkflowLayoutController
import com.example.smartcard.ui.common.WorkflowContext
import com.example.smartcard.ui.common.WorkflowActionSheet

/** Shared preview bindings for the concrete Fragment classes declared in nav_graph.xml. */
abstract class ReleasePassFragment(private val destination: String) : Fragment() {
    private val workflow = if (BuildConfig.PREVIEW_MODE) WorkflowLayoutController(this, destination) else null
    private val liveFeature = if (!BuildConfig.PREVIEW_MODE && destination in com.example.smartcard.ui.releases.LiveReleaseController.routes)
        com.example.smartcard.ui.releases.LiveReleaseController(this, destination) else null
    private val liveApproval = if (!BuildConfig.PREVIEW_MODE && destination in com.example.smartcard.ui.approvals.LiveApprovalController.routes)
        com.example.smartcard.ui.approvals.LiveApprovalController(this, destination) else null
    private val liveQuota = if (!BuildConfig.PREVIEW_MODE && destination in com.example.smartcard.ui.quota.LiveQuotaController.routes)
        com.example.smartcard.ui.quota.LiveQuotaController(this, destination) else null
    private val liveDeployment = if (!BuildConfig.PREVIEW_MODE && destination in com.example.smartcard.ui.deployments.LiveDeploymentController.routes)
        com.example.smartcard.ui.deployments.LiveDeploymentController(this, destination) else null
    private val liveAccount = if (!BuildConfig.PREVIEW_MODE && destination in com.example.smartcard.ui.account.LiveAccountController.routes)
        com.example.smartcard.ui.account.LiveAccountController(this, destination) else null
    private val liveTools = if (!BuildConfig.PREVIEW_MODE && destination in setOf("backend_tools", "enrollment"))
        com.example.smartcard.ui.backend.LiveBackendToolsController(this, destination) else null
    private var contentView: View? = null
    private val content: View get() = checkNotNull(contentView)
    private val host: MainActivity get() = requireActivity() as MainActivity
    private val listAdapters = mutableMapOf<String, PreviewListAdapter>()
    private var comparisonAcknowledged = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        if (!BuildConfig.PREVIEW_MODE) return inflater.inflate(if (liveTools != null) R.layout.view_live_backend_tools
            else if (liveAccount != null) com.example.smartcard.ui.account.LiveAccountController.layout(destination)
            else if (liveDeployment != null) com.example.smartcard.ui.deployments.LiveDeploymentController.layout(destination)
            else if (liveQuota != null) com.example.smartcard.ui.quota.LiveQuotaController.layout(destination)
            else if (liveApproval != null) R.layout.view_live_approval
            else if (liveFeature != null) com.example.smartcard.ui.releases.LiveReleaseController.layout(destination)
            else if (destination in setOf("home", "more")) R.layout.view_live_workspace else R.layout.view_live_unavailable, container, false)
        val screen = DesignPreview.screens[destination] ?: DesignPreview.screens.getValue("home")
        val stateView = destination in PreviewLists.screens && arguments?.getString("ui_state") != null
        return inflater.inflate(if (stateView) R.layout.view_content_state else screen.layout, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        contentView = view
        if (!BuildConfig.PREVIEW_MODE) {
            if (liveTools != null) liveTools.bind(view)
            else if (liveAccount != null) liveAccount.bind(view)
            else if (liveDeployment != null) liveDeployment.bind(view)
            else if (liveQuota != null) liveQuota.bind(view)
            else if (liveApproval != null) liveApproval.bind(view)
            else if (liveFeature != null) liveFeature.bind(view) else com.example.smartcard.ui.workspace.LiveWorkspaceBinding.bind(this, view)
            return
        }
        requireNotNull(workflow).restore(savedInstanceState)
        workflow.attach()
        if (view.findViewById<View>(R.id.content_state_title) != null) {
            val state = arguments?.getString("ui_state")
            view.findViewById<TextView>(R.id.content_state_title).setText(when (state) {
                "loading" -> R.string.flow_loading_title
                "error" -> R.string.flow_error_title
                "forbidden" -> R.string.flow_forbidden_title
                else -> R.string.flow_empty_title
            })
            view.findViewById<TextView>(R.id.content_state_body).setText(when (state) {
                "loading" -> R.string.flow_loading_body
                "error" -> R.string.flow_error_body
                "forbidden" -> R.string.flow_forbidden_body
                else -> R.string.flow_empty_body
            })
            view.findViewById<View>(R.id.content_state_loading).visibility = if (state == "loading") View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.content_state_retry).apply {
                visibility = if (state == "error") View.VISIBLE else View.GONE
                setOnClickListener { dialog(R.string.flow_error_title, R.string.flow_error_body) }
            }
            return
        }
        // Do not let selectable hashes or empty inputs steal focus when opening a page.
        view.isFocusableInTouchMode = true
        view.requestFocus()
        comparisonAcknowledged = savedInstanceState?.getBoolean("comparison_acknowledged") ?: host.isComparisonReviewed(arguments)
        val sections = PreviewLists.sections(destination, arguments)
        if (sections == null) {
            bindPreviewContent(view)
        } else {
            bindCollections(view as RecyclerView, sections)
        }
    }

    private fun bindCollections(recycler: RecyclerView, sections: List<PreviewLists.Section>) {
        val adapters = sections.map { section ->
            when (section) {
                is PreviewLists.Section.Static -> PreviewStaticAdapter(section.layout, ::bindPreviewContent)
                is PreviewLists.Section.Rows -> PreviewListAdapter { item ->
                    if (item.route == "member_editor") {
                        WorkflowActionSheet.create("member").apply { requireArguments().putString("member_id", item.entityId) }
                            .show(childFragmentManager, WorkflowActionSheet.TAG)
                        return@PreviewListAdapter
                    }
                    val args = when {
                        item.requestId != null -> WorkflowContext.bundle(WorkflowContext.REQUEST, item.requestId)
                        item.entityId != null -> WorkflowContext.bundle(when (item.route) {
                            "card_detail" -> WorkflowContext.CARD
                            "quota_claim" -> WorkflowContext.GRANT
                            else -> WorkflowContext.DEPLOYMENT
                        }, item.entityId).apply { putBoolean("admin_mode", item.adminView) }
                        else -> null
                    }
                    host.navigate(checkNotNull(item.route), args)
                }.also {
                    listAdapters[section.key] = it
                    it.submitList(itemsFor(section))
                }
            }
        }
        recycler.adapter = ConcatAdapter(adapters)
    }

    private fun itemsFor(section: PreviewLists.Section.Rows): List<PreviewListItem> =
        if (destination != "requests") section.items else section.items.filter {
            when (host.requestFilter) {
                R.id.filter_pending -> it.pending
                R.id.filter_mine -> it.mine
                else -> true
            }
        }

    private fun bindPreviewContent(root: View) {
        DesignPreview.samples.forEach { (id, string) -> root.findViewById<TextView>(id)?.setText(string) }
        DesignPreview.routes.forEach { (id, route) ->
            root.findViewById<View>(id)?.setOnClickListener { host.navigate(route) }
        }
        bindGenericActions(root)
        when (destination) {
            "login" -> click(root, R.id.login_submit) {
                clearSecrets(content)
                host.openHome()
            }
            "requests" -> bindRequestFilters(root)
            "comparison" -> {
                val acknowledge = root.findViewById<MaterialCheckBox>(R.id.comparison_ack) ?: return
                acknowledge.setOnCheckedChangeListener(null)
                acknowledge.isChecked = comparisonAcknowledged
                acknowledge.setOnCheckedChangeListener { _, checked -> comparisonAcknowledged = checked }
                click(root, R.id.comparison_continue) {
                    if (arguments?.getBoolean("policy_blocked") == true || arguments?.getBoolean("frozen") == true) return@click
                    if (acknowledge.isChecked) {
                        host.acknowledgeComparison(arguments, true)
                        host.navigate("sign", arguments)
                    } else {
                        message(R.string.comparison_required)
                    }
                }
            }
            "card" -> click(root, R.id.card_connect) {
                dialog(R.string.connection_unavailable_title, R.string.connection_unavailable_body)
            }
            "sign" -> click(root, R.id.sign_connect) {
                if (content.findViewById<MaterialCheckBox>(R.id.sign_ack).isChecked) {
                    host.navigate("card")
                } else message(R.string.sign_ack_required)
            }
            "quota_claim" -> click(root, R.id.claim_connect) {
                if (content.findViewById<MaterialCheckBox>(R.id.claim_ack).isChecked) {
                    host.navigate("card")
                } else message(R.string.sign_ack_required)
            }
            "change_pin" -> click(root, R.id.pin_change) { validatePinForm() }
            "receipt_detail" -> click(root, R.id.receipt_copy) {
                val clipboard = requireContext().getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText(
                    getString(R.string.evidence_clip_label), getString(R.string.receipt_detail_hash)
                ))
                message(R.string.evidence_copied)
            }
            "receipts" -> click(root, R.id.receipts_archive) {
                dialog(R.string.archive_dialog_title, R.string.archive_dialog_body)
            }
            "request_detail" -> click(root, R.id.detail_reject) {
                dialog(R.string.reject_dialog_title, R.string.reject_dialog_body)
            }
            "release_control" -> click(root, R.id.control_freeze) {
                val field = content.findViewById<EditText>(R.id.control_reason)
                if (field.text.isNullOrBlank()) {
                    field.error = getString(R.string.reason_required)
                } else {
                    dialog(R.string.freeze_dialog_title, R.string.freeze_dialog_body)
                }
            }
        }
        workflow?.bind(root)
    }

    private fun bindGenericActions(root: View) {
        val actions = intArrayOf(
            R.id.form_save, R.id.form_submit, R.id.profile_save, R.id.profile_sync,
            R.id.photo_choose, R.id.photo_camera, R.id.upload_choose, R.id.prepare_run,
            R.id.job_reconcile, R.id.rollback_submit, R.id.members_add,
            R.id.admin_card_revoke, R.id.enroll_prepare, R.id.grant_create,
            R.id.policy_edit, R.id.connection_check, R.id.auth_verify
        )
        actions.forEach { id -> click(root, id) { dialog(R.string.demo_dialog_title, R.string.demo_dialog_body) } }
    }

    private fun bindRequestFilters(root: View) {
        val filters = root.findViewById<ChipGroup>(R.id.request_filters) ?: return
        filters.setOnCheckedStateChangeListener(null)
        filters.check(host.requestFilter)
        filters.setOnCheckedStateChangeListener { _, ids ->
            ids.firstOrNull()?.let {
                host.requestFilter = it
                val rows = PreviewLists.screens.getValue("requests").filterIsInstance<PreviewLists.Section.Rows>().single()
                listAdapters[rows.key]?.submitList(itemsFor(rows))
            }
        }
    }

    private fun validatePinForm() {
        val old = content.findViewById<EditText>(R.id.pin_old)
        val fresh = content.findViewById<EditText>(R.id.pin_new)
        val confirmation = content.findViewById<EditText>(R.id.pin_confirm)
        val format = Regex("[0-9]{6,12}")
        val validOld = format.matches(old.text.toString())
        val validNew = format.matches(fresh.text.toString())
        old.error = if (validOld) null else getString(R.string.pin_invalid_length)
        fresh.error = if (validNew) null else getString(R.string.pin_invalid_length)
        if (!validOld || !validNew) return
        if (fresh.text.toString() == old.text.toString()) {
            fresh.error = getString(R.string.pin_reused_local)
            return
        }
        if (fresh.text.toString() != confirmation.text.toString()) {
            confirmation.error = getString(R.string.pin_mismatch)
            return
        }
        clearSecrets(content)
        message(R.string.pin_demo_valid)
    }

    private fun clearSecrets(view: View) {
        for (id in intArrayOf(R.id.login_password, R.id.pin_old, R.id.pin_new, R.id.pin_confirm, R.id.auth_pin, R.id.sign_pin, R.id.claim_pin)) {
            view.findViewById<EditText>(id)?.text?.clear()
        }
    }

    override fun onStop() {
        if (contentView != null) clearSecrets(content)
        super.onStop()
    }

    override fun onResume() { super.onResume(); workflow?.updateHeader() }

    private fun click(root: View, id: Int, action: () -> Unit) {
        root.findViewById<View>(id)?.setOnClickListener { action() }
    }

    private fun dialog(title: Int, body: Int) {
        MaterialAlertDialogBuilder(requireContext()).setTitle(title).setMessage(body)
            .setPositiveButton(R.string.action_understood, null).show()
    }

    private fun message(text: Int) {
        Snackbar.make(content, text, Snackbar.LENGTH_LONG).show()
    }

    override fun onDestroyView() {
        contentView?.let(::clearSecrets)
        (contentView as? RecyclerView)?.adapter = null
        listAdapters.clear()
        contentView = null
        super.onDestroyView()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("comparison_acknowledged", comparisonAcknowledged)
        workflow?.save(outState)
        super.onSaveInstanceState(outState)
    }

}
