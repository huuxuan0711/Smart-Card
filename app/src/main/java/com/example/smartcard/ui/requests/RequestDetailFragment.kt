package com.example.smartcard.ui.requests

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.smartcard.MainActivity
import com.example.smartcard.R
import com.example.smartcard.ReleasePassFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.example.smartcard.ui.common.WorkflowActionSheet
import com.example.smartcard.ui.common.WorkflowContext

class RequestDetailFragment : ReleasePassFragment("request_detail") {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!com.example.smartcard.BuildConfig.PREVIEW_MODE) return
        val id = arguments?.getString(RequestPreviewData.REQUEST_ID)
        val request = RequestPreviewData.request(id)
        view.findViewById<TextView>(R.id.detail_status).apply {
            setText(request.status)
            setBackgroundResource(if (request.canPrepare) R.drawable.bg_badge_teal else R.drawable.bg_badge_amber)
            setTextColor(ContextCompat.getColor(context, if (request.canPrepare) R.color.rp_teal else R.color.rp_amber))
        }
        view.findViewById<TextView>(R.id.detail_version).setText(request.version)
        view.findViewById<TextView>(R.id.detail_requester).setText(request.requester)
        view.findViewById<TextView>(R.id.detail_revision).setText(request.code)
        view.findViewById<TextView>(R.id.detail_hash).setText(request.hash)
        view.findViewById<TextView>(R.id.detail_reason).setText(request.reason)
        view.findViewById<TextView>(R.id.detail_review_progress).setText(request.progress)
        view.findViewById<TextView>(R.id.detail_approvers_sub).setText(request.progress)
        view.findViewById<TextView>(R.id.detail_availability).setText(request.availability)
        view.findViewById<LinearProgressIndicator>(R.id.detail_review_bar).progress = request.signed
        val actions = mapOf(
            R.id.detail_sign to request.canSign, R.id.detail_reject to request.canSign,
            R.id.detail_edit to request.canEdit, R.id.detail_submit to request.canEdit,
            R.id.detail_withdraw to request.canEdit, R.id.detail_revoke to request.canRevoke,
            R.id.detail_prepare to request.canPrepare,
            R.id.detail_resubmit to request.canResubmit
        )
        actions.forEach { (button, visible) -> view.findViewById<View>(button).isVisible = visible }
        if (arguments?.getBoolean("frozen") == true) {
            for (id in listOf(R.id.detail_sign, R.id.detail_submit, R.id.detail_resubmit, R.id.detail_prepare))
                view.findViewById<View>(id).apply { isEnabled = false; alpha = .45f }
        }
        val host = requireActivity() as MainActivity
        view.findViewById<View>(R.id.detail_edit).setOnClickListener {
            host.navigate("request_form", Bundle().apply { putString(RequestPreviewData.REQUEST_ID, id) })
        }
        view.findViewById<View>(R.id.detail_prepare).setOnClickListener { host.navigate("prepare") }
        for (button in listOf(R.id.detail_submit, R.id.detail_withdraw, R.id.detail_revoke, R.id.detail_resubmit)) {
            view.findViewById<View>(button).setOnClickListener {
                MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.demo_dialog_title)
                    .setMessage(R.string.demo_dialog_body).setPositiveButton(R.string.action_understood, null).show()
            }
        }
        view.findViewById<View>(R.id.detail_revoke).setOnClickListener {
            host.navigate("sign", Bundle(arguments ?: Bundle()).apply {
                putString(WorkflowContext.DECISION, "revoke")
                putString("approval_id", "AP-2026-043")
            })
        }
        view.findViewById<View>(R.id.detail_reject).setOnClickListener {
            WorkflowActionSheet.create("reason", R.string.detail_reject).show(childFragmentManager, WorkflowActionSheet.TAG)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!com.example.smartcard.BuildConfig.PREVIEW_MODE) return
        val request = RequestPreviewData.request(arguments?.getString(RequestPreviewData.REQUEST_ID))
        requireActivity().findViewById<TextView>(R.id.page_subtitle).apply {
            text = getString(R.string.detail_header_project,
                getString(request.code).substringBefore(" ·"), getString(R.string.project_short))
            isVisible = true
        }
    }
}
