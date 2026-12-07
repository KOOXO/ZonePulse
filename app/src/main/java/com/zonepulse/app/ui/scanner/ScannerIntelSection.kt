package com.zonepulse.app.ui.scanner

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.knowledge.CodeValidityScope
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import com.zonepulse.app.scanner.ExtractedCodeCandidate
import com.zonepulse.app.scanner.ScannerAnalysisIssue
import com.zonepulse.app.scanner.ScannerIntelCodeMatch
import com.zonepulse.app.scanner.ScannerIntelligenceEngine
import com.zonepulse.app.scanner.ScannerIntelligenceResult
import com.zonepulse.app.scanner.ScannerKnowledgeHit
import com.zonepulse.app.scanner.ScannerObjectCategory
import com.zonepulse.app.scanner.ScannerTrustStatus
import com.zonepulse.app.scanner.toStorageModeId
import com.zonepulse.app.ui.components.DataOriginBadge
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TrustStatusBadge
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.UUID

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ScannerIntelEntryPoint {
    fun scannerIntelligenceEngine(): ScannerIntelligenceEngine
}

@Composable
internal fun rememberScannerIntelligenceEngine(): ScannerIntelligenceEngine? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current.applicationContext
    return remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                ScannerIntelEntryPoint::class.java,
            ).scannerIntelligenceEngine()
        }.getOrNull()
    }
}

@Composable
internal fun rememberScannerIntelligenceResult(
    rawText: String?,
    hadError: Boolean,
    isEdited: Boolean,
    activeMapId: String,
    activeMode: GameMode,
    engine: ScannerIntelligenceEngine? = rememberScannerIntelligenceEngine(),
): Pair<ScannerIntelligenceResult?, Boolean> {
    val languageCode = LocalLocale.current.platformLocale.language
    var result by remember { mutableStateOf<ScannerIntelligenceResult?>(null) }
    var isAnalyzing by remember { mutableStateOf(false) }

    val cleanText = rawText.orEmpty()
    val shouldAnalyze = (cleanText.isNotBlank() && (!hadError || isEdited)) || (hadError && !isEdited)

    LaunchedEffect(engine, cleanText, hadError, isEdited, activeMapId, activeMode, languageCode, shouldAnalyze) {
        if (!shouldAnalyze || engine == null) {
            result = null
            isAnalyzing = false
            return@LaunchedEffect
        }
        isAnalyzing = true
        result = runCatching {
            engine.analyze(
                rawText = cleanText,
                activeMapId = activeMapId,
                activeMode = activeMode,
                languageCode = languageCode,
                hadCameraOrOcrError = hadError,
                isEditedInput = isEdited,
            )
        }.getOrNull()
        isAnalyzing = false
    }

    return result to isAnalyzing
}

internal fun buildHistoricalScanSnapshot(
    rawText: String,
    activeMapId: String,
    activeMode: GameMode,
    patchIdAtScan: String?,
    intelResult: ScannerIntelligenceResult?,
    scanId: String = UUID.randomUUID().toString(),
    scannedAtEpochMs: Long = System.currentTimeMillis(),
): HistoricalScanSnapshot {
    val cleanRaw = rawText.trim()
    val primaryHit = intelResult?.matches?.firstOrNull()
    val primaryIntel = primaryHit?.intelEntries?.firstOrNull()?.intel
    val resolvedOrigin = primaryHit?.poi?.dataOrigin ?: primaryIntel?.dataOrigin
    val trustStatus = intelResult?.trustStatus ?: ScannerTrustStatus.UNKNOWN
    val normalized = intelResult?.normalizedText?.takeIf { it.isNotBlank() } ?: cleanRaw
    val title = resolveScanSnapshotTitle(primaryHit = primaryHit, normalizedText = normalized, rawText = cleanRaw)

    return HistoricalScanSnapshot(
        scanId = scanId,
        scannedAtEpochMs = scannedAtEpochMs,
        rawText = cleanRaw,
        normalizedText = normalized,
        mapId = activeMapId,
        modeId = activeMode.toStorageModeId(),
        patchIdAtScan = patchIdAtScan?.trim()?.takeIf { it.isNotEmpty() },
        trustStatusAtScan = trustStatus.name,
        dataOriginAtScan = resolvedOrigin?.name,
        matchedPoiId = primaryHit?.poi?.id,
        matchedIntelId = primaryIntel?.id,
        titleAtScan = title,
    )
}

internal fun resolveScanSnapshotTitle(
    primaryHit: ScannerKnowledgeHit?,
    normalizedText: String,
    rawText: String,
): String {
    val hitTitle = primaryHit?.title?.trim()?.takeIf { it.isNotEmpty() }
    if (hitTitle != null) return hitTitle
    val firstLine = normalizedText
        .ifBlank { rawText }
        .lineSequence()
        .map { it.trim() }
        .firstOrNull { it.isNotEmpty() }
        .orEmpty()
    return firstLine.take(56).ifBlank { "OCR Scan" }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScannerIntelligenceSection(
    result: ScannerIntelligenceResult?,
    isAnalyzing: Boolean,
    modifier: Modifier = Modifier,
    onOpenPoiOnMap: ((PoiRecord) -> Unit)? = null,
    onOpenPoiInIntel: ((PoiRecord) -> Unit)? = null,
) {
    if (result == null && !isAnalyzing) return

    val trustStatus = result?.trustStatus ?: ScannerTrustStatus.UNKNOWN
    val trustStyle = TrustSemanticColors.forScannerTrustStatus(trustStatus)
    val borderColor = trustStyle.borderColor

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TacticalSpacing.tilePadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.scanner_intel_kicker),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    color = BrandColors.secondary,
                )
                if (result != null) {
                    ScannerTrustStatusPill(trustStatus = result.trustStatus)
                }
            }

            if (isAnalyzing && result == null) {
                Text(
                    text = stringResource(R.string.scanner_intel_analyzing),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
                return@Column
            }

            if (result == null) return@Column

            // Detected categories (clearly informational)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                result.detectedCategories.forEach { category ->
                    Surface(
                        shape = TacticalShapes.pill,
                        color = ZonePulseColors.surface,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                    ) {
                        Text(
                            text = stringResource(category.labelRes()),
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                            color = ZonePulseColors.text,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // Structured numeric sequences extracted from OCR
            if (result.extractedCodes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.scanner_intel_codes_label),
                        style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                        color = ZonePulseColors.muted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        result.extractedCodes.forEach { code ->
                            ExtractedCodeChip(code = code)
                        }
                    }
                }
            }

            // Issue / safety notices (blur, error, multiple codes, conflict, stale patch, no DB match)
            val surfaceIssues = result.issues.filter { issue ->
                issue in setOf(
                    ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR,
                    ScannerAnalysisIssue.UNREADABLE_OR_BLURRY,
                    ScannerAnalysisIssue.UNCERTAIN_OCR_READ,
                    ScannerAnalysisIssue.MULTIPLE_CODES_DETECTED,
                    ScannerAnalysisIssue.MULTIPLE_CANDIDATES_MATCHED,
                    ScannerAnalysisIssue.CONFLICTING_INTEL,
                    ScannerAnalysisIssue.UNVERIFIED_ONLY,
                    ScannerAnalysisIssue.STALE_PATCH_WARNING,
                )
            }
            surfaceIssues.forEach { issue ->
                IssueBanner(issue = issue)
            }

            // Matched Knowledge Engine entries
            if (result.matches.isEmpty() &&
                ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR !in result.issues &&
                ScannerAnalysisIssue.UNREADABLE_OR_BLURRY !in result.issues
            ) {
                Text(
                    text = stringResource(R.string.scanner_intel_no_match),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
            } else {
                result.matches.take(3).forEach { hit ->
                    KnowledgeHitTile(
                        hit = hit,
                        onOpenPoiOnMap = onOpenPoiOnMap,
                        onOpenPoiInIntel = onOpenPoiInIntel,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerTrustStatusPill(trustStatus: ScannerTrustStatus) {
    TrustStatusBadge(trustStatus = trustStatus)
}

@Composable
private fun ExtractedCodeChip(code: ExtractedCodeCandidate) {
    val borderColor = when {
        code.matchesVerifiedRecord -> TrustSemanticColors.verifiedBorder
        code.isUncertain -> TrustSemanticColors.aiBorder
        else -> TrustSemanticColors.unknownBorder
    }
    val textColor = when {
        code.matchesVerifiedRecord -> TrustSemanticColors.verifiedGreen
        code.isUncertain -> TrustSemanticColors.aiAmber
        else -> TrustSemanticColors.unknownGray
    }
    val statusText = when {
        code.matchesVerifiedRecord -> stringResource(R.string.scanner_intel_code_verified)
        code.isUncertain -> stringResource(R.string.scanner_intel_code_uncertain)
        else -> stringResource(R.string.scanner_intel_code_unconfirmed)
    }

    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.surface,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (code.matchesVerifiedRecord) Icons.Rounded.Check else Icons.Rounded.Lock,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(13.dp),
            )
            Column {
                Text(
                    text = code.normalizedDigits,
                    style = TacticalType.telemetry.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = ZonePulseColors.text,
                )
                Text(
                    text = statusText,
                    style = TacticalType.telemetry.copy(fontSize = 9.5.sp),
                    color = textColor,
                )
            }
        }
    }
}

@Composable
private fun IssueBanner(issue: ScannerAnalysisIssue) {
    val isWarning = issue in setOf(
        ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR,
        ScannerAnalysisIssue.CONFLICTING_INTEL,
        ScannerAnalysisIssue.MULTIPLE_CODES_DETECTED,
        ScannerAnalysisIssue.UNCERTAIN_OCR_READ,
        ScannerAnalysisIssue.STALE_PATCH_WARNING,
    )
    val tint = if (issue == ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR || issue == ScannerAnalysisIssue.CONFLICTING_INTEL) {
        TacticalPalette.dangerTint
    } else if (isWarning) {
        TacticalPalette.amberTint
    } else {
        ZonePulseColors.surface
    }
    val border = if (issue == ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR || issue == ScannerAnalysisIssue.CONFLICTING_INTEL) {
        TacticalPalette.dangerBorder
    } else if (isWarning) {
        TacticalPalette.amberBorder
    } else {
        ZonePulseColors.borderStrong
    }
    val textColor = if (issue == ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR || issue == ScannerAnalysisIssue.CONFLICTING_INTEL) {
        ZonePulseColors.danger
    } else if (isWarning) {
        ZonePulseColors.amber
    } else {
        ZonePulseColors.muted
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = tint,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(issue.messageRes()),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = textColor,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgeHitTile(
    hit: ScannerKnowledgeHit,
    onOpenPoiOnMap: ((PoiRecord) -> Unit)? = null,
    onOpenPoiInIntel: ((PoiRecord) -> Unit)? = null,
) {
    val hitBorderColor = if (hit.hasContradiction) {
        TrustSemanticColors.revokedBorder
    } else {
        TrustSemanticColors.forScannerTrustStatus(hit.trustStatus).borderColor
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.surface,
        border = BorderStroke(1.dp, hitBorderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hit.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = hit.subtitle,
                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                        color = ZonePulseColors.muted,
                    )
                }
                ScannerTrustStatusPill(trustStatus = hit.trustStatus)
            }

            if (hit.poi != null) {
                DataOriginBadge(origin = hit.poi.dataOrigin)
            }

            if (hit.isOtherMap) {
                StatusPill(
                    text = stringResource(R.string.scanner_intel_other_map_badge),
                    containerColor = TrustSemanticColors.staleTint,
                    borderColor = TrustSemanticColors.staleBorder,
                    contentColor = TrustSemanticColors.staleOrange,
                )
            }

            if (hit.hasContradiction && !hit.contradictionReason.isNullOrBlank()) {
                Text(
                    text = hit.contradictionReason,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = TrustSemanticColors.revokedRed,
                )
            }

            hit.intelEntries.forEach { entry ->
                IntelEntryRow(entry = entry)
            }

            val hitPoi = hit.poi
            if (hitPoi != null && (onOpenPoiOnMap != null || onOpenPoiInIntel != null)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (onOpenPoiOnMap != null) {
                        Surface(
                            onClick = { onOpenPoiOnMap(hitPoi) },
                            shape = TacticalShapes.pill,
                            color = BrandColors.primaryTint,
                            border = BorderStroke(1.dp, BrandColors.primaryBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Map,
                                    contentDescription = null,
                                    tint = BrandColors.primary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = stringResource(R.string.scanner_hit_open_map),
                                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                    color = BrandColors.primary,
                                )
                            }
                        }
                    }
                    if (onOpenPoiInIntel != null) {
                        Surface(
                            onClick = { onOpenPoiInIntel(hitPoi) },
                            shape = TacticalShapes.pill,
                            color = ZonePulseColors.raised,
                            border = BorderStroke(1.dp, BrandColors.secondaryBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = BrandColors.secondary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = stringResource(R.string.scanner_hit_open_intel),
                                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                    color = BrandColors.secondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntelEntryRow(entry: ScannerIntelCodeMatch) {
    val intel = entry.intel
    val scopeLabel = when (intel.validityType) {
        CodeValidityScope.STATIC -> stringResource(R.string.scanner_intel_validity_static)
        CodeValidityScope.SEASONAL -> stringResource(R.string.scanner_intel_validity_seasonal, intel.patchId)
        CodeValidityScope.DYNAMIC -> stringResource(R.string.scanner_intel_validity_dynamic)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DataOriginBadge(origin = intel.dataOrigin)
                ScannerTrustStatusPill(trustStatus = entry.trustStatus)
                if (intel.accessCode.isNotBlank()) {
                    Text(
                        text = intel.accessCode,
                        style = TacticalType.telemetry.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = if (entry.trustStatus == ScannerTrustStatus.VERIFIED && !intel.isDynamicPerMatch) {
                            ZonePulseColors.signal
                        } else {
                            ZonePulseColors.amber
                        },
                    )
                }
                Text(
                    text = "${intel.accessType.name} · $scopeLabel",
                    style = TacticalType.telemetry.copy(fontSize = 10.sp),
                    color = ZonePulseColors.muted,
                )
            }

            if (intel.instructions.isNotBlank()) {
                Text(
                    text = intel.instructions,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = ZonePulseColors.text,
                )
            }

            if (intel.isDynamicPerMatch) {
                Text(
                    text = stringResource(R.string.scanner_intel_dynamic_note),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = ZonePulseColors.amber,
                )
            } else if (entry.assessment.freshness == KnowledgeFreshnessStatus.STALE_PATCH) {
                Text(
                    text = stringResource(R.string.scanner_intel_stale_note),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                    color = ZonePulseColors.amber,
                )
            }
        }
    }
}

@StringRes
private fun ScannerObjectCategory.labelRes(): Int = when (this) {
    ScannerObjectCategory.BUNKER -> R.string.scanner_intel_cat_bunker
    ScannerObjectCategory.KEYPAD -> R.string.scanner_intel_cat_keypad
    ScannerObjectCategory.CODE_SEQUENCE -> R.string.scanner_intel_cat_code
    ScannerObjectCategory.WRITTEN_HINT -> R.string.scanner_intel_cat_hint
    ScannerObjectCategory.KEYCARD_DOOR -> R.string.scanner_intel_cat_keycard
    ScannerObjectCategory.SECRET_ROOM -> R.string.scanner_intel_cat_secret
    ScannerObjectCategory.TACTICAL_OBJECT -> R.string.scanner_intel_cat_object
    ScannerObjectCategory.UNKNOWN -> R.string.scanner_intel_cat_unknown
}

@StringRes
private fun ScannerAnalysisIssue.messageRes(): Int = when (this) {
    ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR -> R.string.scanner_intel_issue_error
    ScannerAnalysisIssue.UNREADABLE_OR_BLURRY -> R.string.scanner_intel_issue_unreadable
    ScannerAnalysisIssue.UNCERTAIN_OCR_READ -> R.string.scanner_intel_issue_uncertain
    ScannerAnalysisIssue.MULTIPLE_CODES_DETECTED -> R.string.scanner_intel_issue_multi_codes
    ScannerAnalysisIssue.MULTIPLE_CANDIDATES_MATCHED -> R.string.scanner_intel_issue_multi_hits
    ScannerAnalysisIssue.CONFLICTING_INTEL -> R.string.scanner_intel_issue_conflict
    ScannerAnalysisIssue.UNVERIFIED_ONLY -> R.string.scanner_intel_issue_unverified
    ScannerAnalysisIssue.NO_DATABASE_MATCH -> R.string.scanner_intel_no_match
    ScannerAnalysisIssue.DYNAMIC_CODE_WARNING -> R.string.scanner_intel_dynamic_note
    ScannerAnalysisIssue.STALE_PATCH_WARNING -> R.string.scanner_intel_stale_note
}

