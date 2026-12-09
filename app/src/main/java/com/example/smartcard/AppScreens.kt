package com.example.smartcard

/** One layout registry for every flavor; variant-specific data is injected below the UI. */
internal object AppScreens {
    data class Screen(val layout: Int, val title: Int)
    val screens = mapOf(
        "work" to Screen(R.layout.fragment_workspace, R.string.nav_work),
        "project_overview" to Screen(R.layout.fragment_workspace, R.string.work_project_content),
        "card_hub" to Screen(R.layout.fragment_workspace, R.string.work_personal_card),
        "flow_guide" to Screen(R.layout.fragment_flow_guide, R.string.flow_guide_title),
        "backend_tools" to Screen(R.layout.fragment_backend_tools, R.string.backend_tools_title),
        "change_password" to Screen(R.layout.fragment_change_password, R.string.backend_password_title),
        "recovery" to Screen(R.layout.fragment_account_list, R.string.account_recovery_title),
        "home" to Screen(R.layout.fragment_workspace, R.string.title_home),
        "access_required" to Screen(R.layout.fragment_mobile_access, R.string.mobile_access_title),
        "login" to Screen(R.layout.fragment_login, R.string.title_login),
        "projects" to Screen(R.layout.fragment_projects, R.string.title_projects),
        "requests" to Screen(R.layout.fragment_release_list, R.string.title_requests),
        "request_detail" to Screen(R.layout.fragment_request_detail, R.string.title_request_detail),
        "request_form" to Screen(R.layout.fragment_request_form, R.string.title_request_form),
        "comparison" to Screen(R.layout.fragment_approval, R.string.title_comparison),
        "sign" to Screen(R.layout.fragment_approval, R.string.title_sign),
        "approval_group" to Screen(R.layout.fragment_approval, R.string.title_approval_group),
        "verification" to Screen(R.layout.fragment_approval, R.string.title_verification),
        "card" to Screen(R.layout.fragment_approval, R.string.title_card),
        "profile" to Screen(R.layout.fragment_profile, R.string.title_profile),
        "photo" to Screen(R.layout.fragment_photo, R.string.title_photo),
        "change_pin" to Screen(R.layout.fragment_change_pin, R.string.title_change_pin),
        "receipts" to Screen(R.layout.fragment_receipts, R.string.title_receipts),
        "receipt_detail" to Screen(R.layout.fragment_account_list, R.string.title_receipt_detail),
        "quota" to Screen(R.layout.fragment_quota_list, R.string.title_quota),
        "quota_claim" to Screen(R.layout.fragment_quota_claim, R.string.title_quota_claim),
        "quota_history" to Screen(R.layout.fragment_quota_list, R.string.title_quota_history),
        "artifacts" to Screen(R.layout.fragment_release_list, R.string.title_artifacts),
        "upload" to Screen(R.layout.fragment_upload, R.string.title_upload),
        "deployments" to Screen(R.layout.fragment_deployment_list, R.string.title_deployments),
        "prepare" to Screen(R.layout.fragment_prepare, R.string.title_prepare),
        "deployment_detail" to Screen(R.layout.fragment_deployment_detail, R.string.title_deployment_detail),
        "rollback" to Screen(R.layout.fragment_rollback, R.string.title_rollback),
        "history" to Screen(R.layout.fragment_deployment_list, R.string.title_history),
        "archives" to Screen(R.layout.fragment_receipts, R.string.title_archives),
        "more" to Screen(R.layout.fragment_workspace, R.string.title_more),
        "connection" to Screen(R.layout.fragment_connection, R.string.title_connection),
        "card_auth" to Screen(R.layout.fragment_approval, R.string.title_card_auth),
        "ui_states" to Screen(R.layout.fragment_unavailable, R.string.title_ui_states)
    )
}
