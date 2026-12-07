package com.zonepulse.app.data.prefs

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

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (isNull(key)) return null
        val value = optString(key, "").trim()
        return value.takeIf { it.isNotEmpty() }
    }
}
