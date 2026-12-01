package com.example.smartcard.ui.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.smartcard.R

/** Immutable display data for one row in the design walkthrough. */
internal data class PreviewListItem(
    val key: String,
    val kind: Kind,
    @param:StringRes val title: Int,
    @param:StringRes val subtitle: Int = 0,
    @param:DrawableRes val icon: Int = 0,
    val route: String? = null,
    @param:StringRes val status: Int = 0,
    val tone: Tone = Tone.TEAL,
    @param:StringRes val detail: Int = 0,
    @param:StringRes val meta: Int = 0,
    val detailMono: Boolean = false,
    val padding: Int = 16,
    val topPadding: Int = 0,
    val bottomPadding: Int = 0,
    val badgeGap: Int = 0,
    val pending: Boolean = false,
    val mine: Boolean = false,
    val requestId: String? = null,
    val entityId: String? = null,
    val adminView: Boolean = false
) {
    enum class Kind(val layout: Int) {
        REQUEST(R.layout.item_release_request),
        STATUS_CARD(R.layout.item_status_card),
        ROW(R.layout.item_icon_row),
        APPROVER(R.layout.item_icon_row),
        PERMISSION(R.layout.item_permission)
    }

    enum class Tone(val color: Int, val background: Int) {
        TEAL(R.color.rp_teal, R.drawable.bg_badge_teal),
        AMBER(R.color.rp_amber, R.drawable.bg_badge_amber),
        VIOLET(R.color.rp_violet, R.drawable.bg_badge_violet),
        RED(R.color.rp_red, R.drawable.bg_badge_red),
        NEUTRAL(R.color.rp_neutral, R.drawable.bg_badge_neutral)
    }
}
