package com.zonepulse.app.data.prefs

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.ui.map.MapTacticalChecklistBuilder
import com.zonepulse.app.ui.state.GamingPlatform
import com.zonepulse.app.ui.state.OcrScanFilter
import com.zonepulse.app.ui.state.ScannerReticleColor
import com.zonepulse.app.ui.state.ScannerReticleStyle
import com.zonepulse.app.ui.state.TtsUiConfig
import com.zonepulse.app.ui.theme.TacticalAccentPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UserStateDataStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(
        file: File,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    ): DataStoreUserStateRepository {
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope,
            produceFile = { file },
        )
        return DataStoreUserStateRepository(dataStore)
    }

    @Test
    fun defaultsUseSignalCyanPersonalAccentAndIndependentReticle() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "defaults.preferences_pb"))
        val state = repo.userState.first()

        assertEquals(TacticalAccentPreset.SIGNAL_CYAN, state.settings.personalAccentPreset)
        assertEquals(ScannerReticleStyle.CORNERS, state.settings.reticleStyle)
        assertEquals(ScannerReticleColor.HUD_ACCENT, state.settings.reticleColor)
        assertEquals(GamingPlatform.UNSET, state.settings.platform)
        assertEquals(GameMode.BattleRoyale, state.context.selectedMode)
        assertEquals("hajin-br", state.context.selectedMapId)
    }

    @Test
    fun persistedResurgenceContextIsMigratedToSelectableBattleRoyale() {
        val context = PersistedGameContext.validated(
            modeName = GameMode.Resurgence.name,
            mapId = "rebirth-res",
            patchId = null,
        )

        assertEquals(GameMode.BattleRoyale, context.selectedMode)
        assertEquals("hajin-br", context.selectedMapId)
    }

    @Test
    fun changingPersonalAccentDoesNotAlterReticleSettings() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "reticle_isolation.preferences_pb"))
        repo.saveReticleStyle(ScannerReticleStyle.CROSS)
        repo.saveReticleColor(ScannerReticleColor.TARGET_RED)
        repo.savePersonalAccentPreset(TacticalAccentPreset.NVG_GREEN)

        val state = repo.userState.first()
        assertEquals(TacticalAccentPreset.NVG_GREEN, state.settings.personalAccentPreset)
        assertEquals(ScannerReticleStyle.CROSS, state.settings.reticleStyle)
        assertEquals(ScannerReticleColor.TARGET_RED, state.settings.reticleColor)
    }

    @Test
    fun savesAndReadsContextSettingsFavoritesRecentsAndScanSnapshots() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "full_roundtrip.preferences_pb"))
        repo.saveGameContext(GameMode.BattleRoyale, "verdansk-br", "season-1-reloaded")
        repo.savePlatform(GamingPlatform.PS5)
        repo.saveOcrFilter(OcrScanFilter.FULL_FRAME)
        repo.saveTtsConfig(
            TtsUiConfig(
                enabled = true,
                radioStyle = false,
                soundCues = true,
                volume = 0.65f,
                selectedLanguageTag = "de-DE",
            ),
        )
        repo.toggleFavoritePoi("poi-bunker-11")
        repo.toggleFavoriteBuild("build-kilo-1")
        repo.toggleWatchedWeapon("axion")
        repo.recordRecentMap("verdansk-br")
        repo.recordRecentWeapon("weapon-kilo")
        repo.appendScanSnapshot(
            HistoricalScanSnapshot(
                scanId = "scan-1",
                scannedAtEpochMs = 1_765_000_000_000L,
                rawText = "BUNKER 11",
                normalizedText = "BUNKER 11",
                mapId = "verdansk-br",
                modeId = "BattleRoyale",
                patchIdAtScan = "season-1-reloaded",
                trustStatusAtScan = "COMMUNITY",
                dataOriginAtScan = "COMMUNITY_CURATED",
                matchedPoiId = "poi-bunker-11",
                matchedIntelId = "intel-bunker-11",
                titleAtScan = "Bunker 11",
            ),
        )

        val state = repo.userState.first()
        assertEquals(GameMode.BattleRoyale, state.context.selectedMode)
        assertEquals("verdansk-br", state.context.selectedMapId)
        assertEquals("season-1-reloaded", state.context.selectedPatchId)
        assertEquals(GamingPlatform.PS5, state.settings.platform)
        assertEquals(OcrScanFilter.FULL_FRAME, state.settings.ocrFilter)
        assertTrue(state.settings.tts.enabled)
        assertEquals(0.65f, state.settings.tts.volume, 0.001f)
        assertEquals("de-DE", state.settings.tts.selectedLanguageTag)
        assertEquals(setOf("poi-bunker-11"), state.favorites.favoritePoiIds)
        assertEquals(setOf("build-kilo-1"), state.favorites.favoriteBuildIds)
        assertEquals(setOf("axion"), state.favorites.watchedWeaponIds)
        assertEquals(listOf("verdansk-br"), state.recentMapIds)
        assertEquals(listOf("weapon-kilo"), state.recentWeaponIds)
        assertEquals(1, state.scanHistory.size)
        assertEquals("COMMUNITY", state.scanHistory.first().trustStatusAtScan)
    }

    @Test
    fun setsTogglesAndClearsWeaponPulseVotesPersistently() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "pulse_votes.preferences_pb"))

        repo.setWeaponPulseVote("axion", 1)
        var state = repo.userState.first()
        assertEquals(mapOf("axion" to 1), state.favorites.weaponPulseVotes)

        repo.setWeaponPulseVote("axion", -1)
        repo.setWeaponPulseVote("mx-9", 1)
        state = repo.userState.first()
        assertEquals(mapOf("axion" to -1, "mx-9" to 1), state.favorites.weaponPulseVotes)

        repo.setWeaponPulseVote("axion", 0)
        state = repo.userState.first()
        assertEquals(mapOf("mx-9" to 1), state.favorites.weaponPulseVotes)
    }

    @Test
    fun savesUpdatesAndDeletesBlueprintsInVaultPersistently() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "blueprint_vault.preferences_pb"))

        val first = SavedWeaponBlueprint(
            id = "bp-shadow",
            blueprintName = "Shadow Ops",
            baseWeaponId = "patriot-xmr",
            baseWeaponName = "Patriot XMR",
            weaponClass = "AR",
            source = BlueprintSource.SHOP,
            attachments = mapOf("MUZZLE" to "Bruen R12 Gen. 4", "OPTIC" to "VLK Trimmer"),
            savedAtEpochMs = 1_765_000_010_000L,
        )
        val second = SavedWeaponBlueprint(
            id = "bp-neon",
            blueprintName = "Neon Pulse",
            baseWeaponId = "ppsh-41",
            baseWeaponName = "PPSh-41",
            weaponClass = "SMG",
            source = BlueprintSource.BATTLE_PASS,
            attachments = mapOf("MAGAZINE" to "53 Round Mag"),
            savedAtEpochMs = 1_765_000_020_000L,
        )

        repo.saveBlueprint(first)
        repo.saveBlueprint(second)

        var state = repo.userState.first()
        assertEquals(2, state.savedBlueprints.size)
        assertEquals("bp-neon", state.savedBlueprints.first().id)
        assertEquals(BlueprintSource.SHOP, state.savedBlueprints[1].source)
        assertEquals("Bruen R12 Gen. 4", state.savedBlueprints[1].attachments["MUZZLE"])

        // Upsert updates existing blueprint without duplicating
        repo.saveBlueprint(first.copy(blueprintName = "Shadow Ops v2"))
        state = repo.userState.first()
        assertEquals(2, state.savedBlueprints.size)
        assertEquals("Shadow Ops v2", state.savedBlueprints.first().blueprintName)

        // Delete removes only the targeted blueprint
        repo.deleteBlueprint("bp-shadow")
        state = repo.userState.first()
        assertEquals(1, state.savedBlueprints.size)
        assertEquals("bp-neon", state.savedBlueprints.first().id)
    }

    @Test
    fun togglesEventRewardClaimsPersistently() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "event_claims.preferences_pb"))

        repo.toggleEventRewardClaimed("seed-rew-jak-barrage")
        repo.toggleEventRewardClaimed("seed-rew-patriot-breacher")

        var state = repo.userState.first()
        assertEquals(
            setOf("seed-rew-jak-barrage", "seed-rew-patriot-breacher"),
            state.claimedEventRewardIds,
        )

        repo.toggleEventRewardClaimed("seed-rew-jak-barrage")
        state = repo.userState.first()
        assertEquals(
            setOf("seed-rew-patriot-breacher"),
            state.claimedEventRewardIds,
        )
    }

    @Test
    fun addsWeaponCommentsTogglesUpvotesAndPersistsNotificationPromptFlag() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "weapon_comments.preferences_pb"))

        repo.addWeaponComment(
            weaponId = "axion",
            author = "Operator",
            text = "Stark auf Mid-Range.",
            tags = listOf("CONTROLLER", "NO RECOIL"),
        )
        repo.addWeaponComment(
            weaponId = "axion",
            author = "Operator",
            text = "Auch im Endgame stabil.",
            tags = listOf("NACH PATCH"),
        )

        var state = repo.userState.first()
        val comments = state.weaponComments["axion"].orEmpty()
        assertEquals(2, comments.size)
        assertEquals("Auch im Endgame stabil.", comments[0].text)
        assertEquals(1, comments[0].upvotes)
        assertTrue(comments[0].isUpvotedByMe)

        val targetId = comments[0].id
        repo.toggleWeaponCommentUpvote("axion", targetId)
        state = repo.userState.first()
        val toggled = state.weaponComments.getValue("axion").first { it.id == targetId }
        assertEquals(0, toggled.upvotes)
        assertEquals(false, toggled.isUpvotedByMe)

        assertEquals(false, state.notificationPermissionPrompted)
        repo.markNotificationPermissionPrompted()
        state = repo.userState.first()
        assertTrue(state.notificationPermissionPrompted)
    }

    @Test
    fun favoriteBuildsRecentWeaponsAndChecklistStatesSurviveRepositoryRestartAndIsolateScopes() = runBlocking {
        val targetFile = File(tempFolder.root, "restart_persistence.preferences_pb")
        val firstJob = SupervisorJob()
        val firstRepo = createRepository(targetFile, CoroutineScope(Dispatchers.IO + firstJob))

        // Favorites & recent weapons with deduplication
        firstRepo.toggleFavoriteBuild("build-axion-br")
        firstRepo.toggleFavoriteBuild("build-mx9-res")
        firstRepo.recordRecentWeapon("axion")
        firstRepo.recordRecentWeapon("mx-9")
        firstRepo.recordRecentWeapon("axion")

        // Distinct checklist keys per map / mode / POI
        val verdanskBrKey = MapTacticalChecklistBuilder.checklistKey("verdansk-br", "BattleRoyale", "poi:bunker-01")
        val verdanskResKey = MapTacticalChecklistBuilder.checklistKey("verdansk-br", "Resurgence", "poi:bunker-01")
        val rebirthKey = MapTacticalChecklistBuilder.checklistKey("rebirth-res", "Resurgence", "poi:bioweapons")

        val verdanskBrChecklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "bunker-01",
            poiName = "Bunker 01",
            categoryName = "BUNKER",
            sector = "A4",
        ).toggleStep("1")

        val verdanskResChecklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "bunker-01",
            poiName = "Bunker 01",
            categoryName = "BUNKER",
            sector = "A4",
        ).toggleStep("2")

        val rebirthChecklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "bioweapons",
            poiName = "Bioweapons Lab",
            categoryName = "KEYCARD_DOOR",
            sector = "B2",
        ).toggleStep("1").toggleStep("3")

        firstRepo.saveChecklistState(verdanskBrKey, verdanskBrChecklist)
        firstRepo.saveChecklistState(verdanskResKey, verdanskResChecklist)
        firstRepo.saveChecklistState(rebirthKey, rebirthChecklist)

        // Cancel first process DataStore scope before opening fresh instance on the same file
        firstJob.cancelAndJoin()

        val secondJob = SupervisorJob()
        val restartedRepo = createRepository(targetFile, CoroutineScope(Dispatchers.IO + secondJob))
        val reloaded = restartedRepo.userState.first()

        assertEquals(setOf("build-axion-br", "build-mx9-res"), reloaded.favorites.favoriteBuildIds)
        assertEquals(listOf("axion", "mx-9"), reloaded.recentWeaponIds)

        assertEquals(3, reloaded.checklistStates.size)
        assertTrue(reloaded.checklistStates.getValue(verdanskBrKey).steps[0].isDone)
        assertEquals(false, reloaded.checklistStates.getValue(verdanskBrKey).steps[1].isDone)
        assertEquals(false, reloaded.checklistStates.getValue(verdanskResKey).steps[0].isDone)
        assertTrue(reloaded.checklistStates.getValue(verdanskResKey).steps[1].isDone)
        assertEquals(2, reloaded.checklistStates.getValue(rebirthKey).completedCount)

        // Toggle favorite off and verify persistence after another reload
        restartedRepo.toggleFavoriteBuild("build-axion-br")
        secondJob.cancelAndJoin()

        val thirdJob = SupervisorJob()
        val finalState = createRepository(targetFile, CoroutineScope(Dispatchers.IO + thirdJob)).userState.first()
        assertEquals(setOf("build-mx9-res"), finalState.favorites.favoriteBuildIds)
        thirdJob.cancelAndJoin()
    }

    @Test
    fun corruptionHandlerRecoversCleanlyFromMalformedProtobufFile() = runBlocking {
        val targetFile = File(tempFolder.root, "corrupted.preferences_pb")
        targetFile.writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x7F, -0x80))

        val repo = createRepository(targetFile)
        val recovered = repo.userState.first()
        assertEquals(TacticalAccentPreset.SIGNAL_CYAN, recovered.settings.personalAccentPreset)
        assertEquals(GamingPlatform.UNSET, recovered.settings.platform)
    }
}
