package com.example.smartcard.ui.guide

import com.example.smartcard.R
import com.example.smartcard.core.permissions.RoleUiPolicy
import com.example.smartcard.domain.model.Account
import com.example.smartcard.domain.model.ProjectRole

internal enum class FlowSection { OVERVIEW, ROLES, SETUP, ADMIN, CARD, REQUEST, APPROVAL, INSTALL, ROLLBACK, AUDIT, RECOVERY }

internal data class FlowStep(val title: Int, val body: Int, val icon: Int)
internal data class FlowPage(val section: FlowSection, val title: Int, val summary: Int, val roles: Int, val icon: Int, val result: Int, val steps: List<FlowStep>)

/** Public product guidance. No account data, API calls or business mutations. */
internal object FlowGuideContent {
    private val mainPages = listOf(
        FlowPage(FlowSection.OVERVIEW, R.string.flow_overview_title, R.string.flow_overview_summary, R.string.flow_all_roles,
            R.drawable.ic_lucide_shield_check, R.string.flow_overview_result, listOf(
                FlowStep(R.string.flow_overview_1_title, R.string.flow_overview_1, R.drawable.ic_lucide_upload),
                FlowStep(R.string.flow_overview_2_title, R.string.flow_overview_2, R.drawable.ic_lucide_credit_card),
                FlowStep(R.string.flow_overview_3_title, R.string.flow_overview_3, R.drawable.ic_lucide_check_check))),
        FlowPage(FlowSection.ROLES, R.string.flow_roles_title, R.string.flow_roles_summary, R.string.flow_all_roles,
            R.drawable.ic_lucide_users, R.string.flow_roles_result, listOf(
                FlowStep(R.string.live_admin, R.string.flow_admin_body, R.drawable.ic_lucide_key_round),
                FlowStep(R.string.flow_role_developer, R.string.flow_developer_body, R.drawable.ic_lucide_upload),
                FlowStep(R.string.flow_role_approver, R.string.flow_approver_body, R.drawable.ic_lucide_credit_card),
                FlowStep(R.string.flow_role_operator, R.string.flow_operator_body, R.drawable.ic_lucide_check_check),
                FlowStep(R.string.flow_role_auditor, R.string.flow_auditor_body, R.drawable.ic_lucide_history))),
        FlowPage(FlowSection.SETUP, R.string.flow_setup_title, R.string.flow_setup_summary, R.string.flow_all_roles,
            R.drawable.ic_lucide_plug, R.string.flow_setup_result, listOf(
                FlowStep(R.string.flow_setup_1_title, R.string.flow_setup_1, R.drawable.ic_lucide_plug),
                FlowStep(R.string.flow_setup_2_title, R.string.flow_setup_2, R.drawable.ic_lucide_users),
                FlowStep(R.string.flow_setup_3_title, R.string.flow_setup_3, R.drawable.ic_lucide_credit_card))),
        FlowPage(FlowSection.REQUEST, R.string.flow_request_title, R.string.flow_request_summary, R.string.flow_role_developer,
            R.drawable.ic_lucide_file_text, R.string.flow_request_result, listOf(
                FlowStep(R.string.flow_request_1_title, R.string.flow_request_1, R.drawable.ic_lucide_upload),
                FlowStep(R.string.flow_request_2_title, R.string.flow_request_2, R.drawable.ic_lucide_file_text),
                FlowStep(R.string.flow_request_3_title, R.string.flow_request_3, R.drawable.ic_lucide_arrow_right))),
        FlowPage(FlowSection.APPROVAL, R.string.flow_approve_title, R.string.flow_approve_summary, R.string.flow_role_approver,
            R.drawable.ic_lucide_credit_card, R.string.flow_approve_result, listOf(
                FlowStep(R.string.flow_approve_1_title, R.string.flow_approve_1, R.drawable.ic_lucide_git_compare_arrows),
                FlowStep(R.string.flow_approve_2_title, R.string.flow_approve_2, R.drawable.ic_lucide_lock_keyhole),
                FlowStep(R.string.flow_approve_3_title, R.string.flow_approve_3, R.drawable.ic_lucide_users))),
        FlowPage(FlowSection.INSTALL, R.string.flow_install_title, R.string.flow_install_summary, R.string.flow_role_operator,
            R.drawable.ic_lucide_check_check, R.string.flow_install_result, listOf(
                FlowStep(R.string.flow_install_1_title, R.string.flow_install_1, R.drawable.ic_lucide_shield_check),
                FlowStep(R.string.flow_install_2_title, R.string.flow_install_2, R.drawable.ic_lucide_file_check_2),
                FlowStep(R.string.flow_install_3_title, R.string.flow_install_3, R.drawable.ic_lucide_history))),
        FlowPage(FlowSection.ROLLBACK, R.string.flow_return_title, R.string.flow_return_summary, R.string.flow_release_roles,
            R.drawable.ic_lucide_refresh_cw, R.string.flow_return_result, listOf(
                FlowStep(R.string.flow_return_1_title, R.string.flow_return_1, R.drawable.ic_lucide_history),
                FlowStep(R.string.flow_return_2_title, R.string.flow_return_2, R.drawable.ic_lucide_credit_card),
                FlowStep(R.string.flow_return_3_title, R.string.flow_return_3, R.drawable.ic_lucide_check_check))),
        FlowPage(FlowSection.RECOVERY, R.string.flow_pending_title, R.string.flow_pending_summary, R.string.flow_all_roles,
            R.drawable.ic_lucide_circle_help, R.string.flow_pending_result, listOf(
                FlowStep(R.string.flow_pending_1_title, R.string.flow_pending_1, R.drawable.ic_lucide_history),
                FlowStep(R.string.flow_pending_2_title, R.string.flow_pending_2, R.drawable.ic_lucide_file_check_2),
                FlowStep(R.string.flow_pending_3_title, R.string.flow_pending_3, R.drawable.ic_lucide_circle_help)))
    )
    private val extraPages = listOf(
        FlowPage(FlowSection.ADMIN, R.string.flow_admin_title, R.string.flow_admin_summary, R.string.live_admin,
            R.drawable.ic_lucide_key_round, R.string.flow_admin_result, listOf(
                FlowStep(R.string.flow_admin_1_title, R.string.flow_admin_1, R.drawable.ic_lucide_users),
                FlowStep(R.string.flow_admin_2_title, R.string.flow_admin_2, R.drawable.ic_lucide_credit_card),
                FlowStep(R.string.flow_admin_3_title, R.string.flow_admin_3, R.drawable.ic_lucide_key_round))),
        FlowPage(FlowSection.CARD, R.string.flow_card_title, R.string.flow_card_summary, R.string.flow_role_approver,
            R.drawable.ic_lucide_credit_card, R.string.flow_card_result, listOf(
                FlowStep(R.string.flow_card_1_title, R.string.flow_card_1, R.drawable.ic_lucide_lock_keyhole),
                FlowStep(R.string.flow_card_2_title, R.string.flow_card_2, R.drawable.ic_lucide_credit_card),
                FlowStep(R.string.flow_card_3_title, R.string.flow_card_3, R.drawable.ic_lucide_file_check_2))),
        FlowPage(FlowSection.AUDIT, R.string.flow_audit_title, R.string.flow_audit_summary, R.string.flow_role_auditor,
            R.drawable.ic_lucide_history, R.string.flow_audit_result, listOf(
                FlowStep(R.string.flow_audit_1_title, R.string.flow_audit_1, R.drawable.ic_lucide_file_text),
                FlowStep(R.string.flow_audit_2_title, R.string.flow_audit_2, R.drawable.ic_lucide_shield_check),
                FlowStep(R.string.flow_audit_3_title, R.string.flow_audit_3, R.drawable.ic_lucide_history)))
    )
    val publicPages: List<FlowPage> get() = mainPages
    fun forAccount(account: Account?, projectId: String?): List<FlowPage> {
        if (account == null) return publicPages
        val roles = RoleUiPolicy.roles(account, projectId)
        val sections = buildSet {
            addAll(setOf(FlowSection.OVERVIEW, FlowSection.ROLES, FlowSection.SETUP, FlowSection.RECOVERY))
            if (account.active && account.isAdmin) add(FlowSection.ADMIN)
            if (ProjectRole.DEVELOPER in roles) addAll(setOf(FlowSection.REQUEST, FlowSection.ROLLBACK))
            if (ProjectRole.APPROVER in roles) addAll(setOf(FlowSection.CARD, FlowSection.APPROVAL, FlowSection.ROLLBACK))
            if (ProjectRole.OPERATOR in roles) addAll(setOf(FlowSection.INSTALL, FlowSection.ROLLBACK))
            if (ProjectRole.AUDITOR in roles) add(FlowSection.AUDIT)
        }
        val titles = roles.map { when (it) {
            ProjectRole.DEVELOPER -> R.string.flow_role_developer
            ProjectRole.APPROVER -> R.string.flow_role_approver
            ProjectRole.OPERATOR -> R.string.flow_role_operator
            ProjectRole.AUDITOR -> R.string.flow_role_auditor
        } }.toSet() + if (account.active && account.isAdmin) setOf(R.string.live_admin) else emptySet()
        return (mainPages + extraPages).filter { it.section in sections }.sortedBy { it.section.ordinal }.map { page ->
            when (page.section) {
                FlowSection.ROLES -> page.copy(title = R.string.flow_your_roles_title, summary = R.string.flow_your_roles_summary,
                    steps = page.steps.filter { it.title in titles }.ifEmpty { listOf(FlowStep(R.string.change_project, R.string.flow_choose_project_body, R.drawable.ic_lucide_users)) })
                FlowSection.SETUP -> page.copy(steps = buildList {
                    add(page.steps[0].copy(body = if (RoleUiPolicy.canConfigureService(account, projectId)) R.string.flow_setup_service_body else R.string.flow_setup_account_body))
                    add(page.steps[1].copy(body = if (account.active && account.isAdmin) R.string.flow_setup_2 else R.string.flow_setup_member_body))
                    if (ProjectRole.APPROVER in roles) add(page.steps[2])
                })
                FlowSection.ROLLBACK -> page.copy(steps = page.steps.filterIndexed { index, _ -> when (index) {
                    0 -> ProjectRole.DEVELOPER in roles
                    1 -> ProjectRole.APPROVER in roles
                    else -> ProjectRole.OPERATOR in roles
                } })
                else -> page
            }
        }
    }
}
