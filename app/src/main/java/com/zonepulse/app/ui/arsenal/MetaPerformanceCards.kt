package com.zonepulse.app.ui.arsenal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import java.util.Locale
import kotlin.math.cos

@Composable
internal fun MetaMetricsBar(
    ttkMs: Int?,
    pickRatePercent: Double?,
    easeScore: Double?,
    modifier: Modifier = Modifier,
) {
    val metrics = buildList {
        ttkMs?.let { add(stringResource(R.string.meta_metric_ttk) to "$it ms") }
        pickRatePercent?.let {
            add(stringResource(R.string.meta_metric_pick_rate) to String.format(Locale.getDefault(), "%.1f%%", it))
        }
        easeScore?.let {
            add(stringResource(R.string.meta_metric_ease) to String.format(Locale.getDefault(), "%.1f/10", it))
        }
    }
    if (metrics.isEmpty()) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            metrics.forEachIndexed { index, (label, value) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = label,
                        style = TacticalType.kicker.copy(fontSize = 8.sp),
                        color = ZonePulseColors.muted,
                        maxLines = 1,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = BrandColors.primary,
                        maxLines = 1,
                    )
                }
                if (index < metrics.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .size(width = 1.dp, height = 28.dp),
                        color = ZonePulseColors.border,
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecoilPatternCard(
    baseRise: Double?,
    baseDrift: Double?,
    baseSpread: Double?,
    metaRise: Double?,
    metaDrift: Double?,
    metaSpread: Double?,
    modifier: Modifier = Modifier,
) {
    if (
        baseRise == null || baseDrift == null || baseSpread == null ||
        metaRise == null || metaDrift == null || metaSpread == null
    ) return

    val baseColor = Color(0xFFADB8C2)
    val metaColor = BrandColors.primary
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.meta_recoil_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.text,
                )
                Text(
                    text = stringResource(R.string.meta_recoil_index),
                    style = TacticalType.telemetry.copy(fontSize = 8.5.sp),
                    color = ZonePulseColors.muted,
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp),
            ) {
                val centerX = size.width / 2f
                for (line in 1..3) {
                    val y = size.height * line / 4f
                    drawLine(
                        color = ZonePulseColors.border,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                drawLine(
                    color = ZonePulseColors.border.copy(alpha = 0.7f),
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
                drawPath(
                    path = recoilPath(size.width, size.height, baseRise, baseDrift, baseSpread),
                    color = baseColor,
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawPath(
                    path = recoilPath(size.width, size.height, metaRise, metaDrift, metaSpread),
                    color = metaColor,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            }
            RecoilLegend(
                color = baseColor,
                label = stringResource(R.string.meta_recoil_base),
                rise = baseRise,
                drift = baseDrift,
                spread = baseSpread,
            )
            RecoilLegend(
                color = metaColor,
                label = stringResource(R.string.meta_recoil_meta),
                rise = metaRise,
                drift = metaDrift,
                spread = metaSpread,
            )
        }
    }
}

@Composable
private fun RecoilLegend(
    color: Color,
    label: String,
    rise: Double,
    drift: Double,
    spread: Double,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(7.dp),
            shape = RoundedCornerShape(50),
            color = color,
        ) {}
        Text(
            text = label,
            style = TacticalType.kicker.copy(fontSize = 8.sp),
            color = color,
            maxLines = 1,
        )
        Text(
            modifier = Modifier.weight(1f),
            text = String.format(Locale.getDefault(), "↑%.0f  ↔%.0f  ±%.0f", rise, drift, spread),
            style = TacticalType.telemetry.copy(fontSize = 8.sp),
            color = ZonePulseColors.muted,
            maxLines = 1,
        )
    }
}

private fun recoilPath(
    width: Float,
    height: Float,
    rise: Double,
    drift: Double,
    spread: Double,
): Path = Path().apply {
    val steps = 10
    val driftDirection = if (drift < 0.0) -1f else 1f
    moveTo(width * 0.5f, height * 0.94f)
    for (step in 1..steps) {
        val progress = step / steps.toFloat()
        val wave = if (step % 2 == 0) 1f else -1f
        val x = width * 0.5f +
            driftDirection * (kotlin.math.abs(drift).toFloat() / 100f) * width * 0.34f * progress +
            wave * (spread.toFloat() / 100f) * width * 0.045f
        val y = height * 0.94f -
            (rise.toFloat() / 100f) * height * 0.78f * progress +
            cos(step.toFloat() * 1.15f) * (spread.toFloat() / 100f) * height * 0.035f
        lineTo(x, y)
    }
}
