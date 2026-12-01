package com.example.smartcard.ui.requests

import com.example.smartcard.R

/** Presentation samples only. API integration must supply identities, policy and allowed actions. */
internal object RequestPreviewData {
    const val REQUEST_ID = "request_id"
    const val DRAFT_ID = "request_draft"

    enum class Picker { ARTIFACT, ENVIRONMENT, DEVICE, APPROVERS, RUNNER, OWNER, CARD, ROLLBACK, PROJECT, MEMBER_ACCOUNT }

    data class Option(val id: String, val title: Int, val subtitle: Int, val environment: String? = null,
                      val enabled: Boolean = true)

    val artifacts = listOf(
        Option("apk250", R.string.picker_apk_250, R.string.picker_apk_250_sub),
        Option("apk240", R.string.picker_apk_240, R.string.picker_apk_240_sub),
        Option("apk231", R.string.picker_apk_231, R.string.picker_apk_231_sub),
        Option("apk220", R.string.picker_apk_220, R.string.picker_apk_220_sub)
    )
    val environments = listOf(
        Option("production", R.string.environment_production, R.string.environment_production_sub),
        Option("staging", R.string.environment_staging, R.string.environment_staging_sub)
    )
    val devices = listOf(
        Option("pixel7", R.string.device_pixel7, R.string.device_production_sub, "production"),
        Option("pixel4", R.string.device_pixel4, R.string.device_production_sub, "production"),
        Option("test_emulator", R.string.device_test_emulator, R.string.device_staging_sub, "staging")
    )
    val approvers = listOf(
        Option("nam", R.string.member_nam_title, R.string.picker_approver_active),
        Option("mai", R.string.picker_mai, R.string.picker_approver_active),
        Option("linh", R.string.member_linh_title, R.string.picker_requester_excluded, enabled = false)
    )
    val owners = listOf(
        Option("linh", R.string.member_linh_title, R.string.member_linh_sub),
        Option("nam", R.string.member_nam_title, R.string.member_nam_sub),
        Option("mai", R.string.picker_mai, R.string.picker_approver_active)
    )
    val cards = listOf(
        Option("card_linh", R.string.flow_card_linh, R.string.registry_active, "linh"),
        Option("card_nam", R.string.flow_card_nam, R.string.registry_active, "nam"),
        Option("card_mai", R.string.flow_card_mai, R.string.registry_active, "mai")
    )
    val projects = listOf(
        Option("atlas", R.string.project_short, R.string.flow_project_member),
        Option("orion", R.string.flow_project_orion, R.string.flow_project_member)
    )
    val memberAccounts = owners + listOf(
        Option("minhanh", R.string.member_anh_title, R.string.member_anh_sub),
        Option("huy", R.string.member_huy_title, R.string.member_huy_sub)
    )
    val runners = listOf(
        Option("runner_local", R.string.flow_runner_local, R.string.flow_runner_active),
        Option("runner_backup", R.string.flow_runner_backup, R.string.flow_runner_active)
    )
    val rollbackTargets = listOf(
        Option("job_success", R.string.flow_rollback_option, R.string.flow_rollback_option_sub),
        Option("job_older", R.string.flow_rollback_option_old, R.string.flow_rollback_option_sub)
    )

    fun requiredApprovals(environment: String?) = if (environment == "staging") 1 else 2
    fun options(picker: Picker, environment: String?) = when (picker) {
        Picker.ARTIFACT -> artifacts
        Picker.ENVIRONMENT -> environments
        Picker.DEVICE -> devices.filter { it.environment == environment }
        Picker.APPROVERS -> approvers
        Picker.RUNNER -> runners
        Picker.OWNER -> owners
        Picker.CARD -> cards.filter { it.environment == environment }
        Picker.ROLLBACK -> rollbackTargets
        Picker.PROJECT -> projects
        Picker.MEMBER_ACCOUNT -> memberAccounts
    }

    data class Request(
        val code: Int, val status: Int, val version: Int, val requester: Int,
        val signed: Int, val progress: Int, val availability: Int,
        val canSign: Boolean = false, val canRevoke: Boolean = false,
        val canPrepare: Boolean = false, val canEdit: Boolean = false,
        val hash: Int = R.string.detail_hash, val reason: Int = R.string.detail_reason,
        val canResubmit: Boolean = false
    )

    fun request(id: String?) = when (id) {
        "request_two" -> Request(R.string.detail_code_two, R.string.request_two_status,
            R.string.request_two_sub, R.string.detail_requester, 1, R.string.detail_progress_one,
            R.string.detail_waiting_other, canRevoke = true,
            hash = R.string.detail_hash_231, reason = R.string.detail_rollback_reason)
        "request_three" -> Request(R.string.detail_code_three, R.string.request_three_status,
            R.string.request_three_sub, R.string.detail_requester, 2, R.string.detail_progress_complete,
            R.string.detail_ready_to_deploy, canPrepare = true, hash = R.string.detail_hash_220)
        DRAFT_ID -> Request(R.string.detail_code_draft, R.string.request_draft_status,
            R.string.request_draft_sub, R.string.detail_requester_self, 0, R.string.detail_progress_draft,
            R.string.detail_draft_availability, canEdit = true, hash = R.string.detail_hash_250)
        else -> Request(R.string.detail_code_one, R.string.request_one_status,
            R.string.request_one_sub, R.string.detail_requester, 0, R.string.detail_progress_zero,
            R.string.detail_waiting_approval, canSign = true)
    }
}
