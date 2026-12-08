package com.zonepulse.app.data

import android.content.Context
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.data.sync.CatalogSyncRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONException
import java.io.FileNotFoundException
import javax.inject.Inject
import javax.inject.Singleton

internal interface CatalogSeedBackend {
    suspend fun getCatalogVersion(): Int?
    suspend fun getCatalogState(): CatalogStateEntity?
    suspend fun getWeaponCount(): Int
    suspend fun readSeedBytes(): ByteArray
    suspend fun importSeedBytes(rawBytes: ByteArray, allowSameVersion: Boolean)
}

/** Versioned, source-backed facts loaded from bundled catalog-seed.json without overwriting user loadouts. */
@Singleton
class OfficialCatalogSeeder internal constructor(
    private val backend: CatalogSeedBackend,
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        dao: GameCatalogDao,
        syncRepository: CatalogSyncRepository,
    ) : this(
        backend = object : CatalogSeedBackend {
            override suspend fun getCatalogVersion(): Int? = dao.getCatalogVersion()
            override suspend fun getCatalogState(): CatalogStateEntity? = dao.getCatalogState()
            override suspend fun getWeaponCount(): Int = dao.getWeaponCount()
            override suspend fun readSeedBytes(): ByteArray =
                context.assets.open(SEED_ASSET_PATH).use { it.readBytes() }
            override suspend fun importSeedBytes(rawBytes: ByteArray, allowSameVersion: Boolean) {
                syncRepository.importFromCatalogBytes(
                    rawBytes = rawBytes,
                    markAsSeeded = true,
                    allowSameVersion = allowSameVersion,
                )
            }
        },
    )

    private val seedMutex = Mutex()
    private val mutableBootstrapState = MutableStateFlow<CatalogBootstrapState>(CatalogBootstrapState.Seeding)
    val bootstrapState: StateFlow<CatalogBootstrapState> = mutableBootstrapState.asStateFlow()

    suspend fun seedIfOutdated(forceReseed: Boolean = false): CatalogBootstrapState =
        seedWithAutoRetry(maxAttempts = 1, forceReseed = forceReseed)

    suspend fun retrySeed(): CatalogBootstrapState =
        seedWithAutoRetry(maxAttempts = RETRY_MAX_ATTEMPTS, forceReseed = true)

    suspend fun seedWithAutoRetry(
        maxAttempts: Int = DEFAULT_AUTO_RETRY_ATTEMPTS,
        forceReseed: Boolean = false,
    ): CatalogBootstrapState = seedMutex.withLock {
        val currentVersion = runCatching { backend.getCatalogVersion() ?: 0 }.getOrDefault(0)
        val currentState = runCatching { backend.getCatalogState() }.getOrNull()
        val currentWeaponCount = runCatching { backend.getWeaponCount() }.getOrDefault(0)

        val needsRepair = currentWeaponCount <= 0 || currentState == null
        val needsSeed = forceReseed || currentVersion < VERSION || needsRepair

        if (!needsSeed) {
            val ready = CatalogBootstrapState.Ready(
                catalogVersion = currentVersion,
                patchId = currentState.patchId,
                patchLabel = currentState.patchLabel,
                weaponCount = currentWeaponCount,
            )
            mutableBootstrapState.value = ready
            return@withLock ready
        }

        if (currentWeaponCount <= 0) {
            mutableBootstrapState.value = CatalogBootstrapState.Seeding
        }

        val boundedAttempts = maxAttempts.coerceAtLeast(1)
        var lastError: Throwable? = null
        var attemptsRun = 0
        val allowSameVersion = forceReseed || currentVersion >= VERSION

        for (attempt in 1..boundedAttempts) {
            attemptsRun = attempt
            try {
                val rawBytes = backend.readSeedBytes()
                backend.importSeedBytes(rawBytes = rawBytes, allowSameVersion = allowSameVersion)
                val nextVersion = backend.getCatalogVersion() ?: VERSION
                val nextState = backend.getCatalogState()
                val nextWeaponCount = backend.getWeaponCount()
                check(nextWeaponCount > 0 && nextState != null) {
                    "Seed import completed without catalog weapons or catalog state."
                }
                val ready = CatalogBootstrapState.Ready(
                    catalogVersion = nextVersion,
                    patchId = nextState.patchId,
                    patchLabel = nextState.patchLabel,
                    weaponCount = nextWeaponCount,
                )
                mutableBootstrapState.value = ready
                return@withLock ready
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                lastError = error
                if (isNonRetryableSeedError(error) || attempt == boundedAttempts) {
                    break
                }
                val backoffMs = RETRY_BASE_BACKOFF_MS * attempt
                delayFn(backoffMs)
            }
        }

        val fallbackVersion = runCatching { backend.getCatalogVersion() ?: 0 }.getOrDefault(0)
        val fallbackState = runCatching { backend.getCatalogState() }.getOrNull()
        val fallbackWeapons = runCatching { backend.getWeaponCount() }.getOrDefault(0)
        if (fallbackWeapons > 0 && fallbackState != null) {
            val cachedReady = CatalogBootstrapState.Ready(
                catalogVersion = fallbackVersion,
                patchId = fallbackState.patchId,
                patchLabel = fallbackState.patchLabel,
                weaponCount = fallbackWeapons,
                hadSeedErrorWithCachedFallback = true,
            )
            mutableBootstrapState.value = cachedReady
            return@withLock cachedReady
        }

        val failed = CatalogBootstrapState.Failed(
            reason = lastError?.message?.takeIf { it.isNotBlank() }
                ?: "Local catalog seed failed.",
            attemptCount = attemptsRun,
        )
        mutableBootstrapState.value = failed
        return@withLock failed
    }

    suspend fun refreshStateFromRoom(): CatalogBootstrapState = seedMutex.withLock {
        val version = runCatching { backend.getCatalogVersion() ?: 0 }.getOrDefault(0)
        val state = runCatching { backend.getCatalogState() }.getOrNull()
        val weapons = runCatching { backend.getWeaponCount() }.getOrDefault(0)
        if (weapons > 0 && state != null) {
            val ready = CatalogBootstrapState.Ready(
                catalogVersion = version,
                patchId = state.patchId,
                patchLabel = state.patchLabel,
                weaponCount = weapons,
            )
            mutableBootstrapState.value = ready
            return@withLock ready
        }
        return@withLock mutableBootstrapState.value
    }

    private fun isNonRetryableSeedError(error: Throwable): Boolean =
        error is FileNotFoundException ||
            error is JSONException ||
            error is IllegalArgumentException

    companion object {
        const val VERSION = 6
        const val CURRENT_PATCH_ID = "season-1-reloaded"
        const val SEED_ASSET_PATH = "catalog-seed.json"
        internal const val DEFAULT_AUTO_RETRY_ATTEMPTS = 3
        private const val RETRY_MAX_ATTEMPTS = 2
        private const val RETRY_BASE_BACKOFF_MS = 250L

        private const val SEASON_URL =
            "https://www.callofduty.com/en/blog/2026/11/call-of-duty-modern-warfare-4-warzone-season-1"
        private const val PATCH_URL =
            "https://www.callofduty.com/patchnotes/2026/11/call-of-duty-mw4-warzone-season-1-patch-notes"
        private const val RELOADED_URL =
            "https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes"
        private const val DMZ_URL = "https://www.callofduty.com/guides/modernwarfare4/dmz-maps/hajin"
        private const val CHECKED_AT = "2026-12-04"
        private const val RELOADED_CHECKED_AT = "2026-12-05"
        private const val RELOADED_PUBLISHED_AT = "2026-12-02"

        val sources = listOf(
            ContentSourceEntity("cod-season-1", SEASON_URL, "Call of Duty · Season 1", CHECKED_AT),
            ContentSourceEntity("cod-patch-season-1", PATCH_URL, "Call of Duty · Season 1 Patch Notes", RELOADED_CHECKED_AT),
            ContentSourceEntity("cod-season-1-reloaded", RELOADED_URL, "Call of Duty · Season 1 Reloaded", RELOADED_CHECKED_AT),
            ContentSourceEntity("cod-dmz-hajin", DMZ_URL, "Call of Duty · DMZ Hajin Guide", CHECKED_AT),
        )

        val maps = listOf(
            GameMapEntity("hajin-br", "Hajin", "BATTLE_ROYALE", "Battle Royale", "cod-season-1", VERSION),
            GameMapEntity("verdansk-br", "Verdansk", "BATTLE_ROYALE", "Returning in Season 1", "cod-season-1", VERSION),
            GameMapEntity("hajin-dmz", "Hajin", "DMZ", "DMZ operations in Hajin", "cod-dmz-hajin", VERSION),
            GameMapEntity("x01-dmz", "X01", "DMZ", "Underground facility beneath Hajin", "cod-season-1-reloaded", VERSION),
        )

        val apexAttachments = listOf(
            ApexAttachmentEntity(
                id = "hyeon-auto",
                name = "Hyeon Auto",
                weapon = "Hyeon Burst",
                effect = "Converts burst fire to full-auto fire.",
                availability = "Season 1 Event",
                blockedSlots = "",
                sourceId = "cod-patch-season-1",
                dataVersion = VERSION,
            ),
            ApexAttachmentEntity(
                id = "kastov-545",
                name = "Kastov 545",
                weapon = "Kastov 762",
                effect = "Converts caliber to 5.45×39 mm ammunition.",
                availability = "Season 1 Event",
                blockedSlots = "",
                sourceId = "cod-patch-season-1",
                dataVersion = VERSION,
            ),
            ApexAttachmentEntity(
                id = "csg-crossfire",
                name = "CSG Crossfire",
                weapon = "CSG-35",
                effect = "Dual-wield akimbo CSG-35 SMGs, trading accuracy for close-range fire volume.",
                availability = "Season 1 · Battle Pass",
                blockedSlots = "",
                sourceId = "cod-patch-season-1",
                dataVersion = VERSION,
            ),
            ApexAttachmentEntity(
                id = "jak-barrage",
                name = "JAK Barrage",
                weapon = "JAK 12",
                effect = "Fires adhesive explosive charges onto surfaces and targets.",
                availability = "Season 1 Reloaded · Event Pass (In-Season)",
                blockedSlots = "LASER",
                sourceId = "cod-season-1-reloaded",
                dataVersion = VERSION,
            ),
            ApexAttachmentEntity(
                id = "m16-burst",
                name = "M16 Burst",
                weapon = "M4",
                effect = "Swaps full-auto fire for controlled bursts.",
                availability = "Season 1 Reloaded · Event Pass (In-Season)",
                blockedSlots = "",
                sourceId = "cod-season-1-reloaded",
                dataVersion = VERSION,
            ),
        )

        val weapons = listOf(
            WeaponEntity("axion", "Axion", "AR", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("cronen-osprey", "Cronen Osprey", "AR", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("patriot-xmr", "Patriot XMR", "AR", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("hyeon-burst", "Hyeon Burst", "AR", null, "cod-patch-season-1", VERSION),
            WeaponEntity("kastov-762", "Kastov 762", "AR", null, "cod-patch-season-1", VERSION),
            WeaponEntity("m4", "M4", "AR", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("ppsh-41", "PPSh-41", "SMG", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("csg-35", "CSG-35", "SMG", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("iso-nightshade", "ISO Nightshade", "SMG", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("wz-55-striga", "WZ.55 Striga", "SMG", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("vel-46", "VEL 46", "SMG", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("astaroth-57", "Astaroth .57", "Sniper", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("kg-7-vulcan", "KG-7 Vulcan", "Sniper", null, "cod-season-1-reloaded", VERSION),
            WeaponEntity("jak-12", "JAK 12", "Shotgun", null, "cod-season-1-reloaded", VERSION),
        )

        val weaponAttachments = listOf(
            WeaponAttachmentEntity(
                id = "hyeon-auto",
                name = "Hyeon Auto",
                slotId = "APEX",
                effect = "Converts burst fire to full-auto fire.",
                availabilityStatus = "LIVE",
                sourceId = "cod-patch-season-1",
                dataVersion = VERSION,
                blockedSlots = "",
            ),
            WeaponAttachmentEntity(
                id = "kastov-545",
                name = "Kastov 545",
                slotId = "APEX",
                effect = "Converts caliber to 5.45×39 mm ammunition.",
                availabilityStatus = "LIVE",
                sourceId = "cod-patch-season-1",
                dataVersion = VERSION,
                blockedSlots = "",
            ),
            WeaponAttachmentEntity(
                id = "csg-crossfire",
                name = "CSG Crossfire",
                slotId = "APEX",
                effect = "Dual-wield akimbo CSG-35 SMGs, trading accuracy for close-range fire volume.",
                availabilityStatus = "LIVE",
                sourceId = "cod-patch-season-1",
                dataVersion = VERSION,
                blockedSlots = "",
            ),
            WeaponAttachmentEntity(
                id = "jak-barrage",
                name = "JAK Barrage",
                slotId = "APEX",
                effect = "Fires adhesive explosive charges onto surfaces and targets.",
                availabilityStatus = "IN_SEASON_LOCKED",
                sourceId = "cod-season-1-reloaded",
                dataVersion = VERSION,
                blockedSlots = "LASER",
            ),
            WeaponAttachmentEntity(
                id = "m16-burst",
                name = "M16 Burst",
                slotId = "APEX",
                effect = "Swaps full-auto fire for controlled bursts.",
                availabilityStatus = "IN_SEASON_LOCKED",
                sourceId = "cod-season-1-reloaded",
                dataVersion = VERSION,
                blockedSlots = "",
            ),
        )

        val attachmentCompatibility = listOf(
            WeaponAttachmentCompatibilityEntity("hyeon-burst", "hyeon-auto", "cod-patch-season-1"),
            WeaponAttachmentCompatibilityEntity("kastov-762", "kastov-545", "cod-patch-season-1"),
            WeaponAttachmentCompatibilityEntity("csg-35", "csg-crossfire", "cod-patch-season-1"),
            WeaponAttachmentCompatibilityEntity("jak-12", "jak-barrage", "cod-season-1-reloaded"),
            WeaponAttachmentCompatibilityEntity("m4", "m16-burst", "cod-season-1-reloaded"),
        )

        val patchChanges = listOf(
            PatchChangeEntryEntity(
                id = "axion-s1r",
                weaponId = "axion",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "BUFF",
                summary = "Mid-Damage Range 1: 54.99 m → 59.99 m · Min Damage: 30 → 32 · Gun Kick −8 % · View Kick −10 % · Bullet Velocity: 880 → 900 m/s.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "patriot-xmr-s1r",
                weaponId = "patriot-xmr",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "BUFF",
                summary = "Gun Kick −10 % · View Kick −15 % · SO 898F 19 Recoil Control: 10 % → 18 % · Replaced M4 in Assault default loadout.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "ppsh-41-s1r",
                weaponId = "ppsh-41",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "BUFF",
                summary = "Max Damage Range: 10.01 m → 11 m · Mid Range 1: 19.99 m → 20.98 m · Gun Kick −8 % · View Kick −5 % · ADS: 210 ms → 200 ms.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "csg-35-s1r",
                weaponId = "csg-35",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "BUFF",
                summary = "Max Damage: 26 → 27 · Max Damage Range: 11 m → 11.48 m · Gun Kick −5 %.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "astaroth-57-s1r",
                weaponId = "astaroth-57",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "BUFF",
                summary = "ADS speed improved: 693 ms → 658 ms.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "kg-7-vulcan-s1r",
                weaponId = "kg-7-vulcan",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "BUFF",
                summary = "ADS speed improved: 610 ms → 590 ms.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "cronen-osprey-s1r",
                weaponId = "cronen-osprey",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "NERF",
                summary = "Max Damage: 31 → 30 · Mid: 28 → 26 · Min: 26 → 24 · Recoil +8 % · Bullet Velocity: 900 → 870 m/s · Headshot mult.: 1.23 → 1.15.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "iso-nightshade-s1r",
                weaponId = "iso-nightshade",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "NERF",
                summary = "Max Damage: 34 → 32 · Max Range: 14 m → 12.52 m · Mid: 30 → 29 · Mid Range 1: 24 m → 21.01 m · ADS: 175 ms → 185 ms.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "wz-55-striga-s1r",
                weaponId = "wz-55-striga",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "NERF",
                summary = "Max Damage: 45 → 44 · Mid Damage 1: 41 → 39 · Mid Damage Range 1: 22.99 m → 21.51 m.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "vel-46-s1r",
                weaponId = "vel-46",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "NERF",
                summary = "Neck & Upper Torso mult.: 1.0 → 0.95 · Replaced ISO Nightshade in Stalker default loadout.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "jak-barrage-s1r",
                weaponId = "jak-12",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "NEW_CONTENT",
                summary = "JAK Barrage Apex conversion (In-Season Event Pass): adhesive explosive charges, blocks Laser slot.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "m16-burst-s1r",
                weaponId = "m4",
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "NEW_CONTENT",
                summary = "M16 Burst Apex conversion (In-Season Event Pass): swaps full-auto fire for controlled bursts.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
            PatchChangeEntryEntity(
                id = "mw4-global-s1r",
                weaponId = null,
                modeScope = "ALL",
                patchId = CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                publishedAt = RELOADED_PUBLISHED_AT,
                changeType = "ADJUSTMENT",
                summary = "All MW4 weapons: reduced continuous-fire sway (~30 %) and incoming flinch (~20 %). Buy Station Weapon Augments standardized at $6,000.",
                sourceId = "cod-season-1-reloaded",
                status = "APPROVED",
                dataVersion = VERSION,
            ),
        )
    }
}
