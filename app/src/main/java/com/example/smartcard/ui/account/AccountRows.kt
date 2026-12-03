package com.example.smartcard.ui.account

import android.content.Context
import com.example.smartcard.R
import com.example.smartcard.domain.model.*
import com.example.smartcard.ui.quota.QuotaText
import com.example.smartcard.ui.releases.ReleaseRow

object AccountRows {
    fun cardStatus(c:Context,status:String)=when(status){"ACTIVE"->c.getString(R.string.registry_active);"REVOKED"->c.getString(R.string.registry_revoked);else->status}
    fun time(epoch:Long?)=epoch?.let(QuotaText::time) ?: "—"
    fun rows(c:Context,s:AccountFeatureState,route:String,cardId:String?):List<ReleaseRow> {
        fun row(id:String,title:Int,body:String="")=ReleaseRow(id,c.getString(title),body)
        val d=s.data
        val rows=when(route){
            "admin" -> listOf(row("tool:RUNNERS",R.string.backend_tool_runners),row("tool:QUOTA_RESTORE",R.string.backend_tool_quota_restore),row("route:members",R.string.title_members),row("route:admin_cards",R.string.title_admin_cards),row("route:policy",R.string.account_apk_policy),
                row("route:release_control",R.string.account_freeze),row("route:audit",R.string.title_audit),row("route:quota_grants",R.string.quota_live_admin_link),
                row("action:CREATE_USER",R.string.account_create_user),row("action:CREATE_PROJECT",R.string.account_create_project))+
                (if(s.projectId!=null)listOf(row("action:CREATE_ENVIRONMENT",R.string.account_create_environment),row("action:CREATE_DEVICE",R.string.account_create_device),row("action:BIND_RUNNER",R.string.account_bind_runner))else emptyList())+
                d.users.map { ReleaseRow("user:${it.id}",it.username,c.getString(if(it.active)R.string.account_active else R.string.account_inactive)) }
            "members" -> listOf(row("action:ADD_ROLE",R.string.account_add_role),row("action:REMOVE_ROLE",R.string.account_remove_role))+d.members.map { ReleaseRow("member:${it.id}",it.displayName ?: it.username,it.roles.joinToString { roleName(c,it) }) }
            "admin_cards" -> listOf(row("route:card",R.string.native_card_operations),row("route:enrollment",R.string.title_enrollment))+d.cards.map { ReleaseRow("card:${it.id}",it.id,"${d.users.find { u->u.id==it.ownerId }?.username ?: it.ownerId}\n${cardStatus(c,it.status)}") }
            "card_detail" -> d.cards.find { it.id==cardId }?.let { card -> listOf(ReleaseRow("info:card",card.id,c.getString(R.string.account_card_metadata,card.id,
                d.users.find { it.id==card.ownerId }?.username ?: card.ownerId,cardStatus(c,card.status),card.keyVersion,card.keyStatus,card.pinStatus,time(card.keyExpiry),time(card.pinExpiry),card.counter,card.fingerprint,card.revokedReason ?: "—",time(card.revocationSyncedAt))))+
                listOf(row("tool:CARD_KEYS",R.string.backend_tool_card_keys),row("tool:CARD_ARCHIVES",R.string.backend_tool_card_archives),row("tool:CARD_PHOTO",R.string.backend_tool_card_photo))+(if(card.status=="REVOKED")listOf(row("tool:REVOCATION_SYNC",R.string.backend_tool_revocation_sync))else emptyList())+
                if(card.status=="ACTIVE")listOf(row("action:REVOKE_CARD",R.string.account_revoke_card),row("action:KEY_POLICY",R.string.account_key_policy),row("action:PIN_POLICY",R.string.account_pin_policy)) else emptyList() }.orEmpty()
            "policy" -> listOf(row("action:APK_POLICY",R.string.account_apk_policy,d.apkPolicy?.let { "${it.packageName}\n${it.certificate}\nv${it.version}" }.orEmpty()),
                row("action:APPROVAL_POLICY",R.string.account_approval_policy,d.environments.joinToString("\n"){"${it.name}: ${d.approvalPolicy?.counts?.get(it.id) ?: 1}"}))
            "release_control" -> d.control?.let { control -> listOf(row("action:${if(control.frozen)"UNFREEZE" else "FREEZE"}",if(control.frozen)R.string.account_unfreeze else R.string.account_freeze,
                c.getString(R.string.account_control_metadata,c.getString(if(control.frozen)R.string.account_frozen else R.string.account_unfrozen),control.version,control.reason ?: "—",control.actor ?: "—",time(control.at)))) }.orEmpty()
            "audit" -> d.audit.map { ReleaseRow("audit:${it.id}",it.action,"${it.actor}\n${it.entity} · ${it.entityId}\n${it.projectId ?: "—"}\n${time(it.at)}\n${it.correlation}") }
            "enrollment" -> listOf(row("info:enrollment",R.string.title_enrollment,c.getString(R.string.account_enrollment_pending)))
            "receipts","archives","receipt_detail" -> s.receipts.map { ReleaseRow("receipt:${it.id}","${it.cardId} · ${it.counter}",if(route=="receipt_detail")receiptBody(c,it) else "${it.hash}\n${time(it.at)}") }
            else -> emptyList()
        }
        return rows.filter { s.query.isBlank()||"${it.title}\n${it.body}".contains(s.query,true) }
    }
    fun receiptBody(c:Context,r:ArchivedReceipt)=c.getString(R.string.account_receipt_metadata,r.id,r.cardId,r.keyVersion,r.counter,r.hash,r.signature,time(r.at))
    fun roleName(c:Context,role:ProjectRole)=c.getString(when(role){ProjectRole.DEVELOPER->R.string.flow_role_developer;ProjectRole.APPROVER->R.string.flow_role_approver;ProjectRole.OPERATOR->R.string.flow_role_operator;ProjectRole.AUDITOR->R.string.flow_role_auditor})
}
