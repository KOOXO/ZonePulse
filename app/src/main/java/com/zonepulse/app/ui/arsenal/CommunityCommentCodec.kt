package com.zonepulse.app.ui.arsenal

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class CommentSortOrder {
    TOP,
    NEWEST,
}

data class CommunityComment(
    val id: String,
    val author: String,
    val text: String,
    val tags: List<String> = emptyList(),
    val upvotes: Int = 0,
    val isUpvotedByMe: Boolean = false,
    val createdAtEpochMs: Long = 0L,
)

object CommunityCommentCodec {

    const val TAG_APEX_CONVERSION = "APEX_CONVERSION"
    val QUICK_TAGS = listOf("CONTROLLER", "M&K", "NACH PATCH", "NO RECOIL", "SNIPER SUPPORT", TAG_APEX_CONVERSION)
    const val MAX_COMMENT_WEAPONS = 100
    const val MAX_COMMENTS_PER_WEAPON = 50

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
                .filter { it.id.isNotBlank() && it.text.isNotBlank() }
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
                            if (id.isEmpty() || text.isEmpty()) continue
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
    ): Map<String, List<CommunityComment>> {
        val cleanWeaponId = weaponId.trim()
        val cleanText = text.trim()
        if (cleanWeaponId.isEmpty() || cleanText.isEmpty()) return current

        val normalizedComment = CommunityComment(
            id = commentId.trim().ifEmpty { UUID.randomUUID().toString() },
            author = author.trim().ifEmpty { "Operator" },
            text = cleanText,
            tags = tags.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct(),
            upvotes = 1,
            isUpvotedByMe = true,
            createdAtEpochMs = createdAtEpochMs.coerceAtLeast(0L),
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
}
