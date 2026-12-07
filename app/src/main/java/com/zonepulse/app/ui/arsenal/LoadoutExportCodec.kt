package com.zonepulse.app.ui.arsenal

import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.OfficialCatalogSeeder
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ExportedSlotItem(
    val slotId: String,
    val attachmentId: String,
    val attachmentName: String,
)

data class ExportedMeasurementData(
    val scenarioId: String,
    val damagePressure: Double,
    val control: Double,
    val handling: Double,
    val magazineUptime: Double,
    val roleFit: Double,
    val confidence: String,
    val sampleCount: Int,
    val measuredAt: String,
)

data class ZonePulseLoadoutExport(
    val schemaVersion: Int = 1,
    val exportedAt: String,
    val buildId: String,
    val weaponId: String,
    val weaponName: String,
    val weaponClass: String,
    val modeId: String,
    val roleId: String,
    val patchId: String,
    val label: String,
    val slots: List<ExportedSlotItem>,
    val measurement: ExportedMeasurementData? = null,
)

internal object LoadoutExportCodec {

    fun exportBuildToJson(build: MetaBuildItem): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        root.put("buildId", build.id)
        root.put("weaponId", build.weaponId)
        root.put("weaponName", build.weaponName)
        root.put("weaponClass", build.weaponClass)
        root.put("modeId", build.modeId)
        root.put("roleId", build.roleFilter.name)
        root.put("patchId", build.patchId)
        root.put("label", build.label)

        val slotsArray = JSONArray()
        build.attachments.forEach { slot ->
            val slotObj = JSONObject()
            slotObj.put("slotId", slot.slotId)
            slotObj.put("attachmentId", slot.attachmentId)
            slotObj.put("attachmentName", slot.attachmentName)
            slotsArray.put(slotObj)
        }
        root.put("slots", slotsArray)

        build.measurement?.let { m ->
            val measObj = JSONObject()
            measObj.put("scenarioId", m.scenarioId)
            measObj.put("damagePressure", m.damagePressure)
            measObj.put("control", m.control)
            measObj.put("handling", m.handling)
            measObj.put("magazineUptime", m.magazineUptime)
            measObj.put("roleFit", m.roleFit)
            measObj.put("confidence", m.confidence.name)
            measObj.put("sampleCount", m.sampleCount)
            measObj.put("measuredAt", m.measuredAt ?: "")
            root.put("measurement", measObj)
        }

        return root.toString(2)
    }

    fun parseLoadoutJson(jsonString: String): ZonePulseLoadoutExport? {
        if (jsonString.isBlank()) return null
        return runCatching {
            val jsonToParse = extractJsonPayload(jsonString)
            val root = JSONObject(jsonToParse)
            val schemaVersion = root.optInt("schemaVersion", 1)
            val exportedAt = root.optString("exportedAt", "")
            val buildId = root.optString("buildId", UUID.randomUUID().toString())
            val weaponId = root.getString("weaponId")
            val weaponName = root.optString("weaponName", weaponId)
            val weaponClass = root.optString("weaponClass", "AR")
            val modeId = root.optString("modeId", "BATTLE_ROYALE")
            val roleId = root.optString("roleId", "ALL")
            val patchId = root.optString("patchId", OfficialCatalogSeeder.CURRENT_PATCH_ID)
            val label = root.optString("label", "$weaponName Custom")

            val slotsList = mutableListOf<ExportedSlotItem>()
            val slotsArray = root.optJSONArray("slots")
            if (slotsArray != null) {
                for (i in 0 until slotsArray.length()) {
                    val slotObj = slotsArray.getJSONObject(i)
                    slotsList.add(
                        ExportedSlotItem(
                            slotId = slotObj.getString("slotId"),
                            attachmentId = slotObj.getString("attachmentId"),
                            attachmentName = slotObj.optString("attachmentName", slotObj.getString("attachmentId")),
                        ),
                    )
                }
            }

            val measObj = root.optJSONObject("measurement")
            val measurement = if (measObj != null) {
                ExportedMeasurementData(
                    scenarioId = measObj.optString("scenarioId", "ARMOR_300"),
                    damagePressure = measObj.optDouble("damagePressure", 0.0),
                    control = measObj.optDouble("control", 0.0),
                    handling = measObj.optDouble("handling", 0.0),
                    magazineUptime = measObj.optDouble("magazineUptime", 0.0),
                    roleFit = measObj.optDouble("roleFit", 0.0),
                    confidence = measObj.optString("confidence", "NONE"),
                    sampleCount = measObj.optInt("sampleCount", 1),
                    measuredAt = measObj.optString("measuredAt", ""),
                )
            } else {
                null
            }

            ZonePulseLoadoutExport(
                schemaVersion = schemaVersion,
                exportedAt = exportedAt,
                buildId = buildId,
                weaponId = weaponId,
                weaponName = weaponName,
                weaponClass = weaponClass,
                modeId = modeId,
                roleId = roleId,
                patchId = patchId,
                label = label,
                slots = slotsList,
                measurement = measurement,
            )
        }.getOrNull()
    }

    fun buildShareText(build: MetaBuildItem): String {
        val jsonPayload = exportBuildToJson(build)
        val sb = StringBuilder()
        sb.appendLine("🎯 [ZonePulse Loadout] ${build.weaponName} — ${build.label}")
        sb.appendLine("Waffe: ${build.weaponName} (${build.weaponClass})")
        sb.appendLine("Modus: ${build.modeId}")
        if (build.attachments.isNotEmpty()) {
            sb.appendLine("Aufsätze (${build.attachments.size}):")
            build.attachments.forEach { a ->
                sb.appendLine("• ${a.slotId}: ${a.attachmentName}")
            }
        }
        sb.appendLine()
        sb.appendLine("--- ZonePulse Import-Code ---")
        sb.appendLine(jsonPayload)
        return sb.toString()
    }

    suspend fun importExportToRepository(
        export: ZonePulseLoadoutExport,
        repository: CatalogRepository,
    ) {
        val targetBuildId = "user-${export.weaponId}-${UUID.randomUUID()}"
        val nowIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())

        val slotInputs = export.slots.map { slot ->
            CatalogRepository.CustomBuildSlotInput(
                slotId = slot.slotId,
                attachmentName = slot.attachmentName,
                existingAttachmentId = if (slot.attachmentId.startsWith("user-")) null else slot.attachmentId,
            )
        }

        val measInput = export.measurement?.let { m ->
            CatalogRepository.CustomBuildMeasurementInput(
                scenarioId = m.scenarioId,
                damagePressure = m.damagePressure,
                control = m.control,
                handling = m.handling,
                magazineUptime = m.magazineUptime,
                roleFit = m.roleFit,
                confidence = m.confidence,
                sampleCount = m.sampleCount,
                measuredAt = if (m.measuredAt.isBlank()) nowIso else m.measuredAt,
            )
        }

        repository.saveCustomBuild(
            buildId = targetBuildId,
            weaponId = export.weaponId,
            modeId = export.modeId,
            roleId = export.roleId,
            patchId = export.patchId,
            label = "${export.label} (Importiert)",
            updatedAt = nowIso,
            slots = slotInputs,
            measurement = measInput,
        )
    }

    private fun extractJsonPayload(text: String): String {
        val startIndex = text.indexOf('{')
        val endIndex = text.lastIndexOf('}')
        return if (startIndex != -1 && endIndex != -1 && endIndex > startIndex) {
            text.substring(startIndex, endIndex + 1)
        } else {
            text
        }
    }
}
