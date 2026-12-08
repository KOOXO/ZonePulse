package com.zonepulse.app.ui.arsenal

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

enum class WeaponSilhouetteClass {
    AR,
    SMG,
    SNIPER,
    LMG,
    SHOTGUN,
    MARKSMAN,
    PISTOL,
    GENERIC,
}

fun resolveWeaponSilhouetteClass(weaponClass: String): WeaponSilhouetteClass {
    val clean = weaponClass.trim().uppercase()
    return when {
        (clean == "AR" || clean.contains("ASSAULT")) -> WeaponSilhouetteClass.AR
        (clean == "SMG" || clean.contains("SUBMACHINE")) -> WeaponSilhouetteClass.SMG
        clean.contains("SNIPER") -> WeaponSilhouetteClass.SNIPER
        (clean == "LMG" || clean.contains("MACHINE")) -> WeaponSilhouetteClass.LMG
        clean.contains("SHOTGUN") -> WeaponSilhouetteClass.SHOTGUN
        (clean.contains("MARKSMAN") || clean.contains("BATTLE")) -> WeaponSilhouetteClass.MARKSMAN
        (clean.contains("PISTOL") || clean.contains("HANDGUN")) -> WeaponSilhouetteClass.PISTOL
        else -> WeaponSilhouetteClass.GENERIC
    }
}

private data class BlueprintPoint(val x: Float, val y: Float)

private data class BlueprintSegment(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
)

private data class BlueprintAnchors(
    val muzzle: BlueprintPoint,
    val barrelStart: BlueprintPoint,
    val barrelEnd: BlueprintPoint,
    val optic: BlueprintPoint,
    val underbarrel: BlueprintPoint,
    val magazine: BlueprintPoint,
    val stock: BlueprintPoint,
    val rearGrip: BlueprintPoint,
    val laser: BlueprintPoint,
    val receiverHighlight: BlueprintSegment,
)

private data class WeaponBlueprintSpec(
    val bodyPolygon: List<BlueprintPoint>,
    val detailLines: List<BlueprintSegment> = emptyList(),
    val anchors: BlueprintAnchors,
)

private enum class BlueprintModuleCategory {
    BARREL,
    MUZZLE,
    OPTIC,
    UNDERBARREL,
    MAGAZINE,
    STOCK,
    LASER,
    APEX,
}

private data class BlueprintModuleVisual(
    val category: BlueprintModuleCategory,
    val polygons: List<List<BlueprintPoint>> = emptyList(),
    val segments: List<BlueprintSegment> = emptyList(),
    val anchorPoint: BlueprintPoint? = null,
    val laserBeam: BlueprintSegment? = null,
)

private fun blueprintForClass(silhouetteClass: WeaponSilhouetteClass): WeaponBlueprintSpec =
    when (silhouetteClass) {
        WeaponSilhouetteClass.AR -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(6f, 18f),
                BlueprintPoint(20f, 17f),
                BlueprintPoint(25f, 14f),
                BlueprintPoint(62f, 14f),
                BlueprintPoint(64f, 16f),
                BlueprintPoint(91f, 16f),
                BlueprintPoint(91f, 19f),
                BlueprintPoint(66f, 19f),
                BlueprintPoint(64f, 22f),
                BlueprintPoint(56f, 22f),
                BlueprintPoint(52f, 35f),
                BlueprintPoint(46f, 34f),
                BlueprintPoint(48f, 23f),
                BlueprintPoint(39f, 23f),
                BlueprintPoint(36f, 34f),
                BlueprintPoint(30f, 34f),
                BlueprintPoint(33f, 23f),
                BlueprintPoint(23f, 23f),
                BlueprintPoint(19f, 27f),
                BlueprintPoint(6f, 28f),
            ),
            detailLines = listOf(
                BlueprintSegment(27f, 17f, 60f, 17f),
                BlueprintSegment(68f, 17.5f, 89f, 17.5f),
                BlueprintSegment(40f, 23f, 45f, 26f),
                BlueprintSegment(28f, 12.5f, 31f, 14f),
                BlueprintSegment(58f, 12.5f, 60f, 14f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(91f, 17.5f),
                barrelStart = BlueprintPoint(64f, 17.5f),
                barrelEnd = BlueprintPoint(91f, 17.5f),
                optic = BlueprintPoint(42f, 14f),
                underbarrel = BlueprintPoint(72f, 19.2f),
                magazine = BlueprintPoint(49f, 23f),
                stock = BlueprintPoint(15f, 22.5f),
                rearGrip = BlueprintPoint(33f, 27.5f),
                laser = BlueprintPoint(77f, 16f),
                receiverHighlight = BlueprintSegment(25f, 15.5f, 61f, 15.5f),
            ),
        )

        WeaponSilhouetteClass.SMG -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(14f, 19f),
                BlueprintPoint(24f, 16f),
                BlueprintPoint(58f, 16f),
                BlueprintPoint(61f, 18f),
                BlueprintPoint(82f, 18f),
                BlueprintPoint(82f, 21f),
                BlueprintPoint(62f, 21f),
                BlueprintPoint(59f, 24f),
                BlueprintPoint(54f, 24f),
                BlueprintPoint(52f, 36f),
                BlueprintPoint(46f, 36f),
                BlueprintPoint(48f, 24f),
                BlueprintPoint(38f, 24f),
                BlueprintPoint(35f, 34f),
                BlueprintPoint(29f, 34f),
                BlueprintPoint(32f, 24f),
                BlueprintPoint(22f, 24f),
                BlueprintPoint(14f, 24f),
            ),
            detailLines = listOf(
                BlueprintSegment(27f, 19f, 56f, 19f),
                BlueprintSegment(64f, 19.5f, 80f, 19.5f),
                BlueprintSegment(27f, 14.5f, 29f, 16f),
                BlueprintSegment(55f, 14.5f, 57f, 16f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(82f, 19.5f),
                barrelStart = BlueprintPoint(61f, 19.5f),
                barrelEnd = BlueprintPoint(82f, 19.5f),
                optic = BlueprintPoint(40f, 16f),
                underbarrel = BlueprintPoint(66f, 21.2f),
                magazine = BlueprintPoint(49f, 24f),
                stock = BlueprintPoint(16f, 21.5f),
                rearGrip = BlueprintPoint(32f, 28f),
                laser = BlueprintPoint(68f, 18f),
                receiverHighlight = BlueprintSegment(25f, 17.5f, 57f, 17.5f),
            ),
        )

        WeaponSilhouetteClass.SNIPER -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(4f, 20f),
                BlueprintPoint(22f, 18f),
                BlueprintPoint(28f, 16f),
                BlueprintPoint(58f, 16f),
                BlueprintPoint(60f, 18f),
                BlueprintPoint(93f, 18f),
                BlueprintPoint(93f, 20.5f),
                BlueprintPoint(61f, 20.5f),
                BlueprintPoint(57f, 24f),
                BlueprintPoint(47f, 24f),
                BlueprintPoint(45f, 31f),
                BlueprintPoint(39f, 31f),
                BlueprintPoint(41f, 24f),
                BlueprintPoint(31f, 24f),
                BlueprintPoint(28f, 34f),
                BlueprintPoint(22f, 34f),
                BlueprintPoint(25f, 24f),
                BlueprintPoint(14f, 27f),
                BlueprintPoint(4f, 28f),
            ),
            detailLines = listOf(
                BlueprintSegment(30f, 19f, 57f, 19f),
                BlueprintSegment(72f, 20.5f, 77f, 29f),
                BlueprintSegment(72f, 20.5f, 68f, 29f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(93f, 19.25f),
                barrelStart = BlueprintPoint(60f, 19.25f),
                barrelEnd = BlueprintPoint(93f, 19.25f),
                optic = BlueprintPoint(43f, 16f),
                underbarrel = BlueprintPoint(68f, 20.8f),
                magazine = BlueprintPoint(42f, 24f),
                stock = BlueprintPoint(14f, 23f),
                rearGrip = BlueprintPoint(25f, 28f),
                laser = BlueprintPoint(75f, 18f),
                receiverHighlight = BlueprintSegment(29f, 17.2f, 57f, 17.2f),
            ),
        )

        WeaponSilhouetteClass.LMG -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(5f, 17f),
                BlueprintPoint(22f, 16f),
                BlueprintPoint(26f, 13f),
                BlueprintPoint(65f, 13f),
                BlueprintPoint(68f, 16f),
                BlueprintPoint(91f, 16f),
                BlueprintPoint(91f, 19.5f),
                BlueprintPoint(68f, 19.5f),
                BlueprintPoint(64f, 24f),
                BlueprintPoint(58f, 24f),
                BlueprintPoint(58f, 35f),
                BlueprintPoint(42f, 35f),
                BlueprintPoint(42f, 24f),
                BlueprintPoint(33f, 24f),
                BlueprintPoint(30f, 34f),
                BlueprintPoint(24f, 34f),
                BlueprintPoint(27f, 24f),
                BlueprintPoint(18f, 25f),
                BlueprintPoint(5f, 28f),
            ),
            detailLines = listOf(
                BlueprintSegment(43f, 28f, 57f, 28f),
                BlueprintSegment(74f, 19.5f, 79f, 28f),
                BlueprintSegment(29f, 17f, 62f, 17f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(91f, 17.75f),
                barrelStart = BlueprintPoint(68f, 17.75f),
                barrelEnd = BlueprintPoint(91f, 17.75f),
                optic = BlueprintPoint(45f, 13f),
                underbarrel = BlueprintPoint(74f, 19.8f),
                magazine = BlueprintPoint(50f, 24f),
                stock = BlueprintPoint(15f, 21.5f),
                rearGrip = BlueprintPoint(27f, 28f),
                laser = BlueprintPoint(77f, 16f),
                receiverHighlight = BlueprintSegment(27f, 14.8f, 64f, 14.8f),
            ),
        )

        WeaponSilhouetteClass.SHOTGUN -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(6f, 20f),
                BlueprintPoint(24f, 17f),
                BlueprintPoint(32f, 15f),
                BlueprintPoint(89f, 15f),
                BlueprintPoint(89f, 18.5f),
                BlueprintPoint(84f, 18.5f),
                BlueprintPoint(84f, 21f),
                BlueprintPoint(55f, 21f),
                BlueprintPoint(52f, 24f),
                BlueprintPoint(34f, 24f),
                BlueprintPoint(28f, 33f),
                BlueprintPoint(22f, 33f),
                BlueprintPoint(26f, 24f),
                BlueprintPoint(16f, 27f),
                BlueprintPoint(6f, 29f),
            ),
            detailLines = listOf(
                BlueprintSegment(57f, 18f, 82f, 18f),
                BlueprintSegment(35f, 18f, 54f, 18f),
                BlueprintSegment(58f, 21f, 75f, 21f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(89f, 16.75f),
                barrelStart = BlueprintPoint(58f, 16.75f),
                barrelEnd = BlueprintPoint(89f, 16.75f),
                optic = BlueprintPoint(44f, 15f),
                underbarrel = BlueprintPoint(68f, 21f),
                magazine = BlueprintPoint(43f, 24f),
                stock = BlueprintPoint(16f, 23f),
                rearGrip = BlueprintPoint(26f, 28f),
                laser = BlueprintPoint(74f, 15f),
                receiverHighlight = BlueprintSegment(34f, 16.5f, 55f, 16.5f),
            ),
        )

        WeaponSilhouetteClass.MARKSMAN -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(6f, 20f),
                BlueprintPoint(24f, 17f),
                BlueprintPoint(29f, 15f),
                BlueprintPoint(62f, 15f),
                BlueprintPoint(64f, 17f),
                BlueprintPoint(91f, 17f),
                BlueprintPoint(91f, 19.5f),
                BlueprintPoint(65f, 19.5f),
                BlueprintPoint(61f, 23f),
                BlueprintPoint(51f, 23f),
                BlueprintPoint(49f, 32f),
                BlueprintPoint(43f, 32f),
                BlueprintPoint(45f, 23f),
                BlueprintPoint(34f, 23f),
                BlueprintPoint(31f, 33f),
                BlueprintPoint(25f, 33f),
                BlueprintPoint(28f, 23f),
                BlueprintPoint(16f, 26f),
                BlueprintPoint(6f, 28f),
            ),
            detailLines = listOf(
                BlueprintSegment(29f, 18.5f, 59f, 18.5f),
                BlueprintSegment(32f, 13.5f, 34f, 15f),
                BlueprintSegment(59f, 13.5f, 61f, 15f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(91f, 18.25f),
                barrelStart = BlueprintPoint(64f, 18.25f),
                barrelEnd = BlueprintPoint(91f, 18.25f),
                optic = BlueprintPoint(44f, 15f),
                underbarrel = BlueprintPoint(72f, 19.8f),
                magazine = BlueprintPoint(46f, 23f),
                stock = BlueprintPoint(15f, 22.5f),
                rearGrip = BlueprintPoint(28f, 27.5f),
                laser = BlueprintPoint(76f, 17f),
                receiverHighlight = BlueprintSegment(30f, 16.5f, 61f, 16.5f),
            ),
        )

        WeaponSilhouetteClass.PISTOL -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(24f, 14f),
                BlueprintPoint(74f, 14f),
                BlueprintPoint(74f, 21f),
                BlueprintPoint(52f, 21f),
                BlueprintPoint(49f, 27f),
                BlueprintPoint(39f, 27f),
                BlueprintPoint(35f, 38f),
                BlueprintPoint(24f, 38f),
                BlueprintPoint(29f, 23f),
                BlueprintPoint(22f, 21f),
                BlueprintPoint(24f, 14f),
            ),
            detailLines = listOf(
                BlueprintSegment(27f, 17.5f, 70f, 17.5f),
                BlueprintSegment(42f, 22f, 47f, 26f),
                BlueprintSegment(27f, 12.5f, 30f, 14f),
                BlueprintSegment(69f, 12.5f, 72f, 14f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(74f, 17.5f),
                barrelStart = BlueprintPoint(58f, 17.5f),
                barrelEnd = BlueprintPoint(74f, 17.5f),
                optic = BlueprintPoint(36f, 14f),
                underbarrel = BlueprintPoint(62f, 21f),
                magazine = BlueprintPoint(30f, 37f),
                stock = BlueprintPoint(23f, 21f),
                rearGrip = BlueprintPoint(30f, 29f),
                laser = BlueprintPoint(64f, 21f),
                receiverHighlight = BlueprintSegment(27f, 15.8f, 70f, 15.8f),
            ),
        )

        WeaponSilhouetteClass.GENERIC -> WeaponBlueprintSpec(
            bodyPolygon = listOf(
                BlueprintPoint(10f, 18f),
                BlueprintPoint(26f, 15f),
                BlueprintPoint(64f, 15f),
                BlueprintPoint(66f, 17f),
                BlueprintPoint(88f, 17f),
                BlueprintPoint(88f, 20f),
                BlueprintPoint(64f, 20f),
                BlueprintPoint(60f, 24f),
                BlueprintPoint(52f, 24f),
                BlueprintPoint(49f, 34f),
                BlueprintPoint(43f, 34f),
                BlueprintPoint(45f, 24f),
                BlueprintPoint(34f, 24f),
                BlueprintPoint(31f, 34f),
                BlueprintPoint(25f, 34f),
                BlueprintPoint(28f, 24f),
                BlueprintPoint(18f, 26f),
                BlueprintPoint(10f, 27f),
            ),
            detailLines = listOf(
                BlueprintSegment(28f, 18.5f, 60f, 18.5f),
            ),
            anchors = BlueprintAnchors(
                muzzle = BlueprintPoint(88f, 18.5f),
                barrelStart = BlueprintPoint(66f, 18.5f),
                barrelEnd = BlueprintPoint(88f, 18.5f),
                optic = BlueprintPoint(44f, 15f),
                underbarrel = BlueprintPoint(72f, 20.2f),
                magazine = BlueprintPoint(47f, 24f),
                stock = BlueprintPoint(17f, 22f),
                rearGrip = BlueprintPoint(29f, 28f),
                laser = BlueprintPoint(75f, 17f),
                receiverHighlight = BlueprintSegment(27f, 16.5f, 62f, 16.5f),
            ),
        )
    }

private fun buildModuleVisuals(
    blueprint: WeaponBlueprintSpec,
    attachments: WeaponBlueprintAttachments,
): List<BlueprintModuleVisual> {
    val a = blueprint.anchors
    val visuals = mutableListOf<BlueprintModuleVisual>()

    val barrelExtension = if (attachments.hasLongBarrel) 3.5f else 0f
    val extendedBarrelEndX = (a.barrelEnd.x + barrelExtension).coerceAtMost(95f)
    val muzzleX = (a.muzzle.x + barrelExtension).coerceAtMost(95f)
    val muzzleY = a.muzzle.y

    if (attachments.hasLongBarrel) {
        val startX = a.barrelStart.x
        val y = a.barrelStart.y
        visuals += BlueprintModuleVisual(
            category = BlueprintModuleCategory.BARREL,
            polygons = listOf(
                listOf(
                    BlueprintPoint(startX, y - 2.3f),
                    BlueprintPoint(extendedBarrelEndX, y - 2.0f),
                    BlueprintPoint(extendedBarrelEndX, y + 2.0f),
                    BlueprintPoint(startX, y + 2.3f),
                ),
            ),
            segments = listOf(
                BlueprintSegment(startX + 3f, y - 1.5f, startX + 3f, y + 1.5f),
                BlueprintSegment(startX + 7f, y - 1.5f, startX + 7f, y + 1.5f),
                BlueprintSegment(startX + 11f, y - 1.5f, startX + 11f, y + 1.5f),
            ),
            anchorPoint = a.barrelStart,
        )
    }

    when (attachments.muzzleStyle) {
        MuzzleAttachmentStyle.SUPPRESSOR -> {
            val endX = (muzzleX + 9.0f).coerceAtMost(103.5f)
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.MUZZLE,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(muzzleX, muzzleY - 2.2f),
                        BlueprintPoint(endX, muzzleY - 2.2f),
                        BlueprintPoint(endX, muzzleY + 2.2f),
                        BlueprintPoint(muzzleX, muzzleY + 2.2f),
                    ),
                ),
                segments = listOf(
                    BlueprintSegment(muzzleX + 2.5f, muzzleY - 1.8f, muzzleX + 2.5f, muzzleY + 1.8f),
                    BlueprintSegment(muzzleX + 5.5f, muzzleY - 1.8f, muzzleX + 5.5f, muzzleY + 1.8f),
                ),
                anchorPoint = BlueprintPoint(muzzleX, muzzleY),
            )
        }

        MuzzleAttachmentStyle.COMPENSATOR -> {
            val endX = (muzzleX + 5.2f).coerceAtMost(102f)
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.MUZZLE,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(muzzleX, muzzleY - 2.0f),
                        BlueprintPoint(endX, muzzleY - 2.7f),
                        BlueprintPoint(endX + 0.6f, muzzleY + 2.5f),
                        BlueprintPoint(muzzleX, muzzleY + 2.0f),
                    ),
                ),
                segments = listOf(
                    BlueprintSegment(muzzleX + 1.8f, muzzleY - 2.2f, muzzleX + 1.8f, muzzleY + 1.5f),
                    BlueprintSegment(muzzleX + 3.6f, muzzleY - 2.4f, muzzleX + 3.6f, muzzleY + 1.5f),
                ),
                anchorPoint = BlueprintPoint(muzzleX, muzzleY),
            )
        }

        MuzzleAttachmentStyle.NONE -> Unit
    }

    when (attachments.opticStyle) {
        OpticAttachmentStyle.RED_DOT -> {
            val ox = a.optic.x
            val oy = a.optic.y
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.OPTIC,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(ox - 5f, oy),
                        BlueprintPoint(ox - 4f, oy - 4.4f),
                        BlueprintPoint(ox + 4.5f, oy - 4.4f),
                        BlueprintPoint(ox + 5.5f, oy),
                    ),
                ),
                segments = listOf(
                    BlueprintSegment(ox - 1f, oy - 2.2f, ox + 1f, oy - 2.2f),
                ),
                anchorPoint = a.optic,
            )
        }

        OpticAttachmentStyle.SCOPE -> {
            val ox = a.optic.x
            val oy = a.optic.y
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.OPTIC,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(ox - 11.5f, oy - 4.0f),
                        BlueprintPoint(ox - 6.5f, oy - 5.4f),
                        BlueprintPoint(ox + 7.5f, oy - 5.4f),
                        BlueprintPoint(ox + 12.5f, oy - 6.8f),
                        BlueprintPoint(ox + 12.5f, oy - 1.4f),
                        BlueprintPoint(ox + 7.5f, oy - 2.4f),
                        BlueprintPoint(ox - 6.5f, oy - 2.4f),
                        BlueprintPoint(ox - 11.5f, oy - 1.6f),
                    ),
                ),
                segments = listOf(
                    BlueprintSegment(ox - 5f, oy - 2.4f, ox - 5f, oy),
                    BlueprintSegment(ox + 6f, oy - 2.4f, ox + 6f, oy),
                ),
                anchorPoint = a.optic,
            )
        }

        OpticAttachmentStyle.NONE -> Unit
    }

    when (attachments.underbarrelStyle) {
        UnderbarrelAttachmentStyle.VERTICAL_GRIP -> {
            val ux = a.underbarrel.x
            val uy = a.underbarrel.y
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.UNDERBARREL,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(ux - 2.3f, uy),
                        BlueprintPoint(ux + 2.3f, uy),
                        BlueprintPoint(ux + 1.8f, uy + 8.5f),
                        BlueprintPoint(ux - 2.6f, uy + 8.5f),
                    ),
                ),
                segments = listOf(
                    BlueprintSegment(ux - 1.5f, uy + 3f, ux + 1.5f, uy + 3f),
                    BlueprintSegment(ux - 1.5f, uy + 6f, ux + 1.5f, uy + 6f),
                ),
                anchorPoint = a.underbarrel,
            )
        }

        UnderbarrelAttachmentStyle.ANGLED_GRIP -> {
            val ux = a.underbarrel.x
            val uy = a.underbarrel.y
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.UNDERBARREL,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(ux - 3.2f, uy),
                        BlueprintPoint(ux + 4.2f, uy),
                        BlueprintPoint(ux + 1.5f, uy + 5.5f),
                        BlueprintPoint(ux - 5.2f, uy + 5.5f),
                    ),
                ),
                anchorPoint = a.underbarrel,
            )
        }

        UnderbarrelAttachmentStyle.NONE -> Unit
    }

    when (attachments.magazineStyle) {
        MagazineAttachmentStyle.EXTENDED -> {
            val mx = a.magazine.x
            val my = a.magazine.y
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.MAGAZINE,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(mx - 3.0f, my),
                        BlueprintPoint(mx + 3.0f, my),
                        BlueprintPoint(mx + 0.3f, my + 14.5f),
                        BlueprintPoint(mx - 5.5f, my + 13.8f),
                    ),
                ),
                segments = listOf(
                    BlueprintSegment(mx - 2.2f, my + 10.5f, mx + 1.5f, my + 10.8f),
                ),
                anchorPoint = a.magazine,
            )
        }

        MagazineAttachmentStyle.DRUM -> {
            val mx = a.magazine.x
            val my = a.magazine.y
            visuals += BlueprintModuleVisual(
                category = BlueprintModuleCategory.MAGAZINE,
                polygons = listOf(
                    listOf(
                        BlueprintPoint(mx - 2.5f, my),
                        BlueprintPoint(mx + 2.5f, my),
                        BlueprintPoint(mx + 6.5f, my + 4.5f),
                        BlueprintPoint(mx + 6.5f, my + 11.5f),
                        BlueprintPoint(mx + 2.5f, my + 15.0f),
                        BlueprintPoint(mx - 3.5f, my + 15.0f),
                        BlueprintPoint(mx - 7.0f, my + 11.5f),
                        BlueprintPoint(mx - 7.0f, my + 4.5f),
                    ),
                ),
                segments = listOf(
                    BlueprintSegment(mx - 3.5f, my + 8.0f, mx + 3.0f, my + 8.0f),
                    BlueprintSegment(mx - 0.2f, my + 5.0f, mx - 0.2f, my + 11.0f),
                ),
                anchorPoint = a.magazine,
            )
        }

        MagazineAttachmentStyle.STANDARD -> Unit
    }

    if (attachments.hasCustomStock) {
        val sx = a.stock.x
        val sy = a.stock.y
        visuals += BlueprintModuleVisual(
            category = BlueprintModuleCategory.STOCK,
            polygons = listOf(
                listOf(
                    BlueprintPoint(sx - 8.5f, sy - 4.2f),
                    BlueprintPoint(sx + 4.5f, sy - 3.6f),
                    BlueprintPoint(sx + 4.5f, sy + 4.0f),
                    BlueprintPoint(sx - 8.5f, sy + 4.8f),
                ),
            ),
            segments = listOf(
                BlueprintSegment(sx - 5.5f, sy - 1.5f, sx + 1.5f, sy - 1.5f),
                BlueprintSegment(sx - 5.5f, sy + 1.8f, sx + 1.5f, sy + 1.8f),
            ),
            anchorPoint = a.stock,
        )
    }

    if (attachments.hasLaser) {
        val lx = a.laser.x
        val ly = a.laser.y
        visuals += BlueprintModuleVisual(
            category = BlueprintModuleCategory.LASER,
            polygons = listOf(
                listOf(
                    BlueprintPoint(lx - 4.0f, ly - 2.3f),
                    BlueprintPoint(lx + 4.0f, ly - 2.3f),
                    BlueprintPoint(lx + 4.0f, ly + 0.4f),
                    BlueprintPoint(lx - 4.0f, ly + 0.4f),
                ),
            ),
            anchorPoint = a.laser,
            laserBeam = BlueprintSegment(lx + 4.0f, ly - 1.0f, 104f, ly - 1.0f),
        )
    }

    if (attachments.hasApexConversion) {
        val rh = a.receiverHighlight
        val midX = (rh.x1 + rh.x2) * 0.5f
        visuals += BlueprintModuleVisual(
            category = BlueprintModuleCategory.APEX,
            segments = listOf(
                rh,
                BlueprintSegment(rh.x1 + 3f, rh.y1 + 3f, rh.x2 - 3f, rh.y2 + 3f),
                BlueprintSegment(midX - 5f, rh.y1, midX - 2f, rh.y1 + 3f),
                BlueprintSegment(midX + 2f, rh.y1, midX + 5f, rh.y1 + 3f),
            ),
            anchorPoint = BlueprintPoint(midX, rh.y1 + 1.5f),
        )
    }

    return visuals
}

@Composable
fun WeaponClassSilhouette(
    weaponClass: String,
    modifier: Modifier = Modifier,
    accentColor: Color = ZonePulseColors.amber,
    showGrid: Boolean = true,
    showBlueprintFrame: Boolean = true,
    blueprintAttachments: WeaponBlueprintAttachments = WeaponBlueprintAttachments(),
    mirrored: Boolean = false,
) {
    val silhouetteClass = remember(weaponClass) { resolveWeaponSilhouetteClass(weaponClass) }
    val blueprint = remember(silhouetteClass) { blueprintForClass(silhouetteClass) }
    val moduleVisuals = remember(blueprint, blueprintAttachments) {
        buildModuleVisuals(blueprint, blueprintAttachments)
    }

    val barrelReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.hasLongBarrel) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "blueprintBarrelReveal",
    )
    val muzzleReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.muzzleStyle != MuzzleAttachmentStyle.NONE) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "blueprintMuzzleReveal",
    )
    val opticReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.opticStyle != OpticAttachmentStyle.NONE) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "blueprintOpticReveal",
    )
    val underbarrelReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.underbarrelStyle != UnderbarrelAttachmentStyle.NONE) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "blueprintUnderbarrelReveal",
    )
    val magazineReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.magazineStyle != MagazineAttachmentStyle.STANDARD) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "blueprintMagazineReveal",
    )
    val stockReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.hasCustomStock) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "blueprintStockReveal",
    )
    val laserReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.hasLaser) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "blueprintLaserReveal",
    )
    val apexReveal by animateFloatAsState(
        targetValue = if (blueprintAttachments.hasApexConversion) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "blueprintApexReveal",
    )

    val moduleAccentColor = if (blueprintAttachments.hasApexConversion) {
        TacticalPalette.apexGold
    } else {
        TacticalPalette.tacticalGreen
    }

    val containerModifier = if (showBlueprintFrame) {
        modifier
            .clip(TacticalShapes.innerTile)
            .background(ZonePulseColors.surface.copy(alpha = 0.72f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), TacticalShapes.innerTile)
    } else {
        modifier
    }

    Box(modifier = containerModifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            if (showGrid) {
                val gridColor = TacticalPalette.gridLine.copy(alpha = 0.45f)
                val stepX = w / 4f
                val stepY = h / 3f
                for (i in 1..3) {
                    drawLine(
                        color = gridColor,
                        start = Offset(stepX * i, 0f),
                        end = Offset(stepX * i, h),
                        strokeWidth = 1f,
                    )
                }
                for (j in 1..2) {
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, stepY * j),
                        end = Offset(w, stepY * j),
                        strokeWidth = 1f,
                    )
                }
            }

            if (showBlueprintFrame) {
                val b = (minOf(w, h) * 0.2f).coerceIn(4.dp.toPx(), 10.dp.toPx())
                val bracketColor = accentColor.copy(alpha = 0.8f)
                drawLine(bracketColor, Offset(1f, 1f), Offset(b, 1f), strokeWidth = 1.5f)
                drawLine(bracketColor, Offset(1f, 1f), Offset(1f, b), strokeWidth = 1.5f)
                drawLine(bracketColor, Offset(w - b, h - 1f), Offset(w - 1f, h - 1f), strokeWidth = 1.5f)
                drawLine(bracketColor, Offset(w - 1f, h - b), Offset(w - 1f, h - 1f), strokeWidth = 1.5f)
            }

            val padX = w * 0.08f
            val padY = h * 0.12f
            val drawW = (w - padX * 2f).coerceAtLeast(1f)
            val drawH = (h - padY * 2f).coerceAtLeast(1f)

            fun mapX(nx: Float): Float {
                val effectiveNx = if (mirrored) (100f - nx) else nx
                return padX + (effectiveNx / 100f) * drawW
            }
            fun mapY(ny: Float): Float = padY + (ny / 44f) * drawH

            fun buildComposePath(points: List<BlueprintPoint>): Path = Path().apply {
                points.forEachIndexed { idx, p ->
                    val px = mapX(p.x)
                    val py = mapY(p.y)
                    if (idx == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }

            val strokeWidthPx = (minOf(w, h) * 0.045f).coerceIn(1.2.dp.toPx(), 2.4.dp.toPx())
            val strokeStyle = Stroke(
                width = strokeWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )

            // Base weapon receiver & frame
            val bodyPath = buildComposePath(blueprint.bodyPolygon)
            val bodyFillAlpha = if (blueprintAttachments.hasApexConversion) 0.24f else 0.16f
            drawPath(path = bodyPath, color = accentColor.copy(alpha = bodyFillAlpha), style = Fill)
            drawPath(path = bodyPath, color = accentColor, style = strokeStyle)

            blueprint.detailLines.forEach { seg ->
                drawLine(
                    color = accentColor.copy(alpha = 0.68f),
                    start = Offset(mapX(seg.x1), mapY(seg.y1)),
                    end = Offset(mapX(seg.x2), mapY(seg.y2)),
                    strokeWidth = (strokeWidthPx * 0.7f).coerceAtLeast(1f),
                    cap = StrokeCap.Round,
                )
            }

            // Modular dynamic attachment overlays
            moduleVisuals.forEach { module ->
                val reveal = when (module.category) {
                    BlueprintModuleCategory.BARREL -> barrelReveal
                    BlueprintModuleCategory.MUZZLE -> muzzleReveal
                    BlueprintModuleCategory.OPTIC -> opticReveal
                    BlueprintModuleCategory.UNDERBARREL -> underbarrelReveal
                    BlueprintModuleCategory.MAGAZINE -> magazineReveal
                    BlueprintModuleCategory.STOCK -> stockReveal
                    BlueprintModuleCategory.LASER -> laserReveal
                    BlueprintModuleCategory.APEX -> apexReveal
                }.coerceIn(0f, 1f)

                if (reveal <= 0.01f) return@forEach

                val modColor = if (module.category == BlueprintModuleCategory.APEX) {
                    TacticalPalette.apexGold
                } else {
                    moduleAccentColor
                }
                val modStroke = Stroke(
                    width = (strokeWidthPx * 0.95f).coerceAtLeast(1.1f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                )

                // Laser beam extending forward
                module.laserBeam?.let { beam ->
                    val beamStart = Offset(mapX(beam.x1), mapY(beam.y1))
                    val beamEnd = Offset(mapX(beam.x2), mapY(beam.y2))
                    drawLine(
                        color = modColor.copy(alpha = 0.22f * reveal),
                        start = beamStart,
                        end = beamEnd,
                        strokeWidth = (strokeWidthPx * 1.8f).coerceAtLeast(2.2f),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = modColor.copy(alpha = 0.72f * reveal),
                        start = beamStart,
                        end = beamEnd,
                        strokeWidth = (strokeWidthPx * 0.55f).coerceAtLeast(1f),
                        cap = StrokeCap.Round,
                    )
                }

                module.polygons.forEach { poly ->
                    val modPath = buildComposePath(poly)
                    drawPath(path = modPath, color = modColor.copy(alpha = 0.28f * reveal), style = Fill)
                    drawPath(path = modPath, color = modColor.copy(alpha = 0.95f * reveal), style = modStroke)
                }

                module.segments.forEach { seg ->
                    drawLine(
                        color = modColor.copy(alpha = 0.88f * reveal),
                        start = Offset(mapX(seg.x1), mapY(seg.y1)),
                        end = Offset(mapX(seg.x2), mapY(seg.y2)),
                        strokeWidth = (strokeWidthPx * 0.65f).coerceAtLeast(1f),
                        cap = StrokeCap.Round,
                    )
                }

                // Glowing HUD anchor dot at equipped slot
                if (showBlueprintFrame) {
                    module.anchorPoint?.let { anchor ->
                        val center = Offset(mapX(anchor.x), mapY(anchor.y))
                        val outerRadius = (minOf(w, h) * 0.045f).coerceIn(2.dp.toPx(), 4.5.dp.toPx())
                        val innerRadius = (outerRadius * 0.48f).coerceAtLeast(1.2.dp.toPx())
                        drawCircle(
                            color = modColor.copy(alpha = 0.34f * reveal),
                            radius = outerRadius,
                            center = center,
                        )
                        drawCircle(
                            color = modColor.copy(alpha = reveal),
                            radius = innerRadius,
                            center = center,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive 2.5D hologram wrapper around [WeaponClassSilhouette]:
 * - Continuous smooth idle float & gentle spatial tilt
 * - Finger drag gesture tilts/rotates the weapon in 2.5D space and springs back softly on release
 * - Lightweight tactical perspective depth grid + slow sweeping Cyan scan line
 */
@Composable
fun InteractiveHologramWeaponBlueprint(
    weaponClass: String,
    modifier: Modifier = Modifier,
    accentColor: Color = BrandColors.primary,
    blueprintAttachments: WeaponBlueprintAttachments = WeaponBlueprintAttachments(),
    hudBadgeLabel: String = "2.5D HOLO · DRAG",
    mirrored: Boolean = false,
    silhouettePadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    showHudBadge: Boolean = true,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "WeaponHologramIdle")
    val idlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "WeaponHologramPhase",
    )
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "WeaponHologramScanLine",
    )

    val idleRotY = sin(idlePhase.toDouble()).toFloat() * 8.5f
    val idleRotX = cos((idlePhase * 0.85f).toDouble()).toFloat() * 3.8f
    val idleFloatDp = sin((idlePhase * 1.15f).toDouble()).toFloat() * 2.5f

    val dragRotY = remember { Animatable(0f) }
    val dragRotX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .clip(TacticalShapes.innerTile)
            .background(ZonePulseColors.surface.copy(alpha = 0.86f))
            .border(1.dp, accentColor.copy(alpha = 0.42f), TacticalShapes.innerTile)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val nextY = (dragRotY.value + dragAmount.x * 0.16f).coerceIn(-34f, 34f)
                        val nextX = (dragRotX.value - dragAmount.y * 0.16f).coerceIn(-22f, 22f)
                        scope.launch {
                            dragRotY.snapTo(nextY)
                            dragRotX.snapTo(nextX)
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            dragRotY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow,
                                ),
                            )
                        }
                        scope.launch {
                            dragRotX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow,
                                ),
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragRotY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow,
                                ),
                            )
                        }
                        scope.launch {
                            dragRotX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow,
                                ),
                            )
                        }
                    },
                )
            },
    ) {
        // Background tactical depth grid + sweeping Cyan scan line
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Radial hologram glow behind weapon
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrandColors.primary.copy(alpha = 0.14f),
                        accentColor.copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = maxOf(w, h) * 0.65f,
                ),
            )

            // Subtle tactical depth grid (perspective horizon lines + matrix)
            val gridColor = BrandColors.primary.copy(alpha = 0.14f)
            val depthColor = BrandColors.primary.copy(alpha = 0.10f)
            val cols = 6
            val rows = 4
            for (c in 1 until cols) {
                val x = w * (c.toFloat() / cols)
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            }
            for (r in 1 until rows) {
                val y = h * (r.toFloat() / rows)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            // Perspective depth rays converging subtly toward center
            val center = Offset(w * 0.5f, h * 0.52f)
            listOf(
                Offset(0f, 0f),
                Offset(w, 0f),
                Offset(0f, h),
                Offset(w, h),
            ).forEach { corner ->
                drawLine(
                    color = depthColor,
                    start = corner,
                    end = Offset(
                        corner.x + (center.x - corner.x) * 0.28f,
                        corner.y + (center.y - corner.y) * 0.28f,
                    ),
                    strokeWidth = 1.2f,
                )
            }

            // Sweeping Cyan scan line + soft hologram trail
            val scanX = w * scanProgress
            val trailWidth = (w * 0.14f).coerceAtLeast(18.dp.toPx())
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        BrandColors.primary.copy(alpha = 0.22f),
                    ),
                    startX = scanX - trailWidth,
                    endX = scanX,
                ),
                topLeft = Offset(scanX - trailWidth, 0f),
                size = Size(trailWidth, h),
            )
            drawLine(
                color = BrandColors.primary.copy(alpha = 0.72f),
                start = Offset(scanX, 0f),
                end = Offset(scanX, h),
                strokeWidth = 1.6.dp.toPx(),
            )

            // HUD frame corner brackets
            val b = 9.dp.toPx()
            val bracketColor = accentColor.copy(alpha = 0.85f)
            drawLine(bracketColor, Offset(1f, 1f), Offset(b, 1f), strokeWidth = 1.6f)
            drawLine(bracketColor, Offset(1f, 1f), Offset(1f, b), strokeWidth = 1.6f)
            drawLine(bracketColor, Offset(w - b, 1f), Offset(w - 1f, 1f), strokeWidth = 1.6f)
            drawLine(bracketColor, Offset(w - 1f, 1f), Offset(w - 1f, b), strokeWidth = 1.6f)
            drawLine(bracketColor, Offset(1f, h - 1f), Offset(b, h - 1f), strokeWidth = 1.6f)
            drawLine(bracketColor, Offset(1f, h - b), Offset(1f, h - 1f), strokeWidth = 1.6f)
            drawLine(bracketColor, Offset(w - b, h - 1f), Offset(w - 1f, h - 1f), strokeWidth = 1.6f)
            drawLine(bracketColor, Offset(w - 1f, h - b), Offset(w - 1f, h - 1f), strokeWidth = 1.6f)
        }

        // Depth echo layer for 2.5D parallax feel
        WeaponClassSilhouette(
            weaponClass = weaponClass,
            accentColor = BrandColors.primary.copy(alpha = 0.24f),
            showGrid = false,
            showBlueprintFrame = false,
            blueprintAttachments = blueprintAttachments,
            mirrored = mirrored,
            modifier = Modifier
                .fillMaxSize()
                .padding(silhouettePadding)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    rotationY = (idleRotY + dragRotY.value) * 0.75f
                    rotationX = (idleRotX + dragRotX.value) * 0.75f
                    translationY = idleFloatDp.dp.toPx() + 4.dp.toPx()
                    translationX = -((idleRotY + dragRotY.value) * 0.35f)
                },
        )

        // Primary crisp 2.5D hologram weapon blueprint
        WeaponClassSilhouette(
            weaponClass = weaponClass,
            accentColor = accentColor,
            showGrid = false,
            showBlueprintFrame = false,
            blueprintAttachments = blueprintAttachments,
            mirrored = mirrored,
            modifier = Modifier
                .fillMaxSize()
                .padding(silhouettePadding)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    rotationY = idleRotY + dragRotY.value
                    rotationX = idleRotX + dragRotX.value
                    translationY = idleFloatDp.dp.toPx()
                },
        )

        if (showHudBadge && hudBadgeLabel.isNotBlank()) {
            Text(
                text = hudBadgeLabel,
                style = TacticalType.kicker.copy(fontSize = 8.5.sp),
                color = BrandColors.primary.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            )
        }
    }
}

internal fun gunsmithAnchorNormalized(
    weaponClass: String,
    slotId: String,
    hasLongBarrel: Boolean = false,
    mirrored: Boolean = true,
): Offset {
    val spec = blueprintForClass(resolveWeaponSilhouetteClass(weaponClass))
    val a = spec.anchors
    val rawPoint = when (slotId.trim().uppercase()) {
        "MUZZLE" -> BlueprintPoint(
            x = (a.muzzle.x + if (hasLongBarrel) 3.5f else 0f).coerceAtMost(95f),
            y = a.muzzle.y,
        )
        "BARREL" -> BlueprintPoint(
            x = (a.barrelStart.x + a.barrelEnd.x) * 0.5f,
            y = a.barrelStart.y - 1.5f,
        )
        "OPTIC" -> a.optic
        "UNDERBARREL" -> a.underbarrel
        "MAGAZINE" -> BlueprintPoint(a.magazine.x, a.magazine.y + 4.5f)
        "STOCK" -> BlueprintPoint(a.stock.x, a.stock.y - 1.8f)
        "REAR_GRIP" -> a.rearGrip
        "LASER" -> a.laser
        else -> BlueprintPoint(50f, 22f)
    }
    val effectiveNx = if (mirrored) (100f - rawPoint.x) else rawPoint.x
    val fx = (0.08f + (effectiveNx / 100f) * 0.84f).coerceIn(0f, 1f)
    val fy = (0.12f + (rawPoint.y / 44f) * 0.76f).coerceIn(0f, 1f)
    return Offset(fx, fy)
}

fun drawWeaponSilhouetteOnNativeCanvas(
    canvas: Canvas,
    weaponClass: String,
    bounds: RectF,
    accentColor: Int,
    showGrid: Boolean = true,
    blueprintAttachments: WeaponBlueprintAttachments = WeaponBlueprintAttachments(),
) {
    val silhouetteClass = resolveWeaponSilhouetteClass(weaponClass)
    val blueprint = blueprintForClass(silhouetteClass)
    val moduleVisuals = buildModuleVisuals(blueprint, blueprintAttachments)
    val w = bounds.width()
    val h = bounds.height()
    if (w <= 0f || h <= 0f) return

    // Blueprint frame background
    val bgPaint = Paint().apply {
        color = android.graphics.Color.argb(185, 14, 20, 27)
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    canvas.drawRoundRect(bounds, 12f, 12f, bgPaint)

    if (showGrid) {
        val gridPaint = Paint().apply {
            color = android.graphics.Color.argb(65, 148, 163, 184)
            strokeWidth = 1.5f
        }
        for (i in 1..4) {
            val gx = bounds.left + (w / 5f) * i
            canvas.drawLine(gx, bounds.top, gx, bounds.bottom, gridPaint)
        }
        for (j in 1..2) {
            val gy = bounds.top + (h / 3f) * j
            canvas.drawLine(bounds.left, gy, bounds.right, gy, gridPaint)
        }
    }

    val framePaint = Paint().apply {
        color = android.graphics.Color.argb(
            110,
            android.graphics.Color.red(accentColor),
            android.graphics.Color.green(accentColor),
            android.graphics.Color.blue(accentColor),
        )
        style = Paint.Style.STROKE
        strokeWidth = 2f
        isAntiAlias = true
    }
    canvas.drawRoundRect(bounds, 12f, 12f, framePaint)

    val padX = w * 0.09f
    val padY = h * 0.14f
    val drawW = (w - padX * 2f).coerceAtLeast(1f)
    val drawH = (h - padY * 2f).coerceAtLeast(1f)

    fun mapX(nx: Float): Float = bounds.left + padX + (nx / 100f) * drawW
    fun mapY(ny: Float): Float = bounds.top + padY + (ny / 44f) * drawH

    fun buildNativePath(points: List<BlueprintPoint>): android.graphics.Path = android.graphics.Path().apply {
        points.forEachIndexed { idx, p ->
            val px = mapX(p.x)
            val py = mapY(p.y)
            if (idx == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }

    val fillPaint = Paint().apply {
        color = android.graphics.Color.argb(
            if (blueprintAttachments.hasApexConversion) 62 else 44,
            android.graphics.Color.red(accentColor),
            android.graphics.Color.green(accentColor),
            android.graphics.Color.blue(accentColor),
        )
        style = Paint.Style.FILL
        isAntiAlias = true
    }
    val strokePaint = Paint().apply {
        color = accentColor
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
    }
    val detailPaint = Paint().apply {
        color = android.graphics.Color.argb(
            180,
            android.graphics.Color.red(accentColor),
            android.graphics.Color.green(accentColor),
            android.graphics.Color.blue(accentColor),
        )
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        strokeCap = Paint.Cap.ROUND
        isAntiAlias = true
    }

    val bodyPath = buildNativePath(blueprint.bodyPolygon)
    canvas.drawPath(bodyPath, fillPaint)
    canvas.drawPath(bodyPath, strokePaint)

    blueprint.detailLines.forEach { seg ->
        canvas.drawLine(
            mapX(seg.x1),
            mapY(seg.y1),
            mapX(seg.x2),
            mapY(seg.y2),
            detailPaint,
        )
    }

    // Modular attachment overlays
    val standardModColor = android.graphics.Color.parseColor("#00FF66")
    val apexModColor = android.graphics.Color.parseColor("#FBBF24")
    val baseModuleColor = if (blueprintAttachments.hasApexConversion) apexModColor else standardModColor

    moduleVisuals.forEach { module ->
        val modColor = if (module.category == BlueprintModuleCategory.APEX) apexModColor else baseModuleColor
        val r = android.graphics.Color.red(modColor)
        val g = android.graphics.Color.green(modColor)
        val b = android.graphics.Color.blue(modColor)

        val modFill = Paint().apply {
            color = android.graphics.Color.argb(72, r, g, b)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val modStroke = Paint().apply {
            color = modColor
            style = Paint.Style.STROKE
            strokeWidth = 3.2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
        }
        val modDetail = Paint().apply {
            color = android.graphics.Color.argb(220, r, g, b)
            style = Paint.Style.STROKE
            strokeWidth = 2.0f
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
        }

        module.laserBeam?.let { beam ->
            val glowBeam = Paint().apply {
                color = android.graphics.Color.argb(58, r, g, b)
                strokeWidth = 5.5f
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            val coreBeam = Paint().apply {
                color = android.graphics.Color.argb(185, r, g, b)
                strokeWidth = 2.0f
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            val sx = mapX(beam.x1)
            val sy = mapY(beam.y1)
            val ex = mapX(beam.x2)
            val ey = mapY(beam.y2)
            canvas.drawLine(sx, sy, ex, ey, glowBeam)
            canvas.drawLine(sx, sy, ex, ey, coreBeam)
        }

        module.polygons.forEach { poly ->
            val modPath = buildNativePath(poly)
            canvas.drawPath(modPath, modFill)
            canvas.drawPath(modPath, modStroke)
        }

        module.segments.forEach { seg ->
            canvas.drawLine(
                mapX(seg.x1),
                mapY(seg.y1),
                mapX(seg.x2),
                mapY(seg.y2),
                modDetail,
            )
        }

        module.anchorPoint?.let { anchor ->
            val cx = mapX(anchor.x)
            val cy = mapY(anchor.y)
            val glowDot = Paint().apply {
                color = android.graphics.Color.argb(90, r, g, b)
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            val coreDot = Paint().apply {
                color = modColor
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            canvas.drawCircle(cx, cy, 5.5f, glowDot)
            canvas.drawCircle(cx, cy, 2.8f, coreDot)
        }
    }
}
