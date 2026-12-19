package co.znxdnd.echotalk.data.safety

import co.znxdnd.echotalk.data.remote.ActiveRestrictionInfo
import co.znxdnd.echotalk.ui.screens.vault.VaultReasonCodes

object SafetyCenterRules {

    fun reportStatusLabel(status: String): String = when (status.trim().lowercase()) {
        "pending", "under_review" -> "Under review"
        else -> "Reviewed"
    }

    fun reasonLabel(reasonCode: String): String =
        VaultReasonCodes.USER_REPORT_OPTIONS.firstOrNull { it.code == reasonCode }?.label
            ?: VaultReasonCodes.labelFor(reasonCode)

    fun accountStandingText(restrictions: List<ActiveRestrictionInfo>): String {
        val active = restrictions.firstOrNull {
            it.accountState.isNotBlank() && it.accountState.lowercase() != "active"
        }
        return if (active == null) {
            "Your account is in good standing."
        } else {
            val stateLabel = when (active.accountState.lowercase()) {
                "warned" -> "Warning on your account"
                "disabled_under_review" -> "Account restricted under review"
                "permanently_blocked" -> "Account restricted"
                else -> active.accountState.replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
            val note = active.latestDecisionNote?.takeIf { it.isNotBlank() }
            if (note != null) "$stateLabel: $note" else stateLabel
        }
    }
}
