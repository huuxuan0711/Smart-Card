package com.example.smartcard.core.permissions

import com.example.smartcard.domain.model.Account
import com.example.smartcard.domain.model.ProjectRole

object RoutePermissions {
    private val admin = setOf("admin", "members", "admin_cards", "card_detail", "enrollment", "admin_grant", "quota_grants", "policy", "release_control", "audit")
    private val developer = setOf("request_form", "upload", "rollback")
    private val approver = setOf("sign", "card", "card_auth", "change_pin")
    fun allows(route: String, account: Account, projectId: String?): Boolean {
        if (!account.active) return false
        if (route in setOf("backend_tools", "login", "flow_guide", "projects", "more", "connection", "quota", "quota_claim", "quota_history", "profile", "photo", "receipts", "receipt_detail", "archives", "recovery")) return true
        if (route in admin) return account.isAdmin
        if (projectId == null || !account.canRead(projectId)) return false
        if (route in setOf("card", "card_auth") && account.isAdmin) return true
        return when (route) {
            in developer -> account.hasRole(projectId, ProjectRole.DEVELOPER)
            in approver -> account.hasRole(projectId, ProjectRole.APPROVER)
            "prepare" -> account.hasRole(projectId, ProjectRole.OPERATOR)
            else -> true
        }
    }
}
