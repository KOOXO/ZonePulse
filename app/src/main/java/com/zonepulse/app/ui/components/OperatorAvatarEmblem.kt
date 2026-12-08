package com.zonepulse.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zonepulse.app.data.account.OperatorAvatar
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.ZonePulseColors

data class OperatorAvatarVisualTokens(
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val containerTint: Color,
    val borderColor: Color,
)

fun OperatorAvatar.visualTokens(): OperatorAvatarVisualTokens = when (this) {
    OperatorAvatar.SIGNAL -> OperatorAvatarVisualTokens(
        primaryAccent = BrandColors.primary,
        secondaryAccent = ZonePulseColors.amber,
        containerTint = BrandColors.primaryTint,
        borderColor = BrandColors.primaryBorder,
    )
    OperatorAvatar.RECON -> OperatorAvatarVisualTokens(
        primaryAccent = ZonePulseColors.amber,
        secondaryAccent = BrandColors.primary,
        containerTint = TacticalPalette.amberTint,
        borderColor = TacticalPalette.amberBorder,
    )
    OperatorAvatar.MEDIC -> OperatorAvatarVisualTokens(
        primaryAccent = BrandColors.primary,
        secondaryAccent = ZonePulseColors.signal,
        containerTint = TacticalPalette.signalTint,
        borderColor = TacticalPalette.signalBorder,
    )
    OperatorAvatar.BREACH -> OperatorAvatarVisualTokens(
        primaryAccent = ZonePulseColors.amber,
        secondaryAccent = BrandColors.primary,
        containerTint = TacticalPalette.goldTint,
        borderColor = TacticalPalette.goldBorder,
    )
}

/**
 * Crisp Compose Canvas tactical vector emblem for [OperatorAvatar], tuned for ZonePulse dark HUD
 * surfaces with Neon-Cyan and Amber tactical accents at both badge (18dp) and card/carousel (64dp) sizes.
 */
@Composable
fun OperatorAvatarEmblem(
    avatar: OperatorAvatar,
    modifier: Modifier = Modifier,
    primaryColor: Color = avatar.visualTokens().primaryAccent,
    secondaryColor: Color = avatar.visualTokens().secondaryAccent,
) {
    Canvas(
        modifier = modifier.semantics {
            contentDescription = avatar.label
        },
    ) {
        when (avatar) {
            OperatorAvatar.SIGNAL -> drawSignalRadarEmblem(primaryColor, secondaryColor)
            OperatorAvatar.RECON -> drawReconOpticEmblem(primaryColor, secondaryColor)
            OperatorAvatar.MEDIC -> drawMedicShieldEmblem(primaryColor, secondaryColor)
            OperatorAvatar.BREACH -> drawBreachShieldEmblem(primaryColor, secondaryColor)
        }
    }
}

@Composable
fun OperatorAvatarBadge(
    avatar: OperatorAvatar,
    modifier: Modifier = Modifier,
    badgeSize: Dp = 26.dp,
) {
    val tokens = avatar.visualTokens()
    Surface(
        shape = TacticalShapes.innerTile,
        color = tokens.containerTint,
        border = BorderStroke(1.dp, tokens.borderColor),
        modifier = modifier.size(badgeSize),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
        ) {
            OperatorAvatarEmblem(
                avatar = avatar,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private fun DrawScope.drawSignalRadarEmblem(
    cyan: Color,
    amber: Color,
) {
    val w = size.width
    val h = size.height
    val dim = minOf(w, h)
    val cx = w / 2f
    val cy = h / 2f
    val strokeMain = (dim * 0.085f).coerceAtLeast(1.3f)
    val strokeFine = (dim * 0.055f).coerceAtLeast(1.0f)

    // Outer subtle radar ring
    drawCircle(
        color = cyan.copy(alpha = 0.30f),
        radius = dim * 0.42f,
        center = Offset(cx, cy),
        style = Stroke(width = strokeFine),
    )
    // Inner radar ring
    drawCircle(
        color = cyan.copy(alpha = 0.55f),
        radius = dim * 0.25f,
        center = Offset(cx, cy),
        style = Stroke(width = strokeFine),
    )

    // Radar sweep line toward top-right sector
    drawLine(
        color = cyan,
        start = Offset(cx, cy),
        end = Offset(cx + dim * 0.30f, cy - dim * 0.30f),
        strokeWidth = strokeMain,
        cap = StrokeCap.Round,
    )

    // Radio broadcast wave arcs (top-right & bottom-left)
    val arcOuterRadius = dim * 0.41f
    drawArc(
        color = amber,
        startAngle = -70f,
        sweepAngle = 56f,
        useCenter = false,
        topLeft = Offset(cx - arcOuterRadius, cy - arcOuterRadius),
        size = Size(arcOuterRadius * 2f, arcOuterRadius * 2f),
        style = Stroke(width = strokeMain, cap = StrokeCap.Round),
    )
    val arcMidRadius = dim * 0.29f
    drawArc(
        color = cyan,
        startAngle = -68f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = Offset(cx - arcMidRadius, cy - arcMidRadius),
        size = Size(arcMidRadius * 2f, arcMidRadius * 2f),
        style = Stroke(width = strokeMain, cap = StrokeCap.Round),
    )
    drawArc(
        color = cyan.copy(alpha = 0.78f),
        startAngle = 112f,
        sweepAngle = 52f,
        useCenter = false,
        topLeft = Offset(cx - arcMidRadius, cy - arcMidRadius),
        size = Size(arcMidRadius * 2f, arcMidRadius * 2f),
        style = Stroke(width = strokeMain, cap = StrokeCap.Round),
    )

    // Emitter core & target ping blip
    drawCircle(
        color = cyan,
        radius = dim * 0.085f,
        center = Offset(cx, cy),
    )
    drawCircle(
        color = amber,
        radius = dim * 0.06f,
        center = Offset(cx + dim * 0.24f, cy - dim * 0.24f),
    )
}

private fun DrawScope.drawReconOpticEmblem(
    amber: Color,
    cyan: Color,
) {
    val w = size.width
    val h = size.height
    val dim = minOf(w, h)
    val cx = w / 2f
    val cy = h / 2f
    val strokeMain = (dim * 0.08f).coerceAtLeast(1.3f)
    val strokeFine = (dim * 0.055f).coerceAtLeast(1.0f)

    // Optic outer bezel ring
    val outerR = dim * 0.36f
    drawCircle(
        color = cyan,
        radius = outerR,
        center = Offset(cx, cy),
        style = Stroke(width = strokeMain),
    )

    // Inner range ring
    drawCircle(
        color = amber.copy(alpha = 0.45f),
        radius = dim * 0.19f,
        center = Offset(cx, cy),
        style = Stroke(width = strokeFine),
    )

    // Segmented cardinal crosshairs (extending slightly outside bezel, clear center aperture)
    val outerExt = dim * 0.46f
    val innerGap = dim * 0.13f
    // Top
    drawLine(cyan, Offset(cx, cy - outerExt), Offset(cx, cy - innerGap), strokeWidth = strokeMain, cap = StrokeCap.Round)
    // Bottom
    drawLine(cyan, Offset(cx, cy + innerGap), Offset(cx, cy + outerExt), strokeWidth = strokeMain, cap = StrokeCap.Round)
    // Left
    drawLine(cyan, Offset(cx - outerExt, cy), Offset(cx - innerGap, cy), strokeWidth = strokeMain, cap = StrokeCap.Round)
    // Right
    drawLine(cyan, Offset(cx + innerGap, cy), Offset(cx + outerExt, cy), strokeWidth = strokeMain, cap = StrokeCap.Round)

    // Horizontal mil-dot stadia ticks
    val tickLen = dim * 0.045f
    listOf(-0.24f, 0.24f).forEach { dx ->
        val x = cx + dim * dx
        drawLine(amber, Offset(x, cy - tickLen), Offset(x, cy + tickLen), strokeWidth = strokeFine, cap = StrokeCap.Round)
    }

    // Center tactical diamond + glowing amber target point
    val d = dim * 0.095f
    val diamond = Path().apply {
        moveTo(cx, cy - d)
        lineTo(cx + d, cy)
        lineTo(cx, cy + d)
        lineTo(cx - d, cy)
        close()
    }
    drawPath(diamond, color = amber, style = Stroke(width = strokeFine, join = StrokeJoin.Miter))
    drawCircle(color = amber, radius = dim * 0.045f, center = Offset(cx, cy))
}

private fun DrawScope.drawMedicShieldEmblem(
    cyan: Color,
    signal: Color,
) {
    val w = size.width
    val h = size.height
    val dim = minOf(w, h)
    val cx = w / 2f
    val cy = h / 2f
    val left = cx - dim * 0.5f
    val top = cy - dim * 0.5f
    val strokeMain = (dim * 0.08f).coerceAtLeast(1.3f)
    val strokeFine = (dim * 0.055f).coerceAtLeast(1.0f)

    // Angular tactical shield silhouette
    val shield = Path().apply {
        moveTo(cx, top + dim * 0.08f)
        lineTo(left + dim * 0.85f, top + dim * 0.20f)
        lineTo(left + dim * 0.82f, top + dim * 0.58f)
        lineTo(cx, top + dim * 0.91f)
        lineTo(left + dim * 0.18f, top + dim * 0.58f)
        lineTo(left + dim * 0.15f, top + dim * 0.20f)
        close()
    }
    drawPath(shield, color = cyan.copy(alpha = 0.14f))
    drawPath(shield, color = cyan, style = Stroke(width = strokeMain, join = StrokeJoin.Round))

    // Bold tactical medical cross inside shield
    val armLong = dim * 0.36f
    val armThick = dim * 0.13f
    val crossY = cy - dim * 0.02f
    drawRoundRect(
        color = signal,
        topLeft = Offset(cx - armThick / 2f, crossY - armLong / 2f),
        size = Size(armThick, armLong),
        cornerRadius = CornerRadius(dim * 0.03f, dim * 0.03f),
    )
    drawRoundRect(
        color = signal,
        topLeft = Offset(cx - armLong / 2f, crossY - armThick / 2f),
        size = Size(armLong, armThick),
        cornerRadius = CornerRadius(dim * 0.03f, dim * 0.03f),
    )

    // Amber tactical ECG/core accent across cross center
    val ecg = Path().apply {
        moveTo(cx - dim * 0.14f, crossY)
        lineTo(cx - dim * 0.06f, crossY)
        lineTo(cx - dim * 0.02f, crossY - dim * 0.06f)
        lineTo(cx + dim * 0.02f, crossY + dim * 0.06f)
        lineTo(cx + dim * 0.06f, crossY)
        lineTo(cx + dim * 0.14f, crossY)
    }
    drawPath(
        path = ecg,
        color = ZonePulseColors.amber,
        style = Stroke(width = strokeFine, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawBreachShieldEmblem(
    amber: Color,
    cyan: Color,
) {
    val w = size.width
    val h = size.height
    val dim = minOf(w, h)
    val cx = w / 2f
    val cy = h / 2f
    val left = cx - dim * 0.5f
    val top = cy - dim * 0.5f
    val strokeMain = (dim * 0.085f).coerceAtLeast(1.3f)
    val strokeFine = (dim * 0.055f).coerceAtLeast(1.0f)

    // Heavy angular ballistic breach shield
    val outerShield = Path().apply {
        moveTo(left + dim * 0.22f, top + dim * 0.10f)
        lineTo(left + dim * 0.78f, top + dim * 0.10f)
        lineTo(left + dim * 0.87f, top + dim * 0.24f)
        lineTo(left + dim * 0.82f, top + dim * 0.66f)
        lineTo(cx, top + dim * 0.91f)
        lineTo(left + dim * 0.18f, top + dim * 0.66f)
        lineTo(left + dim * 0.13f, top + dim * 0.24f)
        close()
    }
    drawPath(outerShield, color = amber.copy(alpha = 0.16f))
    drawPath(outerShield, color = amber, style = Stroke(width = strokeMain, join = StrokeJoin.Miter))

    // Ballistic viewport slit near upper third
    drawRoundRect(
        color = cyan,
        topLeft = Offset(cx - dim * 0.21f, top + dim * 0.26f),
        size = Size(dim * 0.42f, dim * 0.09f),
        cornerRadius = CornerRadius(dim * 0.025f, dim * 0.025f),
    )

    // Twin breach chevrons (ram / shockwave)
    val chevron1 = Path().apply {
        moveTo(cx - dim * 0.18f, top + dim * 0.48f)
        lineTo(cx, top + dim * 0.61f)
        lineTo(cx + dim * 0.18f, top + dim * 0.48f)
    }
    val chevron2 = Path().apply {
        moveTo(cx - dim * 0.14f, top + dim * 0.62f)
        lineTo(cx, top + dim * 0.74f)
        lineTo(cx + dim * 0.14f, top + dim * 0.62f)
    }
    drawPath(chevron1, color = cyan, style = Stroke(width = strokeMain, cap = StrokeCap.Round, join = StrokeJoin.Miter))
    drawPath(chevron2, color = amber, style = Stroke(width = strokeFine, cap = StrokeCap.Round, join = StrokeJoin.Miter))
}
