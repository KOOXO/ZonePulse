package com.zonepulse.app.data.sync

import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.knowledge.PoiCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject

data class LiveMapPoi(
    val poi: PoiEntity,
    val bunkerIntel: BunkerIntelEntity?,
)

data class LiveBuildAttachment(
    val slotId: String?,
    val attachmentId: String,
    val slotOrder: Int,
)

data class LiveMetaLoadout(
    val id: String,
    val weaponId: String?,
    val modeId: String?,
    val roleId: String?,
    val patchId: String?,
    val label: String?,
    val evidenceType: String?,
    val status: String?,
    val recommendationTier: String?,
    val focusLabel: String?,
    val rationale: String?,
    val buildCode: String?,
    val ttkMs: Int?,
    val pickRatePercent: Double?,
    val easeScore: Double?,
    val baseRecoilRise: Double?,
    val baseRecoilDrift: Double?,
    val baseRecoilSpread: Double?,
    val metaRecoilRise: Double?,
    val metaRecoilDrift: Double?,
    val metaRecoilSpread: Double?,
    val attachments: List<LiveBuildAttachment>?,
    private val row: JsonObject,
) {
    fun merge(existing: WeaponBuildEntity?, knownWeapon: WeaponEntity?, dataVersion: Int): WeaponBuildEntity {
        val resolvedWeaponId = weaponId ?: existing?.weaponId
            ?: error("Meta loadout $id has no weapon_id and does not match an existing build")
        require(existing == null || existing.weaponId == resolvedWeaponId) {
            "Meta loadout $id attempts to change its weapon_id"
        }
        require(existing != null || knownWeapon?.id == resolvedWeaponId) {
            "Meta loadout $id references unknown weapon $resolvedWeaponId"
        }
        val resolvedModeId = modeId ?: existing?.modeId
            ?: error("Meta loadout $id has no mode_id (columns: ${row.keys.joinToString()})")
        require(resolvedModeId == "BATTLE_ROYALE" || resolvedModeId == "DMZ") {
            "Meta loadout $id has unsupported mode_id $resolvedModeId"
        }
        return WeaponBuildEntity(
            id = id,
            weaponId = resolvedWeaponId,
            modeId = resolvedModeId,
            roleId = roleId ?: existing?.roleId ?: "ALL",
            patchId = patchId ?: existing?.patchId ?: "season-1-reloaded",
            label = label ?: existing?.label
                ?: error("Meta loadout $id has no label (columns: ${row.keys.joinToString()})"),
            evidenceType = evidenceType ?: existing?.evidenceType ?: "OFFICIAL",
            status = status ?: existing?.status ?: "APPROVED",
            sourceId = existing?.sourceId,
            lastVerifiedAt = row.string("last_verified_at", "verified_at")
                ?: existing?.lastVerifiedAt,
            dataVersion = dataVersion,
            recommendationTier = recommendationTier ?: existing?.recommendationTier ?: "EDITORIAL",
            focusLabel = focusLabel ?: existing?.focusLabel.orEmpty(),
            rationale = rationale ?: existing?.rationale.orEmpty(),
            buildCode = nullablePatch("build_code", "buildCode", existing?.buildCode),
            ttkMs = nullablePatch("ttk_ms", "ttkMs", existing?.ttkMs),
            pickRatePercent = nullablePatch(
                "pick_rate_percent",
                "pickRatePercent",
                existing?.pickRatePercent,
            ),
            easeScore = nullablePatch("ease_score", "easeScore", existing?.easeScore),
            baseRecoilRise = nullablePatch(
                "base_recoil_rise",
                "baseRecoilRise",
                existing?.baseRecoilRise,
            ),
            baseRecoilDrift = nullablePatch(
                "base_recoil_drift",
                "baseRecoilDrift",
                existing?.baseRecoilDrift,
            ),
            baseRecoilSpread = nullablePatch(
                "base_recoil_spread",
                "baseRecoilSpread",
                existing?.baseRecoilSpread,
            ),
            metaRecoilRise = nullablePatch(
                "meta_recoil_rise",
                "metaRecoilRise",
                existing?.metaRecoilRise,
            ),
            metaRecoilDrift = nullablePatch(
                "meta_recoil_drift",
                "metaRecoilDrift",
                existing?.metaRecoilDrift,
            ),
            metaRecoilSpread = nullablePatch(
                "meta_recoil_spread",
                "metaRecoilSpread",
                existing?.metaRecoilSpread,
            ),
        )
    }

    private inline fun <reified T : Any> nullablePatch(
        snakeName: String,
        camelName: String,
        oldValue: T?,
    ): T? {
        val key = row.firstPresentKey(snakeName, camelName) ?: return oldValue
        val value = row[key]
        if (value == null || value == JsonNull) return null
        val primitive = value as? JsonPrimitive ?: return oldValue
        return when (T::class) {
            String::class -> primitive.contentOrNull as T?
            Int::class -> primitive.content.toIntOrNull() as T?
            Double::class -> primitive.content.toDoubleOrNull() as T?
            else -> oldValue
        }
    }
}

class PublicCatalogRowMapper @Inject constructor() {
    fun mapPoi(
        row: JsonObject,
        knownMaps: Map<String, GameMapEntity>,
        defaultPatchId: String,
    ): LiveMapPoi {
        val id = row.requiredString("id", "poi_id")
        val mapId = row.requiredString("map_id", "mapId")
        val map = requireNotNull(knownMaps[mapId]) { "POI $id references unknown map $mapId" }
        val mode = row.string("mode_id", "modeId")?.let(::normalizeMode)
        require(mode == null || mode == map.modeId) { "POI $id mode does not match map $mapId" }
        val code = row.string("bunker_code", "access_code", "accessCode").orEmpty().trim()
        val category = row.string("category", "poi_type", "type")
            ?.uppercase()
            ?.let { raw -> PoiCategory.entries.firstOrNull { it.name == raw } }
            ?: if (code.isNotEmpty()) PoiCategory.BUNKER else PoiCategory.OTHER
        val x = row.double("normalized_x", "normalizedX", "x")
        val y = row.double("normalized_y", "normalizedY", "y")
        require((x == null) == (y == null)) { "POI $id must provide both normalized coordinates or neither" }
        require(x == null || x in 0.0..1.0) { "POI $id has invalid normalized_x" }
        require(y == null || y in 0.0..1.0) { "POI $id has invalid normalized_y" }
        val updatedAt = row.string("updated_at", "updatedAt", "verified_at").orEmpty()
        val poi = PoiEntity(
            id = id,
            mapId = mapId,
            modeId = map.modeId,
            name = row.requiredString("name", "label", "title"),
            category = category.name,
            sector = row.string("sector", "grid_sector").orEmpty(),
            normalizedX = x,
            normalizedY = y,
            sourceId = null,
            verificationStatus = row.string("verification_status", "verificationStatus")
                ?.uppercase() ?: "VERIFIED",
            dataOrigin = "OFFICIAL",
            patchId = row.string("patch_id", "patchId") ?: defaultPatchId,
            dataVersion = 0,
            layerId = row.string("layer_id", "layerId").orEmpty().ifBlank { "surface" },
            subCategory = row.string("sub_category", "subCategory").orEmpty(),
            notes = row.string("tactical_hint", "instructions", "notes").orEmpty(),
            updatedAt = updatedAt,
        )
        val intel = if (code.isNotBlank() || row.string("bunker_code", "access_code", "accessCode") != null) {
            val accessType = row.string("access_type", "accessType")
                ?.uppercase()
                ?: "STATIC_CODE"
            BunkerIntelEntity(
                id = row.string("bunker_intel_id", "intel_id") ?: "$id-live-code",
                poiId = id,
                accessType = accessType,
                accessCode = code,
                instructions = row.string("tactical_hint", "instructions").orEmpty(),
                patchId = row.string("patch_id", "patchId") ?: defaultPatchId,
                validityType = row.string("validity_type", "validityType")
                    ?.uppercase() ?: "STATIC",
                sourceId = null,
                confidence = row.string("confidence")?.uppercase() ?: "A",
                verificationStatus = row.string("verification_status", "verificationStatus")
                    ?.uppercase() ?: "VERIFIED",
                dataOrigin = "OFFICIAL",
                verifiedAt = updatedAt,
                dataVersion = 0,
            )
        } else {
            null
        }
        return LiveMapPoi(poi, intel)
    }

    fun mapMetaLoadout(row: JsonObject): LiveMetaLoadout {
        val id = row.requiredString("id", "loadout_id", "build_id")
        val rawMode = row.string("mode_id", "modeId", "game_mode", "gameMode", "mode", "playlist")
        val attachments = row.firstPresent("attachments", "attachment_slots")
            ?.let { parseAttachments(id, it) }
        return LiveMetaLoadout(
            id = id,
            weaponId = row.string("weapon_id", "weaponId", "weapon"),
            modeId = rawMode?.let(::normalizeMode) ?: inferModeFromId(id),
            roleId = row.string("role_id", "roleId", "role")
                ?.uppercase()
                ?.replace('-', '_')
                ?.replace(' ', '_'),
            patchId = row.string("patch_id", "patchId"),
            label = row.string("label", "name", "title", "build_name", "loadout_name", "preset_name"),
            evidenceType = row.string("evidence_type", "evidenceType")?.uppercase()
                ?: row.boolean("is_official", "isOfficial")?.let {
                    if (it) "OFFICIAL" else "EDITORIAL"
                },
            status = row.string("status", "verification_status")?.uppercase()
                ?.let { if (it == "PUBLISHED" || it == "ACTIVE") "APPROVED" else it },
            recommendationTier = row.string("recommendation_tier", "recommendationTier")?.uppercase(),
            focusLabel = row.string("focus_label", "focusLabel"),
            rationale = row.string("rationale", "description"),
            buildCode = row.string("build_code", "buildCode"),
            ttkMs = row.int("ttk_ms", "ttkMs"),
            pickRatePercent = row.double("pick_rate_percent", "pickRatePercent"),
            easeScore = row.double("ease_score", "easeScore"),
            baseRecoilRise = row.double("base_recoil_rise", "baseRecoilRise"),
            baseRecoilDrift = row.double("base_recoil_drift", "baseRecoilDrift"),
            baseRecoilSpread = row.double("base_recoil_spread", "baseRecoilSpread"),
            metaRecoilRise = row.double("meta_recoil_rise", "metaRecoilRise"),
            metaRecoilDrift = row.double("meta_recoil_drift", "metaRecoilDrift"),
            metaRecoilSpread = row.double("meta_recoil_spread", "metaRecoilSpread"),
            attachments = attachments,
            row = row,
        )
    }

    private fun normalizeMode(raw: String): String = when (raw.trim().uppercase()) {
        "BR", "WARZONE", "BATTLE_ROYALE", "BATTLE ROYALE" -> "BATTLE_ROYALE"
        "DMZ" -> "DMZ"
        else -> error("Unsupported game mode: $raw")
    }

    private fun inferModeFromId(id: String): String? {
        val parts = id.lowercase().split('-', '_')
        return when {
            "br" in parts || "warzone" in parts -> "BATTLE_ROYALE"
            "dmz" in parts -> "DMZ"
            else -> null
        }
    }

    private fun parseAttachments(id: String, raw: JsonElement): List<LiveBuildAttachment> =
        when (raw) {
            is JsonArray -> raw.mapIndexed { index, item ->
                when (item) {
                    is JsonObject -> LiveBuildAttachment(
                        slotId = item.string("slot_id", "slotId")?.let(::normalizeAttachmentSlot),
                        attachmentId = item.requiredString(
                            "attachment_id",
                            "attachmentId",
                            "attachment_name",
                            "attachmentName",
                            "name",
                            "id",
                        ),
                        slotOrder = item.int("slot_order", "slotOrder") ?: index,
                    )
                    is JsonPrimitive -> LiveBuildAttachment(
                        slotId = null,
                        attachmentId = item.contentOrNull?.takeIf(String::isNotBlank)
                            ?: error("Meta loadout $id has an empty attachment at index $index"),
                        slotOrder = index,
                    )
                    else -> error("Meta loadout $id has an invalid attachment at index $index")
                }
            }
            is JsonObject -> raw.entries.mapIndexed { index, (slotKey, value) ->
                when (value) {
                    is JsonObject -> LiveBuildAttachment(
                        slotId = value.string("slot_id", "slotId")
                            ?.let(::normalizeAttachmentSlot)
                            ?: normalizeAttachmentSlot(slotKey),
                        attachmentId = value.requiredString(
                            "attachment_id",
                            "attachmentId",
                            "attachment_name",
                            "attachmentName",
                            "name",
                            "id",
                        ),
                        slotOrder = value.int("slot_order", "slotOrder") ?: index,
                    )
                    is JsonPrimitive -> LiveBuildAttachment(
                        slotId = normalizeAttachmentSlot(slotKey),
                        attachmentId = value.contentOrNull?.takeIf(String::isNotBlank)
                            ?: error("Meta loadout $id has an empty $slotKey attachment"),
                        slotOrder = index,
                    )
                    else -> error("Meta loadout $id has an invalid $slotKey attachment")
                }
            }
            is JsonPrimitive -> {
                val encoded = raw.contentOrNull?.takeIf(String::isNotBlank)
                    ?: error("Meta loadout $id attachments are empty")
                val parsed = runCatching { Json.parseToJsonElement(encoded) }
                    .getOrElse { error("Meta loadout $id attachments are not valid JSON") }
                require(parsed != raw) { "Meta loadout $id has recursively encoded attachments" }
                parseAttachments(id, parsed)
            }
            JsonNull -> error("Meta loadout $id attachments cannot be null")
        }

    private fun normalizeAttachmentSlot(raw: String): String =
            when (raw.trim().uppercase().replace(' ', '_').replace('-', '_')) {
                "VISIER", "SIGHT", "OPTIC" -> "OPTIC"
                "MUENDUNG", "MÜNDUNG", "MUZZLE" -> "MUZZLE"
                "LAUF", "BARREL" -> "BARREL"
                "UNTERLAUF", "UNDER_BARREL", "UNDERBARREL" -> "UNDERBARREL"
                "MAGAZIN", "MAGAZINE" -> "MAGAZINE"
                "SCHAFT", "STOCK" -> "STOCK"
                "LASER" -> "LASER"
                "GRIFF", "REAR_GRIP", "REARGRIP" -> "REAR_GRIP"
                "MUNITION", "AMMO", "AMMUNITION" -> "AMMUNITION"
                else -> raw.trim().uppercase().replace(' ', '_').replace('-', '_')
            }
}

private fun JsonObject.requiredString(vararg names: String): String =
    string(*names)?.takeIf(String::isNotBlank)
        ?: error("Missing required field ${names.first()}")

private fun JsonObject.string(vararg names: String): String? =
    firstPresent(*names)?.takeUnless { it == JsonNull }?.let { (it as? JsonPrimitive)?.contentOrNull }

private fun JsonObject.double(vararg names: String): Double? =
    string(*names)?.toDoubleOrNull()

private fun JsonObject.int(vararg names: String): Int? =
    string(*names)?.toIntOrNull()

private fun JsonObject.boolean(vararg names: String): Boolean? =
    string(*names)?.toBooleanStrictOrNull()

private fun JsonObject.firstPresent(vararg names: String): JsonElement? {
    val key = firstPresentKey(*names) ?: return null
    return this[key]
}

private fun JsonObject.firstPresentKey(vararg names: String): String? =
    names.firstOrNull { containsKey(it) }
