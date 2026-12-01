package com.example.smartcard.ui.common

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.smartcard.MainActivity
import com.example.smartcard.R
import com.example.smartcard.ui.requests.RequestPickerBottomSheet
import com.example.smartcard.ui.requests.RequestPreviewData
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/** XML forms for hand-off and management. Only connection preferences return a local UI result. */
class WorkflowActionSheet : BottomSheetDialogFragment() {
    private val kind get() = requireArguments().getString("kind")!!
    private var values = Bundle()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        values = savedInstanceState?.getBundle("values") ?: Bundle()
    }
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(when (kind) {
            "work" -> R.layout.bottom_sheet_work_entry
            "connection" -> R.layout.bottom_sheet_connection
            "policy" -> R.layout.bottom_sheet_release_policy
            "card_policy" -> R.layout.bottom_sheet_card_policy
            "member" -> R.layout.bottom_sheet_member
            "setup" -> R.layout.bottom_sheet_workspace_setup
            else -> R.layout.bottom_sheet_action_reason
        }, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val padding = view.getChildAtContent().paddingBottom
        val memberId = requireArguments().getString("member_id")
        if (kind == "member" && memberId != null && !values.containsKey("member_roles")) {
            RequestPreviewData.memberAccounts.find { it.id == memberId }?.let {
                values.putString(R.id.member_user.toString(), getString(it.title))
            }
            values.putIntegerArrayList("member_roles", ArrayList(when (memberId) {
                "linh" -> listOf(R.id.role_developer, R.id.role_approver)
                "huy" -> listOf(R.id.role_operator)
                "minhanh" -> listOf(R.id.role_developer)
                else -> listOf(R.id.role_approver)
            }))
        }
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            view.getChildAtContent().setPadding(view.getChildAtContent().paddingLeft, view.getChildAtContent().paddingTop,
                view.getChildAtContent().paddingRight, padding + bottom)
            insets
        }
        for (field in listOf(R.id.work_code, R.id.action_reason, R.id.settings_backend, R.id.settings_bridge,
            R.id.settings_environment, R.id.settings_package, R.id.settings_certificate, R.id.member_user,
            R.id.setup_kind, R.id.setup_name, R.id.setup_username, R.id.setup_parent, R.id.setup_serial,
            R.id.card_key_days, R.id.card_pin_days)) {
            view.findViewById<TextInputEditText>(field)?.apply {
                setText(values.getString(field.toString()).orEmpty())
                doAfterTextChanged { values.putString(field.toString(), it.toString()) }
            }
        }
        view.findViewById<ChipGroup>(R.id.work_kind)?.apply {
            check(values.getInt("work_kind", R.id.work_sign))
            setOnCheckedStateChangeListener { _, ids -> ids.firstOrNull()?.let { values.putInt("work_kind", it) } }
        }
        view.findViewById<ChipGroup>(R.id.member_roles)?.apply {
            values.getIntegerArrayList("member_roles")?.forEach(::check)
            setOnCheckedStateChangeListener { _, ids -> values.putIntegerArrayList("member_roles", ArrayList(ids)) }
        }
        view.findViewById<ChipGroup>(R.id.policy_required)?.apply {
            check(values.getInt("policy_required", R.id.policy_two))
            setOnCheckedStateChangeListener { _, ids -> ids.firstOrNull()?.let { values.putInt("policy_required", it) } }
        }
        childFragmentManager.setFragmentResultListener(RequestPickerBottomSheet.RESULT, viewLifecycleOwner) { _, result ->
            val option = result.getStringArrayList(RequestPickerBottomSheet.SELECTED)?.firstOrNull()
            val picker = result.getString(RequestPickerBottomSheet.KIND)
            val list = RequestPreviewData.options(RequestPreviewData.Picker.valueOf(picker!!), null)
            val field = if (kind == "member") R.id.member_user else if (kind == "setup") R.id.setup_parent else R.id.settings_environment
            list.find { it.id == option }?.let { view.findViewById<TextView>(field)?.setText(it.title) }
        }
        click(view, R.id.sheet_cancel) { dismiss() }
        click(view, R.id.workflow_status_retry) { dismiss(); (requireActivity() as MainActivity).navigate("connection") }
        when (kind) {
            "work" -> {
                click(view, R.id.work_open) { openWork(view) }
                view.findViewById<TextInputEditText>(R.id.work_code).setOnEditorActionListener { _, action, _ ->
                    if (action == android.view.inputmethod.EditorInfo.IME_ACTION_GO) { openWork(view); true } else false
                }
            }
            "connection" -> {
                if (input(view, R.id.settings_backend).isBlank()) view.findViewById<TextView>(R.id.settings_backend).setText(R.string.connection_backend_label)
                if (input(view, R.id.settings_bridge).isBlank()) view.findViewById<TextView>(R.id.settings_bridge).setText(R.string.connection_bridge_label)
                click(view, R.id.settings_save) {
                    if (validUrl(input(view, R.id.settings_backend)) && validUrl(input(view, R.id.settings_bridge))) {
                        parentFragmentManager.setFragmentResult(RESULT, Bundle().apply {
                            putString("kind", kind); putString("backend", input(view, R.id.settings_backend)); putString("bridge", input(view, R.id.settings_bridge))
                        }); dismiss()
                    } else unavailable(view, R.string.flow_url_invalid)
                }
            }
            "policy" -> {
                chooseField(view, R.id.settings_environment, RequestPreviewData.Picker.ENVIRONMENT)
                click(view, R.id.settings_save) {
                    unavailable(view, if (input(view, R.id.settings_environment).isBlank() || input(view, R.id.settings_package).isBlank() ||
                        !Regex("[0-9a-fA-F]{64}").matches(input(view, R.id.settings_certificate))) R.string.flow_value_required else R.string.flow_not_available)
                }
            }
            "card_policy" -> {
                if (input(view, R.id.card_key_days).isEmpty()) view.findViewById<TextView>(R.id.card_key_days).setText(R.string.flow_default_key_days)
                if (input(view, R.id.card_pin_days).isEmpty()) view.findViewById<TextView>(R.id.card_pin_days).setText(R.string.flow_default_pin_days)
                click(view, R.id.settings_save) {
                    unavailable(view, if (listOf(R.id.card_key_days, R.id.card_pin_days).any { input(view, it).toIntOrNull() !in 1..365 })
                        R.string.flow_days_invalid else R.string.flow_not_available)
                }
            }
            "member" -> {
                chooseField(view, R.id.member_user, RequestPreviewData.Picker.MEMBER_ACCOUNT)
                if (memberId != null) {
                    view.findViewById<TextView>(R.id.member_edit_heading).setText(R.string.flow_member_edit)
                    view.findViewById<TextView>(R.id.member_save).setText(R.string.profile_save)
                    view.findViewById<TextInputLayout>(R.id.member_user_input).isEnabled = false
                    view.findViewById<View>(R.id.member_remove).isVisible = true
                    view.findViewById<View>(R.id.member_disable).isVisible = memberId != "linh"
                }
                click(view, R.id.member_save) {
                    unavailable(view, if (input(view, R.id.member_user).isBlank() || view.findViewById<ChipGroup>(R.id.member_roles).checkedChipIds.isEmpty())
                        R.string.flow_member_required else R.string.flow_not_available)
                }
                click(view, R.id.member_remove) { unavailable(view, R.string.flow_not_available) }
                click(view, R.id.member_disable) { unavailable(view, R.string.flow_not_available) }
            }
            "setup" -> setup(view)
            else -> {
                view.findViewById<TextView>(R.id.action_title).setText(requireArguments().getInt("title"))
                if (kind == "archive") {
                    view.findViewById<TextInputLayout>(R.id.action_reason_input).isVisible = false
                    view.findViewById<TextView>(R.id.action_body).setText(R.string.flow_archive_impact)
                } else if (requireArguments().getInt("title") == R.string.admin_card_revoke) {
                    view.findViewById<TextView>(R.id.action_body).setText(R.string.flow_card_revoke_impact)
                }
                view.findViewById<MaterialCheckBox>(R.id.action_ack).apply {
                    isChecked = values.getBoolean("ack")
                    setOnCheckedChangeListener { _, checked -> values.putBoolean("ack", checked) }
                }
                click(view, R.id.action_confirm) {
                    unavailable(view, when {
                        kind != "archive" && input(view, R.id.action_reason).isBlank() -> R.string.reason_required
                        !values.getBoolean("ack") -> R.string.flow_action_required
                        else -> R.string.flow_not_available
                    })
                }
            }
        }
    }

    private fun openWork(view: View) {
        val code = input(view, R.id.work_code).uppercase(java.util.Locale.ROOT)
        val type = view.findViewById<ChipGroup>(R.id.work_kind).checkedChipId
        val host = requireActivity() as MainActivity
        val target: Pair<String, Bundle>? = when (type) {
            R.id.work_sign -> mapOf("RP-2026-042" to "request_one", "RP-2026-043" to "request_two", "RP-2026-041" to "request_three")[code]
                ?.let { "request_detail" to WorkflowContext.bundle(WorkflowContext.REQUEST, it) }
            R.id.work_revoke -> if (code == "AP-2026-043") "sign" to WorkflowContext.bundle(WorkflowContext.REQUEST, "request_two").apply {
                putString(WorkflowContext.DECISION, "revoke"); putString("approval_id", code)
            } else null
            R.id.work_run -> WorkflowSamples.jobs.entries.find { it.value.code == code }?.let {
                "deployment_detail" to WorkflowContext.bundle(WorkflowContext.DEPLOYMENT, it.key)
            }
            else -> if (code == "QG-2026-020") "quota_claim" to WorkflowContext.bundle(WorkflowContext.GRANT, code) else null
        }
        if (target == null) {
            view.findViewById<TextView>(R.id.work_error).apply {
                setText(if (code.isEmpty()) R.string.flow_work_required else R.string.flow_work_unavailable); isVisible = true
            }
        } else { dismiss(); host.navigate(target.first, target.second) }
    }

    private fun setup(view: View) {
        val kinds = listOf(R.string.flow_setup_user, R.string.flow_setup_project, R.string.flow_setup_environment,
            R.string.flow_setup_device, R.string.flow_setup_runner)
        fun render() {
            val selected = values.getInt("setup_type", 0)
            view.findViewById<TextView>(R.id.setup_kind).setText(kinds[selected])
            for ((field, show) in mapOf(R.id.setup_username to (selected == 0), R.id.setup_password to (selected == 0),
                R.id.setup_parent to (selected == 2 || selected == 3), R.id.setup_serial to (selected == 3), R.id.setup_name to (selected != 0))) {
                view.findViewById<TextInputLayout>(fieldInput(field))?.isVisible = show
            }
        }
        click(view, R.id.setup_kind) {
            MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.flow_setup_kind)
                .setSingleChoiceItems(kinds.map(::getString).toTypedArray(), values.getInt("setup_type", 0)) { dialog, which ->
                    values.putInt("setup_type", which); render(); dialog.dismiss()
                    view.findViewById<TextView>(R.id.setup_parent).text = ""
                    view.findViewById<TextView>(R.id.setup_password).text = ""
                }.show()
        }
        val parentSelector = {
            val picker = if (values.getInt("setup_type", 0) == 2) RequestPreviewData.Picker.PROJECT else RequestPreviewData.Picker.ENVIRONMENT
            if (childFragmentManager.findFragmentByTag(RequestPickerBottomSheet.TAG) == null)
                RequestPickerBottomSheet.create(picker, emptyList(), null, 1).show(childFragmentManager, RequestPickerBottomSheet.TAG)
        }
        click(view, R.id.setup_parent, parentSelector)
        view.findViewById<TextInputLayout>(R.id.setup_parent_input).setEndIconOnClickListener { parentSelector() }
        click(view, R.id.setup_save) {
            val type = values.getInt("setup_type", 0)
            val required = when (type) {
                0 -> listOf(R.id.setup_username, R.id.setup_password)
                2 -> listOf(R.id.setup_name, R.id.setup_parent)
                3 -> listOf(R.id.setup_name, R.id.setup_parent, R.id.setup_serial)
                else -> listOf(R.id.setup_name)
            }
            unavailable(view, if (required.any { input(view, it).isBlank() }) R.string.flow_value_required else R.string.flow_not_available)
            view.findViewById<TextView>(R.id.setup_password).text = ""
        }
        render()
    }

    private fun fieldInput(id: Int) = when (id) {
        R.id.setup_username -> R.id.setup_username_input
        R.id.setup_password -> R.id.setup_password_input
        R.id.setup_parent -> R.id.setup_parent_input
        R.id.setup_serial -> R.id.setup_serial_input
        else -> R.id.setup_name_input
    }
    private fun chooseField(view: View, id: Int, kind: RequestPreviewData.Picker) {
        val launch = {
            if (childFragmentManager.findFragmentByTag(RequestPickerBottomSheet.TAG) == null)
                RequestPickerBottomSheet.create(kind, emptyList(), null, 1).show(childFragmentManager, RequestPickerBottomSheet.TAG)
        }
        click(view, id, launch)
        (view.findViewById<View>(id)?.parent?.parent as? TextInputLayout)?.setEndIconOnClickListener { launch() }
    }
    private fun unavailable(view: View, message: Int) {
        view.findViewById<View>(R.id.workflow_status)?.isVisible = true
        view.findViewById<TextView>(R.id.workflow_status_title)?.setText(R.string.flow_not_sent)
        view.findViewById<TextView>(R.id.workflow_status_body)?.setText(message)
        view.findViewById<View>(R.id.workflow_status_retry)?.isVisible = false
        view.findViewById<View>(R.id.workflow_status)?.let { it.requestRectangleOnScreen(android.graphics.Rect(0, 0, it.width, it.height), false) }
    }
    private fun validUrl(value: String) = runCatching { Uri.parse(value).let { it.scheme in setOf("http", "https") && !it.host.isNullOrBlank() && it.userInfo == null } }.getOrDefault(false)
    private fun input(view: View, id: Int) = view.findViewById<TextView>(id)?.text?.toString().orEmpty().trim()
    private fun click(view: View, id: Int, block: () -> Unit) { view.findViewById<View>(id)?.setOnClickListener { block() } }
    private fun View.getChildAtContent() = (this as ViewGroup).getChildAt(0)
    override fun onStart() {
        super.onStart()
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val sheet = (dialog as BottomSheetDialog).findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return
        sheet.layoutParams = sheet.layoutParams.apply { height = ViewGroup.LayoutParams.MATCH_PARENT }
        BottomSheetBehavior.from(sheet).apply { maxHeight = (resources.displayMetrics.heightPixels * .88).toInt(); skipCollapsed = true; state = BottomSheetBehavior.STATE_EXPANDED }
    }
    override fun onStop() {
        view?.findViewById<TextView>(R.id.setup_password)?.text = ""
        super.onStop()
    }
    override fun onSaveInstanceState(outState: Bundle) { outState.putBundle("values", values); super.onSaveInstanceState(outState) }
    companion object {
        const val TAG = "workflow_action_sheet"
        const val RESULT = "workflow_action_result"
        internal fun create(kind: String, title: Int = R.string.flow_confirm_action) = WorkflowActionSheet().apply {
            arguments = Bundle().apply { putString("kind", kind); putInt("title", title) }
        }
    }
}
