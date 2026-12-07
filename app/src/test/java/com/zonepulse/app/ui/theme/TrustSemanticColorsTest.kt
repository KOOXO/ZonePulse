package com.zonepulse.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.scanner.ScannerTrustStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TrustSemanticColorsTest {
    @Test
    fun brandAndTrustColorsRemainImmutableAcrossAllPersonalAccentPresets() {
        try {
            TacticalAccentPreset.entries.forEach { preset ->
                applyAccentPreset(preset)

                // Layer 1: BrandColors
                assertEquals(Color(0xFF22D3EE), BrandColors.primary)
                assertEquals(Color(0xFFFF9D00), BrandColors.secondary)
                assertEquals(BrandColors.primary, ZonePulseColors.brandPrimary)
                assertEquals(BrandColors.secondary, ZonePulseColors.brandSecondary)
                assertEquals(BrandColors.secondary, ZonePulseColors.amber)

                // Layer 2: TrustSemanticColors
                assertEquals(Color(0xFF00FF66), TrustSemanticColors.verifiedGreen)
                assertEquals(Color(0xFFC084FC), TrustSemanticColors.communityPurple)
                assertEquals(Color(0xFFFFD166), TrustSemanticColors.observationGold)
                assertEquals(Color(0xFFF59E0B), TrustSemanticColors.aiAmber)
                assertEquals(Color(0xFFFF7A1A), TrustSemanticColors.staleOrange)
                assertEquals(Color(0xFFFF2A4B), TrustSemanticColors.revokedRed)
                assertEquals(Color(0xFF94A3B8), TrustSemanticColors.unknownGray)

                // Layer 3: Personal accent tracks only decorative token
                assertEquals(preset.primary, ZonePulseColors.personalAccent)
            }
        } finally {
            applyAccentPreset(TacticalAccentPreset.SIGNAL_CYAN)
        }
    }

    @Test
    fun communityIsPurpleAndDistinctFromBrandCyanAndOfficialGreen() {
        val communityStyle = TrustSemanticColors.forScannerTrustStatus(ScannerTrustStatus.COMMUNITY)
        val verifiedStyle = TrustSemanticColors.forScannerTrustStatus(ScannerTrustStatus.VERIFIED)
        val observationStyle = TrustSemanticColors.forScannerTrustStatus(ScannerTrustStatus.OBSERVATION)
        val unverifiedStyle = TrustSemanticColors.forScannerTrustStatus(ScannerTrustStatus.UNVERIFIED)
        val unknownStyle = TrustSemanticColors.forScannerTrustStatus(ScannerTrustStatus.UNKNOWN)

        assertEquals(TrustSemanticColors.communityPurple, communityStyle.contentColor)
        assertNotEquals(BrandColors.primary, communityStyle.contentColor)
        assertNotEquals(verifiedStyle.contentColor, communityStyle.contentColor)
        assertEquals(TrustSemanticColors.verifiedGreen, verifiedStyle.contentColor)
        assertEquals(TrustSemanticColors.observationGold, observationStyle.contentColor)
        assertEquals(TrustSemanticColors.aiAmber, unverifiedStyle.contentColor)
        assertEquals(TrustSemanticColors.unknownGray, unknownStyle.contentColor)
    }

    @Test
    fun dataOriginAndFreshnessAndVerificationMapToExpectedSemanticColors() {
        assertEquals(
            TrustSemanticColors.verifiedGreen,
            TrustSemanticColors.forDataOrigin(KnowledgeDataOrigin.OFFICIAL).contentColor,
        )
        assertEquals(
            TrustSemanticColors.communityPurple,
            TrustSemanticColors.forDataOrigin(KnowledgeDataOrigin.COMMUNITY_CURATED).contentColor,
        )
        assertEquals(
            TrustSemanticColors.observationGold,
            TrustSemanticColors.forDataOrigin(KnowledgeDataOrigin.USER_OBSERVATION).contentColor,
        )
        assertEquals(
            TrustSemanticColors.aiAmber,
            TrustSemanticColors.forDataOrigin(KnowledgeDataOrigin.AI_UNVERIFIED).contentColor,
        )

        assertEquals(
            TrustSemanticColors.staleOrange,
            TrustSemanticColors.forFreshnessStatus(KnowledgeFreshnessStatus.STALE_PATCH).contentColor,
        )
        assertEquals(
            TrustSemanticColors.revokedRed,
            TrustSemanticColors.forVerificationStatus(KnowledgeVerificationStatus.REVOKED).contentColor,
        )
        assertEquals(
            TrustSemanticColors.revokedRed,
            TrustSemanticColors.conflictBadge().contentColor,
        )
    }
}
