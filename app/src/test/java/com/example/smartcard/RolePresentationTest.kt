package com.example.smartcard

import com.example.smartcard.R
import com.example.smartcard.core.permissions.RoleUiPolicy
import com.example.smartcard.core.permissions.WorkspaceFeature
import com.example.smartcard.domain.model.*
import com.example.smartcard.ui.guide.FlowGuideContent
import com.example.smartcard.ui.guide.FlowSection
import org.junit.Assert.*
import org.junit.Test

class RolePresentationTest {
    private fun account(vararg roles: ProjectRole, admin: Boolean = false) = Account("actor", "Actor", true, admin,
        roles.map { Membership("p1", "Project", it) })
    private fun sections(actor: Account?, project: String? = "p1") = FlowGuideContent.forAccount(actor, project).map { it.section }.toSet()

    @Test fun approverAndDeveloperInDifferentProjectsDoNotSharePersonalMenusOrGuideSteps() {
        val actor = account(ProjectRole.APPROVER).copy(memberships = listOf(Membership("p1", "One", ProjectRole.APPROVER), Membership("p2", "Two", ProjectRole.DEVELOPER)))
        val first = RoleUiPolicy.workspace(actor, "p1"); val second = RoleUiPolicy.workspace(actor, "p2")
        assertTrue(WorkspaceFeature.QUOTA in first && WorkspaceFeature.PROFILE in first)
        assertFalse(WorkspaceFeature.QUOTA in second || WorkspaceFeature.PROFILE in second)
        assertTrue(FlowSection.APPROVAL in sections(actor, "p1")); assertFalse(FlowSection.REQUEST in sections(actor, "p1"))
        assertTrue(FlowSection.REQUEST in sections(actor, "p2")); assertFalse(FlowSection.APPROVAL in sections(actor, "p2"))
        assertFalse(RoleUiPolicy.canConfigureService(actor, "p2"))
    }
    @Test fun adminKeepsManagementWithoutImplicitSigningOrInstallation() {
        val actor = account(admin = true)
        val features = RoleUiPolicy.workspace(actor, "p1")
        assertTrue(features.containsAll(setOf(WorkspaceFeature.ADMIN, WorkspaceFeature.GRANTS, WorkspaceFeature.RECEIPTS)))
        assertFalse(features.any { it in setOf(WorkspaceFeature.QUOTA, WorkspaceFeature.PROFILE, WorkspaceFeature.DEPLOYMENTS) })
        val guide = sections(actor)
        assertTrue(FlowSection.ADMIN in guide)
        assertFalse(guide.any { it in setOf(FlowSection.REQUEST, FlowSection.APPROVAL, FlowSection.INSTALL, FlowSection.CARD, FlowSection.ROLLBACK) })
        assertEquals(listOf(R.string.live_admin), FlowGuideContent.forAccount(actor, "p1").single { it.section == FlowSection.ROLES }.steps.map { it.title })
    }
    @Test fun multipleRolesAreCombinedWithoutDuplicatePagesOrAdminEscalation() {
        val developer = account(ProjectRole.DEVELOPER)
        val approver = account(ProjectRole.APPROVER)
        val combined = account(ProjectRole.DEVELOPER, ProjectRole.APPROVER)
        assertEquals(RoleUiPolicy.workspace(developer, "p1") + RoleUiPolicy.workspace(approver, "p1"), RoleUiPolicy.workspace(combined, "p1"))
        assertEquals(sections(developer) + sections(approver), sections(combined))
        val pages = FlowGuideContent.forAccount(combined, "p1")
        assertEquals(pages.size, pages.map { it.section }.distinct().size)
        assertFalse(FlowSection.ADMIN in sections(combined)); assertFalse(FlowSection.INSTALL in sections(combined))
    }
    @Test fun auditorHasReadToolsAndGuideWithoutCardOrRunActions() {
        val actor = account(ProjectRole.AUDITOR)
        val features = RoleUiPolicy.workspace(actor, "p1")
        assertTrue(features.containsAll(setOf(WorkspaceFeature.ARTIFACTS, WorkspaceFeature.REQUESTS, WorkspaceFeature.HISTORY)))
        assertFalse(features.any { it in setOf(WorkspaceFeature.QUOTA, WorkspaceFeature.PROFILE, WorkspaceFeature.DEPLOYMENTS) })
        assertTrue(FlowSection.AUDIT in sections(actor)); assertFalse(FlowSection.APPROVAL in sections(actor))
        assertTrue(RoleUiPolicy.toolVisible(BackendTool.CSV, actor, "p1"))
        assertTrue(RoleUiPolicy.toolVisible(BackendTool.PROJECT_LEDGER, actor, "p1"))
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.QUOTA_CLAIM, actor, "p1"))
        assertFalse(RoleUiPolicy.canConfigureService(actor, "p1"))
    }
    @Test fun operatorHasDeploymentAndOnlyItsPartOfRollback() {
        val actor = account(ProjectRole.OPERATOR)
        assertTrue(WorkspaceFeature.DEPLOYMENTS in RoleUiPolicy.workspace(actor, "p1"))
        assertTrue(RoleUiPolicy.canConfigureService(actor, "p1"))
        val pages = FlowGuideContent.forAccount(actor, "p1")
        assertTrue(FlowSection.INSTALL in sections(actor)); assertFalse(FlowSection.REQUEST in sections(actor))
        assertEquals(listOf(R.string.flow_return_3_title), pages.single { it.section == FlowSection.ROLLBACK }.steps.map { it.title })
    }
    @Test fun noSelectedProjectDoesNotInferRolesFromOtherMemberships() {
        val actor = account(ProjectRole.DEVELOPER, ProjectRole.APPROVER, ProjectRole.OPERATOR)
        val noProject = RoleUiPolicy.workspace(actor, null)
        assertFalse(noProject.any { it in setOf(WorkspaceFeature.QUOTA, WorkspaceFeature.PROFILE, WorkspaceFeature.DEPLOYMENTS, WorkspaceFeature.ARTIFACTS, WorkspaceFeature.REQUESTS) })
        assertEquals(setOf(FlowSection.OVERVIEW, FlowSection.ROLES, FlowSection.SETUP, FlowSection.RECOVERY), sections(actor, null))
        assertTrue(FlowSection.ADMIN in sections(account(admin = true), null))
    }
    @Test fun revokedMembershipRemovesRolePagesAndMenusWhileRecoveryRemainsAvailable() {
        val actor = account(ProjectRole.APPROVER).copy(memberships = emptyList())
        assertFalse(WorkspaceFeature.QUOTA in RoleUiPolicy.workspace(actor, "p1"))
        assertTrue(WorkspaceFeature.RECOVERY in RoleUiPolicy.workspace(actor, "p1"))
        assertFalse(FlowSection.CARD in sections(actor) || FlowSection.APPROVAL in sections(actor))
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.DECISION_COMPLETE, actor, "p1"))
        val inactive = account(ProjectRole.OPERATOR, admin = true).copy(active = false)
        assertTrue(RoleUiPolicy.workspace(inactive, "p1").isEmpty())
        assertFalse(RoleUiPolicy.canConfigureService(inactive, "p1"))
    }
    @Test fun signedOutGuideKeepsPublicOverviewAndToolsStayFilteredByRole() {
        assertEquals(8, FlowGuideContent.forAccount(null, null).size)
        assertTrue(setOf(FlowSection.REQUEST, FlowSection.APPROVAL, FlowSection.INSTALL).all { it in sections(null, null) })
        assertTrue(RoleUiPolicy.workspace(null, null).isEmpty())
        val developer = account(ProjectRole.DEVELOPER)
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.RUNNERS, developer, "p1"))
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.OWN_QUOTA, developer, "p1"))
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.VERIFICATION_TEST, developer, "p1"))
        assertTrue(RoleUiPolicy.toolVisible(BackendTool.ARTIFACTS, developer, "p1"))
    }
}
