package com.example.smartcard.ui.common

import com.example.smartcard.R

/** Fixture presentation states. The server and bridge remain authoritative after integration. */
internal object WorkflowSamples {
    enum class JobState { PREPARED, STARTED, SUCCEEDED, FAILED, UNKNOWN, CANCELLED }
    data class Job(val code: String, val state: JobState, val status: Int, val body: Int)
    val jobs = mapOf(
        "job_prepared" to Job("DP-2026-039", JobState.PREPARED, R.string.flow_job_prepared, R.string.flow_job_prepared_body),
        "job_started" to Job("DP-2026-040", JobState.STARTED, R.string.flow_job_started, R.string.flow_job_started_body),
        "job_success" to Job("DP-2026-038", JobState.SUCCEEDED, R.string.deployment_done, R.string.flow_job_success_body),
        "job_failed" to Job("DP-2026-036", JobState.FAILED, R.string.flow_job_failed, R.string.flow_job_failed_body),
        "job_unknown" to Job("DP-2026-037", JobState.UNKNOWN, R.string.deployment_unknown, R.string.flow_job_unknown_body),
        "job_cancelled" to Job("DP-2026-035", JobState.CANCELLED, R.string.flow_job_cancelled, R.string.flow_job_cancelled_body)
    )
    fun job(id: String?) = jobs[id] ?: jobs.getValue("job_success")
}
