package com.zonepulse.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton

data class SourceBackedCatalog(
    val maps: List<GameMapEntity>,
    val apexAttachments: List<ApexAttachmentEntity>,
    val sources: List<ContentSourceEntity>,
) {
    private val sourcesById = sources.associateBy(ContentSourceEntity::id)

    fun sourceFor(sourceId: String): ContentSourceEntity? = sourcesById[sourceId]
}

@Singleton
class CatalogRepository @Inject constructor(
    private val database: ZonePulseDatabase,
    private val dao: GameCatalogDao,
) {
    fun observeCatalog(): Flow<SourceBackedCatalog> = combine(
        dao.observeMaps(),
        dao.observeApexAttachments(),
        dao.observeSources(),
    ) { maps, attachments, sources ->
        SourceBackedCatalog(
            maps = maps,
            apexAttachments = attachments,
            sources = sources,
        )
    }

    fun observeWeapons(): Flow<List<WeaponEntity>> = dao.observeWeapons()

    fun observeWeaponAttachments(): Flow<List<WeaponAttachmentEntity>> = dao.observeWeaponAttachments()

    fun observeBuilds(modeId: String, patchId: String): Flow<List<WeaponBuildEntity>> =
        dao.observeBuilds(modeId, patchId)

    fun observeAllActiveBuilds(): Flow<List<WeaponBuildEntity>> =
        dao.observeAllActiveBuilds()

    fun observeAttachmentsForBuild(buildId: String): Flow<List<WeaponBuildAttachmentEntity>> =
        dao.observeAttachmentsForBuild(buildId)

    fun observeBuildAttachmentsForMode(modeId: String, patchId: String): Flow<List<WeaponBuildAttachmentEntity>> =
        dao.observeBuildAttachmentsForMode(modeId, patchId)

    fun observeMeasurementsForMode(modeId: String, patchId: String): Flow<List<MetaScoreMeasurementEntity>> =
        dao.observeMeasurementsForMode(modeId, patchId)

    fun observeCompatibility(weaponId: String): Flow<List<WeaponAttachmentCompatibilityEntity>> =
        dao.observeCompatibility(weaponId)

    fun observeAllCompatibility(): Flow<List<WeaponAttachmentCompatibilityEntity>> =
        dao.observeAllCompatibility()

    fun observePatchChanges(): Flow<List<PatchChangeEntryEntity>> = dao.observePatchChanges()

    fun observePatchChangesForWeapon(weaponId: String): Flow<List<PatchChangeEntryEntity>> =
        dao.observePatchChangesForWeapon(weaponId)

    fun observeCatalogState(): Flow<CatalogStateEntity?> = dao.observeCatalogState()

    fun observeRankings(modeId: String, patchId: String): Flow<List<MetaRankingEntity>> =
        dao.observeRankings(modeId, patchId)

    data class CustomBuildSlotInput(
        val slotId: String,
        val attachmentName: String,
        val existingAttachmentId: String? = null,
    )

    data class CustomBuildMeasurementInput(
        val scenarioId: String,
        val damagePressure: Double,
        val control: Double,
        val handling: Double,
        val magazineUptime: Double,
        val roleFit: Double,
        val confidence: String,
        val sampleCount: Int,
        val measuredAt: String,
    )

    /** Saves or updates a user-created custom loadout with optional firing-range measurements. */
    suspend fun saveCustomBuild(
        buildId: String,
        weaponId: String,
        modeId: String,
        roleId: String,
        patchId: String,
        label: String,
        updatedAt: String,
        slots: List<CustomBuildSlotInput>,
        measurement: CustomBuildMeasurementInput? = null,
    ) {
        val cleanLabel = label.trim()
        require(cleanLabel.isNotEmpty()) { "Loadout label must not be blank" }
        val normalizedSlots = slots
            .filter { it.existingAttachmentId != null || it.attachmentName.trim().isNotEmpty() }
            .distinctBy { it.slotId.uppercase() }

        database.withTransaction {
            val build = WeaponBuildEntity(
                id = buildId,
                weaponId = weaponId,
                modeId = modeId,
                roleId = roleId,
                patchId = patchId,
                label = cleanLabel,
                evidenceType = "USER_CUSTOM",
                status = "APPROVED",
                sourceId = null,
                lastVerifiedAt = updatedAt,
                dataVersion = OfficialCatalogSeeder.VERSION,
                recommendationTier = "USER_CUSTOM",
                focusLabel = "",
                rationale = "",
            )
            dao.upsertBuilds(listOf(build))

            val customAttachments = mutableListOf<WeaponAttachmentEntity>()
            val customCompatibilities = mutableListOf<WeaponAttachmentCompatibilityEntity>()
            val buildAttachments = mutableListOf<WeaponBuildAttachmentEntity>()

            normalizedSlots.forEachIndexed { index, slot ->
                val normalizedSlotId = slot.slotId.trim().uppercase()
                val existingId = slot.existingAttachmentId
                val resolvedAttachmentId = if (existingId != null) {
                    require(dao.getAttachmentSlot(existingId) == normalizedSlotId) {
                        "Attachment $existingId does not belong to slot $normalizedSlotId"
                    }
                    require(dao.isAttachmentCompatible(weaponId, existingId)) {
                        "Attachment $existingId is not compatible with weapon $weaponId"
                    }
                    existingId
                } else {
                    val cleanName = slot.attachmentName.trim()
                    val slug = cleanName.lowercase()
                        .replace(Regex("[^a-z0-9]+"), "-")
                        .trim('-')
                        .ifEmpty { "custom" }
                    val customId = "user-${weaponId}-${normalizedSlotId.lowercase()}-$slug"
                    customAttachments += WeaponAttachmentEntity(
                        id = customId,
                        name = cleanName,
                        slotId = normalizedSlotId,
                        effect = "",
                        availabilityStatus = "USER_CUSTOM",
                        sourceId = null,
                        dataVersion = 0,
                        blockedSlots = "",
                    )
                    customCompatibilities += WeaponAttachmentCompatibilityEntity(
                        weaponId = weaponId,
                        attachmentId = customId,
                        sourceId = null,
                    )
                    customId
                }

                buildAttachments += WeaponBuildAttachmentEntity(
                    buildId = buildId,
                    slotId = normalizedSlotId,
                    attachmentId = resolvedAttachmentId,
                    slotOrder = index,
                )
            }

            if (customAttachments.isNotEmpty()) {
                dao.upsertWeaponAttachments(customAttachments)
                dao.upsertAttachmentCompatibility(customCompatibilities)
            }
            dao.clearBuildAttachments(buildId)
            if (buildAttachments.isNotEmpty()) {
                dao.insertBuildAttachments(buildAttachments)
            }

            if (measurement != null) {
                dao.deleteMeasurementsForBuild(buildId)
                dao.upsertMeasurement(
                    MetaScoreMeasurementEntity(
                        buildId = buildId,
                        scenarioId = measurement.scenarioId,
                        damagePressure = measurement.damagePressure,
                        control = measurement.control,
                        handling = measurement.handling,
                        magazineUptime = measurement.magazineUptime,
                        roleFit = measurement.roleFit,
                        confidence = measurement.confidence,
                        sampleCount = measurement.sampleCount.coerceAtLeast(1),
                        sourceId = "user-firing-range",
                        measuredAt = measurement.measuredAt,
                    ),
                )
            } else {
                dao.deleteMeasurementsForBuild(buildId)
            }
        }
    }

    suspend fun deleteCustomBuild(buildId: String) {
        database.withTransaction {
            dao.deleteMeasurementsForBuild(buildId)
            dao.deleteCustomBuild(buildId)
        }
    }

    /** Replaces one loadout atomically after checking slot and weapon compatibility. */
    suspend fun replaceBuildAttachments(
        buildId: String,
        attachments: List<WeaponBuildAttachmentEntity>,
    ) {
        require(attachments.all { it.buildId == buildId }) { "Every attachment must belong to the requested build" }
        require(attachments.map(WeaponBuildAttachmentEntity::slotId).distinct().size == attachments.size) {
            "A build can only contain one attachment per slot"
        }
        val build = requireNotNull(dao.getBuild(buildId)) { "Unknown weapon build: $buildId" }
        attachments.forEach { attachment ->
            require(dao.getAttachmentSlot(attachment.attachmentId) == attachment.slotId) {
                "Attachment ${attachment.attachmentId} does not belong to slot ${attachment.slotId}"
            }
            require(dao.isAttachmentCompatible(build.weaponId, attachment.attachmentId)) {
                "Attachment ${attachment.attachmentId} is not compatible with weapon ${build.weaponId}"
            }
        }
        database.withTransaction {
            dao.clearBuildAttachments(buildId)
            dao.insertBuildAttachments(attachments)
        }
    }

    suspend fun measurementsFor(buildId: String, scenarioId: String): MetaScoreMeasurementEntity? =
        dao.getMeasurements(buildId, scenarioId)
}
