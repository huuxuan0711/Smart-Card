package com.example.smartcard.ui.approvals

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
import com.example.smartcard.domain.model.*
import com.example.smartcard.ui.common.LiveUiText
import com.example.smartcard.ui.releases.*
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class LiveApprovalController(private val fragment: Fragment, private val route: String) {
    companion object { val routes = setOf("comparison", "sign", "verification", "approval_group", "card", "card_auth") }
    private val host get() = fragment.requireActivity() as MainActivity
    private val requestId get() = fragment.arguments?.getString("request_id")
    private val revokeId get() = fragment.arguments?.getString("approval_id")
    private fun go(route: String, approvalId: String? = null) {
        host.navigate(route, Bundle().apply {
            requestId?.let { putString("request_id", it) }
            approvalId?.let { putString("approval_id", it); putString("decision", "revoke") }
        })
    }
    fun bind(view: View) {
        val container = (host.application as ReleasePassApplication).container
        val vm = ViewModelProvider(fragment, container.approvalFactory(route, requestId, revokeId))[ApprovalViewModel::class.java]
        var currentRows = emptyList<ReleaseRow>()
        val adapter = ReleaseRowAdapter { id ->
            val ui = vm.state.value
            val approval = ui.review?.approvals?.find { "approval:${it.id}" == id }
            if (approval != null && ui.account != null && SigningRules.canRevoke(ui.review, ui.account, approval)) {
                MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(R.string.approval_revoke)
                    .setMessage(approval.id).setNegativeButton(R.string.picker_cancel, null)
                    .setPositiveButton(R.string.approval_revoke) { _, _ -> go("sign", approval.id) }.show()
            } else currentRows.find { it.id == id }?.let { row ->
                (fragment.requireContext().getSystemService(ClipboardManager::class.java)).setPrimaryClip(ClipData.newPlainText(row.title, row.title + "\n" + row.body))
            }
        }
        view.findViewById<RecyclerView>(R.id.approval_rows).adapter = adapter
        view.findViewById<View>(R.id.approval_backend_complete).setOnClickListener { com.example.smartcard.ui.backend.LiveBackendToolsController.open(host,BackendTool.DECISION_COMPLETE,vm.state.value.challenge?.id) }
        view.findViewById<View>(R.id.approval_emergency).setOnClickListener { com.example.smartcard.ui.backend.LiveBackendToolsController.open(host,BackendTool.EMERGENCY_REVOKE) }
        view.findViewById<View>(R.id.approval_lab).setOnClickListener { com.example.smartcard.ui.backend.LiveBackendToolsController.open(host,BackendTool.VERIFICATION_TEST,requestId) }
        view.findViewById<View>(R.id.approval_reload).setOnClickListener { vm.reload() }
        view.findViewById<MaterialCheckBox>(R.id.approval_ack).setOnCheckedChangeListener { _, checked -> vm.acknowledge(checked) }
        view.findViewById<MaterialCheckBox>(R.id.approval_consent).setOnCheckedChangeListener { _, checked -> vm.consent(checked) }
        view.findViewById<View>(R.id.approval_continue).setOnClickListener { go("sign") }
        view.findViewById<View>(R.id.approval_open_quota).setOnClickListener { host.navigate("quota") }
        view.findViewById<View>(R.id.approval_open_compare).setOnClickListener { go("comparison") }
        view.findViewById<View>(R.id.approval_deploy).setOnClickListener { go("prepare") }
        view.findViewById<View>(R.id.approval_open_verify).setOnClickListener { go("verification") }
        view.findViewById<View>(R.id.approval_open_request).setOnClickListener { go("request_detail") }
        view.findViewById<View>(R.id.approval_card_select).setOnClickListener {
            val ui = vm.state.value
            if (ui.busy || ui.challenge != null || ui.creationUnknown || ui.attempted) return@setOnClickListener
            val cards = ui.cards.filter { it.status == "ACTIVE" }
            MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(R.string.approval_card_select)
                .setItems(cards.map { "${it.id} · v${it.keyVersion}" }.toTypedArray()) { _, index -> vm.selectCard(cards[index].id) }.show()
        }
        view.findViewById<TextInputEditText>(R.id.approval_url).apply { setText(vm.state.value.url); doAfterTextChanged { vm.url(it.toString()) } }
        view.findViewById<TextInputEditText>(R.id.approval_reader).apply { setText(vm.state.value.reader); doAfterTextChanged { vm.reader(it.toString()) } }
        view.findViewById<TextInputEditText>(R.id.approval_revoke_reason).apply { setText(vm.state.value.revocationReason); doAfterTextChanged { vm.reason(it.toString()) } }
        fun consume(id: Int): String = view.findViewById<TextInputEditText>(id).let { field -> field.text.toString().also { field.text?.clear() } }
        view.findViewById<View>(R.id.approval_connect).setOnClickListener { vm.connect(consume(R.id.approval_pairing)) }
        view.findViewById<View>(R.id.approval_auth_submit).setOnClickListener { vm.verifyPin(consume(R.id.approval_auth_pin)) }
        view.findViewById<View>(R.id.approval_disconnect).setOnClickListener { vm.disconnect() }
        view.findViewById<View>(R.id.approval_prepare).setOnClickListener { vm.prepare() }
        view.findViewById<View>(R.id.approval_sign).setOnClickListener { vm.sign(consume(R.id.approval_decision_pin)) }
        view.findViewById<View>(R.id.approval_result).setOnClickListener { vm.checkRecorded() }
        fragment.viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                for (id in listOf(R.id.approval_pairing, R.id.approval_auth_pin, R.id.approval_decision_pin)) view.findViewById<TextInputEditText>(id).text?.clear()
            }
            override fun onDestroy(owner: LifecycleOwner) { view.findViewById<RecyclerView>(R.id.approval_rows).adapter = null }
        })
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            fragment.viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect { ui ->
                view.findViewById<View>(R.id.approval_loading).isVisible = ui.loading || ui.busy
                view.findViewById<TextView>(R.id.approval_error).apply {
                    isVisible = ui.error != null || ui.uncertain || ui.recorded != null || ui.expired || ui.review?.frozen == true
                    setTextColor(androidx.core.content.ContextCompat.getColor(context, if (ui.recorded != null) R.color.rp_teal else if (ui.uncertain) R.color.rp_amber else R.color.rp_red))
                    text = when {
                        ui.recorded != null -> fragment.getString(R.string.approval_recorded)
                        ui.uncertain -> fragment.getString(R.string.approval_pending)
                        ui.error != null -> LiveUiText.error(context, ui.error) + (ui.error.correlationId?.let { "\n" + fragment.getString(R.string.live_correlation, it) } ?: "")
                        ui.expired -> fragment.getString(R.string.approval_expired)
                        ui.review?.frozen == true -> fragment.getString(R.string.live_project_frozen)
                        else -> ""
                    }
                }
                view.findViewById<MaterialButton>(R.id.approval_reload).apply {
                    isEnabled = !ui.busy && !ui.loading
                    setText(when { ui.attempted -> R.string.approval_check_result; ui.creationUnknown -> R.string.live_retry_operation; else -> R.string.live_reload })
                }
                view.findViewById<View>(R.id.approval_content).isVisible = !ui.loading && ui.scope != null &&
                    (ui.review != null || ui.verification != null || route in setOf("card", "card_auth"))
                val rows = render(view, ui)
                currentRows = rows; adapter.submitList(rows)
            } }
        }
    }
    private fun render(view: View, ui: ApprovalState): List<ReleaseRow> {
        fun str(id: Int) = fragment.getString(id)
        fun set(id: Int, value: String) { view.findViewById<TextView>(id).text = value }
        view.findViewById<View>(R.id.approval_backend_complete).apply { isVisible=route=="sign"&&ui.challenge!=null;isEnabled=!ui.busy&&!ui.loading }
        view.findViewById<View>(R.id.approval_emergency).apply { isVisible=route=="approval_group"&&ui.account?.isAdmin==true;isEnabled=!ui.busy }
        view.findViewById<View>(R.id.approval_lab).apply { isVisible=route=="verification"&&BuildConfig.DEBUG;isEnabled=!ui.busy }
        val review = ui.review
        view.findViewById<View>(R.id.approval_deploy).apply {
            isVisible = requestId != null && ui.scope?.let { ui.account?.hasRole(it.projectId, ProjectRole.OPERATOR) } == true && route in setOf("verification", "approval_group")
            isEnabled = !ui.loading && !ui.busy
        }
        val showCard = route in setOf("card", "card_auth", "sign")
        set(R.id.approval_summary, when (route) {
            "comparison" -> str(R.string.approval_compare)
            "verification" -> str(if (ui.verification?.canDeploy == true && ui.verification.checks.all { it.ok }) R.string.approval_deploy_allowed else R.string.approval_deploy_denied)
            "approval_group" -> review?.group?.let { "${it.signed}/${it.required} · ${str(if (it.effective) R.string.approval_effective else R.string.approval_ineffective)}" } ?: str(R.string.approval_group_empty)
            "sign" -> str(if (revokeId != null) R.string.approval_revoke else R.string.detail_sign)
            else -> str(R.string.approval_card_registry)
        })
        set(R.id.approval_metadata, when {
            review != null -> fragment.getString(R.string.live_request_revision, review.request.releaseId, review.request.revision)
            ui.verification != null -> fragment.getString(R.string.approval_checked_at, time(ui.verification.checkedAt))
            else -> ui.account?.username.orEmpty()
        })
        view.findViewById<View>(R.id.approval_ack).isVisible = route == "comparison"
        view.findViewById<MaterialCheckBox>(R.id.approval_ack).apply {
            isChecked = ui.acknowledged; isEnabled = review?.comparison?.policyAllowsSigning == true && !ui.busy
        }
        view.findViewById<MaterialButton>(R.id.approval_continue).apply {
            isVisible = route == "comparison" && review != null && ui.account != null && SigningRules.canSign(review, ui.account)
            isEnabled = ui.acknowledged && !ui.busy
            alpha = if (isEnabled) 1f else .45f
        }
        view.findViewById<View>(R.id.approval_sign_section).isVisible = showCard
        view.findViewById<View>(R.id.approval_open_quota).isVisible = showCard
        view.findViewById<View>(R.id.approval_open_compare).isVisible = requestId != null && route != "comparison"
        view.findViewById<View>(R.id.approval_open_verify).isVisible = requestId != null && route != "verification"
        view.findViewById<View>(R.id.approval_open_request).isVisible = requestId != null
        if (showCard) renderCard(view, ui)
        return when (route) {
            "comparison" -> review?.comparison?.let { c ->
                listOf(ReleaseRow("baseline", str(R.string.approval_baseline), c.baseline?.let(::artifact) ?: str(R.string.approval_no_baseline)),
                    ReleaseRow("proposed", str(R.string.approval_proposed), artifact(c.proposed))) +
                    c.warnings.map { ReleaseRow("warning:$it", str(R.string.approval_warning), it) } +
                    c.added.map { ReleaseRow("added:$it", str(R.string.approval_added), it) } + c.removed.map { ReleaseRow("removed:$it", str(R.string.approval_removed), it) }
            }.orEmpty()
            "approval_group" -> review?.let { r ->
                r.request.approverIds.map { user ->
                    val approval = r.approvals.lastOrNull { it.approverId == user && it.revision == r.request.revision }
                    ReleaseRow(approval?.let { "approval:${it.id}" } ?: "member:$user", user,
                        approval?.let { "${it.status} · ${time(it.expiresAt)}\n${it.id}\n${it.reasons.joinToString(" · ")}" } ?: str(R.string.live_release_pending))
                }
            }.orEmpty()
            "verification" -> ui.verification?.let { result ->
                result.checks.map { check -> ReleaseRow("check:${check.name}", checkLabel(check.name),
                    str(if (check.ok) R.string.approval_check_ok else R.string.approval_check_failed) + (check.reason?.let { "\n$it" } ?: "")) } +
                    result.evidence.mapIndexed { index, e -> ReleaseRow("evidence:$index", str(R.string.approval_evidence),
                        "${e.descriptorHash}\n${e.artifactHash}\n${e.fingerprint}\nv${e.keyVersion} · ${e.counter}\n${e.signature}\n${e.descriptor}") }
            }.orEmpty()
            else -> emptyList()
        }
    }
    private fun renderCard(view: View, ui: ApprovalState) {
        val card = ui.cards.find { it.id == ui.cardId }
        view.findViewById<TextView>(R.id.approval_card_details).text = card?.let {
            "${it.id}\n${it.status} · ${it.keyStatus} · ${it.pinStatus}\n" + fragment.getString(R.string.approval_counter_fingerprint, it.keyVersion, it.counter, it.fingerprint)
        } ?: fragment.getString(R.string.approval_card_empty)
        view.findViewById<MaterialButton>(R.id.approval_card_select).isEnabled = !ui.busy && ui.challenge == null && !ui.creationUnknown && !ui.attempted
        view.findViewById<View>(R.id.approval_bridge_config).isVisible = !ui.bridge.connected
        view.findViewById<View>(R.id.approval_disconnect).isVisible = ui.bridge.connected
        view.findViewById<View>(R.id.approval_auth_section).isVisible = ui.bridge.connected && !ui.bridge.authenticated
        view.findViewById<TextView>(R.id.approval_bridge_status).setText(when {
            ui.bridge.authenticated -> R.string.approval_bridge_ready
            ui.bridge.connected -> R.string.approval_bridge_unverified
            else -> R.string.approval_bridge_disconnected
        })
        for (id in listOf(R.id.approval_connect, R.id.approval_disconnect, R.id.approval_auth_submit, R.id.approval_url, R.id.approval_reader, R.id.approval_pairing, R.id.approval_auth_pin))
            view.findViewById<View>(id).isEnabled = !ui.busy
        val signing = route == "sign"
        for (id in listOf(R.id.approval_prepare, R.id.approval_cost)) view.findViewById<View>(id).isVisible = signing
        (view.findViewById<TextInputEditText>(R.id.approval_revoke_reason).parent.parent as View).isVisible = signing && revokeId != null
        view.findViewById<TextInputEditText>(R.id.approval_revoke_reason).isEnabled = !ui.busy && ui.challenge == null && !ui.creationUnknown && !ui.attempted
        val challenge = ui.challenge
        view.findViewById<MaterialButton>(R.id.approval_prepare).apply {
            isEnabled = signing && !ui.busy && !ui.loading && ui.bridge.authenticated && card != null && !ui.attempted && !ui.creationUnknown &&
                (challenge == null || ui.expired) && (revokeId != null || ui.acknowledged && ui.review?.let { ui.account?.let { account -> SigningRules.canSign(it, account) } } == true) &&
                (revokeId != null || ui.bridge.quotaSupported)
            alpha = if (isEnabled) 1f else .45f
        }
        view.findViewById<TextView>(R.id.approval_descriptor).apply {
            isVisible = signing && challenge != null
            text = challenge?.let { fragment.getString(R.string.approval_descriptor_metadata, it.id, it.descriptorHash, time(it.expiresAt)) + "\n\n" + it.descriptor }.orEmpty()
        }
        for (id in listOf(R.id.approval_consent, R.id.approval_sign)) view.findViewById<View>(id).isVisible = signing && challenge != null
        (view.findViewById<TextInputEditText>(R.id.approval_decision_pin).parent.parent as View).isVisible = signing && challenge != null
        view.findViewById<MaterialCheckBox>(R.id.approval_consent).apply {
            isChecked = ui.consent; isEnabled = !ui.busy && !ui.attempted && !ui.expired
        }
        view.findViewById<TextInputEditText>(R.id.approval_decision_pin).isEnabled = !ui.busy && !ui.attempted && !ui.expired && ui.bridge.authenticated
        view.findViewById<MaterialButton>(R.id.approval_sign).apply {
            isEnabled = !ui.busy && !ui.attempted && !ui.expired && ui.consent && ui.bridge.authenticated
            alpha = if (isEnabled) 1f else .45f
        }
        view.findViewById<View>(R.id.approval_result).apply { isVisible = signing && ui.attempted; isEnabled = !ui.busy }
    }
    private fun artifact(a: Artifact) = ReleaseText.artifact(fragment.requireContext(), a) + "\n${a.size} byte\n${a.certificateSha256}\nSDK ${a.minSdk ?: "—"} / ${a.targetSdk ?: "—"}"
    private fun time(epoch: Long) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(epoch * 1000))
    private fun checkLabel(name: String) = fragment.getString(when (name) {
        "signature_valid" -> R.string.approval_signature_valid
        "descriptor_matches_request" -> R.string.approval_descriptor_valid
        "artifact_hash_valid" -> R.string.approval_hash_valid
        "quorum_met" -> R.string.approval_quorum_valid
        "card_key_pin_valid" -> R.string.approval_card_valid
        "approval_status" -> R.string.approval_status_valid
        else -> R.string.approval_project_valid
    })
}
