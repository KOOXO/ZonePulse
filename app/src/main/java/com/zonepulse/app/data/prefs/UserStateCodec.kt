package com.zonepulse.app.data.prefs

import com.zonepulse.app.data.account.OperatorPlaystyleTag
import com.zonepulse.app.ui.arsenal.AttachedLoadoutSetup
import com.zonepulse.app.ui.arsenal.CommunityComment
import com.zonepulse.app.ui.arsenal.CommunityCommentCodec
import com.zonepulse.app.ui.map.TacticalChecklist
import com.zonepulse.app.ui.map.TacticalChecklistStep
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JSON codec for bounded DataStore preference values (favorites, recents, scan snapshots).
 * Tolerates corrupted payloads by ignoring malformed entries and enforcing strict size caps.
 */
object UserStateCodec {
    const val MAX_FAVORITES = 100
    const val MAX_RECENT_ITEMS = 10
    const val MAX_SCAN_HISTORY = 20
    const val MAX_SAVED_BLUEPRINTS = 50
    const val MAX_CLAIMED_EVENT_REWARDS = 200
    const val MAX_CHECKLIST_STATES = 100

    fun encodeIdSet(ids: Set<String>, maxSize: Int = MAX_FAVORITES): String {
        val array = JSONArray()
        ids.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxSize)
            .forEach { array.put(it) }
        return array.toString()
    }

    fun decodeIdSet(raw: String?, maxSize: Int = MAX_FAVORITES): Set<String> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) {
                    if (size >= maxSize) break
                    val value = array.optString(i, "").trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun encodeRecentList(items: List<String>, maxSize: Int = MAX_RECENT_ITEMS): String {
        val array = JSONArray()
        items.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxSize)
            .forEach { array.put(it) }
        return array.toString()
    }

    fun decodeRecentList(raw: String?, maxSize: Int = MAX_RECENT_ITEMS): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    if (size >= maxSize) break
                    val value = array.optString(i, "").trim()
                    if (value.isNotEmpty() && !contains(value)) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun appendRecent(
        current: List<String>,
        newId: String,
        maxSize: Int = MAX_RECENT_ITEMS,
    ): List<String> {
        val clean = newId.trim()
        if (clean.isEmpty()) return current.take(maxSize)
        return (listOf(clean) + current.filter { it != clean }).take(maxSize)
    }

    fun toggleFavorite(
        current: Set<String>,
        targetId: String,
        maxSize: Int = MAX_FAVORITES,
    ): Set<String> {
        val clean = targetId.trim()
        if (clean.isEmpty()) return current
        return if (clean in current) {
            current - clean
        } else {
            val updated = current.toMutableSet()
            if (updated.size >= maxSize) {
                val oldest = updated.firstOrNull()
                if (oldest != null) updated.remove(oldest)
            }
            updated.add(clean)
            updated.toSet()
        }
    }

    fun encodeScanHistory(
        snapshots: List<HistoricalScanSnapshot>,
        maxSize: Int = MAX_SCAN_HISTORY,
    ): String {
        val array = JSONArray()
        snapshots
            .distinctBy { it.scanId }
            .take(maxSize)
            .forEach { snap ->
                val obj = JSONObject()
                    .put("scanId", snap.scanId)
                    .put("scannedAtEpochMs", snap.scannedAtEpochMs)
                    .put("rawText", snap.rawText)
                    .put("normalizedText", snap.normalizedText)
                    .put("mapId", snap.mapId)
                    .put("modeId", snap.modeId)
                    .put("patchIdAtScan", snap.patchIdAtScan ?: JSONObject.NULL)
                    .put("trustStatusAtScan", snap.trustStatusAtScan)
                    .put("dataOriginAtScan", snap.dataOriginAtScan ?: JSONObject.NULL)
                    .put("matchedPoiId", snap.matchedPoiId ?: JSONObject.NULL)
                    .put("matchedIntelId", snap.matchedIntelId ?: JSONObject.NULL)
                    .put("titleAtScan", snap.titleAtScan)
                array.put(obj)
            }
        return array.toString()
    }

    fun decodeScanHistory(
        raw: String?,
        maxSize: Int = MAX_SCAN_HISTORY,
    ): List<HistoricalScanSnapshot> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    if (size >= maxSize) break
                    val obj = array.optJSONObject(i) ?: continue
                    val scanId = obj.optString("scanId", "").trim()
                    val trustStatus = obj.optString("trustStatusAtScan", "").trim()
                    if (scanId.isEmpty() || trustStatus.isEmpty()) continue
                    add(
                        HistoricalScanSnapshot(
                            scanId = scanId,
                            scannedAtEpochMs = obj.optLong("scannedAtEpochMs", 0L),
                            rawText = obj.optString("rawText", ""),
                            normalizedText = obj.optString("normalizedText", ""),
                            mapId = obj.optString("mapId", ""),
                            modeId = obj.optString("modeId", ""),
                            patchIdAtScan = obj.optStringOrNull("patchIdAtScan"),
                            trustStatusAtScan = trustStatus,
                            dataOriginAtScan = obj.optStringOrNull("dataOriginAtScan"),
                            matchedPoiId = obj.optStringOrNull("matchedPoiId"),
                            matchedIntelId = obj.optStringOrNull("matchedIntelId"),
                            titleAtScan = obj.optString("titleAtScan", ""),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun appendScanSnapshot(
        current: List<HistoricalScanSnapshot>,
        snapshot: HistoricalScanSnapshot,
        maxSize: Int = MAX_SCAN_HISTORY,
    ): List<HistoricalScanSnapshot> =
        (listOf(snapshot) + current.filter { it.scanId != snapshot.scanId }).take(maxSize)

    fun encodeWeaponPulseVotes(
        votes: Map<String, Int>,
        maxSize: Int = MAX_FAVORITES,
    ): String {
        val obj = JSONObject()
        var count = 0
        votes.forEach { (rawId, rawVote) ->
            if (count >= maxSize) return@forEach
            val cleanId = rawId.trim()
            val normalizedVote = normalizePulseVote(rawVote)
            if (cleanId.isNotEmpty() && normalizedVote != 0) {
                obj.put(cleanId, normalizedVote)
                count++
            }
        }
        return obj.toString()
    }

    fun decodeWeaponPulseVotes(
        raw: String?,
        maxSize: Int = MAX_FAVORITES,
    ): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext() && size < maxSize) {
                    val key = keys.next().trim()
                    if (key.isEmpty()) continue
                    val value = normalizePulseVote(obj.optInt(key, 0))
                    if (value != 0) {
                        put(key, value)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun applyWeaponPulseVote(
        current: Map<String, Int>,
        weaponId: String,
        vote: Int,
        maxSize: Int = MAX_FAVORITES,
    ): Map<String, Int> {
        val cleanId = weaponId.trim()
        if (cleanId.isEmpty()) return current
        val normalizedVote = normalizePulseVote(vote)
        val updated = current.toMutableMap()
        if (normalizedVote == 0) {
            updated.remove(cleanId)
        } else {
            if (cleanId !in updated && updated.size >= maxSize) {
                val oldestKey = updated.keys.firstOrNull()
                if (oldestKey != null) updated.remove(oldestKey)
            }
            updated[cleanId] = normalizedVote
        }
        return updated.toMap()
    }

    fun encodeSavedBlueprints(
        blueprints: List<SavedWeaponBlueprint>,
        maxSize: Int = MAX_SAVED_BLUEPRINTS,
    ): String {
        val array = JSONArray()
        blueprints
            .asSequence()
            .filter { it.id.isNotBlank() && it.blueprintName.isNotBlank() && it.baseWeaponId.isNotBlank() }
            .distinctBy { it.id }
            .take(maxSize)
            .forEach { bp ->
                val attachmentsObj = JSONObject()
                bp.attachments.forEach { (slot, name) ->
                    val cleanSlot = slot.trim().uppercase()
                    val cleanName = name.trim()
                    if (cleanSlot.isNotEmpty() && cleanName.isNotEmpty()) {
                        attachmentsObj.put(cleanSlot, cleanName)
                    }
                }
                val obj = JSONObject()
                    .put("id", bp.id.trim())
                    .put("blueprintName", bp.blueprintName.trim())
                    .put("baseWeaponId", bp.baseWeaponId.trim())
                    .put("baseWeaponName", bp.baseWeaponName.trim())
                    .put("weaponClass", bp.weaponClass.trim())
                    .put("source", bp.source.name)
                    .put("attachments", attachmentsObj)
                    .put("savedAtEpochMs", bp.savedAtEpochMs)
                array.put(obj)
            }
        return array.toString()
    }

    fun decodeSavedBlueprints(
        raw: String?,
        maxSize: Int = MAX_SAVED_BLUEPRINTS,
    ): List<SavedWeaponBlueprint> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    if (size >= maxSize) break
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val blueprintName = obj.optString("blueprintName", "").trim()
                    val baseWeaponId = obj.optString("baseWeaponId", "").trim()
                    if (id.isEmpty() || blueprintName.isEmpty() || baseWeaponId.isEmpty()) continue
                    val baseWeaponName = obj.optString("baseWeaponName", baseWeaponId).trim()
                        .ifEmpty { baseWeaponId }
                    val weaponClass = obj.optString("weaponClass", "AR").trim()
                        .ifEmpty { "AR" }
                    val source = BlueprintSource.fromName(obj.optStringOrNull("source"))
                    val attachmentsObj = obj.optJSONObject("attachments")
                    val attachments = buildMap {
                        if (attachmentsObj != null) {
                            val keys = attachmentsObj.keys()
                            while (keys.hasNext()) {
                                val slot = keys.next().trim().uppercase()
                                val name = attachmentsObj.optString(slot, "").trim()
                                    .ifEmpty { attachmentsObj.optString(slot.lowercase(), "").trim() }
                                if (slot.isNotEmpty() && name.isNotEmpty()) {
                                    put(slot, name)
                                }
                            }
                        }
                    }
                    add(
                        SavedWeaponBlueprint(
                            id = id,
                            blueprintName = blueprintName,
                            baseWeaponId = baseWeaponId,
                            baseWeaponName = baseWeaponName,
                            weaponClass = weaponClass,
                            source = source,
                            attachments = attachments,
                            savedAtEpochMs = obj.optLong("savedAtEpochMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun upsertSavedBlueprint(
        current: List<SavedWeaponBlueprint>,
        blueprint: SavedWeaponBlueprint,
        maxSize: Int = MAX_SAVED_BLUEPRINTS,
    ): List<SavedWeaponBlueprint> {
        val cleanId = blueprint.id.trim()
        val cleanName = blueprint.blueprintName.trim()
        val cleanWeaponId = blueprint.baseWeaponId.trim()
        if (cleanId.isEmpty() || cleanName.isEmpty() || cleanWeaponId.isEmpty()) {
            return current.take(maxSize)
        }
        val normalized = blueprint.copy(
            id = cleanId,
            blueprintName = cleanName,
            baseWeaponId = cleanWeaponId,
            baseWeaponName = blueprint.baseWeaponName.trim().ifEmpty { cleanWeaponId },
            weaponClass = blueprint.weaponClass.trim().ifEmpty { "AR" },
            attachments = blueprint.attachments
                .mapNotNull { (slot, name) ->
                    val s = slot.trim().uppercase()
                    val n = name.trim()
                    if (s.isNotEmpty() && n.isNotEmpty()) s to n else null
                }
                .toMap(),
        )
        return (listOf(normalized) + current.filterNot { it.id == cleanId }).take(maxSize)
    }

    fun removeSavedBlueprint(
        current: List<SavedWeaponBlueprint>,
        id: String,
    ): List<SavedWeaponBlueprint> {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return current
        return current.filterNot { it.id == cleanId }
    }

    fun encodeWeaponComments(
        commentsByWeapon: Map<String, List<CommunityComment>>,
    ): String = CommunityCommentCodec.encodeCommentsMap(commentsByWeapon)

    fun decodeWeaponComments(
        raw: String?,
    ): Map<String, List<CommunityComment>> = CommunityCommentCodec.decodeCommentsMap(raw)

    fun addWeaponComment(
        current: Map<String, List<CommunityComment>>,
        weaponId: String,
        author: String,
        text: String,
        tags: List<String>,
        createdAtEpochMs: Long = System.currentTimeMillis(),
        attachedSetup: AttachedLoadoutSetup? = null,
    ): Map<String, List<CommunityComment>> = CommunityCommentCodec.addComment(
        current = current,
        weaponId = weaponId,
        author = author,
        text = text,
        tags = tags,
        createdAtEpochMs = createdAtEpochMs,
        attachedSetup = attachedSetup,
    )

    fun toggleWeaponCommentUpvote(
        current: Map<String, List<CommunityComment>>,
        weaponId: String,
        commentId: String,
    ): Map<String, List<CommunityComment>> = CommunityCommentCodec.toggleUpvote(
        current = current,
        weaponId = weaponId,
        commentId = commentId,
    )

    fun encodeChecklistStates(
        states: Map<String, TacticalChecklist>,
        maxSize: Int = MAX_CHECKLIST_STATES,
    ): String {
        val root = JSONObject()
        var count = 0
        states.forEach { (rawKey, checklist) ->
            if (count >= maxSize) return@forEach
            val cleanKey = rawKey.trim()
            if (cleanKey.isEmpty()) return@forEach
            val stepsArray = JSONArray()
            checklist.steps.forEach { step ->
                val cleanStepId = step.id.trim()
                if (cleanStepId.isNotEmpty()) {
                    stepsArray.put(
                        JSONObject()
                            .put("id", cleanStepId)
                            .put("title", step.title)
                            .put("detail", step.detail)
                            .put("isDone", step.isDone),
                    )
                }
            }
            val itemObj = JSONObject()
                .put("poiId", checklist.poiId)
                .put("title", checklist.title)
                .put("category", checklist.category)
                .put("steps", stepsArray)
            root.put(cleanKey, itemObj)
            count++
        }
        return root.toString()
    }

    fun decodeChecklistStates(
        raw: String?,
        maxSize: Int = MAX_CHECKLIST_STATES,
    ): Map<String, TacticalChecklist> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext() && size < maxSize) {
                    val key = keys.next().trim()
                    if (key.isEmpty()) continue
                    val obj = root.optJSONObject(key) ?: continue
                    val stepsArray = obj.optJSONArray("steps") ?: continue
                    val steps = buildList {
                        for (i in 0 until stepsArray.length()) {
                            val stepObj = stepsArray.optJSONObject(i) ?: continue
                            val stepId = stepObj.optString("id", "").trim()
                            if (stepId.isEmpty()) continue
                            add(
                                TacticalChecklistStep(
                                    id = stepId,
                                    title = stepObj.optString("title", ""),
                                    detail = stepObj.optString("detail", ""),
                                    isDone = stepObj.optBoolean("isDone", false),
                                ),
                            )
                        }
                    }
                    if (steps.isEmpty()) continue
                    put(
                        key,
                        TacticalChecklist(
                            poiId = obj.optString("poiId", key).ifBlank { key },
                            title = obj.optString("title", ""),
                            category = obj.optString("category", "ROTATION").ifBlank { "ROTATION" },
                            steps = steps,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun upsertChecklistState(
        current: Map<String, TacticalChecklist>,
        key: String,
        checklist: TacticalChecklist,
        maxSize: Int = MAX_CHECKLIST_STATES,
    ): Map<String, TacticalChecklist> {
        val cleanKey = key.trim()
        if (cleanKey.isEmpty()) return current
        val updated = current.toMutableMap()
        updated.remove(cleanKey)
        if (updated.size >= maxSize) {
            val oldestKey = updated.keys.firstOrNull()
            if (oldestKey != null) updated.remove(oldestKey)
        }
        updated[cleanKey] = checklist
        return updated.toMap()
    }

    fun encodePlaystyleTags(tags: Set<OperatorPlaystyleTag>): String {
        val array = JSONArray()
        OperatorPlaystyleTag.entries
            .filter { it in tags }
            .forEach { array.put(it.id) }
        return array.toString()
    }

    fun decodePlaystyleTags(raw: String?): Set<OperatorPlaystyleTag> {
        if (raw.isNullOrBlank()) return emptySet()
        return runCatching {
            val array = JSONArray(raw)
            val result = linkedSetOf<OperatorPlaystyleTag>()
            for (i in 0 until array.length()) {
                val tag = OperatorPlaystyleTag.fromId(array.optString(i, ""))
                if (tag != null) {
                    if (tag.isInputMethod) {
                        result.removeAll { existing -> existing.isInputMethod }
                    }
                    result.add(tag)
                }
            }
            result.toSet()
        }.getOrDefault(emptySet())
    }

    fun togglePlaystyleTag(
        current: Set<OperatorPlaystyleTag>,
        target: OperatorPlaystyleTag,
    ): Set<OperatorPlaystyleTag> {
        return if (target in current) {
            current - target
        } else if (target.isInputMethod) {
            current.filterNotTo(linkedSetOf()) { it.isInputMethod }.apply { add(target) }
        } else {
            current + target
        }
    }

    private fun normalizePulseVote(vote: Int): Int = when {
        vote > 0 -> 1
        vote < 0 -> -1
        else -> 0
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() }
    }
}
