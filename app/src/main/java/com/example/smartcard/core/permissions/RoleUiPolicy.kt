package com.example.smartcard.core.permissions

import com.example.smartcard.domain.model.*

enum class WorkspaceFeature {
    GUIDE, TOOLS, ADMIN, PROFILE, RECEIPTS, RECOVERY, CONNECTION, DEPLOYMENTS, HISTORY, QUOTA, GRANTS, ARTIFACTS, REQUESTS, PROJECTS
}

/** Presentation uses the selected project's roles; authorization remains at the operation boundary. */
object RoleUiPolicy {
    fun roles(account: Account?, projectId: String?): Set<ProjectRole> =
        if (account?.active == true && projectId != null && account.canRead(projectId)) account.roles(projectId) else emptySet()

    fun workspace(account: Account?, projectId: String?): Set<WorkspaceFeature> {
        if (account?.active != true) return emptySet()
        val roles = roles(account, projectId)
        return buildSet {
            addAll(setOf(WorkspaceFeature.GUIDE, WorkspaceFeature.TOOLS, WorkspaceFeature.CONNECTION, WorkspaceFeature.RECOVERY, WorkspaceFeature.PROJECTS))
            if (account.isAdmin) addAll(setOf(WorkspaceFeature.ADMIN, WorkspaceFeature.GRANTS, WorkspaceFeature.RECEIPTS))
            if (ProjectRole.APPROVER in roles) addAll(setOf(WorkspaceFeature.PROFILE, WorkspaceFeature.RECEIPTS, WorkspaceFeature.QUOTA))
            if (ProjectRole.OPERATOR in roles) add(WorkspaceFeature.DEPLOYMENTS)
            if (projectId != null && account.canRead(projectId)) addAll(setOf(WorkspaceFeature.ARTIFACTS, WorkspaceFeature.REQUESTS, WorkspaceFeature.HISTORY))
        }
    }

    fun canConfigureService(account: Account?, projectId: String?): Boolean = account?.active == true &&
        (account.isAdmin || roles(account, projectId).any { it == ProjectRole.APPROVER || it == ProjectRole.OPERATOR })

    fun toolVisible(tool: BackendTool, account: Account, projectId: String?): Boolean {
        if (tool.lab || !BackendRules.permitted(tool, account, projectId, debug = false)) return false
        val roles = roles(account, projectId)
        return when (tool) {
            BackendTool.OWN_QUOTA, BackendTool.QUOTA_CLAIM, BackendTool.PIN_EVENT, BackendTool.DECISION_COMPLETE, BackendTool.QUOTA_RECONCILE -> ProjectRole.APPROVER in roles
            BackendTool.KEY_NOTICES, BackendTool.PIN_NOTICES, BackendTool.CARD_KEYS, BackendTool.CARD_ARCHIVES, BackendTool.CARD_PHOTO -> account.isAdmin || ProjectRole.APPROVER in roles
            BackendTool.PROJECT_LEDGER -> account.isAdmin || ProjectRole.APPROVER in roles || ProjectRole.AUDITOR in roles
            else -> true
        }
    }
}
