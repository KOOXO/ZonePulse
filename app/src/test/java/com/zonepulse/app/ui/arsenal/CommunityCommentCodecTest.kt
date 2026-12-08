package com.zonepulse.app.ui.arsenal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class CommunityCommentCodecTest {

    @Test
    fun addCommentPreservesMultipleCommentsPerWeaponAndNormalizesTags() {
        var map = emptyMap<String, List<CommunityComment>>()
        map = CommunityCommentCodec.addComment(
            current = map,
            weaponId = "axion",
            author = "Operator",
            text = "Sehr starkes Setup für Rebirth!",
            tags = listOf("controller", "no recoil", "CONTROLLER"),
            createdAtEpochMs = 1_765_000_001_000L,
            commentId = "c-1",
        )
        map = CommunityCommentCodec.addComment(
            current = map,
            weaponId = "axion",
            author = "Ghost",
            text = "Nach dem Patch immer noch Laser.",
            tags = listOf("M&K"),
            createdAtEpochMs = 1_765_000_002_000L,
            commentId = "c-2",
        )

        val axionComments = map["axion"].orEmpty()
        assertEquals(2, axionComments.size)
        assertEquals("c-2", axionComments[0].id)
        assertEquals("c-1", axionComments[1].id)
        assertEquals(listOf("CONTROLLER", "NO RECOIL"), axionComments[1].tags)
        assertEquals(1, axionComments[0].upvotes)
        assertTrue(axionComments[0].isUpvotedByMe)
    }

    @Test
    fun encodeAndDecodeCommentsMapRoundTripsAndSurvivesMalformedJson() {
        val original = mapOf(
            "axion" to listOf(
                CommunityComment(
                    id = "c-1",
                    author = "Operator",
                    text = "Sehr starkes Setup für Caldera!",
                    tags = listOf("CONTROLLER", "NO RECOIL"),
                    upvotes = 7,
                    isUpvotedByMe = true,
                    createdAtEpochMs = 1_765_000_000_000L,
                ),
            ),
            "mx-9" to listOf(
                CommunityComment(
                    id = "c-2",
                    author = "Scout",
                    text = "Schnelle ADS im Nahkampf.",
                    tags = listOf(CommunityCommentCodec.TAG_APEX_CONVERSION),
                    upvotes = 3,
                    isUpvotedByMe = false,
                    createdAtEpochMs = 1_765_000_050_000L,
                ),
            ),
        )

        val encoded = CommunityCommentCodec.encodeCommentsMap(original)
        val decoded = CommunityCommentCodec.decodeCommentsMap(encoded)

        assertEquals(original, decoded)
        assertTrue(CommunityCommentCodec.decodeCommentsMap("not-valid-json").isEmpty())
        assertTrue(CommunityCommentCodec.decodeCommentsMap(null).isEmpty())
    }

    @Test
    fun toggleUpvoteIncrementsAndDecrementsSpecificCommentOnly() {
        val initial = mapOf(
            "axion" to listOf(
                CommunityComment(
                    id = "c-1",
                    author = "Operator",
                    text = "Test Kommentar",
                    tags = listOf("M&K"),
                    upvotes = 3,
                    isUpvotedByMe = false,
                    createdAtEpochMs = 1_765_000_000_000L,
                ),
                CommunityComment(
                    id = "c-2",
                    author = "Other",
                    text = "Zweiter Kommentar",
                    tags = emptyList(),
                    upvotes = 5,
                    isUpvotedByMe = true,
                    createdAtEpochMs = 1_765_000_001_000L,
                ),
            ),
        )

        val incremented = CommunityCommentCodec.toggleUpvote(initial, "axion", "c-1")
        val incFirst = incremented.getValue("axion").first { it.id == "c-1" }
        val incSecond = incremented.getValue("axion").first { it.id == "c-2" }
        assertEquals(4, incFirst.upvotes)
        assertTrue(incFirst.isUpvotedByMe)
        assertEquals(5, incSecond.upvotes)
        assertTrue(incSecond.isUpvotedByMe)

        val decremented = CommunityCommentCodec.toggleUpvote(incremented, "axion", "c-1")
        val decFirst = decremented.getValue("axion").first { it.id == "c-1" }
        assertEquals(3, decFirst.upvotes)
        assertFalse(decFirst.isUpvotedByMe)
    }

    @Test
    fun sortCommentsOrdersByTopAndNewest() {
        val comment1 = CommunityComment(
            id = "1",
            author = "User1",
            text = "First",
            tags = listOf("M&K"),
            upvotes = 2,
            createdAtEpochMs = 1_765_000_010_000L,
        )
        val comment2 = CommunityComment(
            id = "2",
            author = "User2",
            text = "Second",
            tags = listOf("NO RECOIL"),
            upvotes = 15,
            createdAtEpochMs = 1_765_000_020_000L,
        )
        val comment3 = CommunityComment(
            id = "3",
            author = "User3",
            text = "Third",
            tags = listOf("CONTROLLER"),
            upvotes = 8,
            createdAtEpochMs = 1_765_000_030_000L,
        )

        val list = listOf(comment1, comment2, comment3)

        val sortedTop = CommunityCommentCodec.sortComments(list, CommentSortOrder.TOP)
        assertEquals("2", sortedTop[0].id)
        assertEquals("3", sortedTop[1].id)
        assertEquals("1", sortedTop[2].id)

        val sortedNewest = CommunityCommentCodec.sortComments(list, CommentSortOrder.NEWEST)
        assertEquals("3", sortedNewest[0].id)
        assertEquals("2", sortedNewest[1].id)
        assertEquals("1", sortedNewest[2].id)
    }

    @Test
    fun quickTagsIncludeApexConversionAndFormatTimestampHandlesZero() {
        assertTrue(CommunityCommentCodec.TAG_APEX_CONVERSION in CommunityCommentCodec.QUICK_TAGS)
        assertEquals("APEX_CONVERSION", CommunityCommentCodec.TAG_APEX_CONVERSION)
        assertEquals("—", CommunityCommentCodec.formatTimestamp(0L, Locale.GERMANY))
        val formatted = CommunityCommentCodec.formatTimestamp(1_765_000_000_000L, Locale.GERMANY)
        assertTrue(formatted.contains("."))
        assertTrue(formatted.contains(":"))
    }

    @Test
    fun cloudReviewCommentEncodeDecodeRoundTripsTagsAndPlainComments() {
        val encodedWithTags = CommunityCommentCodec.encodeCloudReviewComment(
            text = "  Stabiler Midrange Beam!  ",
            tags = listOf("controller", "no recoil", "CONTROLLER"),
        )
        assertEquals("[TAGS: CONTROLLER, NO RECOIL]\nStabiler Midrange Beam!", encodedWithTags)

        val (decodedBody, decodedTags) = CommunityCommentCodec.decodeCloudReviewComment(encodedWithTags)
        assertEquals("Stabiler Midrange Beam!", decodedBody)
        assertEquals(listOf("CONTROLLER", "NO RECOIL"), decodedTags)

        val plain = CommunityCommentCodec.encodeCloudReviewComment("Einfach gut.", emptyList())
        assertEquals("Einfach gut.", plain)
        val (plainBody, plainTags) = CommunityCommentCodec.decodeCloudReviewComment(plain)
        assertEquals("Einfach gut.", plainBody)
        assertTrue(plainTags.isEmpty())

        val (ratingOnlyBody, ratingOnlyTags) = CommunityCommentCodec.decodeCloudReviewComment(null, rating = 5)
        assertEquals("★ 5/5", ratingOnlyBody)
        assertTrue(ratingOnlyTags.isEmpty())
    }

    @Test
    fun fromCloudReviewAndMergeCommentsPreserveOperatorIdentityAndLocalFallback() {
        val cloudReview = com.zonepulse.app.data.account.CommunityReview(
            id = "rev-1",
            userId = "user-1",
            contentType = "WEAPON",
            contentId = "ksv",
            rating = null,
            comment = "[TAGS: M&K, NACH PATCH]\nTop TTK im Nahkampf.",
            status = "PENDING",
            createdAt = "2026-12-07T22:00:00Z",
            updatedAt = "2026-12-07T22:15:00+00:00",
            operatorName = "tactical_fox",
            avatarId = "recon",
        )
        val mapped = CommunityCommentCodec.fromCloudReview(cloudReview)!!
        assertEquals("tactical_fox", mapped.author)
        assertEquals("recon", mapped.avatarId)
        assertEquals("PENDING", mapped.status)
        assertTrue(mapped.isCloud)
        assertEquals(listOf("M&K", "NACH PATCH"), mapped.tags)
        assertEquals("Top TTK im Nahkampf.", mapped.text)
        assertTrue(mapped.createdAtEpochMs > 0L)

        val merged = CommunityCommentCodec.mergeWeaponComments(
            localByWeapon = mapOf(
                "ksv" to listOf(
                    CommunityComment(id = "rev-1", author = "stale", text = "old"),
                    CommunityComment(id = "local-1", author = "Operator", text = "Offline report"),
                ),
            ),
            cloudByWeapon = mapOf("ksv" to listOf(mapped)),
            cloudUpvotedIds = setOf("rev-1"),
        )
        val list = merged.getValue("ksv")
        assertEquals(2, list.size)
        assertEquals("rev-1", list[0].id)
        assertTrue(list[0].isUpvotedByMe)
        assertEquals(1, list[0].upvotes)
        assertEquals("local-1", list[1].id)
    }

    @Test
    fun sanitizeAttachedSetupEnforcesMaxFiveSlotsAndNormalizesSlotIds() {
        val raw = AttachedLoadoutSetup(
            name = "  Laser Beam  ",
            attachments = linkedMapOf(
                "muzzle" to " Compensator ",
                "barrel" to "Long Barrel",
                "optic" to "Micro Red Dot",
                "underbarrel" to "Vertical Grip",
                "magazine" to "Ext Mag II",
                "stock" to "ShouldBeDropped",
                "rear_grip" to "",
            ),
        )
        val sanitized = CommunityCommentCodec.sanitizeAttachedSetup(raw)!!
        assertEquals("Laser Beam", sanitized.name)
        assertEquals(5, sanitized.attachments.size)
        assertEquals("Compensator", sanitized.attachments["MUZZLE"])
        assertFalse("STOCK" in sanitized.attachments)
        assertEquals(null, CommunityCommentCodec.sanitizeAttachedSetup(AttachedLoadoutSetup("Test", emptyMap())))
    }

    @Test
    fun encodeAndDecodeCommentsMapRoundTripsAttachedSetup() {
        val setup = AttachedLoadoutSetup(
            name = "Rebirth Beam",
            attachments = linkedMapOf(
                "MUZZLE" to "VT-7 Spiritfire",
                "BARREL" to "Bruen Heavy",
                "OPTIC" to "Jak Glassless",
                "UNDERBARREL" to "Bruen Heavy Support",
                "MAGAZINE" to "60 Round Mag",
            ),
        )
        val original = mapOf(
            "axion" to listOf(
                CommunityComment(
                    id = "c-setup-1",
                    author = "Operator",
                    text = "Mein 5-Slot-Setup für Rebirth.",
                    tags = listOf("CONTROLLER"),
                    upvotes = 4,
                    isUpvotedByMe = true,
                    createdAtEpochMs = 1_765_000_123_000L,
                    attachedSetup = setup,
                ),
            ),
        )

        val encoded = CommunityCommentCodec.encodeCommentsMap(original)
        val decoded = CommunityCommentCodec.decodeCommentsMap(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun cloudReviewPayloadRoundTripsTagsAndAttachedSetup() {
        val setup = AttachedLoadoutSetup(
            name = "Zero Recoil KSV",
            attachments = linkedMapOf(
                "MUZZLE" to "Compensator",
                "BARREL" to "Reinforced Barrel",
                "UNDERBARREL" to "Ranger Foregrip",
                "MAGAZINE" to "Extended Mag I",
                "REAR_GRIP" to "Ergonomic Grip",
            ),
        )
        val encoded = CommunityCommentCodec.encodeCloudReviewComment(
            text = "Kein Verziehen auf 40m.",
            tags = listOf("controller", "no recoil"),
            attachedSetup = setup,
        )
        assertTrue(encoded.contains("[TAGS: CONTROLLER, NO RECOIL]"))
        assertTrue(encoded.contains("[SETUP: "))

        val decoded = CommunityCommentCodec.decodeCloudReviewPayload(encoded)
        assertEquals("Kein Verziehen auf 40m.", decoded.text)
        assertEquals(listOf("CONTROLLER", "NO RECOIL"), decoded.tags)
        assertEquals(setup, decoded.attachedSetup)

        val cloudReview = com.zonepulse.app.data.account.CommunityReview(
            id = "rev-setup-1",
            userId = "u-1",
            contentType = "WEAPON",
            contentId = "ksv",
            rating = null,
            comment = encoded,
            status = "APPROVED",
            createdAt = "2026-12-08T00:00:00Z",
            updatedAt = "2026-12-08T00:00:00Z",
            operatorName = "ghost_recon",
            avatarId = "recon",
        )
        val mapped = CommunityCommentCodec.fromCloudReview(cloudReview)!!
        assertEquals(setup, mapped.attachedSetup)
        assertEquals("Kein Verziehen auf 40m.", mapped.text)
        assertEquals(listOf("CONTROLLER", "NO RECOIL"), mapped.tags)
    }
}
