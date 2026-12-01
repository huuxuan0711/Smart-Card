package com.example.smartcard.ui.requests

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.CompoundButton
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import com.example.smartcard.R
import com.example.smartcard.ui.requests.RequestPreviewData.Picker
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.text.Normalizer

/** Selection is staged in this dialog and delivered to its owning form only on confirmation. */
class RequestPickerBottomSheet : BottomSheetDialogFragment() {
    private val picker get() = Picker.valueOf(requireArguments().getString(KIND)!!)
    private val required get() = requireArguments().getInt(REQUIRED, 1)
    private val selected = linkedSetOf<String>()
    private var query = ""
    private lateinit var options: List<RequestPreviewData.Option>
    private data class Row(val option: RequestPreviewData.Option, val selected: Boolean, val enabled: Boolean)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selected.addAll((savedInstanceState ?: requireArguments()).getStringArrayList(SELECTED).orEmpty())
        query = savedInstanceState?.getString(QUERY).orEmpty()
        options = RequestPreviewData.options(picker, requireArguments().getString(ENVIRONMENT))
        selected.retainAll(options.filter { it.enabled }.map { it.id }.toSet())
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View =
        inflater.inflate(R.layout.bottom_sheet_request_picker, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.findViewById<TextView>(R.id.picker_title).setText(when (picker) {
            Picker.ARTIFACT -> R.string.picker_title_artifact
            Picker.ENVIRONMENT -> R.string.picker_title_environment
            Picker.DEVICE -> R.string.picker_title_device
            Picker.APPROVERS -> R.string.picker_title_approvers
            Picker.RUNNER -> R.string.flow_choose_runner
            Picker.OWNER -> R.string.flow_choose_owner
            Picker.CARD -> R.string.flow_choose_card
            Picker.ROLLBACK -> R.string.flow_choose_target
            Picker.PROJECT -> R.string.flow_choose_project
            Picker.MEMBER_ACCOUNT -> R.string.flow_choose_member
        })
        view.findViewById<TextView>(R.id.picker_policy).apply {
            isVisible = picker == Picker.APPROVERS
            text = getString(R.string.picker_required_count, required)
        }
        val list = view.findViewById<RecyclerView>(R.id.picker_list)
        list.adapter = OptionsAdapter()
        val search = view.findViewById<TextInputEditText>(R.id.picker_search)
        search.setText(query)
        search.doAfterTextChanged { query = it.toString(); render() }
        view.findViewById<View>(R.id.picker_cancel).setOnClickListener { dismiss() }
        view.findViewById<View>(R.id.picker_apply).setOnClickListener {
            if (validSelection()) {
                parentFragmentManager.setFragmentResult(RESULT, Bundle().apply {
                    putString(KIND, picker.name)
                    putStringArrayList(SELECTED, ArrayList(selected))
                })
                dismiss()
            }
        }
        val padding = view.paddingTop
        val compactPadding = (8 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(view) { root, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val typing = insets.isVisible(WindowInsetsCompat.Type.ime())
            root.findViewById<View>(R.id.picker_policy).isVisible = !typing && picker == Picker.APPROVERS
            root.findViewById<View>(R.id.picker_summary).isVisible = !typing
            root.setPadding(root.paddingLeft, if (typing) compactPadding else padding, root.paddingRight,
                if (typing) compactPadding else padding + bars.bottom)
            insets
        }
        render()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val sheet = (dialog as BottomSheetDialog).findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return
        sheet.layoutParams = sheet.layoutParams.apply { height = ViewGroup.LayoutParams.MATCH_PARENT }
        BottomSheetBehavior.from(sheet).apply {
            maxHeight = (resources.displayMetrics.heightPixels * 0.88).toInt()
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    private fun validSelection() = selected.size == if (picker == Picker.APPROVERS) required else 1

    private fun render() {
        val root = view ?: return
        val needle = normalized(query.trim())
        val rows = options.filter { normalized(getString(it.title) + " " + getString(it.subtitle)).contains(needle) }
            .map { option -> Row(option, option.id in selected,
                option.enabled && (picker != Picker.APPROVERS || option.id in selected || selected.size < required)) }
        (root.findViewById<RecyclerView>(R.id.picker_list).adapter as OptionsAdapter).submitList(rows)
        root.findViewById<View>(R.id.picker_empty).isVisible = rows.isEmpty()
        root.findViewById<TextView>(R.id.picker_summary).text = if (picker == Picker.APPROVERS)
            getString(R.string.form_approvers_count, selected.size, required)
        else getString(if (selected.isEmpty()) R.string.picker_single_summary else R.string.picker_single_selected)
        root.findViewById<MaterialButton>(R.id.picker_apply).apply {
            isEnabled = validSelection()
            alpha = if (isEnabled) 1f else .45f
        }
    }

    private fun normalized(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace('đ', 'd').replace('Đ', 'D').lowercase(java.util.Locale.ROOT)

    private inner class OptionsAdapter : ListAdapter<Row, OptionHolder>(object : DiffUtil.ItemCallback<Row>() {
        override fun areItemsTheSame(old: Row, new: Row) = old.option.id == new.option.id
        override fun areContentsTheSame(old: Row, new: Row) = old == new
    }) {
        override fun onCreateViewHolder(parent: ViewGroup, type: Int) = OptionHolder(
            layoutInflater.inflate(R.layout.item_request_picker, parent, false))
        override fun onBindViewHolder(holder: OptionHolder, position: Int) {
            val row = getItem(position)
            val option = row.option
            val checked = row.selected
            val multiple = picker == Picker.APPROVERS
            val allowed = row.enabled
            holder.itemView.tag = option.id
            holder.title.setText(option.title)
            holder.subtitle.setText(option.subtitle)
            holder.radio.isVisible = !multiple
            holder.checkbox.isVisible = multiple
            holder.radio.isChecked = checked
            holder.checkbox.isChecked = checked
            holder.radio.isEnabled = allowed
            holder.checkbox.isEnabled = allowed
            holder.itemView.isEnabled = allowed
            holder.itemView.alpha = if (allowed) 1f else 0.5f
            holder.itemView.isSelected = checked
            ViewCompat.setScreenReaderFocusable(holder.itemView, true)
            ViewCompat.setStateDescription(holder.itemView,
                getString(if (checked) R.string.picker_selected else R.string.picker_not_selected))
            holder.itemView.setOnClickListener {
                if (option.enabled && (!multiple || option.id in selected || selected.size < required)) {
                    if (!multiple) { selected.clear(); selected.add(option.id) }
                    else if (!selected.remove(option.id)) selected.add(option.id)
                    render()
                }
            }
        }
    }

    private class OptionHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.picker_item_title)
        val subtitle: TextView = view.findViewById(R.id.picker_item_subtitle)
        val radio: CompoundButton = view.findViewById(R.id.picker_radio)
        val checkbox: CompoundButton = view.findViewById(R.id.picker_checkbox)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList(SELECTED, ArrayList(selected))
        outState.putString(QUERY, query)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        view?.findViewById<RecyclerView>(R.id.picker_list)?.adapter = null
        super.onDestroyView()
    }

    companion object {
        const val TAG = "request_picker"
        const val RESULT = "request_picker_result"
        const val KIND = "kind"
        const val SELECTED = "selected"
        private const val ENVIRONMENT = "environment"
        private const val REQUIRED = "required"
        private const val QUERY = "query"

        internal fun create(kind: Picker, selected: Collection<String>, environment: String?, required: Int) =
            RequestPickerBottomSheet().apply {
                arguments = Bundle().apply {
                    putString(KIND, kind.name)
                    putStringArrayList(SELECTED, ArrayList(selected))
                    putString(ENVIRONMENT, environment)
                    putInt(REQUIRED, required)
                }
            }
    }
}
