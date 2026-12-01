package com.example.smartcard.ui.requests

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.smartcard.R
import com.example.smartcard.ReleasePassFragment
import com.example.smartcard.ui.requests.RequestPreviewData.Picker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class RequestFormFragment : ReleasePassFragment("request_form") {
    private var artifact: String? = null
    private var environment: String? = null
    private var device: String? = null
    private val approvers = linkedSetOf<String>()
    private var reason = ""
    private val editing get() = arguments?.getString(RequestPreviewData.REQUEST_ID) == RequestPreviewData.DRAFT_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!com.example.smartcard.BuildConfig.PREVIEW_MODE) return
        if (savedInstanceState != null) {
            artifact = savedInstanceState.getString("artifact")
            environment = savedInstanceState.getString("environment")
            device = savedInstanceState.getString("device")
            approvers.addAll(savedInstanceState.getStringArrayList("approvers").orEmpty())
            reason = savedInstanceState.getString("reason").orEmpty()
        } else if (editing) {
            artifact = "apk250"
            environment = "production"
            device = "pixel7"
            approvers.addAll(listOf("nam", "mai"))
            reason = getString(R.string.detail_reason)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!com.example.smartcard.BuildConfig.PREVIEW_MODE) return
        childFragmentManager.setFragmentResultListener(RequestPickerBottomSheet.RESULT, viewLifecycleOwner) { _, result ->
            val ids = result.getStringArrayList(RequestPickerBottomSheet.SELECTED).orEmpty()
            when (Picker.valueOf(result.getString(RequestPickerBottomSheet.KIND)!!)) {
                Picker.ARTIFACT -> artifact = ids.singleOrNull()
                Picker.ENVIRONMENT -> {
                    val next = ids.singleOrNull()
                    if (environment != next) {
                        environment = next
                        device = null
                        // Policy differs by environment. Ask for a deliberate new selection.
                        approvers.clear()
                    }
                }
                Picker.DEVICE -> device = ids.singleOrNull()
                Picker.APPROVERS -> { approvers.clear(); approvers.addAll(ids) }
                else -> Unit
            }
            view.findViewById<View>(R.id.form_selection_error).isVisible = false
            render()
        }
        view.findViewById<View>(R.id.form_artifact).setOnClickListener { openPicker(Picker.ARTIFACT) }
        view.findViewById<View>(R.id.form_approvers).setOnClickListener { openPicker(Picker.APPROVERS) }
        bindSelector(view, R.id.form_environment, R.id.form_environment_input, Picker.ENVIRONMENT)
        bindSelector(view, R.id.form_device, R.id.form_device_input, Picker.DEVICE)
        view.findViewById<TextInputEditText>(R.id.form_reason).apply {
            setText(reason)
            doAfterTextChanged {
                reason = it.toString()
                view.findViewById<TextInputLayout>(R.id.form_reason_input).error = null
            }
        }
        view.findViewById<TextView>(R.id.form_save).setText(
            if (editing) R.string.form_edit_save else R.string.form_save)
        view.findViewById<View>(R.id.form_save).setOnClickListener { validateAndContinue(false) }
        view.findViewById<View>(R.id.form_submit).setOnClickListener { validateAndContinue(true) }
        render()
    }

    override fun onResume() {
        super.onResume()
        if (!com.example.smartcard.BuildConfig.PREVIEW_MODE) return
        requireActivity().findViewById<TextView>(R.id.page_title).setText(
            if (editing) R.string.form_edit_title else R.string.title_request_form)
    }

    private fun bindSelector(view: View, field: Int, container: Int, kind: Picker) {
        view.findViewById<View>(field).setOnClickListener { openPicker(kind) }
        view.findViewById<TextInputLayout>(container).setEndIconOnClickListener { openPicker(kind) }
    }

    private fun openPicker(kind: Picker) {
        if ((kind == Picker.DEVICE || kind == Picker.APPROVERS) && environment == null) {
            showError(R.string.form_error_environment)
            return
        }
        if (childFragmentManager.findFragmentByTag(RequestPickerBottomSheet.TAG) != null) return
        val chosen = when (kind) {
            Picker.ARTIFACT -> listOfNotNull(artifact)
            Picker.ENVIRONMENT -> listOfNotNull(environment)
            Picker.DEVICE -> listOfNotNull(device)
            Picker.APPROVERS -> approvers.toList()
            else -> emptyList()
        }
        RequestPickerBottomSheet.create(kind, chosen, environment,
            RequestPreviewData.requiredApprovals(environment)).show(childFragmentManager, RequestPickerBottomSheet.TAG)
    }

    private fun render() {
        val root = view ?: return
        val apk = RequestPreviewData.artifacts.find { it.id == artifact }
        root.findViewById<TextView>(R.id.form_artifact_title).setText(apk?.title ?: R.string.form_artifact_empty)
        root.findViewById<TextView>(R.id.form_artifact_sub).setText(apk?.subtitle ?: R.string.form_artifact_empty_sub)
        root.findViewById<TextInputEditText>(R.id.form_environment).setText(
            RequestPreviewData.environments.find { it.id == environment }?.let { getString(it.title) }.orEmpty())
        root.findViewById<TextInputEditText>(R.id.form_device).setText(
            RequestPreviewData.devices.find { it.id == device }?.let { getString(it.title) }.orEmpty())
        root.findViewById<TextInputLayout>(R.id.form_device_input).apply {
            isEnabled = environment != null
            helperText = if (environment == null) getString(R.string.form_select_environment_first) else null
        }
        root.findViewById<View>(R.id.form_approvers).apply {
            isEnabled = environment != null
            alpha = if (isEnabled) 1f else .5f
        }
        val required = RequestPreviewData.requiredApprovals(environment)
        root.findViewById<TextView>(R.id.form_policy).text = if (environment == null)
            getString(R.string.form_policy_unselected) else getString(R.string.form_policy_count, required)
        root.findViewById<TextView>(R.id.form_approvers_sub).text = if (approvers.isEmpty())
            getString(R.string.form_select_approvers) else getString(R.string.form_approvers_count, approvers.size, required)
        root.findViewById<TextView>(R.id.form_approver_names).apply {
            isVisible = approvers.isNotEmpty()
            text = RequestPreviewData.approvers.filter { it.id in approvers }.joinToString("\n") { getString(it.title) }
        }
    }

    private fun validateAndContinue(submit: Boolean) {
        if (artifact == null) { showError(R.string.form_error_artifact); return }
        if (submit) {
            if (environment == null) { showError(R.string.form_error_environment); return }
            if (device == null) { showError(R.string.form_error_device); return }
            val required = RequestPreviewData.requiredApprovals(environment)
            if (approvers.size != required) {
                showError(R.string.form_error_approvers, required); return
            }
            if (reason.isBlank()) {
                view?.findViewById<TextInputLayout>(R.id.form_reason_input)?.error = getString(R.string.form_error_reason)
                view?.findViewById<View>(R.id.form_reason)?.requestFocus()
                return
            }
        }
        MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.demo_dialog_title)
            .setMessage(R.string.demo_dialog_body).setPositiveButton(R.string.action_understood, null).show()
    }

    private fun showError(message: Int, vararg args: Any) {
        view?.findViewById<TextView>(R.id.form_selection_error)?.apply {
            text = getString(message, *args)
            isVisible = true
            requestRectangleOnScreen(android.graphics.Rect(0, 0, width, height), false)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (!com.example.smartcard.BuildConfig.PREVIEW_MODE) { super.onSaveInstanceState(outState); return }
        outState.putString("artifact", artifact)
        outState.putString("environment", environment)
        outState.putString("device", device)
        outState.putStringArrayList("approvers", ArrayList(approvers))
        outState.putString("reason", reason)
        super.onSaveInstanceState(outState)
    }
}
