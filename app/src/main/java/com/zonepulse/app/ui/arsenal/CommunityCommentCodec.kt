package com.zonepulse.app.ui.arsenal

import com.zonepulse.app.data.account.CommunityReview
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class CommentSortOrder {
    TOP,
    NEWEST,
}

data class AttachedLoadoutSetup(
    val name: String,
    val attachments: Map<String, String>,
)

data class DecodedCloudReviewPayload(
    val text: String,
    val tags: List<String>,
    val attachedSetup: AttachedLoadoutSetup? = null,
)

data class CommunityComment(
    val id: String,
    val author: String,
    val text: String,
    val tags: List<String> = emptyList(),
    val upvotes: Int = 0,
    val isUpvotedByMe: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val avatarId: String? = null,
    val isCloud: Boolean = false,
    val status: String? = null,
    val attachedSetup: AttachedLoadoutSetup? = null,
)

data class CommunityCommentSubmitResult(
    val shouldClearInput: Boolean,
    val message: String = "",
    val isError: Boolean = false,
)

object CommunityCommentCodec {

    const val TAG_APEX_CONVERSION = "APEX_CONVERSION"
    val QUICK_TAGS = listOf("CONTROLLER", "M&K", "NACH PATCH", "NO RECOIL", "SNIPER SUPPORT", TAG_APEX_CONVERSION)
    const val MAX_COMMENT_WEAPONS = 100
    const val MAX_COMMENTS_PER_WEAPON = 50
    const val MAX_SETUP_ATTACHMENTS = 5

    fun sanitizeAttachedSetup(setup: AttachedLoadoutSetup?): AttachedLoadoutSetup? {
        if (setup == null) return null
        val cleanAttachments = linkedMapOf<String, String>()
        setup.attachments.forEach { (rawSlot, rawName) ->
            if (cleanAttachments.size >= MAX_SETUP_ATTACHMENTS) return@forEach
            val cleanSlot = rawSlot.trim().uppercase(Locale.ROOT)
            val cleanName = rawName.trim()
            if (cleanSlot.isNotEmpty() && cleanName.isNotEmpty()) {
                cleanAttachments[cleanSlot] = cleanName.take(80)
            }
        }
        if (cleanAttachments.isEmpty()) return null
        val cleanName = setup.name.trim().ifEmpty { "Custom Setup" }.take(60)
        return AttachedLoadoutSetup(
            name = cleanName,
            attachments = cleanAttachments.toMap(),
        )
    }

    fun encodeCommentsMap(
        commentsByWeapon: Map<String, List<CommunityComment>>,
        maxWeapons: Int = MAX_COMMENT_WEAPONS,
        maxCommentsPerWeapon: Int = MAX_COMMENTS_PER_WEAPON,
    ): String {
        val root = JSONObject()
        var weaponCount = 0
        commentsByWeapon.forEach { (rawWeaponId, comments) ->
            if (weaponCount >= maxWeapons) return@forEach
            val cleanWeaponId = rawWeaponId.trim()
            if (cleanWeaponId.isEmpty() || comments.isEmpty()) return@forEach

            val array = JSONArray()
            comments
                .asSequence()
                .filter { it.id.isNotBlank() && (it.text.isNotBlank() || it.attachedSetup != null) }
                .distinctBy { it.id }
                .take(maxCommentsPerWeapon)
                .forEach { comment ->
                    val tagsArray = JSONArray()
                    comment.tags
                        .asSequence()
                        .map { it.trim().uppercase() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .forEach { tagsArray.put(it) }

                    val obj = JSONObject()
                        .put("id", comment.id.trim())
                        .put("author", comment.author.trim().ifEmpty { "Operator" })
                        .put("text", comment.text.trim())
                        .put("tags", tagsArray)
                        .put("upvotes", comment.upvotes.coerceAtLeast(0))
                        .put("isUpvotedByMe", comment.isUpvotedByMe)
                        .put("createdAtEpochMs", comment.createdAtEpochMs.coerceAtLeast(0L))

                    sanitizeAttachedSetup(comment.attachedSetup)?.let { cleanSetup ->
                        val attObj = JSONObject()
                        cleanSetup.attachments.forEach { (slot, name) ->
                            attObj.put(slot, name)
                        }
                        obj.put(
                            "attachedSetup",
                            JSONObject()
                                .put("name", cleanSetup.name)
                                .put("attachments", attObj),
                        )
                    }
                    array.put(obj)
                }

            if (array.length() > 0) {
                root.put(cleanWeaponId, array)
                weaponCount++
            }
        }
        return root.toString()
    }

    fun decodeCommentsMap(
        raw: String?,
        maxWeapons: Int = MAX_COMMENT_WEAPONS,
        maxCommentsPerWeapon: Int = MAX_COMMENTS_PER_WEAPON,
    ): Map<String, List<CommunityComment>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext() && size < maxWeapons) {
                    val weaponId = keys.next().trim()
                    if (weaponId.isEmpty()) continue
                    val array = root.optJSONArray(weaponId) ?: continue
                    val parsedList = buildList {
                        for (i in 0 until array.length()) {
                            if (size >= maxCommentsPerWeapon) break
                            val obj = array.optJSONObject(i) ?: continue
                            val id = obj.optString("id", "").trim()
                            val text = obj.optString("text", "").trim()
                            val setup = parseAttachedSetupJson(obj.optJSONObject("attachedSetup"))
                            if (id.isEmpty() || (text.isEmpty() && setup == null)) continue
                            val author = obj.optString("author", "Operator").trim().ifEmpty { "Operator" }
                            val tagsArray = obj.optJSONArray("tags")
                            val tags = buildList {
                                if (tagsArray != null) {
                                    for (t in 0 until tagsArray.length()) {
                                        val cleanTag = tagsArray.optString(t, "").trim().uppercase()
                                        if (cleanTag.isNotEmpty() && !contains(cleanTag)) {
                                            add(cleanTag)
                                        }
                                    }
                                }
                            }
                            add(
                                CommunityComment(
                                    id = id,
                                    author = author,
                                    text = text,
                                    tags = tags,
                                    upvotes = obj.optInt("upvotes", 0).coerceAtLeast(0),
                                    isUpvotedByMe = obj.optBoolean("isUpvotedByMe", false),
                                    createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L).coerceAtLeast(0L),
                                    attachedSetup = setup,
                                ),
                            )
                        }
                    }
                    if (parsedList.isNotEmpty()) {
                        put(weaponId, parsedList)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun addComment(
        current: Map<String, List<CommunityComment>>,
        weaponId: String,
        author: String,
        text: String,
        tags: List<String>,
        createdAtEpochMs: Long = System.currentTimeMillis(),
        commentId: String = UUID.randomUUID().toString(),
        maxWeapons: Int = MAX_COMMENT_WEAPONS,
        maxCommentsPerWeapon: Int = MAX_COMMENTS_PER_WEAPON,
        attachedSetup: AttachedLoadoutSetup? = null,
    ): Map<String, List<CommunityComment>> {
        val cleanWeaponId = weaponId.trim()
        val cleanText = text.trim()
        val cleanSetup = sanitizeAttachedSetup(attachedSetup)
        if (cleanWeaponId.isEmpty() || (cleanText.isEmpty() && cleanSetup == null)) return current

        val normalizedComment = CommunityComment(
            id = commentId.trim().ifEmpty { UUID.randomUUID().toString() },
            author = author.trim().ifEmpty { "Operator" },
            text = cleanText,
            tags = tags.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct(),
            upvotes = 1,
            isUpvotedByMe = true,
            createdAtEpochMs = createdAtEpochMs.coerceAtLeast(0L),
            attachedSetup = cleanSetup,
        )

        val existing = current[cleanWeaponId].orEmpty()
        val updatedList = (listOf(normalizedComment) + existing.filterNot { it.id == normalizedComment.id })
            .take(maxCommentsPerWeapon)

        val updatedMap = current.toMutableMap()
        if (cleanWeaponId !in updatedMap && updatedMap.size >= maxWeapons) {
            val oldestWeapon = updatedMap.keys.firstOrNull()
            if (oldestWeapon != null) updatedMap.remove(oldestWeapon)
        }
        updatedMap[cleanWeaponId] = updatedList
        return updatedMap.toMap()
    }

    fun toggleUpvote(
        current: Map<String, List<CommunityComment>>,
        weaponId: String,
        commentId: String,
    ): Map<String, List<CommunityComment>> {
        val cleanWeaponId = weaponId.trim()
        val cleanCommentId = commentId.trim()
        if (cleanWeaponId.isEmpty() || cleanCommentId.isEmpty()) return current
        val existingList = current[cleanWeaponId] ?: return current

        var changed = false
        val updatedList = existingList.map { comment ->
            if (comment.id == cleanCommentId) {
                changed = true
                if (comment.isUpvotedByMe) {
                    comment.copy(
                        upvotes = (comment.upvotes - 1).coerceAtLeast(0),
                        isUpvotedByMe = false,
                    )
                } else {
                    comment.copy(
                        upvotes = comment.upvotes + 1,
                        isUpvotedByMe = true,
                    )
                }
            } else {
                comment
            }
        }
        if (!changed) return current
        return current.toMutableMap().apply {
            this[cleanWeaponId] = updatedList
        }.toMap()
    }

    fun sortComments(comments: List<CommunityComment>, order: CommentSortOrder): List<CommunityComment> =
        when (order) {
            CommentSortOrder.TOP -> comments.sortedWith(
                compareByDescending<CommunityComment> { it.upvotes }
                    .thenByDescending { it.createdAtEpochMs },
            )
            CommentSortOrder.NEWEST -> comments.sortedByDescending { it.createdAtEpochMs }
        }

    fun formatTimestamp(
        createdAtEpochMs: Long,
        locale: Locale = Locale.getDefault(),
    ): String {
        if (createdAtEpochMs <= 0L) return "—"
        return SimpleDateFormat("dd.MM.yyyy · HH:mm", locale).format(Date(createdAtEpochMs))
    }

    private val CLOUD_TAGS_LINE_REGEX = Regex(
        pattern = "^\\[TAGS:\\s*([^\\]\\r\\n]+)\\]$",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val CLOUD_SETUP_LINE_REGEX = Regex(
        pattern = "^\\[SETUP:\\s*(\\{.+\\})\\]$",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    fun encodeCloudReviewComment(
        text: String,
        tags: List<String>,
        attachedSetup: AttachedLoadoutSetup? = null,
    ): String {
        val cleanText = text.trim()
        val cleanTags = tags
            .asSequence()
            .map { it.trim().uppercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
        val cleanSetup = sanitizeAttachedSetup(attachedSetup)

        val lines = mutableListOf<String>()
        if (cleanTags.isNotEmpty()) {
            lines.add("[TAGS: ${cleanTags.joinToString(", ")}]")
        }
        if (cleanSetup != null) {
            val slotsObj = JSONObject()
            cleanSetup.attachments.forEach { (slot, att) ->
                slotsObj.put(slot, att)
            }
            val setupObj = JSONObject()
                .put("n", cleanSetup.name)
                .put("s", slotsObj)
            lines.add("[SETUP: $setupObj]")
        }
        if (cleanText.isNotEmpty()) {
            lines.add(cleanText)
        }
        return lines.joinToString("\n")
    }

    fun decodeCloudReviewComment(rawComment: String?, rating: Int? = null): Pair<String, List<String>> {
        val payload = decodeCloudReviewPayload(rawComment, rating)
        return payload.text to payload.tags
    }

    fun decodeCloudReviewPayload(
        rawComment: String?,
        rating: Int? = null,
    ): DecodedCloudReviewPayload {
        val trimmed = rawComment?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            val ratingText = rating?.let { "★ $it/5" }.orEmpty()
            return DecodedCloudReviewPayload(text = ratingText, tags = emptyList(), attachedSetup = null)
        }

        val lines = trimmed.lines()
        var index = 0
        val parsedTags = linkedSetOf<String>()
        var parsedSetup: AttachedLoadoutSetup? = null

        while (index < lines.size) {
            val line = lines[index].trim()
            if (line.isEmpty()) {
                index++
                continue
            }
            val tagsMatch = CLOUD_TAGS_LINE_REGEX.matchEntire(line)
            if (tagsMatch != null) {
                tagsMatch.groupValues[1]
                    .split(",")
                    .asSequence()
                    .map { it.trim().uppercase(Locale.ROOT) }
                    .filter { it.isNotEmpty() }
                    .forEach { parsedTags.add(it) }
                index++
                continue
            }
            val setupMatch = CLOUD_SETUP_LINE_REGEX.matchEntire(line)
            if (setupMatch != null) {
                if (parsedSetup == null) {
                    parsedSetup = parseCompactCloudSetupJson(setupMatch.groupValues[1])
                }
                index++
                continue
            }
            break
        }

        val body = lines.drop(index).joinToString("\n").trim()
        return DecodedCloudReviewPayload(
            text = body,
            tags = parsedTags.toList(),
            attachedSetup = parsedSetup,
        )
    }

    fun parseIsoTimestampEpochMs(isoTimestamp: String?): Long {
        val clean = isoTimestamp?.trim().orEmpty()
        if (clean.isEmpty()) return 0L
        return runCatching {
            OffsetDateTime.parse(clean).toInstant().toEpochMilli()
        }.recoverCatching {
            Instant.parse(clean).toEpochMilli()
        }.getOrDefault(0L)
    }

    fun fromCloudReview(
        review: CommunityReview,
        isUpvotedByMe: Boolean = false,
    ): CommunityComment? {
        val decoded = decodeCloudReviewPayload(review.comment, review.rating)
        if (decoded.text.isBlank() && decoded.tags.isEmpty() && decoded.attachedSetup == null) return null
        val timestampIso = review.updatedAt.ifBlank { review.createdAt }
        val authorName = review.operatorName?.trim()?.takeIf { it.isNotEmpty() } ?: "Operator"
        return CommunityComment(
            id = review.id,
            author = authorName,
            text = decoded.text,
            tags = decoded.tags,
            upvotes = if (isUpvotedByMe) 1 else 0,
            isUpvotedByMe = isUpvotedByMe,
            createdAtEpochMs = parseIsoTimestampEpochMs(timestampIso),
            avatarId = review.avatarId?.trim()?.takeIf { it.isNotEmpty() },
            isCloud = true,
            status = review.status.trim().uppercase(Locale.ROOT).takeIf { it.isNotEmpty() },
            attachedSetup = decoded.attachedSetup,
        )
    }

    fun mergeWeaponComments(
        localByWeapon: Map<String, List<CommunityComment>>,
        cloudByWeapon: Map<String, List<CommunityComment>>,
        cloudUpvotedIds: Set<String> = emptySet(),
    ): Map<String, List<CommunityComment>> {
        val allWeapons = localByWeapon.keys + cloudByWeapon.keys
        if (allWeapons.isEmpty()) return emptyMap()
        return buildMap {
            allWeapons.forEach { weaponId ->
                val cloud = cloudByWeapon[weaponId].orEmpty().map { comment ->
                    val upvoted = comment.id in cloudUpvotedIds
                    if (comment.isUpvotedByMe == upvoted) {
                        comment
                    } else {
                        comment.copy(
                            isUpvotedByMe = upvoted,
                            upvotes = if (upvoted) 1 else 0,
                        )
                    }
                }
                val cloudIds = cloud.mapTo(mutableSetOf(), CommunityComment::id)
                val local = localByWeapon[weaponId].orEmpty().filterNot { it.id in cloudIds }
                val combined = cloud + local
                if (combined.isNotEmpty()) {
                    put(weaponId, combined)
                }
            }
        }
    }

    private fun parseAttachedSetupJson(obj: JSONObject?): AttachedLoadoutSetup? {
        if (obj == null) return null
        val name = obj.optString("name", "").trim()
        val attObj = obj.optJSONObject("attachments") ?: return null
        val map = linkedMapOf<String, String>()
        val keys = attObj.keys()
        while (keys.hasNext()) {
            val slot = keys.next()
            val value = attObj.optString(slot, "").trim()
            if (slot.isNotBlank() && value.isNotEmpty()) {
                map[slot] = value
            }
        }
        return sanitizeAttachedSetup(AttachedLoadoutSetup(name = name, attachments = map))
    }

    private fun parseCompactCloudSetupJson(rawJson: String): AttachedLoadoutSetup? {
        return runCatching {
            val obj = JSONObject(rawJson)
            val name = obj.optString("n", obj.optString("name", "")).trim()
            val slotsObj = obj.optJSONObject("s") ?: obj.optJSONObject("attachments") ?: return null
            val map = linkedMapOf<String, String>()
            val keys = slotsObj.keys()
            while (keys.hasNext()) {
                val slot = keys.next()
                val value = slotsObj.optString(slot, "").trim()
                if (slot.isNotBlank() && value.isNotEmpty()) {
                    map[slot] = value
                }
            }
            sanitizeAttachedSetup(AttachedLoadoutSetup(name = name, attachments = map))
        }.getOrNull()
    }
}
