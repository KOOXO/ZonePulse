package com.zonepulse.app.ui.arsenal

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

internal object LoadoutShareHelper {

    internal fun createSpecFromBuild(build: MetaBuildItem, modeLabel: String): LoadoutShareCardSpec {
        val attachmentsList = build.attachments.map { slot ->
            slot.slotId to slot.attachmentName
        }
        val apexSlot = build.attachments.firstOrNull(MetaBuildAttachmentItem::isApex)
        return LoadoutShareCardSpec(
            weaponName = build.weaponName,
            weaponClass = build.weaponClass,
            modeLabel = modeLabel,
            buildLabel = build.label,
            tierLabel = build.recommendationTier,
            scoreText = build.scoreResult.score?.toString() ?: "—",
            patchLabel = build.patchId,
            attachments = attachmentsList,
            footerText = "ZONEPULSE • TACTICAL COMPANION",
            isApexConversion = build.hasApexAttachment,
            apexAttachmentName = apexSlot?.attachmentName,
            blockedSlots = apexSlot?.blockedSlotIds?.sorted().orEmpty(),
        )
    }

    suspend fun shareLoadoutCard(
        context: Context,
        spec: LoadoutShareCardSpec,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = LoadoutShareCardRenderer.renderBitmap(spec)
            val cacheFolder = File(context.cacheDir, "shared_cards")
            if (!cacheFolder.exists()) {
                cacheFolder.mkdirs()
            }
            val cardFile = File(cacheFolder, "zonepulse_loadout_${System.currentTimeMillis()}.png")
            FileOutputStream(cardFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                cardFile,
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, "🎯 [ZonePulse Loadout] ${spec.weaponName} — ${spec.buildLabel} (${spec.modeLabel})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "ZonePulse Loadout-Karte teilen")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
