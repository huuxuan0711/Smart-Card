package com.example.smartcard

import com.example.smartcard.ui.common.PreviewListItem as Item
import com.example.smartcard.ui.common.PreviewListItem.Kind
import com.example.smartcard.ui.common.PreviewListItem.Tone

/** Sample collections for the XML walkthrough; replace these with backend data on integration. */
internal object PreviewLists {
    sealed interface Section {
        data class Static(val layout: Int) : Section
        data class Rows(val key: String, val items: List<Item>) : Section
    }

    private val projects_main = listOf(
        Item(key = "project_atlas", kind = Kind.STATUS_CARD, title = R.string.project_atlas_title, subtitle = R.string.project_atlas_sub, icon = R.drawable.ic_lucide_folder_kanban, route = "home", status = R.string.project_current, tone = Tone.TEAL, padding = 20, topPadding = 14, bottomPadding = 14)
    )

    private val requests_main = listOf(
        Item(key = "request_one", kind = Kind.REQUEST, title = R.string.request_one_title, subtitle = R.string.request_one_sub, icon = R.drawable.ic_lucide_package, route = "request_detail", status = R.string.request_one_status, tone = Tone.AMBER, badgeGap = 14, detail = R.string.request_one_target, meta = R.string.request_one_meta, pending = true, mine = false, padding = 20, topPadding = 14, bottomPadding = 14),
        Item(key = "request_two", kind = Kind.REQUEST, title = R.string.request_two_title, subtitle = R.string.request_two_sub, icon = R.drawable.ic_lucide_package, route = "request_detail", status = R.string.request_two_status, tone = Tone.VIOLET, badgeGap = 14, detail = R.string.request_two_target, meta = R.string.request_two_meta, pending = true, mine = false, padding = 20, topPadding = 14, bottomPadding = 14),
        Item(key = "request_three", kind = Kind.REQUEST, title = R.string.request_three_title, subtitle = R.string.request_three_sub, icon = R.drawable.ic_lucide_package, route = "request_detail", status = R.string.request_three_status, tone = Tone.TEAL, badgeGap = 14, detail = R.string.request_three_target, meta = R.string.request_three_meta, pending = false, mine = false, padding = 20, topPadding = 14, bottomPadding = 14),
        Item(key = "request_draft", kind = Kind.REQUEST, title = R.string.request_draft_title, subtitle = R.string.request_draft_sub, icon = R.drawable.ic_lucide_file_text, route = "request_form", status = R.string.request_draft_status, tone = Tone.NEUTRAL, badgeGap = 0, pending = false, mine = true, padding = 20, topPadding = 14, bottomPadding = 14)
    )

    private val artifacts_main = listOf(
        Item(key = "artifact_new", kind = Kind.STATUS_CARD, title = R.string.artifact_new_title, subtitle = R.string.artifact_new_sub, icon = R.drawable.ic_lucide_package, route = "request_form", status = R.string.artifact_latest, tone = Tone.VIOLET, detail = R.string.artifact_package, detailMono = true, padding = 16, topPadding = 14, bottomPadding = 14),
        Item(key = "artifact_base", kind = Kind.STATUS_CARD, title = R.string.artifact_base_title, subtitle = R.string.artifact_base_sub, icon = R.drawable.ic_lucide_package, route = "comparison", status = R.string.artifact_installed, tone = Tone.TEAL, padding = 16, topPadding = 14, bottomPadding = 0)
    )

    private val deployments_main = listOf(
        Item(key = "deployment_prepare", kind = Kind.STATUS_CARD, title = R.string.deployment_prepare_title, subtitle = R.string.deployment_prepare_sub, icon = R.drawable.ic_lucide_smartphone, route = "prepare", status = R.string.deployment_ready, tone = Tone.TEAL, padding = 16, topPadding = 14, bottomPadding = 0),
        Item(key = "deployment_previous", kind = Kind.STATUS_CARD, title = R.string.deployment_previous_title, subtitle = R.string.deployment_previous_sub, icon = R.drawable.ic_lucide_check_check, route = "deployment_detail", status = R.string.deployment_done, tone = Tone.TEAL, padding = 16, topPadding = 14, bottomPadding = 0),
        Item(key = "deployment_uncertain", kind = Kind.STATUS_CARD, title = R.string.deployment_uncertain_title, subtitle = R.string.deployment_uncertain_sub, icon = R.drawable.ic_lucide_refresh_cw, route = "deployment_detail", status = R.string.deployment_unknown, tone = Tone.AMBER, padding = 16, topPadding = 14, bottomPadding = 0)
    )

    private val archives_main = listOf(
        Item(key = "archive_batch", kind = Kind.STATUS_CARD, title = R.string.archive_batch_title, subtitle = R.string.archive_batch_sub, icon = R.drawable.ic_lucide_archive, route = "receipt_detail", status = R.string.archive_current, tone = Tone.TEAL, padding = 16, topPadding = 14, bottomPadding = 0),
        Item(key = "archive_old_batch", kind = Kind.STATUS_CARD, title = R.string.archive_old_batch_title, subtitle = R.string.archive_old_batch_sub, icon = R.drawable.ic_lucide_archive, route = "receipt_detail", status = R.string.archive_old, tone = Tone.NEUTRAL, padding = 16, topPadding = 14, bottomPadding = 0)
    )

    private val admin_cards_main = listOf(
        Item(key = "registry_linh", kind = Kind.STATUS_CARD, title = R.string.registry_linh_title, subtitle = R.string.registry_linh_sub, icon = R.drawable.ic_lucide_credit_card, route = "profile", status = R.string.registry_active, tone = Tone.TEAL, padding = 16, topPadding = 14, bottomPadding = 0),
        Item(key = "registry_old", kind = Kind.STATUS_CARD, title = R.string.registry_old_title, subtitle = R.string.registry_old_sub, icon = R.drawable.ic_lucide_ban, status = R.string.registry_revoked, tone = Tone.RED, padding = 16, topPadding = 14, bottomPadding = 0)
    )

    private val members_main = listOf(
        Item(key = "member_linh", kind = Kind.ROW, title = R.string.member_linh_title, subtitle = R.string.member_linh_sub, icon = R.drawable.ic_lucide_user, padding = 16, topPadding = 30, bottomPadding = 14),
        Item(key = "member_nam", kind = Kind.ROW, title = R.string.member_nam_title, subtitle = R.string.member_nam_sub, icon = R.drawable.ic_lucide_user, padding = 16, topPadding = 14, bottomPadding = 14),
        Item(key = "member_huy", kind = Kind.ROW, title = R.string.member_huy_title, subtitle = R.string.member_huy_sub, icon = R.drawable.ic_lucide_user, padding = 16, topPadding = 14, bottomPadding = 14),
        Item(key = "member_anh", kind = Kind.ROW, title = R.string.member_anh_title, subtitle = R.string.member_anh_sub, icon = R.drawable.ic_lucide_user, padding = 16, topPadding = 14, bottomPadding = 30)
    )

    private val history_main = listOf(
        Item(key = "history_deploy", kind = Kind.ROW, title = R.string.history_deploy_title, subtitle = R.string.history_deploy_sub, icon = R.drawable.ic_lucide_smartphone, route = "deployment_detail", padding = 16, topPadding = 16, bottomPadding = 14),
        Item(key = "history_sign", kind = Kind.ROW, title = R.string.history_sign_title, subtitle = R.string.history_sign_sub, icon = R.drawable.ic_lucide_pen_line, route = "receipt_detail", padding = 16, topPadding = 14, bottomPadding = 14),
        Item(key = "history_archive", kind = Kind.ROW, title = R.string.history_archive_title, subtitle = R.string.history_archive_sub, icon = R.drawable.ic_lucide_archive, route = "archives", padding = 16, topPadding = 14, bottomPadding = 16)
    )

    private val quota_history_main = listOf(
        Item(key = "ledger_receive", kind = Kind.ROW, title = R.string.ledger_receive_title, subtitle = R.string.ledger_receive_sub, icon = R.drawable.ic_lucide_wallet, padding = 20, topPadding = 34, bottomPadding = 14),
        Item(key = "ledger_release", kind = Kind.ROW, title = R.string.ledger_release_title, subtitle = R.string.ledger_release_sub, icon = R.drawable.ic_lucide_pen_line, padding = 20, topPadding = 14, bottomPadding = 14),
        Item(key = "ledger_rollback", kind = Kind.ROW, title = R.string.ledger_rollback_title, subtitle = R.string.ledger_rollback_sub, icon = R.drawable.ic_lucide_undo_2, padding = 20, topPadding = 14, bottomPadding = 34)
    )

    private val audit_main = listOf(
        Item(key = "audit_grant", kind = Kind.ROW, title = R.string.audit_grant_title, subtitle = R.string.audit_grant_sub, icon = R.drawable.ic_lucide_wallet, padding = 16, topPadding = 16, bottomPadding = 14),
        Item(key = "audit_member", kind = Kind.ROW, title = R.string.audit_member_title, subtitle = R.string.audit_member_sub, icon = R.drawable.ic_lucide_users, padding = 16, topPadding = 14, bottomPadding = 14),
        Item(key = "audit_policy", kind = Kind.ROW, title = R.string.audit_policy_title, subtitle = R.string.audit_policy_sub, icon = R.drawable.ic_lucide_sliders_horizontal, padding = 16, topPadding = 14, bottomPadding = 16)
    )

    private val approval_group_main = listOf(
        Item(key = "group_linh", kind = Kind.APPROVER, title = R.string.group_linh_title, subtitle = R.string.group_linh_sub, icon = R.drawable.ic_lucide_user, route = "sign", padding = 16, topPadding = 16, bottomPadding = 0),
        Item(key = "group_nam", kind = Kind.APPROVER, title = R.string.group_nam_title, subtitle = R.string.group_nam_sub, icon = R.drawable.ic_lucide_user, padding = 16, topPadding = 16, bottomPadding = 16)
    )

    private val receipts_main = listOf(
        Item(key = "receipt_one", kind = Kind.ROW, title = R.string.receipt_one_title, subtitle = R.string.receipt_one_sub, icon = R.drawable.ic_lucide_file_check_2, route = "receipt_detail", padding = 20, topPadding = 34, bottomPadding = 14),
        Item(key = "receipt_two", kind = Kind.ROW, title = R.string.receipt_two_title, subtitle = R.string.receipt_two_sub, icon = R.drawable.ic_lucide_undo_2, route = "receipt_detail", padding = 20, topPadding = 14, bottomPadding = 34)
    )

    private val quota_main = listOf(
        Item(key = "quota_grant", kind = Kind.STATUS_CARD, title = R.string.quota_grant_title, subtitle = R.string.quota_grant_sub, icon = R.drawable.ic_lucide_wallet, route = "quota_claim", status = R.string.quota_pending, tone = Tone.VIOLET, padding = 20, topPadding = 14, bottomPadding = 14)
    )

    private val home_requests = listOf(
        Item(key = "home_request", kind = Kind.REQUEST, title = R.string.home_request_title, subtitle = R.string.home_request_sub, icon = R.drawable.ic_lucide_package, route = "request_detail", status = R.string.home_request_status, tone = Tone.AMBER, badgeGap = 0, detail = R.string.home_request_target, meta = R.string.home_request_meta, pending = false, mine = false, padding = 16, topPadding = 14, bottomPadding = 14)
    )

    private val home_activity = listOf(
        Item(key = "home_deploy", kind = Kind.ROW, title = R.string.home_deploy_title, subtitle = R.string.home_deploy_sub, icon = R.drawable.ic_lucide_smartphone, route = "deployment_detail", padding = 16, topPadding = 16, bottomPadding = 14),
        Item(key = "home_history", kind = Kind.ROW, title = R.string.home_history_title, subtitle = R.string.home_history_sub, icon = R.drawable.ic_lucide_history, route = "history", padding = 16, topPadding = 14, bottomPadding = 16)
    )

    private val comparison_main = listOf(
        Item(key = "compare_camera", kind = Kind.PERMISSION, title = R.string.compare_camera, subtitle = R.string.compare_camera_desc, status = R.string.permission_added, tone = Tone.AMBER, padding = 16),
        Item(key = "compare_notify", kind = Kind.PERMISSION, title = R.string.compare_notify, subtitle = R.string.compare_notify_desc, status = R.string.permission_added, tone = Tone.AMBER, padding = 16),
        Item(key = "compare_storage", kind = Kind.PERMISSION, title = R.string.compare_storage, subtitle = R.string.permission_storage_description, status = R.string.permission_removed, tone = Tone.TEAL, padding = 16)
    )

    val screens = mapOf(
        "projects" to listOf(
            Section.Rows("main", projects_main),
        ),
        "requests" to listOf(
            Section.Static(R.layout.item_requests_header),
            Section.Rows("main", requests_main)
        ),
        "artifacts" to listOf(
            Section.Static(R.layout.item_artifacts_header),
            Section.Rows("main", artifacts_main)
        ),
        "deployments" to listOf(
            Section.Rows("main", deployments_main)
        ),
        "archives" to listOf(
            Section.Rows("main", archives_main),
        ),
        "admin_cards" to listOf(
            Section.Static(R.layout.item_admin_cards_header),
            Section.Rows("main", admin_cards_main),
            Section.Static(R.layout.item_admin_cards_footer)
        ),
        "members" to listOf(
            Section.Rows("main", members_main),
            Section.Static(R.layout.item_members_footer)
        ),
        "history" to listOf(
            Section.Rows("main", history_main),
            Section.Static(R.layout.item_history_footer)
        ),
        "quota_history" to listOf(
            Section.Rows("main", quota_history_main),
        ),
        "audit" to listOf(
            Section.Rows("main", audit_main),
        ),
        "approval_group" to listOf(
            Section.Static(R.layout.item_approval_group_header),
            Section.Rows("main", approval_group_main),
            Section.Static(R.layout.item_approval_group_footer)
        ),
        "receipts" to listOf(
            Section.Static(R.layout.item_receipts_header),
            Section.Rows("main", receipts_main),
            Section.Static(R.layout.item_receipts_footer)
        ),
        "quota" to listOf(
            Section.Static(R.layout.item_quota_header),
            Section.Rows("main", quota_main),
            Section.Static(R.layout.item_quota_footer)
        ),
        "home" to listOf(
            Section.Static(R.layout.item_home_header),
            Section.Rows("requests", home_requests),
            Section.Static(R.layout.item_home_actions),
            Section.Rows("activity", home_activity)
        ),
        "comparison" to listOf(
            Section.Static(R.layout.item_comparison_header),
            Section.Rows("main", comparison_main),
            Section.Static(R.layout.item_comparison_footer)
        )
    )
}
