package com.zonepulse.app.data.sync

import com.zonepulse.app.data.ApexAttachmentEntity
import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.ContentSourceEntity
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.MapZoneEntity
import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.MetaScoreMeasurementEntity
import com.zonepulse.app.data.PatchChangeEntryEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.RecognitionAliasEntity
import com.zonepulse.app.data.WeaponAttachmentCompatibilityEntity
import com.zonepulse.app.data.WeaponAttachmentEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.knowledge.GeometryValidator
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogPayloadParser @Inject constructor() {

    fun parseManifest(rawJson: String): CatalogManifest {
        val root = JSONObject(rawJson)
        val manifest = CatalogManifest(
            schemaVersion = root.getInt("schemaVersion"),
            catalogVersion = root.getInt("catalogVersion"),
            patchId = root.getString("patchId").trim(),
            patchLabel = root.getString("patchLabel").trim(),
            publishedAtUtc = root.getString("publishedAtUtc").trim(),
            minAppVersionCode = root.getInt("minAppVersionCode"),
            catalogUrl = root.getString("catalogUrl").trim(),
            catalogSha256 = root.getString("catalogSha256").trim(),
            signatureAlg = root.getString("signatureAlg").trim(),
            signature = root.getString("signature").trim(),
            revokedBuildIds = root.optJSONArray("revokedBuildIds").toStringList(),
        )
        require(manifest.schemaVersion == SUPPORTED_SCHEMA_VERSION) {
            "Unsupported manifest schemaVersion: ${manifest.schemaVersion}"
        }
        require(manifest.catalogVersion >= 1) { "Invalid manifest catalogVersion" }
        require(manifest.patchId.isNotEmpty() && manifest.patchLabel.isNotEmpty()) {
            "Manifest patchId and patchLabel must not be blank"
        }
        require(manifest.catalogUrl.startsWith("https://")) {
            "Manifest catalogUrl must use HTTPS"
        }
        return manifest
    }

    fun parseAndValidateCatalog(rawBytes: ByteArray): CatalogPayload {
        val root = JSONObject(rawBytes.toString(Charsets.UTF_8))
        val schemaVersion = root.getInt("schemaVersion")
        val catalogVersion = root.getInt("catalogVersion")
        val patchId = root.getString("patchId").trim()
        val patchLabel = root.getString("patchLabel").trim()
        val updatedAt = root.optString("updatedAt", "").trim()
        val revokedBuildIds = root.optJSONArray("revokedBuildIds").toStringList()

        val sources = root.getJSONArray("sources").mapObjects { obj ->
            ContentSourceEntity(
                id = obj.getString("id").trim(),
                url = obj.getString("url").trim(),
                publisher = obj.getString("publisher").trim(),
                checkedAt = obj.getString("checkedAt").trim(),
            )
        }

        val maps = root.getJSONArray("maps").mapObjects { obj ->
            GameMapEntity(
                id = obj.getString("id").trim(),
                name = obj.getString("name").trim(),
                modeId = obj.getString("modeId").trim().uppercase(),
                description = obj.getString("description").trim(),
                sourceId = obj.getString("sourceId").trim(),
                dataVersion = catalogVersion,
                availabilityStatus = obj.optString("availabilityStatus", "ACTIVE").trim().uppercase().ifEmpty { "ACTIVE" },
            )
        }

        val apexAttachments = root.getJSONArray("apexAttachments").mapObjects { obj ->
            ApexAttachmentEntity(
                id = obj.getString("id").trim(),
                name = obj.getString("name").trim(),
                weapon = obj.getString("weapon").trim(),
                effect = obj.getString("effect").trim(),
                availability = obj.getString("availability").trim(),
                blockedSlots = obj.optString("blockedSlots", "").trim().uppercase(),
                sourceId = obj.getString("sourceId").trim(),
                dataVersion = catalogVersion,
            )
        }

        val weapons = root.getJSONArray("weapons").mapObjects { obj ->
            WeaponEntity(
                id = obj.getString("id").trim(),
                name = obj.getString("name").trim(),
                weaponClass = obj.getString("weaponClass").trim(),
                imageAssetRef = obj.optNullableString("imageAssetRef"),
                sourceId = obj.optNullableString("sourceId"),
                dataVersion = catalogVersion,
            )
        }

        val weaponAttachments = root.getJSONArray("weaponAttachments").mapObjects { obj ->
            WeaponAttachmentEntity(
                id = obj.getString("id").trim(),
                name = obj.getString("name").trim(),
                slotId = obj.getString("slotId").trim().uppercase(),
                effect = obj.optString("effect", "").trim(),
                availabilityStatus = obj.optString("availabilityStatus", "LIVE").trim().uppercase(),
                sourceId = obj.optNullableString("sourceId"),
                dataVersion = catalogVersion,
                blockedSlots = obj.optString("blockedSlots", "").trim().uppercase(),
            )
        }

        val compatibility = root.getJSONArray("compatibility").mapObjects { obj ->
            WeaponAttachmentCompatibilityEntity(
                weaponId = obj.getString("weaponId").trim(),
                attachmentId = obj.getString("attachmentId").trim(),
                sourceId = obj.optNullableString("sourceId"),
            )
        }

        val builds = root.getJSONArray("builds").mapObjects { obj ->
            val buildId = obj.getString("id").trim()
            val build = WeaponBuildEntity(
                id = buildId,
                weaponId = obj.getString("weaponId").trim(),
                modeId = obj.getString("modeId").trim().uppercase(),
                roleId = obj.getString("roleId").trim().uppercase(),
                patchId = obj.getString("patchId").trim(),
                label = obj.getString("label").trim(),
                evidenceType = obj.getString("evidenceType").trim().uppercase(),
                status = obj.getString("status").trim().uppercase(),
                sourceId = obj.optNullableString("sourceId"),
                lastVerifiedAt = obj.optNullableString("lastVerifiedAt"),
                dataVersion = catalogVersion,
                recommendationTier = obj.optString("recommendationTier", "EDITORIAL").trim().uppercase(),
                focusLabel = obj.optString("focusLabel", "").trim(),
                rationale = obj.optString("rationale", "").trim(),
                buildCode = obj.optNullableString("buildCode"),
                ttkMs = obj.optIntOrNull("ttkMs"),
                pickRatePercent = obj.optDoubleOrNull("pickRatePercent"),
                easeScore = obj.optDoubleOrNull("easeScore"),
                baseRecoilRise = obj.optDoubleOrNull("recoilPattern", "base", "rise"),
                baseRecoilDrift = obj.optDoubleOrNull("recoilPattern", "base", "drift"),
                baseRecoilSpread = obj.optDoubleOrNull("recoilPattern", "base", "spread"),
                metaRecoilRise = obj.optDoubleOrNull("recoilPattern", "meta", "rise"),
                metaRecoilDrift = obj.optDoubleOrNull("recoilPattern", "meta", "drift"),
                metaRecoilSpread = obj.optDoubleOrNull("recoilPattern", "meta", "spread"),
            )
            val buildSlots = obj.getJSONArray("attachments").mapObjectsIndexed { index, slotObj ->
                WeaponBuildAttachmentEntity(
                    buildId = buildId,
                    slotId = slotObj.getString("slotId").trim().uppercase(),
                    attachmentId = slotObj.getString("attachmentId").trim(),
                    slotOrder = index,
                )
            }
            CatalogBuildBundle(build = build, attachments = buildSlots)
        }

        val rankings = root.optJSONArray("rankings").mapObjects { obj ->
            MetaRankingEntity(
                modeId = obj.getString("modeId").trim().uppercase(),
                roleId = obj.optString("roleId", "ALL").trim().uppercase(),
                rank = obj.getInt("rank"),
                weaponId = obj.getString("weaponId").trim(),
                primaryBuildId = obj.optNullableString("primaryBuildId"),
                patchId = obj.getString("patchId").trim(),
                badgeLabel = obj.optString("badgeLabel", "").trim(),
                tierLabel = obj.optString("tierLabel", "").trim(),
                sourceId = obj.optNullableString("sourceId"),
                updatedAt = obj.optString("updatedAt", updatedAt).trim(),
                status = obj.optString("status", "APPROVED").trim().uppercase(),
                dataVersion = catalogVersion,
            )
        }

        val measurements = root.optJSONArray("measurements").mapObjects { obj ->
            MetaScoreMeasurementEntity(
                buildId = obj.getString("buildId").trim(),
                scenarioId = obj.getString("scenarioId").trim(),
                damagePressure = obj.optDoubleOrNull("damagePressure"),
                control = obj.optDoubleOrNull("control"),
                handling = obj.optDoubleOrNull("handling"),
                magazineUptime = obj.optDoubleOrNull("magazineUptime"),
                roleFit = obj.optDoubleOrNull("roleFit"),
                confidence = obj.optNullableString("confidence")?.uppercase(),
                sampleCount = obj.getInt("sampleCount"),
                sourceId = obj.optNullableString("sourceId"),
                measuredAt = obj.optNullableString("measuredAt"),
            )
        }

        val patchChanges = root.optJSONArray("patchChanges").mapObjects { obj ->
            PatchChangeEntryEntity(
                id = obj.getString("id").trim(),
                weaponId = obj.optNullableString("weaponId"),
                modeScope = obj.optString("modeScope", "ALL").trim().uppercase(),
                patchId = obj.getString("patchId").trim(),
                patchLabel = obj.optString("patchLabel", patchLabel).trim(),
                publishedAt = obj.getString("publishedAt").trim(),
                changeType = obj.getString("changeType").trim().uppercase(),
                summary = obj.getString("summary").trim(),
                sourceId = obj.optNullableString("sourceId"),
                status = obj.optString("status", "APPROVED").trim().uppercase(),
                dataVersion = catalogVersion,
            )
        }

        val hasPoisSection = root.has("pois") && !root.isNull("pois")
        val pois = if (hasPoisSection) {
            root.getJSONArray("pois").mapObjects { obj ->
                PoiEntity(
                    id = obj.getString("id").trim(),
                    mapId = obj.getString("mapId").trim(),
                    modeId = obj.getString("modeId").trim().uppercase(),
                    name = obj.getString("name").trim(),
                    category = obj.getString("category").trim().uppercase(),
                    sector = obj.optString("sector", "").trim(),
                    normalizedX = obj.optDoubleOrNull("normalizedX"),
                    normalizedY = obj.optDoubleOrNull("normalizedY"),
                    sourceId = obj.optNullableString("sourceId"),
                    verificationStatus = obj.optString("verificationStatus", "VERIFIED").trim().uppercase(),
                    dataOrigin = obj.optString("dataOrigin", "OFFICIAL").trim().uppercase(),
                    patchId = obj.optString("patchId", patchId).trim(),
                    dataVersion = catalogVersion,
                    layerId = obj.optString("layerId", "surface").trim().ifEmpty { "surface" },
                    subCategory = obj.optString("subCategory", "").trim(),
                    notes = obj.optString("notes", "").trim(),
                    updatedAt = obj.optString("updatedAt", updatedAt).trim(),
                )
            }
        } else {
            emptyList()
        }

        val hasMapZonesSection = root.has("mapZones") && !root.isNull("mapZones")
        val mapZones = if (hasMapZonesSection) {
            root.getJSONArray("mapZones").mapObjects { obj ->
                val rawGeometry = if (obj.has("geometryJson") && !obj.isNull("geometryJson")) {
                    obj.opt("geometryJson")
                } else {
                    null
                }
                val geometryJson = when (rawGeometry) {
                    null -> ""
                    is JSONObject -> rawGeometry.toString()
                    is JSONArray -> rawGeometry.toString()
                    is String -> rawGeometry.trim()
                    else -> rawGeometry.toString().trim()
                }
                MapZoneEntity(
                    id = obj.getString("id").trim(),
                    mapId = obj.getString("mapId").trim(),
                    modeId = obj.getString("modeId").trim().uppercase(),
                    layerId = obj.optString("layerId", "surface").trim().ifEmpty { "surface" },
                    name = obj.getString("name").trim(),
                    zoneType = obj.getString("zoneType").trim().uppercase(),
                    shapeType = obj.getString("shapeType").trim().uppercase(),
                    geometryJson = geometryJson,
                    centerX = obj.optDoubleOrNull("centerX"),
                    centerY = obj.optDoubleOrNull("centerY"),
                    radius = obj.optDoubleOrNull("radius"),
                    colorToken = obj.optString("colorToken", "amber").trim().ifEmpty { "amber" },
                    notes = obj.optString("notes", "").trim(),
                    sourceId = obj.optNullableString("sourceId"),
                    verificationStatus = obj.optString("verificationStatus", "VERIFIED").trim().uppercase(),
                    dataOrigin = obj.optString("dataOrigin", "OFFICIAL").trim().uppercase(),
                    patchId = obj.optString("patchId", patchId).trim(),
                    updatedAt = obj.optString("updatedAt", updatedAt).trim(),
                    dataVersion = catalogVersion,
                )
            }
        } else {
            emptyList()
        }

        val hasBunkerIntelSection = root.has("bunkerIntel") && !root.isNull("bunkerIntel")
        val bunkerIntel = if (hasBunkerIntelSection) {
            root.getJSONArray("bunkerIntel").mapObjects { obj ->
                BunkerIntelEntity(
                    id = obj.getString("id").trim(),
                    poiId = obj.getString("poiId").trim(),
                    accessType = obj.getString("accessType").trim().uppercase(),
                    accessCode = obj.optString("accessCode", "").trim(),
                    instructions = obj.optString("instructions", "").trim(),
                    patchId = obj.optString("patchId", patchId).trim(),
                    validityType = obj.getString("validityType").trim().uppercase(),
                    sourceId = obj.optNullableString("sourceId"),
                    confidence = obj.optString("confidence", "NONE").trim().uppercase(),
                    verificationStatus = obj.optString("verificationStatus", "VERIFIED").trim().uppercase(),
                    dataOrigin = obj.optString("dataOrigin", "OFFICIAL").trim().uppercase(),
                    verifiedAt = obj.optString("verifiedAt", updatedAt).trim(),
                    dataVersion = catalogVersion,
                )
            }
        } else {
            emptyList()
        }

        val hasRecognitionAliasesSection = root.has("recognitionAliases") && !root.isNull("recognitionAliases")
        val recognitionAliases = if (hasRecognitionAliasesSection) {
            root.getJSONArray("recognitionAliases").mapObjects { obj ->
                val spellings = when {
                    obj.isNull("alternativeSpellings") || !obj.has("alternativeSpellings") -> ""
                    obj.optJSONArray("alternativeSpellings") != null ->
                        obj.optJSONArray("alternativeSpellings").toStringList().joinToString("|")
                    else -> obj.optString("alternativeSpellings", "").trim()
                }
                RecognitionAliasEntity(
                    id = obj.getString("id").trim(),
                    canonicalTerm = obj.getString("canonicalTerm").trim(),
                    alternativeSpellings = spellings,
                    targetId = obj.getString("targetId").trim(),
                    targetType = obj.getString("targetType").trim().uppercase(),
                    recognitionType = obj.getString("recognitionType").trim().uppercase(),
                    languageCode = obj.optString("languageCode", "all").trim().lowercase(),
                    dataOrigin = obj.optString("dataOrigin", "OFFICIAL").trim().uppercase(),
                    verificationStatus = obj.optString("verificationStatus", "VERIFIED").trim().uppercase(),
                    sourceId = obj.optNullableString("sourceId"),
                    dataVersion = catalogVersion,
                )
            }
        } else {
            emptyList()
        }

        val payload = CatalogPayload(
            schemaVersion = schemaVersion,
            catalogVersion = catalogVersion,
            patchId = patchId,
            patchLabel = patchLabel,
            updatedAt = updatedAt,
            revokedBuildIds = revokedBuildIds,
            sources = sources,
            maps = maps,
            apexAttachments = apexAttachments,
            weapons = weapons,
            weaponAttachments = weaponAttachments,
            compatibility = compatibility,
            builds = builds,
            rankings = rankings,
            measurements = measurements,
            patchChanges = patchChanges,
            hasPoisSection = hasPoisSection,
            hasMapZonesSection = hasMapZonesSection,
            hasBunkerIntelSection = hasBunkerIntelSection,
            hasRecognitionAliasesSection = hasRecognitionAliasesSection,
            pois = pois,
            mapZones = mapZones,
            bunkerIntel = bunkerIntel,
            recognitionAliases = recognitionAliases,
        )
        validatePayload(payload)
        return payload
    }

    fun validatePayload(payload: CatalogPayload) {
        require(payload.schemaVersion == SUPPORTED_SCHEMA_VERSION) {
            "Unsupported catalog schemaVersion: ${payload.schemaVersion}"
        }
        require(payload.catalogVersion >= 1) { "Invalid catalogVersion: ${payload.catalogVersion}" }
        require(payload.patchId.isNotBlank() && payload.patchLabel.isNotBlank()) {
            "patchId and patchLabel must not be blank"
        }

        val sourceIds = payload.sources.map(ContentSourceEntity::id).toSet()
        payload.sources.forEach { src ->
            require(src.id.isNotBlank() && src.publisher.isNotBlank() && src.url.isNotBlank()) {
                "Invalid ContentSource: ${src.id}"
            }
        }

        val weaponIds = payload.weapons.map(WeaponEntity::id).toSet()
        payload.weapons.forEach { w ->
            require(w.id.isNotBlank() && w.name.isNotBlank() && w.weaponClass.isNotBlank()) {
                "Invalid Weapon: ${w.id}"
            }
            if (w.sourceId != null) {
                require(w.sourceId in sourceIds) { "Unknown sourceId ${w.sourceId} on weapon ${w.id}" }
            }
        }

        val attachmentsById = payload.weaponAttachments.associateBy(WeaponAttachmentEntity::id)
        payload.weaponAttachments.forEach { att ->
            require(att.id.isNotBlank() && att.name.isNotBlank()) { "Invalid attachment: ${att.id}" }
            require(att.slotId in VALID_SLOTS) { "Invalid slotId ${att.slotId} on ${att.id}" }
            require(!att.availabilityStatus.equals("USER_CUSTOM", ignoreCase = true)) {
                "Catalog attachment ${att.id} cannot use USER_CUSTOM"
            }
            if (att.sourceId != null) {
                require(att.sourceId in sourceIds) { "Unknown sourceId ${att.sourceId} on attachment ${att.id}" }
            }
        }

        val compatSet = payload.compatibility.mapTo(mutableSetOf()) { it.weaponId to it.attachmentId }
        payload.compatibility.forEach { comp ->
            require(comp.weaponId in weaponIds) { "Compatibility references unknown weapon ${comp.weaponId}" }
            require(comp.attachmentId in attachmentsById) {
                "Compatibility references unknown attachment ${comp.attachmentId}"
            }
        }

        val buildsById = payload.builds.associateBy { it.build.id }
        payload.builds.forEach { bundle ->
            val build = bundle.build
            require(build.id.isNotBlank() && build.label.isNotBlank()) { "Invalid build id/label" }
            require(build.weaponId in weaponIds) { "Build ${build.id} references unknown weapon ${build.weaponId}" }
            require(build.modeId in VALID_MODES) { "Build ${build.id} has invalid modeId ${build.modeId}" }
            require(!build.evidenceType.equals("USER_CUSTOM", ignoreCase = true)) {
                "Catalog build ${build.id} cannot claim USER_CUSTOM"
            }
            require(build.status in VALID_PUBLISH_STATUSES) {
                "Build ${build.id} has non-publishable status ${build.status}"
            }
            if (build.sourceId != null) {
                require(build.sourceId in sourceIds) { "Build ${build.id} references unknown source ${build.sourceId}" }
            }
            build.ttkMs?.let { require(it > 0) { "Build ${build.id} has invalid ttkMs" } }
            build.pickRatePercent?.let {
                require(it in 0.0..100.0) { "Build ${build.id} has invalid pickRatePercent" }
            }
            build.easeScore?.let { require(it in 0.0..10.0) { "Build ${build.id} has invalid easeScore" } }
            val recoilValues = listOf(
                build.baseRecoilRise,
                build.baseRecoilDrift,
                build.baseRecoilSpread,
                build.metaRecoilRise,
                build.metaRecoilDrift,
                build.metaRecoilSpread,
            )
            require(recoilValues.all { it == null } || recoilValues.all { it != null }) {
                "Build ${build.id} must provide all recoil pattern values or none"
            }
            recoilValues.filterNotNull().forEach {
                require(it in 0.0..100.0) { "Build ${build.id} has out-of-range recoil pattern value" }
            }

            val slots = bundle.attachments
            require(slots.map(WeaponBuildAttachmentEntity::slotId).distinct().size == slots.size) {
                "Build ${build.id} has duplicate slots"
            }

            val blockedSlots = mutableSetOf<String>()
            slots.forEach { slot ->
                val att = requireNotNull(attachmentsById[slot.attachmentId]) {
                    "Build ${build.id} references unknown attachment ${slot.attachmentId}"
                }
                require(att.slotId == slot.slotId) {
                    "Build ${build.id} attachment ${att.id} slot ${att.slotId} != ${slot.slotId}"
                }
                require((build.weaponId to att.id) in compatSet) {
                    "Build ${build.id} attachment ${att.id} is not compatible with ${build.weaponId}"
                }
                if (att.blockedSlots.isNotBlank()) {
                    blockedSlots += att.blockedSlots.split(',').map { it.trim().uppercase() }.filter { it.isNotEmpty() }
                }
            }
            slots.forEach { slot ->
                if (!slot.slotId.equals("APEX", ignoreCase = true)) {
                    require(slot.slotId !in blockedSlots) {
                        "Build ${build.id} equips blocked slot ${slot.slotId}"
                    }
                }
            }
        }

        payload.measurements.forEach { m ->
            require(m.buildId in buildsById) { "Measurement references unknown build ${m.buildId}" }
            val conf = m.confidence
            require(conf in setOf("A", "B", "C")) {
                "Catalog measurement for ${m.buildId} must use confidence A, B, or C (was $conf)"
            }
            val factors = listOf(m.damagePressure, m.control, m.handling, m.magazineUptime, m.roleFit)
            require(factors.all { it != null && it in 0.0..100.0 }) {
                "Catalog measurement for ${m.buildId} has missing or out-of-range subscore"
            }
            require(m.sampleCount >= 1) { "Measurement sampleCount must be >= 1" }
        }

        payload.rankings.forEach { r ->
            require(r.modeId in VALID_MODES) { "Ranking has invalid modeId ${r.modeId}" }
            require(r.rank >= 1) { "Ranking rank must be >= 1" }
            require(r.weaponId in weaponIds) { "Ranking references unknown weapon ${r.weaponId}" }
            require(r.status in VALID_PUBLISH_STATUSES) { "Ranking has invalid status ${r.status}" }
            if (r.primaryBuildId != null) {
                val linked = requireNotNull(buildsById[r.primaryBuildId]) {
                    "Ranking references unknown primaryBuildId ${r.primaryBuildId}"
                }
                require(linked.build.modeId == r.modeId) {
                    "Ranking mode ${r.modeId} cannot link build in mode ${linked.build.modeId}"
                }
                require(linked.build.weaponId == r.weaponId) {
                    "Ranking weapon ${r.weaponId} cannot link build for ${linked.build.weaponId}"
                }
            }
            if (r.sourceId != null) {
                require(r.sourceId in sourceIds) { "Ranking references unknown source ${r.sourceId}" }
            }
        }

        payload.patchChanges.forEach { p ->
            require(p.status in VALID_PUBLISH_STATUSES) { "PatchChange ${p.id} has invalid status ${p.status}" }
            if (p.weaponId != null) {
                require(p.weaponId in weaponIds) { "PatchChange ${p.id} references unknown weapon ${p.weaponId}" }
            }
            if (p.sourceId != null) {
                require(p.sourceId in sourceIds) { "PatchChange ${p.id} references unknown source ${p.sourceId}" }
            }
        }

        payload.maps.forEach { map ->
            require(map.id.isNotBlank() && map.name.isNotBlank()) { "Invalid Map id/name: ${map.id}" }
            require(map.modeId in VALID_MODES) { "Map ${map.id} has invalid modeId ${map.modeId}" }
            require(map.availabilityStatus in VALID_MAP_AVAILABILITY_STATUSES) {
                "Map ${map.id} has invalid availabilityStatus ${map.availabilityStatus}"
            }
            require(map.sourceId in sourceIds) { "Map ${map.id} references unknown source ${map.sourceId}" }
        }

        val mapsById = payload.maps.associateBy(GameMapEntity::id)
        val apexIds = payload.apexAttachments.map(ApexAttachmentEntity::id).toSet()
        val poisById = payload.pois.associateBy(PoiEntity::id)
        payload.pois.forEach { poi ->
            require(poi.id.isNotBlank() && poi.name.isNotBlank() && poi.layerId.isNotBlank()) {
                "Invalid POI id/name/layerId: ${poi.id}"
            }
            require(poi.modeId in VALID_MODES) { "POI ${poi.id} has invalid modeId ${poi.modeId}" }
            require(poi.category in VALID_POI_CATEGORIES) { "POI ${poi.id} has invalid category ${poi.category}" }
            require(poi.dataOrigin in VALID_CATALOG_ORIGINS) {
                "Catalog POI ${poi.id} cannot use origin ${poi.dataOrigin}"
            }
            validateCatalogKnowledgeStatus(
                entityLabel = "POI ${poi.id}",
                origin = poi.dataOrigin,
                verificationStatus = poi.verificationStatus,
            )
            val map = requireNotNull(mapsById[poi.mapId]) {
                "POI ${poi.id} references unknown mapId ${poi.mapId}"
            }
            require(map.modeId == poi.modeId) {
                "POI ${poi.id} mode ${poi.modeId} does not match map ${map.id} mode ${map.modeId}"
            }
            GeometryValidator.requireValid(
                GeometryValidator.validatePoiCoordinates(poi.normalizedX, poi.normalizedY),
            )
            if (poi.sourceId != null) {
                require(poi.sourceId in sourceIds) { "POI ${poi.id} references unknown source ${poi.sourceId}" }
            }
        }

        val mapZoneIds = payload.mapZones.map(MapZoneEntity::id).toSet()
        payload.mapZones.forEach { zone ->
            require(zone.id.isNotBlank() && zone.name.isNotBlank() && zone.layerId.isNotBlank()) {
                "Invalid MapZone id/name/layerId: ${zone.id}"
            }
            require(zone.modeId in VALID_MODES) { "MapZone ${zone.id} has invalid modeId ${zone.modeId}" }
            require(zone.zoneType in VALID_MAP_ZONE_TYPES) {
                "MapZone ${zone.id} has invalid zoneType ${zone.zoneType}"
            }
            require(zone.dataOrigin in VALID_CATALOG_ORIGINS) {
                "Catalog MapZone ${zone.id} cannot use origin ${zone.dataOrigin}"
            }
            validateCatalogKnowledgeStatus(
                entityLabel = "MapZone ${zone.id}",
                origin = zone.dataOrigin,
                verificationStatus = zone.verificationStatus,
            )
            val map = requireNotNull(mapsById[zone.mapId]) {
                "MapZone ${zone.id} references unknown mapId ${zone.mapId}"
            }
            require(map.modeId == zone.modeId) {
                "MapZone ${zone.id} mode ${zone.modeId} does not match map ${map.id} mode ${map.modeId}"
            }
            GeometryValidator.requireValid(
                GeometryValidator.validateZoneGeometry(
                    shapeTypeRaw = zone.shapeType,
                    geometryJson = zone.geometryJson,
                    centerX = zone.centerX,
                    centerY = zone.centerY,
                    radius = zone.radius,
                ),
            )
            if (zone.sourceId != null) {
                require(zone.sourceId in sourceIds) { "MapZone ${zone.id} references unknown source ${zone.sourceId}" }
            }
        }

        val bunkerIntelIds = payload.bunkerIntel.map(BunkerIntelEntity::id).toSet()
        payload.bunkerIntel.forEach { intel ->
            require(intel.id.isNotBlank() && intel.poiId.isNotBlank() && intel.patchId.isNotBlank()) {
                "Invalid BunkerIntel id/poiId/patchId: ${intel.id}"
            }
            require(intel.accessType in VALID_BUNKER_ACCESS_TYPES) {
                "BunkerIntel ${intel.id} has invalid accessType ${intel.accessType}"
            }
            require(intel.validityType in VALID_CODE_VALIDITY_SCOPES) {
                "BunkerIntel ${intel.id} has invalid validityType ${intel.validityType}"
            }
            if (intel.accessType == "DYNAMIC_MATCH_CODE") {
                require(intel.validityType == "DYNAMIC") {
                    "Dynamic match code ${intel.id} must declare validityType=DYNAMIC"
                }
            }
            if (intel.accessType == "STATIC_CODE") {
                require(intel.accessCode.isNotBlank()) {
                    "Static code ${intel.id} must provide a verified accessCode"
                }
                require(intel.validityType != "DYNAMIC") {
                    "Static code ${intel.id} cannot use validityType=DYNAMIC"
                }
            }
            require(intel.confidence in VALID_TRUST_LEVELS) {
                "BunkerIntel ${intel.id} has invalid confidence ${intel.confidence}"
            }
            require(intel.dataOrigin in VALID_CATALOG_ORIGINS) {
                "Catalog BunkerIntel ${intel.id} cannot use origin ${intel.dataOrigin}"
            }
            validateCatalogKnowledgeStatus(
                entityLabel = "BunkerIntel ${intel.id}",
                origin = intel.dataOrigin,
                verificationStatus = intel.verificationStatus,
            )
            if (payload.hasPoisSection) {
                require(intel.poiId in poisById) {
                    "BunkerIntel ${intel.id} references unknown poiId ${intel.poiId}"
                }
            }
            if (intel.sourceId != null) {
                require(intel.sourceId in sourceIds) { "BunkerIntel ${intel.id} references unknown source ${intel.sourceId}" }
            }
        }

        payload.recognitionAliases.forEach { alias ->
            require(
                alias.id.isNotBlank() &&
                    alias.canonicalTerm.isNotBlank() &&
                    alias.targetId.isNotBlank() &&
                    alias.languageCode.isNotBlank(),
            ) {
                "Invalid RecognitionAlias: ${alias.id}"
            }
            require(alias.targetType in VALID_RECOGNITION_TARGET_TYPES) {
                "RecognitionAlias ${alias.id} has invalid targetType ${alias.targetType}"
            }
            require(alias.recognitionType in VALID_RECOGNITION_TYPES) {
                "RecognitionAlias ${alias.id} has invalid recognitionType ${alias.recognitionType}"
            }
            require(alias.dataOrigin in VALID_CATALOG_ORIGINS) {
                "Catalog RecognitionAlias ${alias.id} cannot use origin ${alias.dataOrigin}"
            }
            validateCatalogKnowledgeStatus(
                entityLabel = "RecognitionAlias ${alias.id}",
                origin = alias.dataOrigin,
                verificationStatus = alias.verificationStatus,
            )
            when (alias.targetType) {
                "POI" -> if (payload.hasPoisSection) {
                    require(alias.targetId in poisById) {
                        "RecognitionAlias ${alias.id} references unknown POI ${alias.targetId}"
                    }
                }
                "MAP_ZONE" -> if (payload.hasMapZonesSection) {
                    require(alias.targetId in mapZoneIds) {
                        "RecognitionAlias ${alias.id} references unknown MapZone ${alias.targetId}"
                    }
                }
                "BUNKER_INTEL" -> if (payload.hasBunkerIntelSection) {
                    require(alias.targetId in bunkerIntelIds) {
                        "RecognitionAlias ${alias.id} references unknown BunkerIntel ${alias.targetId}"
                    }
                }
                "MAP" -> require(alias.targetId in mapsById) {
                    "RecognitionAlias ${alias.id} references unknown map ${alias.targetId}"
                }
                "WEAPON" -> require(alias.targetId in weaponIds) {
                    "RecognitionAlias ${alias.id} references unknown weapon ${alias.targetId}"
                }
                "APEX_ATTACHMENT" -> require(alias.targetId in apexIds) {
                    "RecognitionAlias ${alias.id} references unknown apex ${alias.targetId}"
                }
            }
            if (alias.sourceId != null) {
                require(alias.sourceId in sourceIds) {
                    "RecognitionAlias ${alias.id} references unknown source ${alias.sourceId}"
                }
            }
        }
    }

    private fun validateCatalogKnowledgeStatus(
        entityLabel: String,
        origin: String,
        verificationStatus: String,
    ) {
        when (origin) {
            "OFFICIAL" -> require(verificationStatus in VALID_KNOWLEDGE_CATALOG_STATUSES) {
                "$entityLabel has invalid OFFICIAL catalog verificationStatus $verificationStatus"
            }
            "COMMUNITY_CURATED" -> require(verificationStatus in VALID_COMMUNITY_CATALOG_STATUSES) {
                "$entityLabel has invalid COMMUNITY_CURATED catalog verificationStatus $verificationStatus"
            }
            else -> throw IllegalArgumentException("Unsupported catalog origin $origin on $entityLabel")
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                val item = optString(i, "").trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }

    private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                add(transform(getJSONObject(i)))
            }
        }
    }

    private inline fun <T> JSONArray?.mapObjectsIndexed(transform: (Int, JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                add(transform(i, getJSONObject(i)))
            }
        }
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key) || !has(key)) return null
        return optString(key, "").trim().takeIf { it.isNotEmpty() }
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (isNull(key) || !has(key)) return null
        val value = optDouble(key, Double.NaN)
        return if (value.isNaN()) null else value
    }

    private fun JSONObject.optDoubleOrNull(parentKey: String, childKey: String, valueKey: String): Double? =
        optJSONObject(parentKey)?.optJSONObject(childKey)?.optDoubleOrNull(valueKey)

    private fun JSONObject.optIntOrNull(key: String): Int? {
        if (isNull(key) || !has(key)) return null
        val value = optInt(key, Int.MIN_VALUE)
        return value.takeIf { it != Int.MIN_VALUE }
    }

    companion object {
        const val SUPPORTED_SCHEMA_VERSION = 1

        val VALID_MODES = setOf("BATTLE_ROYALE", "RESURGENCE", "DMZ")
        val VALID_PUBLISH_STATUSES = setOf("APPROVED", "STALE")
        val VALID_SLOTS = setOf(
            "OPTIC",
            "MUZZLE",
            "BARREL",
            "UNDERBARREL",
            "MAGAZINE",
            "REAR_GRIP",
            "STOCK",
            "LASER",
            "AMMUNITION",
            "FIRE_MOD",
            "APEX",
        )
        val VALID_POI_CATEGORIES = setOf(
            "BUNKER",
            "ACCESS_SYSTEM",
            "KEYCARD_DOOR",
            "SECRET_ROOM",
            "BUY_STATION",
            "TACTICAL_OBJECT",
            "LANDMARK",
            "KEY_LOCATION",
            "BOSS",
            "HAZARD_POINT",
            "MISSION",
            "EXFIL",
            "BUILDING",
            "OTHER",
        )
        val VALID_MAP_ZONE_TYPES = setOf(
            "HAZARD",
            "GAS_RADIATION",
            "BOSS_ZONE",
            "EXTRACTION_ZONE",
            "KEY_ZONE",
            "RESTRICTED_AREA",
            "LOOT_TIER",
            "OTHER",
        )
        val VALID_BUNKER_ACCESS_TYPES = setOf(
            "STATIC_CODE",
            "SEASONAL_CODE",
            "DYNAMIC_MATCH_CODE",
            "KEYCARD",
            "PUZZLE",
            "POWER_RESTORE",
            "BIOMETRIC",
            "UNKNOWN",
        )
        val VALID_CODE_VALIDITY_SCOPES = setOf("STATIC", "SEASONAL", "DYNAMIC")
        val VALID_TRUST_LEVELS = setOf("A", "B", "C", "NONE")
        val VALID_CATALOG_ORIGINS = setOf("OFFICIAL", "COMMUNITY_CURATED")
        val VALID_KNOWLEDGE_CATALOG_STATUSES = setOf("VERIFIED", "STALE")
        val VALID_COMMUNITY_CATALOG_STATUSES = setOf("UNVERIFIED", "STALE")
        val VALID_MAP_AVAILABILITY_STATUSES = setOf("ACTIVE", "RETIRED")
        val VALID_RECOGNITION_TARGET_TYPES = setOf(
            "POI",
            "MAP_ZONE",
            "BUNKER_INTEL",
            "MAP",
            "WEAPON",
            "APEX_ATTACHMENT",
            "TACTICAL_OBJECT",
            "KEYCARD",
            "KEYPAD",
            "MODE",
        )
        val VALID_RECOGNITION_TYPES = setOf(
            "OCR_TEXT",
            "OCR_CODE_CONTEXT",
            "VISUAL_LABEL",
            "SYMBOL",
            "AUDIO_CALLOUT",
        )
    }
}
