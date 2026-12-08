package com.zonepulse.app.ui.arsenal

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.MetaScoreInputs
import com.zonepulse.app.arsenal.MetaScoreResult
import com.zonepulse.app.arsenal.MetaScoreScenario
import com.zonepulse.app.arsenal.TrustLevel
import com.zonepulse.app.arsenal.evaluateMetaScore
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.MetaScoreMeasurementEntity
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.PatchChangeEntryEntity
import com.zonepulse.app.data.SourceBackedCatalog
import com.zonepulse.app.data.WeaponAttachmentCompatibilityEntity
import com.zonepulse.app.data.WeaponAttachmentEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.data.sync.CatalogSyncRepository
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

internal enum class MetaRoleFilter(@StringRes val labelRes: Int) {
    ALL(R.string.meta_role_all),
    CLOSE(R.string.meta_role_close),
    LONG_RANGE(R.string.meta_role_long_range),
    SNIPER_SUPPORT(R.string.meta_role_sniper_support),
}

internal enum class GunsmithSlot(
    val id: String,
    @StringRes val labelRes: Int,
) {
    OPTIC("OPTIC", R.string.meta_slot_optic),
    MUZZLE("MUZZLE", R.string.meta_slot_muzzle),
    BARREL("BARREL", R.string.meta_slot_barrel),
    UNDERBARREL("UNDERBARREL", R.string.meta_slot_underbarrel),
    MAGAZINE("MAGAZINE", R.string.meta_slot_magazine),
    REAR_GRIP("REAR_GRIP", R.string.meta_slot_rear_grip),
    STOCK("STOCK", R.string.meta_slot_stock),
    LASER("LASER", R.string.meta_slot_laser),
    AMMUNITION("AMMUNITION", R.string.meta_slot_ammunition),
    FIRE_MOD("FIRE_MOD", R.string.meta_slot_fire_mod),
}

internal data class MetaApexItem(
    val id: String,
    val name: String,
    val weapon: String,
    val effect: String,
    val availability: String,
    val blockedSlotIds: Set<String>,
    val sourcePublisher: String,
    val sourceUrl: String,
    val checkedAt: String,
) {
    val hasSlotRestrictions: Boolean
        get() = blockedSlotIds.isNotEmpty()
}

internal data class MetaSourceItem(
    val id: String,
    val publisher: String,
    val url: String,
    val checkedAt: String,
)

internal data class MetaAttachmentOption(
    val id: String,
    val name: String,
    val slotId: String,
    val effect: String,
    val availabilityStatus: String,
    val blockedSlotIds: Set<String>,
) {
    val isApex: Boolean
        get() = slotId.equals("APEX", ignoreCase = true)
}

internal data class MetaBuildAttachmentItem(
    val slotId: String,
    val attachmentId: String,
    val attachmentName: String,
    val effect: String,
    val isApex: Boolean,
    val blockedSlotIds: Set<String>,
)

internal data class MetaBuildMeasurementItem(
    val scenarioId: String,
    val damagePressure: Double,
    val control: Double,
    val handling: Double,
    val magazineUptime: Double,
    val roleFit: Double,
    val confidence: TrustLevel,
    val sampleCount: Int,
    val measuredAt: String?,
)

internal data class MetaBuildItem(
    val id: String,
    val weaponId: String,
    val weaponName: String,
    val weaponClass: String,
    val modeId: String,
    val roleFilter: MetaRoleFilter,
    val patchId: String,
    val label: String,
    val evidenceType: String,
    val status: String,
    val recommendationTier: String,
    val focusLabel: String,
    val rationale: String,
    val lastVerifiedAt: String?,
    val sourcePublisher: String?,
    val sourceUrl: String?,
    val attachments: List<MetaBuildAttachmentItem>,
    val scoreResult: MetaScoreResult,
    val measurement: MetaBuildMeasurementItem? = null,
    val buildCode: String? = null,
    val ttkMs: Int? = null,
    val pickRatePercent: Double? = null,
    val easeScore: Double? = null,
    val baseRecoilRise: Double? = null,
    val baseRecoilDrift: Double? = null,
    val baseRecoilSpread: Double? = null,
    val metaRecoilRise: Double? = null,
    val metaRecoilDrift: Double? = null,
    val metaRecoilSpread: Double? = null,
) {
    val isUserCustom: Boolean
        get() = evidenceType.equals("USER_CUSTOM", ignoreCase = true)

    val hasApexAttachment: Boolean
        get() = attachments.any(MetaBuildAttachmentItem::isApex)
}

internal data class MetaPatchChangeItem(
    val id: String,
    val weaponId: String?,
    val weaponName: String?,
    val weaponClass: String?,
    val modeScope: String,
    val patchId: String,
    val patchLabel: String,
    val publishedAt: String,
    val changeType: String,
    val summary: String,
    val sourcePublisher: String,
    val sourceUrl: String,
    val checkedAt: String,
)

internal data class MetaWeaponItem(
    val id: String,
    val name: String,
    val weaponClass: String,
    val defaultRole: MetaRoleFilter,
    val latestPatchChange: MetaPatchChangeItem?,
    val allPatchChanges: List<MetaPatchChangeItem>,
    val compatibleApex: List<MetaApexItem>,
    val compatibleAttachments: List<MetaAttachmentOption>,
    val buildCountForMode: Int,
    val sourcePublisher: String,
    val sourceUrl: String,
)

internal data class MetaRankedWeaponItem(
    val rank: Int,
    val modeId: String,
    val roleFilter: MetaRoleFilter,
    val weapon: MetaWeaponItem,
    val primaryBuild: MetaBuildItem?,
    val tierLabel: String,
    val badgeLabel: String,
    val sourcePublisher: String,
    val sourceUrl: String,
    val updatedAt: String,
)

internal data class MetaCatalogUiData(
    val apexItems: List<MetaApexItem>,
    val sources: List<MetaSourceItem>,
    val weapons: List<MetaWeaponItem>,
    val verifiedWeaponCount: Int,
    val builds: List<MetaBuildItem>,
    val rankedWeapons: List<MetaRankedWeaponItem>,
    val patchChanges: List<MetaPatchChangeItem>,
    val activePatchId: String,
    val activePatchLabel: String,
    val catalogVersion: Int,
    val latestCheckedAt: String?,
    val syncSnapshot: CatalogSyncSnapshot?,
    val isFromRoom: Boolean,
    val bootstrapState: CatalogBootstrapState = CatalogBootstrapState.Seeding,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface MetaCatalogEntryPoint {
    fun catalogRepository(): CatalogRepository
    fun catalogSyncRepository(): CatalogSyncRepository
    fun catalogSeeder(): OfficialCatalogSeeder
}

@Composable
internal fun rememberMetaCatalogRepository(): CatalogRepository? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current.applicationContext
    return remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                MetaCatalogEntryPoint::class.java,
            ).catalogRepository()
        }.getOrNull()
    }
}

@Composable
internal fun rememberMetaCatalogSyncRepository(): CatalogSyncRepository? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current.applicationContext
    return remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                MetaCatalogEntryPoint::class.java,
            ).catalogSyncRepository()
        }.getOrNull()
    }
}

@Composable
internal fun rememberMetaCatalogSeeder(): OfficialCatalogSeeder? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current.applicationContext
    return remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                MetaCatalogEntryPoint::class.java,
            ).catalogSeeder()
        }.getOrNull()
    }
}

@Composable
internal fun rememberMetaCatalogData(
    selectedMode: GameMode,
    repository: CatalogRepository? = rememberMetaCatalogRepository(),
    syncRepository: CatalogSyncRepository? = rememberMetaCatalogSyncRepository(),
    catalogSeeder: OfficialCatalogSeeder? = rememberMetaCatalogSeeder(),
): MetaCatalogUiData {
    if (LocalInspectionMode.current || repository == null) {
        return remember(selectedMode) { previewMetaCatalogData() }
    }

    val modeId = modeStorageId(selectedMode)
    val emptyCatalog = remember {
        SourceBackedCatalog(
            maps = emptyList(),
            apexAttachments = emptyList(),
            sources = emptyList(),
        )
    }

    val catalogState by repository.observeCatalogState().collectAsStateWithLifecycle(initialValue = null)
    val activePatchId = catalogState?.patchId ?: OfficialCatalogSeeder.CURRENT_PATCH_ID
    val activePatchLabel = catalogState?.patchLabel ?: "Season 1 Reloaded"
    val catalogVersion = catalogState?.version ?: OfficialCatalogSeeder.VERSION

    val catalog by repository.observeCatalog().collectAsStateWithLifecycle(initialValue = emptyCatalog)
    val weapons by repository.observeWeapons().collectAsStateWithLifecycle(initialValue = emptyList())
    val weaponAttachments by repository.observeWeaponAttachments().collectAsStateWithLifecycle(initialValue = emptyList())
    val compatibility by repository.observeAllCompatibility().collectAsStateWithLifecycle(initialValue = emptyList())
    val builds by repository.observeBuilds(modeId, activePatchId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val buildAttachments by repository.observeBuildAttachmentsForMode(modeId, activePatchId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val measurements by repository.observeMeasurementsForMode(modeId, activePatchId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val rankings by repository.observeRankings(modeId, activePatchId)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val patchChanges by repository.observePatchChanges().collectAsStateWithLifecycle(initialValue = emptyList())
    val syncSnapshot by (syncRepository?.observeSyncSnapshot() ?: remember {
        kotlinx.coroutines.flow.MutableStateFlow<CatalogSyncSnapshot?>(null)
    }).collectAsStateWithLifecycle(initialValue = null)
    val bootstrapState by (catalogSeeder?.bootstrapState ?: remember {
        kotlinx.coroutines.flow.MutableStateFlow<CatalogBootstrapState>(CatalogBootstrapState.Seeding)
    }).collectAsStateWithLifecycle(initialValue = CatalogBootstrapState.Seeding)

    return remember(
        catalog,
        catalogState,
        weapons,
        weaponAttachments,
        compatibility,
        builds,
        buildAttachments,
        measurements,
        rankings,
        patchChanges,
        syncSnapshot,
        bootstrapState,
        activePatchId,
        activePatchLabel,
        catalogVersion,
    ) {
        buildMetaCatalogUiData(
            catalog = catalog,
            weapons = weapons,
            weaponAttachments = weaponAttachments,
            builds = builds,
            buildAttachments = buildAttachments,
            measurements = measurements,
            patchChanges = patchChanges,
            compatibility = compatibility,
            rankings = rankings,
            catalogState = catalogState,
            syncSnapshot = syncSnapshot,
            bootstrapState = bootstrapState,
        )
    }
}

internal fun modeStorageId(mode: GameMode): String = when (mode) {
    GameMode.BattleRoyale -> "BATTLE_ROYALE"
    GameMode.Resurgence -> "RESURGENCE"
    GameMode.Dmz -> "DMZ"
}

internal fun preferredMetaBuildIndex(builds: List<MetaBuildItem>, modeId: String): Int {
    val matchingMode = builds.withIndex().filter { (_, build) ->
        build.modeId.equals(modeId, ignoreCase = true)
    }
    val completePreset = matchingMode.filter { (_, build) ->
        !build.isUserCustom && build.attachments.count { !it.isApex } == 5
    }
    return completePreset.firstOrNull { (_, build) ->
        build.recommendationTier.equals("RECOMMENDED", ignoreCase = true)
    }?.index
        ?: completePreset.firstOrNull()?.index
        ?: matchingMode.firstOrNull { (_, build) -> !build.isUserCustom }?.index
        ?: matchingMode.firstOrNull()?.index
        ?: builds.indices.firstOrNull()
        ?: 0
}

internal fun parseBlockedSlotIds(raw: String): Set<String> =
    raw.split(',')
        .map { it.trim().uppercase() }
        .filter { it.isNotEmpty() }
        .toSet()

internal fun defaultRoleForWeaponClass(weaponClass: String): MetaRoleFilter =
    when (weaponClass.trim().uppercase()) {
        "SMG", "SHOTGUN", "PISTOL" -> MetaRoleFilter.CLOSE
        "SNIPER", "MARKSMAN" -> MetaRoleFilter.SNIPER_SUPPORT
        else -> MetaRoleFilter.LONG_RANGE
    }

internal fun buildMetaCatalogUiData(
    catalog: SourceBackedCatalog,
    weapons: List<WeaponEntity>,
    weaponAttachments: List<WeaponAttachmentEntity>,
    builds: List<WeaponBuildEntity>,
    buildAttachments: List<WeaponBuildAttachmentEntity>,
    measurements: List<MetaScoreMeasurementEntity>,
    patchChanges: List<PatchChangeEntryEntity>,
    compatibility: List<WeaponAttachmentCompatibilityEntity> = emptyList(),
    rankings: List<MetaRankingEntity> = emptyList(),
    catalogState: CatalogStateEntity? = null,
    syncSnapshot: CatalogSyncSnapshot? = null,
    bootstrapState: CatalogBootstrapState = CatalogBootstrapState.Seeding,
): MetaCatalogUiData {
    val weaponsById = weapons.associateBy(WeaponEntity::id)
    val attachmentsById = weaponAttachments.associateBy(WeaponAttachmentEntity::id)
    val attachmentsByBuildId = buildAttachments.groupBy(WeaponBuildAttachmentEntity::buildId)
    val measurementsByBuildId = measurements.groupBy(MetaScoreMeasurementEntity::buildId)

    val apexItems = catalog.apexAttachments.map { entity ->
        val source = catalog.sourceFor(entity.sourceId)
        MetaApexItem(
            id = entity.id,
            name = entity.name,
            weapon = entity.weapon,
            effect = entity.effect,
            availability = entity.availability,
            blockedSlotIds = parseBlockedSlotIds(entity.blockedSlots),
            sourcePublisher = source?.publisher ?: "Call of Duty",
            sourceUrl = source?.url ?: "",
            checkedAt = source?.checkedAt ?: "",
        )
    }
    val apexById = apexItems.associateBy(MetaApexItem::id)

    val sourceItems = catalog.sources.map { src ->
        MetaSourceItem(
            id = src.id,
            publisher = src.publisher,
            url = src.url,
            checkedAt = src.checkedAt,
        )
    }

    val buildItems = builds.mapNotNull { build ->
        val weapon = weaponsById[build.weaponId] ?: return@mapNotNull null
        val source = build.sourceId?.let(catalog::sourceFor)
        val slots = attachmentsByBuildId[build.id].orEmpty().map { slot ->
            val attachment = attachmentsById[slot.attachmentId]
            val isApex = slot.slotId.equals("APEX", ignoreCase = true) ||
                attachment?.slotId.equals("APEX", ignoreCase = true)
            MetaBuildAttachmentItem(
                slotId = slot.slotId,
                attachmentId = slot.attachmentId,
                attachmentName = attachment?.name ?: slot.attachmentId,
                effect = attachment?.effect.orEmpty(),
                isApex = isApex,
                blockedSlotIds = parseBlockedSlotIds(attachment?.blockedSlots.orEmpty()),
            )
        }
        val measurement = measurementsByBuildId[build.id]?.firstOrNull()
        val scoreResult = if (measurement == null) {
            evaluateMetaScore(
                inputs = MetaScoreInputs(null, null, null, null, null),
                trustLevel = TrustLevel.NONE,
                scenario = null,
            )
        } else {
            val trust = parseTrustLevel(measurement.confidence)
            val scenario = MetaScoreScenario(
                modeId = build.modeId,
                patchVersion = build.patchId,
                armorProfile = measurement.scenarioId,
                testProtocol = measurement.sourceId ?: build.evidenceType,
            )
            evaluateMetaScore(
                inputs = MetaScoreInputs(
                    damagePressure = measurement.damagePressure,
                    control = measurement.control,
                    handling = measurement.handling,
                    magazineUptime = measurement.magazineUptime,
                    roleFit = measurement.roleFit,
                ),
                trustLevel = trust,
                scenario = scenario,
            )
        }

        val measurementDetail = if (
            measurement != null &&
            measurement.damagePressure != null &&
            measurement.control != null &&
            measurement.handling != null &&
            measurement.magazineUptime != null &&
            measurement.roleFit != null
        ) {
            MetaBuildMeasurementItem(
                scenarioId = measurement.scenarioId,
                damagePressure = measurement.damagePressure,
                control = measurement.control,
                handling = measurement.handling,
                magazineUptime = measurement.magazineUptime,
                roleFit = measurement.roleFit,
                confidence = parseTrustLevel(measurement.confidence),
                sampleCount = measurement.sampleCount,
                measuredAt = measurement.measuredAt,
            )
        } else {
            null
        }

        MetaBuildItem(
            id = build.id,
            weaponId = build.weaponId,
            weaponName = weapon.name,
            weaponClass = weapon.weaponClass,
            modeId = build.modeId,
            roleFilter = parseRoleFilter(build.roleId),
            patchId = build.patchId,
            label = build.label,
            evidenceType = build.evidenceType,
            status = build.status,
            recommendationTier = build.recommendationTier,
            focusLabel = build.focusLabel,
            rationale = build.rationale,
            lastVerifiedAt = build.lastVerifiedAt,
            sourcePublisher = source?.publisher,
            sourceUrl = source?.url,
            attachments = slots,
            scoreResult = scoreResult,
            measurement = measurementDetail,
            buildCode = build.buildCode,
            ttkMs = build.ttkMs,
            pickRatePercent = build.pickRatePercent,
            easeScore = build.easeScore,
            baseRecoilRise = build.baseRecoilRise,
            baseRecoilDrift = build.baseRecoilDrift,
            baseRecoilSpread = build.baseRecoilSpread,
            metaRecoilRise = build.metaRecoilRise,
            metaRecoilDrift = build.metaRecoilDrift,
            metaRecoilSpread = build.metaRecoilSpread,
        )
    }.sortedWith(
        compareBy<MetaBuildItem>(
            { if (it.isUserCustom) 1 else 0 },
            {
                when (it.recommendationTier.uppercase()) {
                    "RECOMMENDED" -> 0
                    "ALTERNATIVE" -> 1
                    else -> 2
                }
            },
            { it.weaponName },
            { it.label },
        ),
    )

    val buildsById = buildItems.associateBy(MetaBuildItem::id)
    val catalogBuildsByWeaponId = buildItems
        .filterNot(MetaBuildItem::isUserCustom)
        .groupBy(MetaBuildItem::weaponId)

    val patchItems = patchChanges.map { entry ->
        val weapon = entry.weaponId?.let(weaponsById::get)
        val source = entry.sourceId?.let(catalog::sourceFor)
        MetaPatchChangeItem(
            id = entry.id,
            weaponId = entry.weaponId,
            weaponName = weapon?.name,
            weaponClass = weapon?.weaponClass,
            modeScope = entry.modeScope,
            patchId = entry.patchId,
            patchLabel = entry.patchLabel,
            publishedAt = entry.publishedAt,
            changeType = entry.changeType,
            summary = entry.summary,
            sourcePublisher = source?.publisher ?: "Call of Duty",
            sourceUrl = source?.url ?: "",
            checkedAt = source?.checkedAt ?: entry.publishedAt,
        )
    }

    val patchesByWeaponId = patchItems.filter { !it.weaponId.isNullOrBlank() }.groupBy { it.weaponId!! }
    val compatByWeaponId = compatibility.groupBy(WeaponAttachmentCompatibilityEntity::weaponId)
    val buildCountByWeaponId = buildItems.groupingBy(MetaBuildItem::weaponId).eachCount()

    val weaponItems = weapons.map { weapon ->
        val weaponPatches = patchesByWeaponId[weapon.id].orEmpty()
        val compatEntries = compatByWeaponId[weapon.id].orEmpty()
        val compatApex = compatEntries
            .mapNotNull { apexById[it.attachmentId] }
            .ifEmpty {
                apexItems.filter { it.weapon.equals(weapon.name, ignoreCase = true) }
            }
        val compatOptions = compatEntries
            .mapNotNull { attachmentsById[it.attachmentId] }
            .filter { !it.availabilityStatus.equals("USER_CUSTOM", ignoreCase = true) }
            .distinctBy(WeaponAttachmentEntity::id)
            .map { att ->
                MetaAttachmentOption(
                    id = att.id,
                    name = att.name,
                    slotId = att.slotId,
                    effect = att.effect,
                    availabilityStatus = att.availabilityStatus,
                    blockedSlotIds = parseBlockedSlotIds(att.blockedSlots),
                )
            }
        val source = weapon.sourceId?.let(catalog::sourceFor)
        MetaWeaponItem(
            id = weapon.id,
            name = weapon.name,
            weaponClass = weapon.weaponClass,
            defaultRole = defaultRoleForWeaponClass(weapon.weaponClass),
            latestPatchChange = weaponPatches.firstOrNull(),
            allPatchChanges = weaponPatches,
            compatibleApex = compatApex,
            compatibleAttachments = compatOptions,
            buildCountForMode = buildCountByWeaponId[weapon.id] ?: 0,
            sourcePublisher = source?.publisher ?: "Call of Duty",
            sourceUrl = source?.url ?: "",
        )
    }

    val weaponItemsById = weaponItems.associateBy(MetaWeaponItem::id)
    val rankedWeapons = rankings
        .sortedBy(MetaRankingEntity::rank)
        .mapNotNull { ranking ->
            val weapon = weaponItemsById[ranking.weaponId] ?: return@mapNotNull null
            val primaryBuild = ranking.primaryBuildId?.let(buildsById::get)
                ?: catalogBuildsByWeaponId[ranking.weaponId]?.firstOrNull()
            val source = ranking.sourceId?.let(catalog::sourceFor)
            val resolvedRole = parseRoleFilter(ranking.roleId).takeIf { it != MetaRoleFilter.ALL }
                ?: primaryBuild?.roleFilter
                ?: weapon.defaultRole
            MetaRankedWeaponItem(
                rank = ranking.rank,
                modeId = ranking.modeId,
                roleFilter = resolvedRole,
                weapon = weapon,
                primaryBuild = primaryBuild,
                tierLabel = ranking.tierLabel,
                badgeLabel = ranking.badgeLabel,
                sourcePublisher = source?.publisher ?: "ZonePulse Catalog",
                sourceUrl = source?.url ?: weapon.sourceUrl,
                updatedAt = ranking.updatedAt,
            )
        }

    val latest = (sourceItems.map { it.checkedAt.trim() } + apexItems.map { it.checkedAt.trim() })
        .filter { it.isNotEmpty() }
        .plus(catalogState?.updatedAt.orEmpty().trim())
        .filter { it.isNotEmpty() }
        .maxOrNull()

    val isFromRoom = apexItems.isNotEmpty() || sourceItems.isNotEmpty() || weapons.isNotEmpty()
    val resolvedBootstrap = if (isFromRoom && bootstrapState is CatalogBootstrapState.Seeding) {
        CatalogBootstrapState.Ready(
            catalogVersion = catalogState?.version ?: OfficialCatalogSeeder.VERSION,
            patchId = catalogState?.patchId ?: OfficialCatalogSeeder.CURRENT_PATCH_ID,
            patchLabel = catalogState?.patchLabel ?: "Season 1 Reloaded",
            weaponCount = weapons.size,
        )
    } else {
        bootstrapState
    }

    return MetaCatalogUiData(
        apexItems = apexItems,
        sources = sourceItems,
        weapons = weaponItems,
        verifiedWeaponCount = weapons.size,
        builds = buildItems,
        rankedWeapons = rankedWeapons,
        patchChanges = patchItems,
        activePatchId = catalogState?.patchId ?: OfficialCatalogSeeder.CURRENT_PATCH_ID,
        activePatchLabel = catalogState?.patchLabel ?: "Season 1 Reloaded",
        catalogVersion = catalogState?.version ?: OfficialCatalogSeeder.VERSION,
        latestCheckedAt = latest,
        syncSnapshot = syncSnapshot,
        isFromRoom = isFromRoom,
        bootstrapState = resolvedBootstrap,
    )
}

internal fun parseRoleFilter(roleId: String): MetaRoleFilter = when (roleId.uppercase()) {
    "CLOSE" -> MetaRoleFilter.CLOSE
    "LONG_RANGE" -> MetaRoleFilter.LONG_RANGE
    "SNIPER_SUPPORT" -> MetaRoleFilter.SNIPER_SUPPORT
    else -> MetaRoleFilter.ALL
}

internal fun roleStorageId(role: MetaRoleFilter): String = when (role) {
    MetaRoleFilter.CLOSE -> "CLOSE"
    MetaRoleFilter.SNIPER_SUPPORT -> "SNIPER_SUPPORT"
    MetaRoleFilter.LONG_RANGE, MetaRoleFilter.ALL -> "LONG_RANGE"
}

private fun parseTrustLevel(raw: String?): TrustLevel = when (raw?.uppercase()) {
    "A", "HIGH" -> TrustLevel.A
    "B", "MEDIUM" -> TrustLevel.B
    "C", "LOW" -> TrustLevel.C
    else -> TrustLevel.NONE
}

@Composable
internal fun localizedApexEffect(id: String, fallback: String): String {
    val resId = when (id) {
        "hyeon-auto" -> R.string.meta_apex_hyeon_auto_effect
        "kastov-545" -> R.string.meta_apex_kastov_545_effect
        "csg-crossfire" -> R.string.meta_apex_csg_crossfire_effect
        "jak-barrage" -> R.string.meta_apex_jak_barrage_effect
        "m16-burst" -> R.string.meta_apex_m16_burst_effect
        else -> null
    }
    return if (resId != null) stringResource(resId) else fallback
}

@Composable
internal fun localizedApexAvailability(id: String, fallback: String): String {
    val resId = when (id) {
        "hyeon-auto" -> R.string.meta_apex_hyeon_auto_avail
        "kastov-545" -> R.string.meta_apex_kastov_545_avail
        "csg-crossfire" -> R.string.meta_apex_csg_crossfire_avail
        "jak-barrage" -> R.string.meta_apex_jak_barrage_avail
        "m16-burst" -> R.string.meta_apex_m16_burst_avail
        else -> null
    }
    return if (resId != null) stringResource(resId) else fallback
}

@Composable
internal fun localizedPatchSummary(id: String, fallback: String): String {
    val resId = when (id) {
        "axion-s1r" -> R.string.meta_patch_axion_s1r
        "patriot-xmr-s1r" -> R.string.meta_patch_patriot_xmr_s1r
        "ppsh-41-s1r" -> R.string.meta_patch_ppsh_41_s1r
        "csg-35-s1r" -> R.string.meta_patch_csg_35_s1r
        "astaroth-57-s1r" -> R.string.meta_patch_astaroth_57_s1r
        "kg-7-vulcan-s1r" -> R.string.meta_patch_kg_7_vulcan_s1r
        "cronen-osprey-s1r" -> R.string.meta_patch_cronen_osprey_s1r
        "iso-nightshade-s1r" -> R.string.meta_patch_iso_nightshade_s1r
        "wz-55-striga-s1r" -> R.string.meta_patch_wz_55_striga_s1r
        "vel-46-s1r" -> R.string.meta_patch_vel_46_s1r
        "jak-barrage-s1r" -> R.string.meta_patch_jak_barrage_s1r
        "m16-burst-s1r" -> R.string.meta_patch_m16_burst_s1r
        "mw4-global-s1r" -> R.string.meta_patch_mw4_global_s1r
        else -> null
    }
    return if (resId != null) stringResource(resId) else fallback
}

private fun previewMetaCatalogData(): MetaCatalogUiData {
    val catalog = SourceBackedCatalog(
        maps = emptyList(),
        apexAttachments = OfficialCatalogSeeder.apexAttachments,
        sources = OfficialCatalogSeeder.sources,
    )
    return buildMetaCatalogUiData(
        catalog = catalog,
        weapons = OfficialCatalogSeeder.weapons,
        weaponAttachments = OfficialCatalogSeeder.weaponAttachments,
        compatibility = OfficialCatalogSeeder.attachmentCompatibility,
        builds = emptyList(),
        buildAttachments = emptyList(),
        measurements = emptyList(),
        patchChanges = OfficialCatalogSeeder.patchChanges,
    ).copy(isFromRoom = false)
}
