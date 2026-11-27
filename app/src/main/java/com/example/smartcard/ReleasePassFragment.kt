package com.example.smartcard

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/** Shared preview bindings for the concrete Fragment classes declared in nav_graph.xml. */
abstract class ReleasePassFragment(private val destination: String) : Fragment() {
    private var contentView: View? = null
    private val content: View get() = checkNotNull(contentView)
    private val host: MainActivity get() = requireActivity() as MainActivity

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val screen = DesignPreview.screens[destination] ?: DesignPreview.screens.getValue("home")
        return inflater.inflate(screen.layout, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        contentView = view
        // Do not let selectable hashes or empty inputs steal focus when opening a page.
        view.isFocusableInTouchMode = true
        view.requestFocus()
        DesignPreview.samples.forEach { (id, string) -> content.findViewById<TextView>(id)?.setText(string) }
        DesignPreview.routes.forEach { (id, route) ->
            content.findViewById<View>(id)?.setOnClickListener { host.navigate(route) }
        }
        bindGenericActions()
        when (destination) {
            "login" -> click(R.id.login_submit) {
                clearSecrets(content)
                host.openHome()
            }
            "requests" -> bindRequestFilters()
            "comparison" -> {
                val acknowledge = content.findViewById<MaterialCheckBox>(R.id.comparison_ack)
                acknowledge.isChecked = host.comparisonReviewed
                click(R.id.comparison_continue) {
                    if (acknowledge.isChecked) {
                        host.comparisonReviewed = true
                        host.navigate("sign")
                    } else {
                        message(R.string.comparison_required)
                    }
                }
            }
            "card" -> click(R.id.card_connect) {
                dialog(R.string.connection_unavailable_title, R.string.connection_unavailable_body)
            }
            "sign" -> click(R.id.sign_connect) {
                if (content.findViewById<MaterialCheckBox>(R.id.sign_ack).isChecked) {
                    host.navigate("card")
                } else message(R.string.sign_ack_required)
            }
            "quota_claim" -> click(R.id.claim_connect) {
                if (content.findViewById<MaterialCheckBox>(R.id.claim_ack).isChecked) {
                    host.navigate("card")
                } else message(R.string.sign_ack_required)
            }
            "change_pin" -> click(R.id.pin_change) { validatePinForm() }
            "receipt_detail" -> click(R.id.receipt_copy) {
                val clipboard = requireContext().getSystemService(ClipboardManager::class.java)
                clipboard.setPrimaryClip(ClipData.newPlainText(
                    getString(R.string.evidence_clip_label), getString(R.string.receipt_detail_hash)
                ))
                message(R.string.evidence_copied)
            }
            "receipts" -> click(R.id.receipts_archive) {
                dialog(R.string.archive_dialog_title, R.string.archive_dialog_body)
            }
            "request_detail" -> click(R.id.detail_reject) {
                dialog(R.string.reject_dialog_title, R.string.reject_dialog_body)
            }
            "release_control" -> click(R.id.control_freeze) {
                val field = content.findViewById<EditText>(R.id.control_reason)
                if (field.text.isNullOrBlank()) {
                    field.error = getString(R.string.reason_required)
                } else {
                    dialog(R.string.freeze_dialog_title, R.string.freeze_dialog_body)
                }
            }
        }
    }

    private fun bindGenericActions() {
        val actions = intArrayOf(
            R.id.form_save, R.id.form_submit, R.id.profile_save, R.id.profile_sync,
            R.id.photo_choose, R.id.photo_camera, R.id.upload_choose, R.id.prepare_run,
            R.id.job_reconcile, R.id.rollback_submit, R.id.members_add,
            R.id.admin_card_revoke, R.id.enroll_prepare, R.id.grant_create,
            R.id.policy_edit, R.id.connection_check, R.id.auth_verify
        )
        actions.forEach { id -> click(id) { dialog(R.string.demo_dialog_title, R.string.demo_dialog_body) } }
    }

    private fun bindRequestFilters() {
        val filters = content.findViewById<ChipGroup>(R.id.request_filters)
        filters.check(host.requestFilter)
        fun applyFilter(id: Int) {
            content.findViewById<View>(R.id.request_one_container).isVisible = id != R.id.filter_mine
            content.findViewById<View>(R.id.request_two_container).isVisible = id != R.id.filter_mine
            content.findViewById<View>(R.id.request_three_container).isVisible = id == R.id.filter_all
            content.findViewById<View>(R.id.request_draft_container).isVisible = id != R.id.filter_pending
        }
        applyFilter(host.requestFilter)
        filters.setOnCheckedStateChangeListener { _, ids ->
            ids.firstOrNull()?.let {
                host.requestFilter = it
                applyFilter(it)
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
        for (id in intArrayOf(R.id.login_password, R.id.pin_old, R.id.pin_new, R.id.pin_confirm, R.id.auth_pin)) {
            view.findViewById<EditText>(id)?.text?.clear()
        }
    }

    override fun onStop() {
        if (contentView != null) clearSecrets(content)
        super.onStop()
    }

    private fun click(id: Int, action: () -> Unit) {
        content.findViewById<View>(id)?.setOnClickListener { action() }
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
        contentView = null
        super.onDestroyView()
    }

}
