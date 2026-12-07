package com.zonepulse.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.scanner.ScannerTrustStatus
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.LocalPersonalUiAccent
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors

internal fun performTacticalHaptic(haptic: HapticFeedback?) {
    haptic?.performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

@Composable
internal fun ZonePulseBrandMark(
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
) {
    Canvas(modifier = modifier.size(28.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension * 0.44f
        val innerR = size.minDimension * 0.21f
        val coreColor = if (isLive) TrustSemanticColors.verifiedGreen else BrandColors.primary

        drawCircle(
            color = ZonePulseColors.raised,
            radius = size.minDimension * 0.48f,
            center = center,
        )
        drawCircle(
            color = BrandColors.primary.copy(alpha = 0.85f),
            radius = outerR,
            center = center,
            style = Stroke(width = 1.6.dp.toPx()),
        )
        drawCircle(
            color = BrandColors.secondary.copy(alpha = 0.85f),
            radius = innerR,
            center = center,
            style = Stroke(width = 1.3.dp.toPx()),
        )
        drawCircle(
            color = coreColor,
            radius = 2.3.dp.toPx(),
            center = center,
        )
        drawLine(
            color = BrandColors.primary.copy(alpha = 0.9f),
            start = Offset(center.x, center.y - outerR - 2.dp.toPx()),
            end = Offset(center.x, center.y - innerR),
            strokeWidth = 1.4.dp.toPx(),
            cap = StrokeCap.Square,
        )
    }
}

@Composable
internal fun TacticalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ZonePulseColors.outlineSoft,
    bracketColor: Color = LocalPersonalUiAccent.current.primary.copy(alpha = 0.55f),
    backgroundColor: Color = ZonePulseColors.surface0,
    isHighlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val shape = TacticalShapes.card
    val effectiveBorder = if (isHighlighted) BrandColors.primaryBorder else borderColor

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable {
                        performTacticalHaptic(haptic)
                        onClick()
                    }
                } else Modifier
            ),
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(0.8.dp, effectiveBorder),
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(
                            TacticalPalette.cardGradientTop.copy(alpha = if (isHighlighted) 0.85f else 0.72f),
                            TacticalPalette.cardGradientBottom,
                        ),
                    ),
                )
                .drawWithContent {
                    drawContent()
                    val bracketLen = 10.dp.toPx()
                    val stroke = 1.5.dp.toPx()
                    val activeBracket = if (isHighlighted) BrandColors.primary else bracketColor
                    drawLine(activeBracket, Offset(0f, 0f), Offset(bracketLen, 0f), stroke)
                    drawLine(activeBracket, Offset(0f, 0f), Offset(0f, bracketLen), stroke)
                    drawLine(
                        activeBracket,
                        Offset(size.width - bracketLen, size.height),
                        Offset(size.width, size.height),
                        stroke,
                    )
                    drawLine(
                        activeBracket,
                        Offset(size.width, size.height - bracketLen),
                        Offset(size.width, size.height),
                        stroke,
                    )
                }
                .padding(TacticalSpacing.cardPadding),
            content = content,
        )
    }
}

@Composable
internal fun TacticalShimmerBox(
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ShimmerTransition")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ShimmerAlpha",
    )

    Box(
        modifier = modifier
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        ZonePulseColors.surface1.copy(alpha = 0.6f),
                        ZonePulseColors.surface2.copy(alpha = alphaAnim),
                        ZonePulseColors.surface1.copy(alpha = 0.6f),
                    ),
                ),
            )
            .clip(TacticalShapes.innerTile),
    )
}

@Composable
internal fun TacticalSkeletonCard(
    modifier: Modifier = Modifier,
) {
    TacticalCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TacticalShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(16.dp),
            )
            TacticalShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(12.dp),
            )
            TacticalShimmerBox(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(12.dp),
            )
        }
    }
}

@Composable
internal fun TacticalRetryBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = TrustSemanticColors.revokedTint,
        border = BorderStroke(1.dp, TrustSemanticColors.revokedBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = TrustSemanticColors.revokedRed,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.text,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = {
                    performTacticalHaptic(haptic)
                    onRetry()
                },
                shape = TacticalShapes.pill,
                border = BorderStroke(1.dp, TrustSemanticColors.revokedBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = TrustSemanticColors.revokedRed,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.map_poi_open_scanner_btn),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    color = TrustSemanticColors.revokedRed,
                )
            }
        }
    }
}

@Composable
internal fun StatusPill(
    text: String,
    containerColor: Color,
    borderColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(
        modifier = modifier,
        shape = TacticalShapes.pill,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(12.dp),
                )
            }
            Text(
                text = text,
                color = contentColor,
                style = TacticalType.kicker.copy(fontSize = 10.sp, letterSpacing = 0.4.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TrustStatusBadge(
    trustStatus: ScannerTrustStatus,
    modifier: Modifier = Modifier,
) {
    val style = TrustSemanticColors.forScannerTrustStatus(trustStatus)
    SemanticTrustPill(style = style, modifier = modifier)
}

@Composable
internal fun TrustStatusBadge(
    verificationStatus: KnowledgeVerificationStatus,
    modifier: Modifier = Modifier,
) {
    val style = TrustSemanticColors.forVerificationStatus(verificationStatus)
    SemanticTrustPill(style = style, modifier = modifier)
}

@Composable
internal fun TrustStatusBadge(
    freshnessStatus: KnowledgeFreshnessStatus,
    modifier: Modifier = Modifier,
) {
    val style = TrustSemanticColors.forFreshnessStatus(freshnessStatus)
    SemanticTrustPill(style = style, modifier = modifier)
}

@Composable
internal fun DataOriginBadge(
    origin: KnowledgeDataOrigin,
    modifier: Modifier = Modifier,
) {
    val style = TrustSemanticColors.forDataOrigin(origin)
    SemanticTrustPill(style = style, modifier = modifier)
}

@Composable
internal fun SemanticTrustPill(
    style: TrustSemanticColors.SemanticBadgeStyle,
    modifier: Modifier = Modifier,
) {
    StatusPill(
        text = stringResource(style.labelRes),
        containerColor = style.containerColor,
        borderColor = style.borderColor,
        contentColor = style.contentColor,
        icon = style.icon,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TacticalCardHeader(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: Color = ZonePulseColors.muted,
    badge: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = title,
            style = TacticalType.kicker,
            color = titleColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(end = 8.dp)
                .align(Alignment.CenterVertically),
        )
        Box(modifier = Modifier.align(Alignment.CenterVertically)) {
            badge()
        }
    }
}

@Composable
internal fun SourceStampRow(
    sourceUrl: String,
    checkedAt: String,
    modifier: Modifier = Modifier,
) {
    val host = sourceUrl
        .removePrefix("https://")
        .removePrefix("http://")
        .substringBefore('/')
        .removePrefix("www.")

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.source_host, host),
            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
            color = ZonePulseColors.dim,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.source_checked_at, checkedAt),
            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
            color = ZonePulseColors.dim,
        )
    }
}

@Composable
internal fun EmptyIntelState(
    icon: ImageVector,
    title: String,
    description: String,
    badgeText: String,
    modifier: Modifier = Modifier,
    accentColor: Color = ZonePulseColors.amber,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(TacticalShapes.innerTile)
                            .background(TacticalPalette.amberTint),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = badgeText,
                            style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                            color = ZonePulseColors.gold,
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
internal fun FactorWeightRow(
    label: String,
    weightPercent: Int,
    detail: String,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = ZonePulseColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.factor_weight_empty, weightPercent),
                style = TacticalType.telemetry,
                color = ZonePulseColors.muted,
            )
        }
        LinearProgressIndicator(
            progress = { 0f },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(TacticalShapes.pill),
            color = accent,
            trackColor = ZonePulseColors.border,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = ZonePulseColors.dim,
        )
    }
}

@Composable
internal fun TacticalGridBackdrop(
    modifier: Modifier = Modifier,
    lineColor: Color = TacticalPalette.gridLine,
    showRadarCircles: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val step = 24.dp.toPx()
        var x = step
        while (x < size.width) {
            drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = step
        while (y < size.height) {
            drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }
        if (showRadarCircles) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val minSide = minOf(size.width, size.height)
            drawCircle(
                color = lineColor,
                radius = minSide * 0.42f,
                center = center,
                style = Stroke(width = 1f),
            )
            drawCircle(
                color = lineColor,
                radius = minSide * 0.24f,
                center = center,
                style = Stroke(width = 1f),
            )
            drawLine(lineColor, Offset(center.x, 0f), Offset(center.x, size.height), strokeWidth = 1f)
            drawLine(lineColor, Offset(0f, center.y), Offset(size.width, center.y), strokeWidth = 1f)
        }
    }
}
