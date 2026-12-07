package com.zonepulse.app.ui.arsenal

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

data class LoadoutShareCardSpec(
    val weaponName: String,
    val weaponClass: String,
    val modeLabel: String,
    val buildLabel: String,
    val tierLabel: String,
    val scoreText: String,
    val patchLabel: String,
    val attachments: List<Pair<String, String>>,
    val footerText: String = "ZONEPULSE • TACTICAL COMPANION",
    val isApexConversion: Boolean = false,
    val apexAttachmentName: String? = null,
    val blockedSlots: List<String> = emptyList(),
) {
    fun truncatedWeaponName(maxLength: Int = 22): String {
        val clean = weaponName.trim()
        return if (clean.length > maxLength) clean.take(maxLength - 1) + "…" else clean
    }

    fun truncatedBuildLabel(maxLength: Int = 28): String {
        val clean = buildLabel.trim()
        return if (clean.length > maxLength) clean.take(maxLength - 1) + "…" else clean
    }

    fun formattedAttachments(): List<Pair<String, String>> {
        if (attachments.isEmpty()) {
            return listOf("GUNSMITH" to "Keine Aufsätze ausgerüstet")
        }
        return attachments.map { (slot, name) ->
            val cleanSlot = slot.trim().uppercase()
            val cleanName = if (name.length > 32) name.trim().take(31) + "…" else name.trim()
            cleanSlot to cleanName
        }
    }
}

object LoadoutShareCardRenderer {

    const val CARD_WIDTH = 1080
    const val CARD_HEIGHT = 1350

    fun renderBitmap(spec: LoadoutShareCardSpec): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 1. Radial Dark HUD Background Gradient
        val bgPaint = Paint().apply {
            shader = RadialGradient(
                CARD_WIDTH * 0.3f,
                CARD_HEIGHT * 0.2f,
                CARD_WIDTH * 1.2f,
                Color.parseColor("#132030"),
                Color.parseColor("#06090D"),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        // 2. Outer Translucent Hairline Border
        val borderPaint = Paint().apply {
            color = Color.parseColor("#3394A3B8")
            style = Paint.Style.STROKE
            strokeWidth = 3f
            isAntiAlias = true
        }
        val outerRect = RectF(30f, 30f, CARD_WIDTH - 30f, CARD_HEIGHT - 30f)
        canvas.drawRoundRect(outerRect, 24f, 24f, borderPaint)

        // 3. Tactical Corner Reticles (Brackets)
        val reticlePaint = Paint().apply {
            color = Color.parseColor("#22D3EE")
            style = Paint.Style.STROKE
            strokeWidth = 6f
            isAntiAlias = true
        }
        val bLen = 36f
        // Top-Left
        canvas.drawLine(30f, 30f, 30f + bLen, 30f, reticlePaint)
        canvas.drawLine(30f, 30f, 30f, 30f + bLen, reticlePaint)
        // Bottom-Right
        canvas.drawLine(CARD_WIDTH - 30f - bLen, CARD_HEIGHT - 30f, CARD_WIDTH - 30f, CARD_HEIGHT - 30f, reticlePaint)
        canvas.drawLine(CARD_WIDTH - 30f, CARD_HEIGHT - 30f - bLen, CARD_WIDTH - 30f, CARD_HEIGHT - 30f, reticlePaint)

        // 4. Header Kicker & Mode Pill
        val kickerPaint = Paint().apply {
            color = Color.parseColor("#22D3EE")
            textSize = 28f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            isAntiAlias = true
        }
        canvas.drawText("ZONEPULSE // META LOADOUT", 70f, 95f, kickerPaint)

        // Mode Pill Background
        val pillPaint = Paint().apply {
            color = Color.parseColor("#2422D3EE")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val pillBorder = Paint().apply {
            color = Color.parseColor("#8822D3EE")
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        }
        val pillRect = RectF(CARD_WIDTH - 280f, 65f, CARD_WIDTH - 70f, 115f)
        canvas.drawRoundRect(pillRect, 12f, 12f, pillPaint)
        canvas.drawRoundRect(pillRect, 12f, 12f, pillBorder)

        val pillTextPaint = Paint().apply {
            color = Color.parseColor("#22D3EE")
            textSize = 22f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText(spec.modeLabel.uppercase(), pillRect.centerX(), pillRect.centerY() + 7f, pillTextPaint)

        // Horizontal Divider Line
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#242A38")
            strokeWidth = 2f
        }
        canvas.drawLine(70f, 140f, CARD_WIDTH - 70f, 140f, dividerPaint)

        // 5. Hero Block: Weapon Name, Class, Build Label, Score
        val weaponNamePaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 60f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText(spec.truncatedWeaponName(), 70f, 212f, weaponNamePaint)

        val weaponSubPaint = Paint().apply {
            color = Color.parseColor("#FF9D00")
            textSize = 27f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }
        val subText = "${spec.weaponClass} • ${spec.truncatedBuildLabel()}"
        canvas.drawText(subText, 70f, 254f, weaponSubPaint)

        // Meta Score Badge Box
        val scoreBoxPaint = Paint().apply {
            color = Color.parseColor("#1C00FF66")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val scoreBorderPaint = Paint().apply {
            color = Color.parseColor("#6600FF66")
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        }
        val scoreRect = RectF(CARD_WIDTH - 270f, 170f, CARD_WIDTH - 70f, 255f)
        canvas.drawRoundRect(scoreRect, 16f, 16f, scoreBoxPaint)
        canvas.drawRoundRect(scoreRect, 16f, 16f, scoreBorderPaint)

        val scoreTextPaint = Paint().apply {
            color = Color.parseColor("#00FF66")
            textSize = 28f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("SCORE ${spec.scoreText}", scoreRect.centerX(), scoreRect.centerY() + 9f, scoreTextPaint)

        // 5b. Gunsmith Blueprint Silhouette & Apex Conversion Panel
        val blueprintRect = RectF(70f, 280f, 520f, 405f)
        val hasApex = spec.isApexConversion || spec.attachments.any { it.first.equals("APEX", ignoreCase = true) }
        val blueprintAttachments = WeaponBlueprintAttachments.fromAttachments(spec.attachments).let { mapped ->
            if (hasApex && !mapped.hasApexConversion) mapped.copy(hasApexConversion = true) else mapped
        }
        val silhouetteAccent = if (hasApex) Color.parseColor("#FBBF24") else Color.parseColor("#22D3EE")
        drawWeaponSilhouetteOnNativeCanvas(
            canvas = canvas,
            weaponClass = spec.weaponClass,
            bounds = blueprintRect,
            accentColor = silhouetteAccent,
            showGrid = true,
            blueprintAttachments = blueprintAttachments,
        )

        // Right-side Blueprint Telemetry / Apex Conversion Highlight
        val metaInfoRect = RectF(542f, 280f, CARD_WIDTH - 70f, 405f)
        val infoBgPaint = Paint().apply {
            color = if (hasApex) Color.parseColor("#24FBBF24") else Color.parseColor("#141C26")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val infoBorderPaint = Paint().apply {
            color = if (hasApex) Color.parseColor("#AAFB923C") else Color.parseColor("#242A38")
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        }
        canvas.drawRoundRect(metaInfoRect, 12f, 12f, infoBgPaint)
        canvas.drawRoundRect(metaInfoRect, 12f, 12f, infoBorderPaint)

        val infoKickerPaint = Paint().apply {
            color = if (hasApex) Color.parseColor("#FBBF24") else Color.parseColor("#94A3B8")
            textSize = 20f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            isAntiAlias = true
        }
        val infoTitlePaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val infoSubPaint = Paint().apply {
            color = if (spec.blockedSlots.isNotEmpty()) Color.parseColor("#FB7185") else Color.parseColor("#94A3B8")
            textSize = 19f
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }

        if (hasApex) {
            canvas.drawText("⚡ APEX CONVERSION", metaInfoRect.left + 20f, metaInfoRect.top + 38f, infoKickerPaint)
            val apexLabel = spec.apexAttachmentName?.take(24) ?: "APEX UMBAU AKTIV"
            canvas.drawText(apexLabel, metaInfoRect.left + 20f, metaInfoRect.top + 74f, infoTitlePaint)
            val blockedLine = if (spec.blockedSlots.isNotEmpty()) {
                "BLOCKED: ${spec.blockedSlots.joinToString(", ")}"
            } else {
                "TIER: ${spec.tierLabel.ifBlank { "META" }}"
            }
            canvas.drawText(blockedLine, metaInfoRect.left + 20f, metaInfoRect.top + 106f, infoSubPaint)
        } else {
            canvas.drawText("GUNSMITH BLUEPRINT", metaInfoRect.left + 20f, metaInfoRect.top + 38f, infoKickerPaint)
            canvas.drawText("${spec.weaponClass.uppercase()} // ${spec.tierLabel.ifBlank { "LOADOUT" }}", metaInfoRect.left + 20f, metaInfoRect.top + 74f, infoTitlePaint)
            canvas.drawText("PATCH: ${spec.patchLabel}", metaInfoRect.left + 20f, metaInfoRect.top + 106f, infoSubPaint)
        }

        // Section Title: GUNSMITH ATTACHMENTS
        val sectionTitlePaint = Paint().apply {
            color = Color.parseColor("#94A3B8")
            textSize = 22f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            isAntiAlias = true
        }
        canvas.drawText("GUNSMITH AUFSÄTZE (${spec.attachments.size})", 70f, 448f, sectionTitlePaint)

        // 6. Attachments List Rows
        val formattedSlots = spec.formattedAttachments()
        var startY = 472f
        val rowHeight = 96f
        val rowPadding = 12f

        val rowBgPaint = Paint().apply {
            color = Color.parseColor("#141C26")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val rowApexBgPaint = Paint().apply {
            color = Color.parseColor("#24FBBF24")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val rowBorderPaint = Paint().apply {
            color = Color.parseColor("#242A38")
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        }
        val rowApexBorderPaint = Paint().apply {
            color = Color.parseColor("#AAFBBF24")
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            isAntiAlias = true
        }
        val slotLabelPaint = Paint().apply {
            color = Color.parseColor("#FF9D00")
            textSize = 20f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            isAntiAlias = true
        }
        val slotApexLabelPaint = Paint().apply {
            color = Color.parseColor("#FBBF24")
            textSize = 20f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            isAntiAlias = true
        }
        val attNamePaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        formattedSlots.take(7).forEach { (slot, attName) ->
            val isApexSlot = slot.equals("APEX", ignoreCase = true)
            val rowRect = RectF(70f, startY, CARD_WIDTH - 70f, startY + rowHeight)
            canvas.drawRoundRect(rowRect, 14f, 14f, if (isApexSlot) rowApexBgPaint else rowBgPaint)
            canvas.drawRoundRect(rowRect, 14f, 14f, if (isApexSlot) rowApexBorderPaint else rowBorderPaint)

            val labelText = if (isApexSlot) "⚡ APEX CONVERSION" else slot
            canvas.drawText(labelText, 95f, startY + 36f, if (isApexSlot) slotApexLabelPaint else slotLabelPaint)
            canvas.drawText(attName, 95f, startY + 74f, attNamePaint)

            startY += rowHeight + rowPadding
        }

        // 7. Footer Branding
        canvas.drawLine(70f, CARD_HEIGHT - 110f, CARD_WIDTH - 70f, CARD_HEIGHT - 110f, dividerPaint)

        val footerPaint = Paint().apply {
            color = Color.parseColor("#94A3B8")
            textSize = 22f
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            isAntiAlias = true
        }
        canvas.drawText(spec.footerText, 70f, CARD_HEIGHT - 58f, footerPaint)

        val patchPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 20f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        canvas.drawText(spec.patchLabel, CARD_WIDTH - 70f, CARD_HEIGHT - 58f, patchPaint)

        return bitmap
    }
}
