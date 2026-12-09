package com.example.smartcard

import com.example.smartcard.core.permissions.*
import com.example.smartcard.domain.model.*
import com.example.smartcard.ui.guide.*
import org.junit.Assert.*
import org.junit.Test

class RolePresentationTest {
    private fun account(vararg roles: ProjectRole, admin: Boolean = false) = Account("actor", "Actor", true, admin, roles.map { Membership("p1", "Project", it) })
    private fun sections(actor: Account?, project: String? = "p1") = FlowGuideContent.forAccount(actor, project).map { it.section }.toSet()
    @Test fun adminOnlyHasNoMobileFeaturesOrCardService() {
        val actor = account(admin = true)
        assertTrue(RoleUiPolicy.workspace(actor, "p1").isEmpty())
        assertFalse(RoleUiPolicy.canConfigureService(actor, "p1"))
        assertFalse(sections(actor).any { it in setOf(FlowSection.REQUEST, FlowSection.APPROVAL, FlowSection.INSTALL, FlowSection.CARD) })
    }
    @Test fun globalAdminDoesNotChangeDeveloperOrApproverPresentation() {
        for (role in listOf(ProjectRole.DEVELOPER, ProjectRole.APPROVER)) {
            val member = account(role)
            assertEquals(RoleUiPolicy.workspace(member, "p1"), RoleUiPolicy.workspace(member.copy(isAdmin = true), "p1"))
            assertEquals(FlowGuideContent.forAccount(member, "p1"), FlowGuideContent.forAccount(member.copy(isAdmin = true), "p1"))
        }
    }
    @Test fun multipleRolesCombineWithoutDuplicatePages() {
        val developer = account(ProjectRole.DEVELOPER); val approver = account(ProjectRole.APPROVER)
        val combined = account(ProjectRole.DEVELOPER, ProjectRole.APPROVER)
        assertEquals(RoleUiPolicy.workspace(developer, "p1") + RoleUiPolicy.workspace(approver, "p1"), RoleUiPolicy.workspace(combined, "p1"))
        assertEquals(sections(developer) + sections(approver), sections(combined))
        val pages = FlowGuideContent.forAccount(combined, "p1")
        assertEquals(pages.size, pages.map { it.section }.distinct().size)
    }
    @Test fun legacyRolesAloneDoNotBecomeMobileRoles() {
        for (role in listOf(ProjectRole.OPERATOR, ProjectRole.AUDITOR)) {
            val actor = account(role, admin = true)
            assertTrue(RoleUiPolicy.workspace(actor, "p1").isEmpty())
            assertFalse(RoleUiPolicy.canConfigureService(actor, "p1"))
            assertFalse(RoleUiPolicy.toolVisible(BackendTool.CSV, actor, "p1"))
        }
    }
    @Test fun noProjectDoesNotInferRoleFromAnotherMembership() {
        val actor = account(ProjectRole.DEVELOPER, ProjectRole.APPROVER)
        assertFalse(RoleUiPolicy.workspace(actor, null).any { it in setOf(WorkspaceFeature.QUOTA, WorkspaceFeature.PROFILE, WorkspaceFeature.DEPLOYMENTS, WorkspaceFeature.ARTIFACTS) })
        assertEquals(setOf(FlowSection.OVERVIEW, FlowSection.ROLES, FlowSection.SETUP, FlowSection.RECOVERY), sections(actor, null))
    }
    @Test fun membershipRemovalClosesMobileAccessWithoutPromotingAdmin() {
        val actor = account(ProjectRole.APPROVER, admin = true).copy(memberships = emptyList())
        assertTrue(RoleUiPolicy.workspace(actor, "p1").isEmpty())
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.DECISION_COMPLETE, actor, "p1"))
        assertFalse(RoleUiPolicy.canConfigureService(actor, "p1"))
    }
    @Test fun publicGuideTeachesTwoMobileRolesAndAdvancedToolsStayFiltered() {
        assertEquals(8, FlowGuideContent.publicPages.size)
        assertEquals(listOf(R.string.flow_role_developer, R.string.flow_role_approver), FlowGuideContent.publicPages.single { it.section == FlowSection.ROLES }.steps.map { it.title })
        val developer = account(ProjectRole.DEVELOPER, admin = true)
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.RUNNERS, developer, "p1"))
        assertFalse(RoleUiPolicy.toolVisible(BackendTool.OWN_QUOTA, developer, "p1"))
        assertTrue(RoleUiPolicy.toolVisible(BackendTool.ARTIFACTS, developer, "p1"))
    }
}
