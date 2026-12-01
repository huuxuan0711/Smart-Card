package com.example.smartcard.ui.common

import android.os.Bundle

/** Identifiers travel through navigation; secrets never belong in these arguments. */
internal object WorkflowContext {
    const val REQUEST = "request_id"
    const val DEPLOYMENT = "deployment_id"
    const val CARD = "card_id"
    const val GRANT = "grant_id"
    const val DECISION = "decision"
    val requestRoutes = setOf("request_detail", "comparison", "sign", "approval_group", "verification", "prepare")
    fun requestId(args: Bundle?) = args?.getString(REQUEST) ?: "request_one"
    fun comparisonKey(args: Bundle?) = listOf(requestId(args), args?.getInt("revision", 3) ?: 3,
        args?.getString("comparison_version") ?: "comparison-7").joinToString(":")
    fun bundle(key: String, value: String) = Bundle().apply { putString(key, value) }
}
