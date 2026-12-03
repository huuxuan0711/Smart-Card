package com.example.smartcard

/** Resource IDs used to connect preview links to destinations declared in nav_graph.xml. */
internal object AppNavigation {
    data class Destination(val id: Int, val action: Int, val graph: Int)

    val destinations = mapOf(
        "flow_guide" to Destination(R.id.flowGuideFragment, R.id.action_open_flow_guide, R.id.nav_graph),
        "backend_tools" to Destination(R.id.backendToolsFragment, R.id.action_open_backend_tools, R.id.nav_more),
        "recovery" to Destination(R.id.recoveryFragment, R.id.action_open_recovery, R.id.nav_more),
        "quota_grants" to Destination(R.id.quotaGrantsFragment, R.id.action_open_quota_grants, R.id.nav_more),
        "card_detail" to Destination(R.id.cardDetailFragment, R.id.action_open_card_detail, R.id.nav_more),
        "login" to Destination(R.id.loginFragment, R.id.action_open_login, R.id.nav_graph),
        "home" to Destination(R.id.homeFragment, R.id.action_open_home, R.id.nav_home),
        "projects" to Destination(R.id.projectsFragment, R.id.action_open_projects, R.id.nav_home),
        "requests" to Destination(R.id.requestsFragment, R.id.action_open_requests, R.id.nav_requests),
        "request_form" to Destination(R.id.requestFormFragment, R.id.action_open_request_form, R.id.nav_requests),
        "request_detail" to Destination(R.id.requestDetailFragment, R.id.action_open_request_detail, R.id.nav_requests),
        "comparison" to Destination(R.id.comparisonFragment, R.id.action_open_comparison, R.id.nav_requests),
        "sign" to Destination(R.id.signFragment, R.id.action_open_sign, R.id.nav_requests),
        "approval_group" to Destination(R.id.approvalGroupFragment, R.id.action_open_approval_group, R.id.nav_requests),
        "verification" to Destination(R.id.verificationFragment, R.id.action_open_verification, R.id.nav_requests),
        "card" to Destination(R.id.cardFragment, R.id.action_open_card, R.id.nav_card),
        "card_auth" to Destination(R.id.cardAuthFragment, R.id.action_open_card_auth, R.id.nav_card),
        "profile" to Destination(R.id.profileFragment, R.id.action_open_profile, R.id.nav_card),
        "photo" to Destination(R.id.photoFragment, R.id.action_open_photo, R.id.nav_card),
        "change_pin" to Destination(R.id.changePinFragment, R.id.action_open_change_pin, R.id.nav_card),
        "receipts" to Destination(R.id.receiptsFragment, R.id.action_open_receipts, R.id.nav_card),
        "receipt_detail" to Destination(R.id.receiptDetailFragment, R.id.action_open_receipt_detail, R.id.nav_card),
        "quota" to Destination(R.id.quotaFragment, R.id.action_open_quota, R.id.nav_card),
        "quota_claim" to Destination(R.id.quotaClaimFragment, R.id.action_open_quota_claim, R.id.nav_card),
        "quota_history" to Destination(R.id.quotaHistoryFragment, R.id.action_open_quota_history, R.id.nav_card),
        "history" to Destination(R.id.historyFragment, R.id.action_open_history, R.id.nav_history),
        "archives" to Destination(R.id.archivesFragment, R.id.action_open_archives, R.id.nav_history),
        "more" to Destination(R.id.moreFragment, R.id.action_open_more, R.id.nav_more),
        "connection" to Destination(R.id.connectionFragment, R.id.action_open_connection, R.id.nav_graph),
        "ui_states" to Destination(R.id.uiStatesFragment, R.id.action_open_ui_states, R.id.nav_more),
        "artifacts" to Destination(R.id.artifactsFragment, R.id.action_open_artifacts, R.id.nav_more),
        "upload" to Destination(R.id.uploadFragment, R.id.action_open_upload, R.id.nav_more),
        "deployments" to Destination(R.id.deploymentsFragment, R.id.action_open_deployments, R.id.nav_more),
        "prepare" to Destination(R.id.prepareFragment, R.id.action_open_prepare, R.id.nav_more),
        "deployment_detail" to Destination(R.id.deploymentDetailFragment, R.id.action_open_deployment_detail, R.id.nav_more),
        "rollback" to Destination(R.id.rollbackFragment, R.id.action_open_rollback, R.id.nav_more),
        "admin" to Destination(R.id.adminFragment, R.id.action_open_admin, R.id.nav_more),
        "members" to Destination(R.id.membersFragment, R.id.action_open_members, R.id.nav_more),
        "admin_cards" to Destination(R.id.adminCardsFragment, R.id.action_open_admin_cards, R.id.nav_more),
        "enrollment" to Destination(R.id.enrollmentFragment, R.id.action_open_enrollment, R.id.nav_more),
        "admin_grant" to Destination(R.id.adminGrantFragment, R.id.action_open_admin_grant, R.id.nav_more),
        "policy" to Destination(R.id.policyFragment, R.id.action_open_policy, R.id.nav_more),
        "release_control" to Destination(R.id.releaseControlFragment, R.id.action_open_release_control, R.id.nav_more),
        "audit" to Destination(R.id.auditFragment, R.id.action_open_audit, R.id.nav_more)
    )

    val topLevelDestinations = setOf(
        R.id.homeFragment, R.id.requestsFragment, R.id.cardFragment,
        R.id.historyFragment, R.id.moreFragment
    )

    val tabGraphs = setOf(
        R.id.nav_home, R.id.nav_requests, R.id.nav_card, R.id.nav_history, R.id.nav_more
    )

    fun routeFor(destinationId: Int): String? =
        destinations.entries.firstOrNull { it.value.id == destinationId }?.key
}
