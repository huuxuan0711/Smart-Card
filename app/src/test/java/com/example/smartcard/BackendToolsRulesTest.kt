package com.example.smartcard

import com.example.smartcard.core.permissions.RoutePermissions
import com.example.smartcard.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class BackendToolsRulesTest {
    private val owner=Account("owner","Owner",true,false,listOf(Membership("p","P",ProjectRole.APPROVER)))
    private val admin=Account("admin","Admin",true,true,emptyList())
    private val runner=BackendRecord("r","Runner",mapOf("active" to "true"),version=3)
    private fun request(action:BackendAction,fields:Map<String,String> = emptyMap(),proof:String?=null,ack:Boolean=false)=BackendRequest(action,"id",fields,proof,ack)
    @Test fun accountToolsWorkBeforeProjectSelectionButProjectToolsRequireReadableProject() {
        assertTrue(RoutePermissions.allows("backend_tools",owner,null))
        assertTrue(BackendRules.permitted(BackendTool.OWN_QUOTA,owner,null))
        assertFalse(BackendRules.permitted(BackendTool.CSV,owner,null))
        assertFalse(BackendRules.permitted(BackendTool.CSV,owner,"other"))
        assertTrue(BackendRules.permitted(BackendTool.CSV,owner,"p"))
    }
    @Test fun adminDoesNotInheritApproverAndReleaseBuildNeverOffersLabChecks() {
        assertTrue(BackendRules.permitted(BackendTool.RUNNERS,admin,null))
        assertFalse(BackendRules.permitted(BackendTool.RUNNERS,owner,null))
        assertFalse(BackendRules.permitted(BackendTool.DECISION_COMPLETE,admin,"p"))
        assertTrue(BackendRules.permitted(BackendTool.DECISION_COMPLETE,owner,"p"))
        assertFalse(BackendRules.permitted(BackendTool.VERIFICATION_TEST,owner,"p",false))
        BackendTool.entries.forEach { assertFalse(BackendRules.permitted(it,admin.copy(active=false),"p")) }
    }
    @Test fun runnerRotationRequiresActiveVersionedRecordAndCannotBeUsedByOrdinaryUser() {
        val req=request(BackendAction.ROTATE_RUNNER)
        assertTrue(BackendRules.command(req,admin,null,runner))
        assertFalse(BackendRules.command(req,owner,null,runner))
        assertFalse(BackendRules.command(req,admin,null,runner.copy(version=null)))
        assertFalse(BackendRules.command(req,admin,null,runner.copy(fields=mapOf("active" to "false"))))
    }
    @Test fun enrollmentRequiresUserAndBoundedValidityWhileCompletionRequiresRealProof() {
        val days=mapOf("key_validity_days" to "365","pin_validity_days" to "1")
        assertTrue(BackendRules.command(request(BackendAction.START_ENROLLMENT,days),admin,null,runner))
        assertFalse(BackendRules.command(request(BackendAction.START_ENROLLMENT,days+ ("pin_validity_days" to "366")),admin,null,runner))
        assertFalse(BackendRules.command(request(BackendAction.START_ENROLLMENT,days),admin,null,null))
        assertFalse(BackendRules.command(request(BackendAction.FINISH_ENROLLMENT,mapOf("enrollment_id" to "e")),admin,null,null))
    }
    @Test fun adminCanReadOtherCardButCannotSubmitOwnerReceiptsOrClaimItsQuota() {
        val card=BackendRecord("c","Card",emptyMap(),owner.id,"ACTIVE",1)
        assertTrue(BackendRules.permitted(BackendTool.CARD_ARCHIVES,admin,null))
        assertFalse(BackendRules.command(request(BackendAction.ARCHIVE_RECEIPTS,proof="proof"),admin,null,card))
        assertTrue(BackendRules.command(request(BackendAction.ARCHIVE_RECEIPTS,proof="proof"),owner,null,card))
        val grant=card.copy(status="PENDING_ACCEPTANCE")
        assertFalse(BackendRules.command(request(BackendAction.CLAIM_TICKET),admin,null,grant))
        assertTrue(BackendRules.command(request(BackendAction.CLAIM_TICKET),owner,null,grant))
    }
    @Test fun completedGrantCannotBeSubmittedAgainAndTicketAloneIsNotCompletion() {
        val grant=BackendRecord("g","Grant",mapOf("operation_id" to "op"),owner.id,"CLAIMING")
        assertTrue(BackendRules.command(request(BackendAction.COMPLETE_GRANT,proof="proof"),owner,null,grant))
        assertFalse(BackendRules.command(request(BackendAction.COMPLETE_GRANT),owner,null,grant))
        assertFalse(BackendRules.command(request(BackendAction.COMPLETE_GRANT,proof="proof"),owner,null,grant.copy(status="ACCEPTED")))
        assertFalse(BackendRules.command(request(BackendAction.COMPLETE_GRANT,proof="proof"),owner,null,grant.copy(fields=emptyMap())))
    }
    @Test fun restoreRequiresActiveFlagVersionReasonAndExplicitReconciliationAcknowledgment() {
        val state=BackendRecord("q","Quota",mapOf("reconciliation_required" to "true"),version=8)
        val req=request(BackendAction.CONFIRM_RESTORE,mapOf("reason" to "Đã đối soát"),ack=true)
        assertTrue(BackendRules.command(req,admin,null,state))
        assertFalse(BackendRules.command(req.copy(acknowledged=false),admin,null,state))
        assertFalse(BackendRules.command(req.copy(fields=mapOf("reason" to " ")),admin,null,state))
        assertFalse(BackendRules.command(req,admin,null,state.copy(version=null)))
        assertFalse(BackendRules.command(req,admin,null,state.copy(fields=mapOf("reconciliation_required" to "false"))))
    }
    @Test fun emergencyRevocationCannotTargetConsumedApprovalAndUnknownCannotTargetTerminalJob() {
        val req=request(BackendAction.EMERGENCY_REVOKE,mapOf("reason" to "Compromised key"))
        val approval=BackendRecord("a","Approval",emptyMap(),status="ISSUED")
        assertTrue(BackendRules.command(req,admin,"p",approval))
        assertFalse(BackendRules.command(req,admin,"p",approval.copy(status="CONSUMED")))
        val job=req.copy(action=BackendAction.MARK_UNKNOWN)
        assertTrue(BackendRules.command(job,admin,"p",approval.copy(status="STARTED")))
        assertFalse(BackendRules.command(job,admin,"p",approval.copy(status="SUCCEEDED")))
    }
}
