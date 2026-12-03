package com.example.smartcard.ui.quota

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import androidx.recyclerview.widget.RecyclerView
import com.example.smartcard.*
import com.example.smartcard.core.session.QuotaMutation
import com.example.smartcard.domain.model.*
import com.example.smartcard.ui.common.LiveUiText
import com.example.smartcard.ui.common.AppGuides
import com.example.smartcard.ui.common.GuideTopic
import com.example.smartcard.ui.releases.*
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.*
import kotlinx.coroutines.launch
import java.util.Calendar

class LiveQuotaController(private val fragment: Fragment, private val route: String) {
    companion object {
        val routes = setOf("quota", "quota_history", "quota_claim", "quota_grants", "admin_grant")
    }
    private val host get() = fragment.requireActivity() as MainActivity
    private val admin get() = route in setOf("quota_grants", "admin_grant") || fragment.arguments?.getBoolean("quota_admin") == true
    private fun open(route: String, cardId: String? = null, grantId: String? = null) {
        host.navigate(route, Bundle().apply { putBoolean("quota_admin", admin); cardId?.let { putString("card_id", it) }; grantId?.let { putString("grant_id", it) } })
    }
    fun bind(view: View) {
        val container = (host.application as ReleasePassApplication).container
        val vm = ViewModelProvider(fragment, container.quotaFactory(route, admin, fragment.arguments?.getString("card_id"), fragment.arguments?.getString("grant_id")))[QuotaViewModel::class.java]
        view.findViewById<View>(R.id.live_quota_refresh).setOnClickListener { vm.refresh() }
        view.findViewById<View>(R.id.quota_help).setOnClickListener {
            val ui = vm.state.value
            AppGuides.show(fragment, if (ui.pending != null) GuideTopic.RECOVERY else GuideTopic.forError(ui.error?.code, GuideTopic.QUOTA))
        }
        view.findViewById<View>(R.id.live_quota_resume).setOnClickListener {
            val pending = vm.state.value.pending ?: return@setOnClickListener
            val details = when (val mutation = pending.mutation) {
                is QuotaMutation.Create -> fragment.getString(R.string.quota_live_confirm_create, mutation.draft.amount, mutation.cardId, QuotaText.time(mutation.draft.expiresAt), mutation.draft.reason)
                is QuotaMutation.Cancel -> fragment.getString(R.string.quota_live_confirm_cancel, mutation.grant.id, mutation.cardId, mutation.reason)
            }
            MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(R.string.quota_live_resume)
                .setMessage(fragment.getString(R.string.quota_live_confirm_resume, pending.mutation.cardId) + "\n\n" + details)
                .setNegativeButton(R.string.picker_cancel, null).setPositiveButton(R.string.picker_apply) { _, _ -> vm.resumePending(pending.mutation.key) }.show()
        }
        fun choose(kind: String) {
            if (fragment.childFragmentManager.findFragmentByTag("quota-choice") == null && !vm.state.value.loading)
                QuotaChoiceSheet.create(kind, vm.state.value, route, admin).show(fragment.childFragmentManager, "quota-choice")
        }
        view.findViewById<View>(R.id.live_quota_card)?.setOnClickListener { choose("card") }
        view.findViewById<View>(R.id.live_quota_status_filter)?.setOnClickListener { choose(if (route == "quota_history") "status" else "grant") }
        view.findViewById<View>(R.id.live_quota_type_filter)?.setOnClickListener { choose("type") }
        val adapter = if (route in setOf("quota", "quota_grants", "quota_history")) ReleaseRowAdapter { id ->
            val state = vm.state.value
            if (route == "quota_history") state.transactions.find { it.id == id }?.let { transaction ->
                val evidence = fragment.getString(R.string.quota_live_transaction_details, transaction.id, transaction.ownerId,
                    transaction.projectId ?: "—", transaction.requestId ?: "—", transaction.operationId, transaction.keyVersion,
                    transaction.counter, transaction.descriptorHash, transaction.signature)
                MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(QuotaText.type(fragment.requireContext(), transaction.type)).setMessage(evidence)
                    .setNegativeButton(R.string.picker_cancel, null).setPositiveButton(R.string.quota_live_copy) { _, _ ->
                        fragment.requireContext().getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(fragment.getString(R.string.quota_live_ledger), evidence))
                    }.show()
            } else state.grants.find { it.id == id }?.let { open("quota_claim", it.cardId, it.id) }
        }.also { view.findViewById<RecyclerView>(R.id.live_quota_list).adapter = it } else null
        view.findViewById<View>(R.id.live_quota_more)?.setOnClickListener { vm.more() }
        view.findViewById<View>(R.id.live_quota_history)?.setOnClickListener { open("quota_history", vm.state.value.cardId) }
        view.findViewById<View>(R.id.live_quota_create)?.setOnClickListener { open("admin_grant", vm.state.value.cardId) }
        if (route == "admin_grant") bindForm(view, vm)
        view.findViewById<View>(R.id.live_quota_claim)?.setOnClickListener { host.navigate("card") }
        if (route == "quota_claim") view.findViewById<View>(R.id.live_quota_cancel).setOnClickListener {
            val ui = vm.state.value; val grant = ui.detail ?: return@setOnClickListener; val scope = ui.scope ?: return@setOnClickListener
            val input = fragment.layoutInflater.inflate(R.layout.dialog_release_reason, null) as TextInputLayout
            val dialog = MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(R.string.quota_live_cancel).setView(input)
                .setNegativeButton(R.string.picker_cancel, null).setPositiveButton(R.string.picker_apply, null).create()
            dialog.setOnShowListener { dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val reason = input.editText!!.text.toString().trim()
                if (reason.isBlank() || reason.length > 4096) input.error = fragment.getString(R.string.live_reason_required)
                else { dialog.dismiss(); vm.cancel(reason, scope, grant) }
            } }; dialog.show()
        }
        for (id in listOf(R.id.live_quota_from, R.id.live_quota_to)) view.findViewById<View>(id)?.setOnClickListener {
            val s = vm.state.value; pickTime(if (id == R.id.live_quota_from) s.from else s.to) { epoch ->
                if (id == R.id.live_quota_from) vm.dates(epoch, s.to) else vm.dates(s.from, epoch)
            }
        }
        view.findViewById<View>(R.id.live_quota_clear_dates)?.setOnClickListener { vm.dates(null, null) }
        var initialized = false
        fragment.viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                if (initialized && route != "admin_grant" && !vm.state.value.loading) vm.refresh()
                initialized = true
            }
            override fun onDestroy(owner: LifecycleOwner) { view.findViewById<RecyclerView>(R.id.live_quota_list)?.adapter = null }
        })
        fragment.viewLifecycleOwner.lifecycleScope.launch { fragment.viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect { s ->
            host.findViewById<TextView>(R.id.page_title).setText(when (route) { "admin_grant" -> R.string.quota_live_create; "quota_claim" -> R.string.quota_live_detail; "quota_history" -> R.string.quota_live_history; else -> if (admin) R.string.quota_live_admin else R.string.quota_live_owner })
            view.findViewById<View>(R.id.live_quota_loading).isVisible = s.loading || s.loadingMore || s.busy
            view.findViewById<TextView>(R.id.live_quota_error).apply {
                isVisible = s.error != null || s.reconciliation
                text = when { s.reloadRequired -> fragment.getString(R.string.quota_live_reload_needed); s.error != null -> LiveUiText.error(context, s.error) + (s.error.correlationId?.let { "\n" + fragment.getString(R.string.live_correlation, it) } ?: ""); s.reconciliation -> fragment.getString(R.string.quota_live_reset_admin); else -> "" }
            }
            view.findViewById<View>(R.id.live_quota_pending).isVisible = s.pending != null
            view.findViewById<View>(R.id.live_quota_resume).apply { isVisible = s.pending != null; isEnabled = !s.busy && s.pending?.inFlight == false }
            view.findViewById<View>(R.id.live_quota_refresh).isEnabled = !s.busy && !s.loading && !s.loadingMore
            when (route) { "admin_grant" -> renderForm(view, s); "quota_claim" -> renderDetail(view, s); else -> renderList(view, s, adapter!!) }
            s.saved?.let { grant ->
                vm.consumeSaved()
                if (route == "quota_claim" && fragment.arguments?.getString("grant_id") == grant.id) vm.refresh()
                else host.showQuotaGrant(grant.cardId, grant.id, admin, route == "admin_grant")
            }
        } } }
    }
    private fun bindForm(view: View, vm: QuotaViewModel) {
        view.findViewById<TextInputEditText>(R.id.live_quota_amount).apply { setText(vm.state.value.amount); doAfterTextChanged { vm.amount(it.toString()) } }
        view.findViewById<TextInputEditText>(R.id.live_quota_reason).apply { setText(vm.state.value.reason); doAfterTextChanged { vm.reason(it.toString()) } }
        view.findViewById<View>(R.id.live_quota_expiry).setOnClickListener { pickTime(vm.state.value.expiresAt, vm::expiry) }
        view.findViewById<View>(R.id.live_quota_submit).setOnClickListener {
            val (scope, draft) = vm.draftForConfirmation() ?: return@setOnClickListener
            MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(R.string.quota_live_create)
                .setMessage(fragment.getString(R.string.quota_live_confirm_create, draft.amount, draft.cardId, QuotaText.time(draft.expiresAt), draft.reason))
                .setNegativeButton(R.string.picker_cancel, null).setPositiveButton(R.string.picker_apply) { _, _ -> vm.create(scope, draft) }.show()
        }
    }
    private fun renderForm(view: View, s: QuotaState) {
        renderCard(view, s)
        for ((id, value) in listOf(R.id.live_quota_amount to s.amount, R.id.live_quota_reason to s.reason)) view.findViewById<TextInputEditText>(id).apply {
            if (text.toString() != value) setText(value)
            isEnabled = s.canEdit
        }
        view.findViewById<TextInputLayout>(R.id.live_quota_amount_input).error = if (s.error?.code == "QUOTA_AMOUNT_INVALID" || s.error?.fieldErrors?.keys?.any { it.endsWith("amount") } == true) fragment.getString(R.string.quota_live_amount_error) else null
        view.findViewById<TextInputLayout>(R.id.live_quota_reason_input).error = if (s.error?.code == "FORM_REASON" || s.error?.fieldErrors?.keys?.any { it.endsWith("reason") } == true) fragment.getString(R.string.live_reason_required) else null
        view.findViewById<MaterialButton>(R.id.live_quota_expiry).apply { text = fragment.getString(R.string.quota_live_expiry, QuotaText.time(s.expiresAt)); isEnabled = s.canEdit }
        view.findViewById<View>(R.id.live_quota_submit).apply { isEnabled = s.canEdit && s.selectedCard?.status == "ACTIVE" && !s.reconciliation && s.balance?.syncStatus == "SYNCED"; alpha = if (isEnabled) 1f else .45f }
    }
    private fun renderCard(view: View, s: QuotaState) {
        val card = s.selectedCard
        view.findViewById<MaterialButton>(R.id.live_quota_card)?.apply {
            text = card?.let { fragment.getString(R.string.quota_live_card_value, it.id, it.status) } ?: fragment.getString(if (route == "quota_history" && !admin) R.string.quota_live_all_cards else R.string.quota_live_no_card)
            isEnabled = !s.loading && !s.loadingMore && !s.busy && s.directory.cards.isNotEmpty() && (route != "admin_grant" || s.pending == null)
        }
        view.findViewById<TextView>(R.id.live_quota_metadata)?.text = if (card == null) fragment.getString(R.string.quota_live_scope_private) else buildString {
            append(fragment.getString(R.string.quota_live_owner_name, QuotaText.name(s, card.ownerId)))
            s.balance?.let { balance ->
                append("\n").append(fragment.getString(R.string.quota_live_asof, QuotaText.time(balance.asOf)))
                append("\n").append(fragment.getString(when (balance.syncStatus) { "SYNCED" -> R.string.quota_live_synced; "PENDING_RECONCILIATION" -> R.string.quota_live_pending_sync; else -> R.string.quota_live_unknown_sync }))
                append(" · ").append(fragment.getString(R.string.quota_live_pending_count, balance.pending))
            }
        }
    }
    private fun renderList(view: View, s: QuotaState, adapter: ReleaseRowAdapter) {
        renderCard(view, s)
        val history = route == "quota_history"
        view.findViewById<TextView>(R.id.live_quota_value).apply { isVisible = !history && s.balance != null; text = s.balance?.let { fragment.getString(R.string.quota_live_balance, it.balance) }.orEmpty() }
        view.findViewById<View>(R.id.live_quota_history).isVisible = !history
        view.findViewById<View>(R.id.live_quota_create).apply { isVisible = admin && !history; isEnabled = s.canEdit && s.selectedCard?.status == "ACTIVE" && !s.reconciliation && s.balance?.syncStatus == "SYNCED" }
        view.findViewById<View>(R.id.live_quota_type_filter).isVisible = history
        view.findViewById<View>(R.id.live_quota_dates).isVisible = history
        view.findViewById<TextView>(R.id.live_quota_status_filter).text = fragment.getString(R.string.quota_live_status_value, QuotaText.status(view.context, if (history) s.ledgerStatus else s.grantStatus))
        view.findViewById<TextView>(R.id.live_quota_type_filter).text = fragment.getString(R.string.quota_live_type_value, QuotaText.type(view.context, s.ledgerType))
        view.findViewById<TextView>(R.id.live_quota_from).text = s.from?.let { fragment.getString(R.string.quota_live_from_value, QuotaText.time(it)) } ?: fragment.getString(R.string.quota_live_from)
        view.findViewById<TextView>(R.id.live_quota_to).text = s.to?.let { fragment.getString(R.string.quota_live_to_value, QuotaText.time(it)) } ?: fragment.getString(R.string.quota_live_to)
        val rows = if (history) s.transactions.map { tx -> ReleaseRow(tx.id, fragment.getString(R.string.quota_live_change, tx.delta), fragment.getString(R.string.quota_live_transaction_body,
            QuotaText.type(view.context, tx.type), QuotaText.status(view.context, tx.status), tx.cardId, tx.before, tx.after) + "\n" + QuotaText.time(tx.createdAt)) }
        else s.grants.map { grant -> ReleaseRow(grant.id, fragment.getString(R.string.quota_live_grant_title, grant.amount, QuotaText.status(view.context, grant.status)), fragment.getString(R.string.quota_live_grant_body,
            grant.id, QuotaText.name(s, grant.grantedBy), QuotaText.time(grant.expiresAt), grant.reason)) }
        adapter.submitList(rows)
        view.findViewById<TextView>(R.id.live_quota_empty).apply { isVisible = !s.loading && s.error == null && rows.isEmpty(); setText(if (history) R.string.quota_live_empty_ledger else R.string.quota_live_empty_grants) }
        view.findViewById<View>(R.id.live_quota_more).apply { isVisible = s.nextCursor != null; isEnabled = !s.loading && !s.loadingMore && !s.busy }
    }
    private fun renderDetail(view: View, s: QuotaState) {
        val row = s.detail
        view.findViewById<View>(R.id.live_quota_detail_content).isVisible = row != null && !s.loading
        if (row == null) return
        view.findViewById<TextView>(R.id.live_quota_value).text = fragment.getString(R.string.quota_live_grant_title, row.amount, QuotaText.status(view.context, row.status))
        view.findViewById<TextView>(R.id.live_quota_detail).text = fragment.getString(R.string.quota_live_detail_body, row.id, row.cardId, QuotaText.name(s, row.ownerId),
            QuotaText.name(s, row.grantedBy), row.amount, QuotaText.status(view.context, row.status), QuotaText.time(row.expiresAt), row.reason) +
            (row.operationId?.let { "\n" + fragment.getString(R.string.quota_live_operation_id, it) } ?: "") + (row.acceptedAt?.let { "\n" + fragment.getString(R.string.quota_live_received_at, QuotaText.time(it)) } ?: "")
        view.findViewById<View>(R.id.live_quota_cancel).apply { isVisible = admin && s.account?.let { QuotaRules.cancelable(row, it, System.currentTimeMillis() / 1000) } == true; isEnabled = !s.busy && !s.reloadRequired && s.pending == null }
        view.findViewById<View>(R.id.live_quota_claim).isVisible = !admin && row.status in setOf("PENDING_ACCEPTANCE", "CLAIMING", "PENDING_RECONCILIATION")
        view.findViewById<View>(R.id.live_quota_claim).isEnabled = !s.busy && !s.loading
        view.findViewById<View>(R.id.live_quota_claim_note).isVisible = !admin && row.status in setOf("PENDING_ACCEPTANCE", "CLAIMING", "PENDING_RECONCILIATION")
    }
    private fun pickTime(initial: Long?, result: (Long) -> Unit) {
        val calendar = Calendar.getInstance().apply { timeInMillis = (initial ?: System.currentTimeMillis() / 1000) * 1000 }
        DatePickerDialog(fragment.requireContext(), { _, year, month, day ->
            calendar.set(year, month, day)
            TimePickerDialog(fragment.requireContext(), { _, hour, minute ->
                calendar.set(Calendar.HOUR_OF_DAY, hour); calendar.set(Calendar.MINUTE, minute); calendar.set(Calendar.SECOND, 0); calendar.set(Calendar.MILLISECOND, 0)
                result(calendar.timeInMillis / 1000)
            }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), true).show()
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
    }
}
