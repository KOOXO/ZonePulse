package com.zonepulse.app.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object TacticalShapes {
    val card = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp)
    val innerTile = CutCornerShape(6.dp)
    val pill = CutCornerShape(4.dp)
    val viewfinder = CutCornerShape(8.dp)
}

internal object TacticalSpacing {
    val screenHorizontal = 14.dp
    val sectionGap = 12.dp
    val cardPadding = 14.dp
    val tilePadding = 11.dp
}

internal object TacticalPalette {
    val navBar = Color(0xFF090A0D)
    val surface0 = Color(0xFF0E141B)
    val surface1 = Color(0xFF141C26)
    val surface2 = Color(0xFF1A2431)
    val surface3 = Color(0xFF222F40)

    val outlineSoft = Color(0x2994A3B8) // rgba(148, 163, 184, 0.16)
    val cardGradientTop = Color(0xFF181D27)
    val cardGradientBottom = Color(0xFF10131A)
    val gridLine = Color(0x66242A38)

    // CoD Tactical Accent Palette
    val tacticalGreen = Color(0xFF4ADE80)
    val apexGold = Color(0xFFFBBF24)
    val signalRed = Color(0xFFFB7185)

    // Fixed Brand Colors (Signal Cyan & Orange)
    val brandPrimaryTint: Color = BrandColors.primaryTint
    val brandPrimaryBorder: Color = BrandColors.primaryBorder

    val amberTint: Color = BrandColors.secondaryTint
    val amberBorder: Color = BrandColors.secondaryBorder

    // Decorative Personal UI Accent ONLY
    val personalAccentTint: Color
        get() = activeAccentState.tint
    val personalAccentBorder: Color
        get() = activeAccentState.border

    // Fixed Semantic Trust Colors
    val goldTint = TrustSemanticColors.observationTint
    val goldBorder = TrustSemanticColors.observationBorder

    val signalTint = TrustSemanticColors.verifiedTint
    val signalBorder = TrustSemanticColors.verifiedBorder

    val dangerTint = TrustSemanticColors.revokedTint
    val dangerBorder = TrustSemanticColors.revokedBorder
}

internal object TacticalType {
    val kicker = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
    )

    val telemetry = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
    )

    val hudTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    )

    val bodyText = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Normal,
    )

    val metricEmpty = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    )
}
