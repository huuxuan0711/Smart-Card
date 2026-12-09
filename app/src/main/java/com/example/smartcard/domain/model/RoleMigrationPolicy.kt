package com.example.smartcard.domain.model

/** The backend has migrated to Developer/Approver. Native runner dispatch awaits the JC bridge update. */
object RoleMigrationPolicy {
    val assignableRoles = setOf(ProjectRole.DEVELOPER, ProjectRole.APPROVER)
    const val bridgeRunAvailable = false
    fun canDeploy(account: Account, projectId: String) = account.hasRole(projectId, ProjectRole.APPROVER)
    fun deploymentPending(account: Account, projectId: String) = canDeploy(account, projectId) && !bridgeRunAvailable
    fun legacyRoles(account: Account, projectId: String) = account.roles(projectId) - assignableRoles
}
