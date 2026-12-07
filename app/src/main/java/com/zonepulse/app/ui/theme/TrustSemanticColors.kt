package com.zonepulse.app.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.zonepulse.app.R
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.scanner.ScannerTrustStatus

/**
 * Fixed brand palette (Layer 1). Never overridden by [LocalPersonalUiAccent] or [TrustSemanticColors].
 */
object BrandColors {
    val primary = Color(0xFF22D3EE) // Signal Cyan
    val primaryTint = Color(0x2422D3EE)
    val primaryBorder = Color(0x8822D3EE)

    val secondary = Color(0xFFFF9D00) // Orange
    val secondaryTint = Color(0x24FF9D00)
    val secondaryBorder = Color(0x88FF9D00)
}

/**
 * Immutable semantic trust & verification colors (Layer 2).
 * Completely independent of [BrandColors] and [TacticalAccentPreset] (Personal UI Accent).
 */
object TrustSemanticColors {
    // OFFICIAL / VERIFIED -> Green
    val verifiedGreen = Color(0xFF00FF66)
    val verifiedTint = Color(0x1C00FF66)
    val verifiedBorder = Color(0x6600FF66)

    // COMMUNITY -> Purple
    val communityPurple = Color(0xFFC084FC)
    val communityTint = Color(0x24C084FC)
    val communityBorder = Color(0x88C084FC)

    // USER_OBSERVATION -> Gold
    val observationGold = Color(0xFFFFD166)
    val observationTint = Color(0x20FFD166)
    val observationBorder = Color(0x70FFD166)

    // AI_UNVERIFIED -> Amber
    val aiAmber = Color(0xFFF59E0B)
    val aiTint = Color(0x24F59E0B)
    val aiBorder = Color(0x88F59E0B)

    // STALE -> Orange
    val staleOrange = Color(0xFFFF7A1A)
    val staleTint = Color(0x24FF7A1A)
    val staleBorder = Color(0x88FF7A1A)

    // REVOKED / CONFLICT -> Red
    val revokedRed = Color(0xFFFF2A4B)
    val revokedTint = Color(0x1FFF2A4B)
    val revokedBorder = Color(0x70FF2A4B)

    // UNKNOWN -> Gray
    val unknownGray = Color(0xFF94A3B8)
    val unknownTint = Color(0x2094A3B8)
    val unknownBorder = Color(0x6694A3B8)

    data class SemanticBadgeStyle(
        val contentColor: Color,
        val containerColor: Color,
        val borderColor: Color,
        val icon: ImageVector,
        @StringRes val labelRes: Int,
    )

    fun forScannerTrustStatus(status: ScannerTrustStatus): SemanticBadgeStyle = when (status) {
        ScannerTrustStatus.VERIFIED -> SemanticBadgeStyle(
            contentColor = verifiedGreen,
            containerColor = verifiedTint,
            borderColor = verifiedBorder,
            icon = Icons.Rounded.Verified,
            labelRes = R.string.scanner_intel_trust_verified,
        )

        ScannerTrustStatus.COMMUNITY -> SemanticBadgeStyle(
            contentColor = communityPurple,
            containerColor = communityTint,
            borderColor = communityBorder,
            icon = Icons.Rounded.Groups,
            labelRes = R.string.scanner_intel_trust_community,
        )

        ScannerTrustStatus.OBSERVATION -> SemanticBadgeStyle(
            contentColor = observationGold,
            containerColor = observationTint,
            borderColor = observationBorder,
            icon = Icons.Rounded.Visibility,
            labelRes = R.string.scanner_intel_trust_observation,
        )

        ScannerTrustStatus.UNVERIFIED -> SemanticBadgeStyle(
            contentColor = aiAmber,
            containerColor = aiTint,
            borderColor = aiBorder,
            icon = Icons.Rounded.WarningAmber,
            labelRes = R.string.scanner_intel_trust_unverified,
        )

        ScannerTrustStatus.UNKNOWN -> SemanticBadgeStyle(
            contentColor = unknownGray,
            containerColor = unknownTint,
            borderColor = unknownBorder,
            icon = Icons.AutoMirrored.Rounded.HelpOutline,
            labelRes = R.string.scanner_intel_trust_unknown,
        )
    }

    fun forVerificationStatus(status: KnowledgeVerificationStatus): SemanticBadgeStyle = when (status) {
        KnowledgeVerificationStatus.VERIFIED -> SemanticBadgeStyle(
            contentColor = verifiedGreen,
            containerColor = verifiedTint,
            borderColor = verifiedBorder,
            icon = Icons.Rounded.Verified,
            labelRes = R.string.trust_status_verified,
        )

        KnowledgeVerificationStatus.STALE -> SemanticBadgeStyle(
            contentColor = staleOrange,
            containerColor = staleTint,
            borderColor = staleBorder,
            icon = Icons.Rounded.History,
            labelRes = R.string.trust_status_stale,
        )

        KnowledgeVerificationStatus.USER_OBSERVED -> SemanticBadgeStyle(
            contentColor = observationGold,
            containerColor = observationTint,
            borderColor = observationBorder,
            icon = Icons.Rounded.Visibility,
            labelRes = R.string.trust_status_user_observed,
        )

        KnowledgeVerificationStatus.AI_SUGGESTED -> SemanticBadgeStyle(
            contentColor = aiAmber,
            containerColor = aiTint,
            borderColor = aiBorder,
            icon = Icons.Rounded.AutoAwesome,
            labelRes = R.string.trust_status_ai_unverified,
        )

        KnowledgeVerificationStatus.UNVERIFIED -> SemanticBadgeStyle(
            contentColor = aiAmber,
            containerColor = aiTint,
            borderColor = aiBorder,
            icon = Icons.Rounded.WarningAmber,
            labelRes = R.string.trust_status_unverified,
        )

        KnowledgeVerificationStatus.REVOKED -> SemanticBadgeStyle(
            contentColor = revokedRed,
            containerColor = revokedTint,
            borderColor = revokedBorder,
            icon = Icons.Rounded.Block,
            labelRes = R.string.trust_status_revoked,
        )
    }

    fun forFreshnessStatus(freshness: KnowledgeFreshnessStatus): SemanticBadgeStyle = when (freshness) {
        KnowledgeFreshnessStatus.CURRENT -> SemanticBadgeStyle(
            contentColor = verifiedGreen,
            containerColor = verifiedTint,
            borderColor = verifiedBorder,
            icon = Icons.Rounded.Verified,
            labelRes = R.string.trust_freshness_current,
        )

        KnowledgeFreshnessStatus.STALE_PATCH -> SemanticBadgeStyle(
            contentColor = staleOrange,
            containerColor = staleTint,
            borderColor = staleBorder,
            icon = Icons.Rounded.History,
            labelRes = R.string.trust_freshness_stale_patch,
        )

        KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH -> SemanticBadgeStyle(
            contentColor = aiAmber,
            containerColor = aiTint,
            borderColor = aiBorder,
            icon = Icons.Rounded.WarningAmber,
            labelRes = R.string.trust_freshness_dynamic,
        )

        KnowledgeFreshnessStatus.COMMUNITY_CURATED -> SemanticBadgeStyle(
            contentColor = communityPurple,
            containerColor = communityTint,
            borderColor = communityBorder,
            icon = Icons.Rounded.Groups,
            labelRes = R.string.trust_origin_community,
        )

        KnowledgeFreshnessStatus.UNVERIFIED -> SemanticBadgeStyle(
            contentColor = aiAmber,
            containerColor = aiTint,
            borderColor = aiBorder,
            icon = Icons.Rounded.Info,
            labelRes = R.string.trust_status_unverified,
        )

        KnowledgeFreshnessStatus.REVOKED -> SemanticBadgeStyle(
            contentColor = revokedRed,
            containerColor = revokedTint,
            borderColor = revokedBorder,
            icon = Icons.Rounded.Block,
            labelRes = R.string.trust_status_revoked,
        )
    }

    fun forDataOrigin(origin: KnowledgeDataOrigin): SemanticBadgeStyle = when (origin) {
        KnowledgeDataOrigin.OFFICIAL -> SemanticBadgeStyle(
            contentColor = verifiedGreen,
            containerColor = verifiedTint,
            borderColor = verifiedBorder,
            icon = Icons.Rounded.Verified,
            labelRes = R.string.trust_origin_official,
        )

        KnowledgeDataOrigin.COMMUNITY_CURATED -> SemanticBadgeStyle(
            contentColor = communityPurple,
            containerColor = communityTint,
            borderColor = communityBorder,
            icon = Icons.Rounded.Groups,
            labelRes = R.string.trust_origin_community,
        )

        KnowledgeDataOrigin.USER_OBSERVATION -> SemanticBadgeStyle(
            contentColor = observationGold,
            containerColor = observationTint,
            borderColor = observationBorder,
            icon = Icons.Rounded.Visibility,
            labelRes = R.string.trust_origin_user_observation,
        )

        KnowledgeDataOrigin.AI_UNVERIFIED -> SemanticBadgeStyle(
            contentColor = aiAmber,
            containerColor = aiTint,
            borderColor = aiBorder,
            icon = Icons.Rounded.AutoAwesome,
            labelRes = R.string.trust_origin_ai_unverified,
        )
    }

    fun conflictBadge(): SemanticBadgeStyle = SemanticBadgeStyle(
        contentColor = revokedRed,
        containerColor = revokedTint,
        borderColor = revokedBorder,
        icon = Icons.Rounded.WarningAmber,
        labelRes = R.string.trust_status_conflict,
    )
}
