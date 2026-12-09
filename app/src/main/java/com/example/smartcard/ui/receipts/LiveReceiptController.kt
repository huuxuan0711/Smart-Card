package com.example.smartcard.ui.receipts

import android.content.ClipData
import android.content.ClipboardManager
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.*
import androidx.recyclerview.widget.RecyclerView
import com.example.smartcard.*
import com.example.smartcard.ui.common.*
import com.example.smartcard.ui.quota.QuotaText
import com.example.smartcard.ui.releases.*
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class LiveReceiptController(private val fragment: Fragment, private val route: String) {
    fun bind(view: View) {
        val host = fragment.requireActivity() as MainActivity
        val container = (host.application as ReleasePassApplication).container
        val vm = ViewModelProvider(fragment, container.receiptFactory(route == "archives"))[ReceiptViewModel::class.java]
        val adapter = ReleaseRowAdapter { id ->
            val s = vm.state.value
            val text = if (id.startsWith("card:")) s.snapshot?.receipts?.find { it.index.toString() == id.substringAfter(':') }?.let {
                fragment.getString(R.string.p6_receipt_technical, it.counter, it.challengeId ?: "—", it.descriptorHash ?: "—")
            } else s.archives.find { it.id == id }?.let { "${it.id}\n${it.cardId}\nv${it.keyVersion} · ${it.counter}\n${it.hash}\n${it.signature}" }
            if (text != null) MaterialAlertDialogBuilder(fragment.requireContext()).setTitle(R.string.p6_technical).setMessage(text)
                .setNegativeButton(R.string.action_understood, null).setPositiveButton(R.string.quota_live_copy) { _, _ ->
                    fragment.requireContext().getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(fragment.getString(R.string.title_receipts), text))
                }.showForView(fragment)
        }
        view.findViewById<RecyclerView>(R.id.receipt_rows).adapter = adapter
        view.findViewById<View>(R.id.receipt_on_card).setOnClickListener { vm.tab(false) }
        view.findViewById<View>(R.id.receipt_archived).setOnClickListener { vm.tab(true) }
        view.findViewById<View>(R.id.receipt_refresh).setOnClickListener { vm.refresh() }
        view.findViewById<View>(R.id.receipt_connection).setOnClickListener { host.navigate("connection") }
        view.findViewById<View>(R.id.receipt_more).setOnClickListener { vm.more() }
        view.findViewById<View>(R.id.receipt_auth).setOnClickListener {
            val s = vm.state.value
            AppDialogs.pin(fragment, R.string.approval_bridge_authenticate, fragment.getString(R.string.modal_auth_body)) { vm.authenticate(it, s.bridge) }
        }
        view.findViewById<View>(R.id.receipt_archive).setOnClickListener {
            val expected = vm.confirmation() ?: return@setOnClickListener
            AppDialogs.confirm(fragment, R.string.native_archive,
                fragment.getString(R.string.p6_archive_confirm, expected.snapshot.cardId, expected.snapshot.receiptCount), R.string.native_archive) { vm.archive(expected) }
        }
        fragment.viewLifecycleOwner.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) { view.findViewById<RecyclerView>(R.id.receipt_rows).adapter = null }
        })
        fragment.viewLifecycleOwner.lifecycleScope.launch { fragment.viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect { s ->
            view.findViewById<View>(R.id.receipt_loading).isVisible = s.loading || s.busy
            view.findViewById<TextView>(R.id.receipt_error).apply { isVisible = s.error != null; text = s.error?.let { LiveUiText.error(context, it) }.orEmpty() }
            view.findViewById<MaterialButton>(R.id.receipt_on_card).apply { isChecked = !s.archived; isEnabled = !s.busy && !s.loading }
            view.findViewById<MaterialButton>(R.id.receipt_archived).apply { isChecked = s.archived; isEnabled = !s.busy && !s.loading }
            view.findViewById<View>(R.id.receipt_refresh).isEnabled = !s.busy && !s.loading
            view.findViewById<View>(R.id.receipt_connection).apply { isVisible = !s.archived; isEnabled = !s.busy }
            view.findViewById<View>(R.id.receipt_auth).apply { isVisible = !s.archived && !s.bridge.authenticated; isEnabled = !s.busy && !s.loading && s.project != null && s.bridge.connected && s.bridge.ownerId == s.scope?.accountId && s.bridge.pinRetries != 0 }
            view.findViewById<View>(R.id.receipt_archive).apply { isVisible = !s.archived; isEnabled = vm.confirmation() != null }
            view.findViewById<View>(R.id.receipt_more).apply { isVisible = s.archived && s.nextOffset != null; isEnabled = !s.loading && !s.busy }
            val rows = if (s.archived) s.archives.map { ReleaseRow(it.id, fragment.getString(R.string.p6_archive_row, it.counter), fragment.getString(R.string.p6_archive_row_body, it.cardId, QuotaText.time(it.at))) }
                else s.snapshot?.receipts.orEmpty().map { ReleaseRow("card:${it.index}", fragment.getString(R.string.p6_receipt_row, it.counter),
                    when (it.action) { "1" -> fragment.getString(R.string.detail_sign); "2" -> fragment.getString(R.string.deploy_live_rollback); "3" -> fragment.getString(R.string.approval_revoke); else -> it.kind }) }
            adapter.submitList(rows)
            val summary = when {
                s.archived -> fragment.getString(R.string.p6_archives_summary, s.archives.size)
                s.snapshot != null -> fragment.getString(R.string.p6_receipts_summary, s.snapshot.receiptCount, s.snapshot.receiptCapacity, s.snapshot.counter)
                else -> fragment.getString(R.string.p6_receipts_connect)
            }
            view.findViewById<TextView>(R.id.receipt_summary).text = s.archivedCount?.let {
                fragment.getString(R.string.p6_summary_result, summary, fragment.getString(R.string.p6_archive_done, it))
            } ?: summary
            view.findViewById<TextView>(R.id.receipt_empty).isVisible = !s.loading && s.error == null && rows.isEmpty()
        } } }
    }
}
