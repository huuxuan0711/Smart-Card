package com.example.smartcard.ui.account

import android.app.Dialog
import android.text.InputType
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import com.example.smartcard.R
import com.example.smartcard.domain.model.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.example.smartcard.ui.common.showForView
import com.google.android.material.textfield.*

data class EditorField(val key:String,val title:String,val value:String="",val secret:Boolean=false,val number:Boolean=false,val options:List<Pair<String,String>> = emptyList())
class AdminEditor(private val fragment:Fragment) {
    private var editor:Dialog?=null
    private var confirmation:Dialog?=null
    private val secrets=mutableListOf<TextInputEditText>()
    fun close(){secrets.forEach { it.text?.clear() };secrets.clear();editor?.dismiss();confirmation?.dismiss();editor=null;confirmation=null}
    fun open(type:AdminAction,s:AccountFeatureState,cardId:String?,userId:String?,submit:(AdminCommand)->Unit) {
        close()
        val c=fragment.requireContext();val data=s.data
        fun f(key:String,title:Int,value:String="",secret:Boolean=false,number:Boolean=false,options:List<Pair<String,String>> = emptyList())=EditorField(key,fragment.getString(title),value,secret,number,options)
        val roles=ProjectRole.entries.map { it.name to AccountRows.roleName(c,it) }
        val users=data.users.filter { it.active }.map { it.id to it.username }
        val card=data.cards.find { it.id==cardId }
        val title=when(type){
            AdminAction.CREATE_USER->R.string.account_create_user;AdminAction.CREATE_PROJECT->R.string.account_create_project
            AdminAction.CREATE_ENVIRONMENT->R.string.account_create_environment;AdminAction.CREATE_DEVICE->R.string.account_create_device;AdminAction.BIND_RUNNER->R.string.account_bind_runner
            AdminAction.ADD_ROLE->R.string.account_add_role;AdminAction.REMOVE_ROLE->R.string.account_remove_role
            AdminAction.USER_STATE->if(data.users.find { it.id==userId }?.active==true)R.string.account_disable_user else R.string.account_enable_user
            AdminAction.REVOKE_CARD->R.string.account_revoke_card;AdminAction.KEY_POLICY->R.string.account_key_policy;AdminAction.PIN_POLICY->R.string.account_pin_policy
            AdminAction.APK_POLICY->R.string.account_apk_policy;AdminAction.APPROVAL_POLICY->R.string.account_approval_policy
            AdminAction.FREEZE->R.string.account_freeze;AdminAction.UNFREEZE->R.string.account_unfreeze
        }
        val fields=when(type){
            AdminAction.CREATE_USER->listOf(f("username",R.string.account_username),f("password",R.string.account_password,secret=true))
            AdminAction.CREATE_PROJECT->listOf(f("name",R.string.account_project_name))
            AdminAction.CREATE_ENVIRONMENT->listOf(f("name",R.string.account_environment_name))
            AdminAction.CREATE_DEVICE->listOf(f("resource",R.string.account_environment,options=data.environments.map { it.id to it.name }),f("name",R.string.account_device_name),f("serial",R.string.account_device_serial))
            AdminAction.BIND_RUNNER->listOf(f("resource",R.string.account_device,options=data.devices.map { it.id to "${it.name} · ${it.serial}" }),f("runner_id",R.string.account_runner,options=data.runners.filter { it.active }.map { it.id to it.name }))
            AdminAction.ADD_ROLE->listOf(f("resource",R.string.account_user,options=users),f("role",R.string.account_role,options=roles))
            AdminAction.REMOVE_ROLE->listOf(f("resource",R.string.account_user,options=data.members.map { it.id to (it.displayName ?: it.username) }),f("role",R.string.account_role,options=roles))
            AdminAction.USER_STATE->emptyList()
            AdminAction.REVOKE_CARD,AdminAction.FREEZE,AdminAction.UNFREEZE->listOf(f("reason",R.string.account_reason))
            AdminAction.KEY_POLICY->listOf(f("days",R.string.account_days,card?.keyDays?.toString().orEmpty(),number=true))
            AdminAction.PIN_POLICY->listOf(f("days",R.string.account_days,card?.pinDays?.toString().orEmpty(),number=true))
            AdminAction.APK_POLICY->listOf(f("package_name",R.string.account_package,data.apkPolicy?.packageName.orEmpty()),f("certificate_sha256",R.string.account_certificate,data.apkPolicy?.certificate.orEmpty()))
            AdminAction.APPROVAL_POLICY->data.environments.map { EditorField(it.id,fragment.getString(R.string.account_required_count,it.name),(data.approvalPolicy?.counts?.get(it.id) ?: 1).toString(),number=true) }
        }
        val root=fragment.layoutInflater.inflate(R.layout.dialog_account_editor,null)
        val container=root.findViewById<LinearLayout>(R.id.account_editor_fields)
        val values=linkedMapOf<String,String>();val inputs=mutableMapOf<String,TextInputLayout>()
        fields.forEach { field ->
            val layout=fragment.layoutInflater.inflate(R.layout.item_account_field,container,false) as TextInputLayout
            layout.hint=field.title;val input=layout.editText as TextInputEditText;input.id=android.view.View.generateViewId();inputs[field.key]=layout
            if(field.secret){input.inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD;secrets.add(input)}
            else if(field.number)input.inputType=InputType.TYPE_CLASS_NUMBER
            input.setText(field.value);input.filters=arrayOf(android.text.InputFilter.LengthFilter(if(field.key=="reason")4096 else if(field.secret)1024 else 255))
            if(field.options.isNotEmpty()||field.key in setOf("resource","runner_id","role")) {
                input.isFocusable=false;input.isClickable=true
                input.setOnClickListener {
                    MaterialAlertDialogBuilder(c).setTitle(field.title).setItems(field.options.map { it.second }.toTypedArray()) { _,index ->
                        values[field.key]=field.options[index].first;input.setText(field.options[index].second)
                    }.showForView(fragment)
                }
            }
            container.addView(layout)
        }
        val dialog=MaterialAlertDialogBuilder(c).setTitle(title).setView(root).setNegativeButton(R.string.picker_cancel,null).setPositiveButton(R.string.picker_apply,null).create()
        dialog.setOnShowListener { dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            var valid=true
            fields.forEach { field ->
                val layout=inputs.getValue(field.key)
                if(field.options.isEmpty()&&field.key !in setOf("resource","runner_id","role"))values[field.key]=layout.editText!!.text.toString()
                if(values[field.key].isNullOrBlank()){layout.error=fragment.getString(R.string.account_check_fields);valid=false}
            }
            if(valid){
                val version=when(type){AdminAction.APK_POLICY->data.apkPolicy?.version;AdminAction.APPROVAL_POLICY->data.approvalPolicy?.version;AdminAction.FREEZE,AdminAction.UNFREEZE->data.control?.version;else->null}
                val command=AdminCommand(type,values["resource"] ?: if(type==AdminAction.USER_STATE)userId else cardId,
                    if(type==AdminAction.USER_STATE)mapOf("active" to (!(data.users.find { it.id==userId }?.active ?: false)).toString()) else values.filterKeys { it!="resource" },version)
                val summary=fields.filterNot { it.secret }.joinToString("\n") { field->"${field.title}: ${inputs[field.key]?.editText?.text}" }
                dialog.dismiss()
                confirmation=MaterialAlertDialogBuilder(c).setTitle(title).setMessage(fragment.getString(R.string.account_confirm_action,fragment.getString(title),summary)+
                    if(type in setOf(AdminAction.APK_POLICY,AdminAction.APPROVAL_POLICY,AdminAction.FREEZE))"\n\n"+fragment.getString(R.string.account_policy_impact) else "")
                    .setNegativeButton(R.string.picker_cancel,null).setPositiveButton(R.string.picker_apply){_,_->submit(command);secrets.forEach { it.text?.clear() };secrets.clear()}.showForView(fragment) { confirmation=null }
            }
        } }
        dialog.setOnDismissListener { secrets.forEach { it.text?.clear() };secrets.clear();editor=null }
        editor=dialog;dialog.show()
    }
}
