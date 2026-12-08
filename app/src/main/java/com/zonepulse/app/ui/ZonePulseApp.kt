package com.zonepulse.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zonepulse.app.R
import com.zonepulse.app.audio.RadioSpeechController
import com.zonepulse.app.audio.TtsAvailabilityStatus
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.account.OperatorAccountRepository
import com.zonepulse.app.data.account.OperatorProfile
import com.zonepulse.app.data.account.OperatorProfileStats
import com.zonepulse.app.data.account.isNetworkConnectivityFailure
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.prefs.UserStateRepository
import com.zonepulse.app.data.sync.CatalogSyncRepository
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.scanner.ScannerCameraHost
import com.zonepulse.app.ui.arsenal.ArsenalScreen
import com.zonepulse.app.ui.arsenal.AttachedLoadoutSetup
import com.zonepulse.app.ui.arsenal.CommunityComment
import com.zonepulse.app.ui.arsenal.CommunityCommentCodec
import com.zonepulse.app.ui.arsenal.CommunityCommentSubmitResult
import com.zonepulse.app.ui.account.OperatorAccountScreen
import com.zonepulse.app.ui.components.ZonePulseBrandMark
import com.zonepulse.app.ui.dashboard.DashboardScreen
import com.zonepulse.app.ui.intel.IntelScreen
import com.zonepulse.app.ui.map.MapScreen
import com.zonepulse.app.ui.scanner.ScannerScreen
import com.zonepulse.app.ui.sheets.MapModePickerSheet
import com.zonepulse.app.ui.sheets.SettingsProfileSheet
import com.zonepulse.app.ui.sheets.TtsControlSheet
import com.zonepulse.app.ui.state.AppDestination
import com.zonepulse.app.ui.state.CompanionTab
import com.zonepulse.app.ui.state.CompanionUiState
import com.zonepulse.app.ui.state.IntelHubSection
import com.zonepulse.app.ui.state.OcrCandidateState
import com.zonepulse.app.ui.state.OcrScanFilter
import com.zonepulse.app.ui.state.OcrTextStabilizer
import com.zonepulse.app.ui.state.PatchOption
import com.zonepulse.app.ui.state.ScannerCameraStatus
import com.zonepulse.app.ui.state.TtsUiAvailability
import com.zonepulse.app.ui.state.TtsUiConfig
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseBackground
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.ZonePulseTheme
import com.zonepulse.app.ui.theme.applyAccentPreset
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ZonePulseAppEntryPoint {
    fun userStateRepository(): UserStateRepository
    fun catalogRepository(): CatalogRepository
    fun catalogSyncRepository(): CatalogSyncRepository
    fun catalogSeeder(): OfficialCatalogSeeder
    fun operatorAccountRepository(): OperatorAccountRepository
    fun knowledgeRepository(): KnowledgeRepository
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZonePulseApp(
    modifier: Modifier = Modifier,
    initialDestination: AppDestination = AppDestination.Dashboard,
    onManualTtsTest: ((TtsUiConfig) -> Unit)? = null,
    cameraPreviewSlot: (@Composable (Modifier) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val displayLocale = LocalLocale.current.platformLocale
    val isInPreview = LocalInspectionMode.current

    val appEntryPoint = remember(context, isInPreview) {
        if (isInPreview) {
            null
        } else {
            runCatching {
                EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    ZonePulseAppEntryPoint::class.java,
                )
            }.getOrNull()
        }
    }
    val userStateRepository = appEntryPoint?.userStateRepository()
    val catalogRepository = appEntryPoint?.catalogRepository()
    val catalogSyncRepository = appEntryPoint?.catalogSyncRepository()
    val catalogSeeder = appEntryPoint?.catalogSeeder()
    val operatorAccountRepository = appEntryPoint?.operatorAccountRepository()
    val knowledgeRepository = appEntryPoint?.knowledgeRepository()

    var uiState by remember {
        mutableStateOf(
            CompanionUiState(
                activeDestination = initialDestination,
                hasCameraPermission = if (isInPreview) {
                    false
                } else {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                },
            ),
        )
    }

    // Hydrate persisted user preferences & shared context from Jetpack DataStore Preferences (AP 9 / AP 2).
    if (!isInPreview && userStateRepository != null) {
        val persistedState by userStateRepository.userState.collectAsState(initial = null)
        LaunchedEffect(persistedState) {
            val loaded = persistedState ?: return@LaunchedEffect
            applyAccentPreset(loaded.settings.personalAccentPreset)
            uiState = uiState.copy(
                gameContext = uiState.gameContext.copy(
                    selectedMode = loaded.context.selectedMode,
                    selectedMapId = loaded.context.selectedMapId,
                    selectedPatchId = loaded.context.selectedPatchId,
                ),
                platform = loaded.settings.platform,
                accentPreset = loaded.settings.personalAccentPreset,
                reticleStyle = loaded.settings.reticleStyle,
                reticleColor = loaded.settings.reticleColor,
                ocrFilter = loaded.settings.ocrFilter,
                tts = loaded.settings.tts,
                favorites = loaded.favorites,
                recentMapIds = loaded.recentMapIds,
                recentWeaponIds = loaded.recentWeaponIds,
                scanHistory = loaded.scanHistory,
                savedBlueprints = loaded.savedBlueprints,
                claimedEventRewardIds = loaded.claimedEventRewardIds,
                weaponComments = loaded.weaponComments,
                checklistStates = loaded.checklistStates,
                notificationPermissionPrompted = loaded.notificationPermissionPrompted,
                operatorPlaystyleTags = loaded.operatorPlaystyleTags,
                signatureWeaponId = loaded.signatureWeaponId,
            )
        }
    }

    var catalogVersion by remember { mutableStateOf(0) }
    var syncSnapshot by remember { mutableStateOf<CatalogSyncSnapshot?>(null) }

    if (!isInPreview && catalogSyncRepository != null) {
        val observedSync by remember(catalogSyncRepository) {
            catalogSyncRepository.observeSyncSnapshot()
        }.collectAsState(initial = null)
        LaunchedEffect(observedSync) {
            syncSnapshot = observedSync
        }
    }

    // Observe authoritative catalog patch state & available patch entries from Room (AP 2).
    if (!isInPreview && catalogRepository != null) {
        val catalogState by remember(catalogRepository) {
            catalogRepository.observeCatalogState()
        }.collectAsState(initial = null)
        val patchEntries by remember(catalogRepository) {
            catalogRepository.observePatchChanges()
        }.collectAsState(initial = emptyList())

        LaunchedEffect(catalogState, patchEntries) {
            catalogVersion = catalogState?.version ?: 0
            val currentCatalogId = catalogState?.patchId?.takeIf { it.isNotBlank() }
            val currentCatalogLabel = catalogState?.patchLabel?.takeIf { it.isNotBlank() } ?: currentCatalogId
            val options = buildList {
                if (currentCatalogId != null) {
                    add(
                        PatchOption(
                            patchId = currentCatalogId,
                            patchLabel = currentCatalogLabel ?: currentCatalogId,
                            updatedAt = catalogState?.updatedAt.orEmpty(),
                            isCatalogCurrent = true,
                        ),
                    )
                }
                patchEntries
                    .distinctBy { it.patchId }
                    .forEach { entry ->
                        if (entry.patchId.isNotBlank() && none { it.patchId == entry.patchId }) {
                            add(
                                PatchOption(
                                    patchId = entry.patchId,
                                    patchLabel = entry.patchLabel.ifBlank { entry.patchId },
                                    updatedAt = entry.publishedAt,
                                    isCatalogCurrent = entry.patchId == currentCatalogId,
                                ),
                            )
                        }
                    }
            }
            uiState = uiState.copy(
                gameContext = uiState.gameContext.copy(
                    catalogPatchId = currentCatalogId,
                    catalogPatchLabel = currentCatalogLabel,
                    availablePatches = options,
                ),
            )
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var speechController by remember { mutableStateOf<RadioSpeechController?>(null) }

    val accountSession by remember(operatorAccountRepository, isInPreview) {
        if (isInPreview || operatorAccountRepository == null) {
            flowOf(null)
        } else {
            operatorAccountRepository.session
        }
    }.collectAsState(initial = null)

    var activeOperatorProfile by remember { mutableStateOf<OperatorProfile?>(null) }
    var ownCloudReviewIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cloudCommentsByWeapon by remember { mutableStateOf<Map<String, List<CommunityComment>>>(emptyMap()) }
    var loadingCloudCommentWeapons by remember { mutableStateOf<Set<String>>(emptySet()) }
    var cloudUpvotedCommentIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val catalogWeapons by remember(catalogRepository, isInPreview) {
        if (isInPreview || catalogRepository == null) flowOf(emptyList())
        else catalogRepository.observeWeapons()
    }.collectAsState(initial = emptyList())

    val allActiveBuilds by remember(catalogRepository, isInPreview) {
        if (isInPreview || catalogRepository == null) flowOf(emptyList())
        else catalogRepository.observeAllActiveBuilds()
    }.collectAsState(initial = emptyList())

    val allKnowledgePois by remember(knowledgeRepository, isInPreview) {
        if (isInPreview || knowledgeRepository == null) flowOf(emptyList())
        else knowledgeRepository.observeAllPois()
    }.collectAsState(initial = emptyList())

    val operatorStats = remember(
        ownCloudReviewIds,
        uiState.weaponComments,
        allActiveBuilds,
        allKnowledgePois,
    ) {
        val localCommentIds = uiState.weaponComments.values
            .asSequence()
            .flatten()
            .map { it.id }
            .toSet()
        OperatorProfileStats(
            fieldReportsCount = (ownCloudReviewIds + localCommentIds).size,
            customLoadoutsCount = allActiveBuilds.count { it.evidenceType == "USER_CUSTOM" },
            tacticalPinsCount = allKnowledgePois.count { it.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION },
        )
    }

    val hasUsableAccountSession = !isInPreview &&
        operatorAccountRepository != null &&
        operatorAccountRepository.isConfigured &&
        accountSession != null &&
        (accountSession!!.isAnonymous || accountSession!!.emailVerified)

    LaunchedEffect(
        operatorAccountRepository,
        accountSession?.userId,
        accountSession?.emailVerified,
        uiState.activeDestination,
        isInPreview,
    ) {
        if (!hasUsableAccountSession) {
            activeOperatorProfile = null
            if (accountSession == null) {
                // Keep only public/cached reviews clean when signing out or switching user
                cloudCommentsByWeapon = emptyMap()
                ownCloudReviewIds = emptySet()
            }
            return@LaunchedEffect
        }
        activeOperatorProfile = runCatching { operatorAccountRepository.loadProfile() }.getOrNull()
        ownCloudReviewIds = runCatching { operatorAccountRepository.loadOwnCommunityReviewIds() }
            .getOrElse { ownCloudReviewIds }
    }

    val mergedWeaponComments = remember(
        uiState.weaponComments,
        cloudCommentsByWeapon,
        cloudUpvotedCommentIds,
    ) {
        CommunityCommentCodec.mergeWeaponComments(
            localByWeapon = uiState.weaponComments,
            cloudByWeapon = cloudCommentsByWeapon,
            cloudUpvotedIds = cloudUpvotedCommentIds,
        )
    }

    val loadWeaponReviews: (String) -> Unit = { rawWeaponId ->
        val weaponId = rawWeaponId.trim()
        if (!isInPreview &&
            operatorAccountRepository != null &&
            operatorAccountRepository.isConfigured &&
            weaponId.isNotEmpty()
        ) {
            scope.launch {
                loadingCloudCommentWeapons = loadingCloudCommentWeapons + weaponId
                try {
                    if (hasUsableAccountSession) {
                        runCatching { operatorAccountRepository.loadProfile() }
                            .onSuccess { activeOperatorProfile = it }
                    }
                    val cloudReviews = operatorAccountRepository.loadCommunityReviews(
                        contentType = "WEAPON",
                        contentId = weaponId,
                    )
                    val mapped = cloudReviews.mapNotNull { review ->
                        CommunityCommentCodec.fromCloudReview(
                            review = review,
                            isUpvotedByMe = review.id in cloudUpvotedCommentIds,
                        )
                    }
                    cloudCommentsByWeapon = cloudCommentsByWeapon.toMutableMap().apply {
                        this[weaponId] = mapped
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Clean local fallback: retain cached cloud comments & DataStore fallback comments.
                } finally {
                    loadingCloudCommentWeapons = loadingCloudCommentWeapons - weaponId
                }
            }
        }
    }

    val submitWeaponComment: suspend (String, String, List<String>, AttachedLoadoutSetup?) -> CommunityCommentSubmitResult =
        submit@{ rawWeaponId, rawText, tags, rawAttachedSetup ->
            val weaponId = rawWeaponId.trim()
            val cleanText = rawText.trim()
            val attachedSetup = CommunityCommentCodec.sanitizeAttachedSetup(rawAttachedSetup)
            if (weaponId.isEmpty() || (cleanText.isEmpty() && attachedSetup == null)) {
                return@submit CommunityCommentSubmitResult(shouldClearInput = false)
            }
            if (!hasUsableAccountSession || operatorAccountRepository == null) {
                userStateRepository?.addWeaponComment(
                    weaponId = weaponId,
                    author = "Operator",
                    text = cleanText,
                    tags = tags,
                    attachedSetup = attachedSetup,
                )
                val msg = resources.getString(R.string.meta_comments_saved_snackbar)
                scope.launch { snackbarHostState.showSnackbar(msg) }
                return@submit CommunityCommentSubmitResult(
                    shouldClearInput = true,
                    message = msg,
                    isError = false,
                )
            }

            val profile = activeOperatorProfile
                ?: runCatching { operatorAccountRepository.loadProfile() }.getOrNull()?.also {
                    activeOperatorProfile = it
                }
            if (profile == null) {
                userStateRepository?.addWeaponComment(
                    weaponId = weaponId,
                    author = "Operator",
                    text = cleanText,
                    tags = tags,
                    attachedSetup = attachedSetup,
                )
                val msg = resources.getString(R.string.meta_comments_local_needs_profile_snackbar)
                scope.launch { snackbarHostState.showSnackbar(msg) }
                return@submit CommunityCommentSubmitResult(
                    shouldClearInput = true,
                    message = msg,
                    isError = false,
                )
            }

            val encodedComment = CommunityCommentCodec.encodeCloudReviewComment(
                text = cleanText,
                tags = tags,
                attachedSetup = attachedSetup,
            )
            try {
                val createdReviewId = operatorAccountRepository.submitCommunityReview(
                    contentType = "WEAPON",
                    contentId = weaponId,
                    rating = null,
                    comment = encodedComment,
                )
                ownCloudReviewIds = ownCloudReviewIds + createdReviewId
                val refreshed = runCatching {
                    operatorAccountRepository.loadCommunityReviews(
                        contentType = "WEAPON",
                        contentId = weaponId,
                    )
                }.getOrNull()
                if (refreshed != null) {
                    cloudCommentsByWeapon = cloudCommentsByWeapon.toMutableMap().apply {
                        this[weaponId] = refreshed.mapNotNull { review ->
                            CommunityCommentCodec.fromCloudReview(
                                review = review,
                                isUpvotedByMe = review.id in cloudUpvotedCommentIds,
                            )
                        }
                    }
                } else {
                    val optimistic = CommunityComment(
                        id = "pending-${profile.id}-$weaponId",
                        author = profile.operatorName,
                        text = cleanText,
                        tags = tags.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct(),
                        upvotes = 0,
                        isUpvotedByMe = false,
                        createdAtEpochMs = System.currentTimeMillis(),
                        avatarId = profile.avatarId,
                        isCloud = true,
                        status = "PENDING",
                        attachedSetup = attachedSetup,
                    )
                    cloudCommentsByWeapon = cloudCommentsByWeapon.toMutableMap().apply {
                        val existing = this[weaponId].orEmpty()
                            .filterNot { it.isCloud && it.author == profile.operatorName }
                        this[weaponId] = listOf(optimistic) + existing
                    }
                }
                val msg = resources.getString(R.string.meta_comments_cloud_saved_snackbar, profile.operatorName)
                scope.launch { snackbarHostState.showSnackbar(msg) }
                CommunityCommentSubmitResult(
                    shouldClearInput = true,
                    message = msg,
                    isError = false,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (isNetworkConnectivityFailure(error)) {
                    userStateRepository?.addWeaponComment(
                        weaponId = weaponId,
                        author = profile.operatorName,
                        text = cleanText,
                        tags = tags,
                        attachedSetup = attachedSetup,
                    )
                    val msg = resources.getString(R.string.meta_comments_offline_fallback_snackbar)
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                    CommunityCommentSubmitResult(
                        shouldClearInput = true,
                        message = msg,
                        isError = false,
                    )
                } else {
                    val msg = error.message?.takeIf { it.isNotBlank() }
                        ?: resources.getString(R.string.meta_comments_cloud_error_snackbar)
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                    CommunityCommentSubmitResult(
                        shouldClearInput = false,
                        message = msg,
                        isError = true,
                    )
                }
            }
        }

    val updateGameContext: (GameMode, GameMap, String?) -> Unit = { mode, map, patchId ->
        val selectedMode = mode.takeIf { it in GameMode.selectableModes } ?: GameMode.BattleRoyale
        val selectedMap = map.takeIf { it.mode == selectedMode && it.id in GameCatalog.maps.map(GameMap::id) }
            ?: GameCatalog.maps.first { it.mode == selectedMode }
        val normalizedPatch = patchId?.takeIf { it.isNotBlank() }
        uiState = uiState.copy(
            gameContext = uiState.gameContext.copy(
                selectedMode = selectedMode,
                selectedMapId = selectedMap.id,
                selectedPatchId = normalizedPatch,
            ),
        )
        if (!isInPreview && userStateRepository != null) {
            scope.launch {
                userStateRepository.saveGameContext(selectedMode, selectedMap.id, normalizedPatch)
                userStateRepository.recordRecentMap(selectedMap.id)
            }
        }
    }

    val hasAnyTopSheet = uiState.showMapPickerSheet || uiState.showTtsSheet || uiState.showSettingsSheet

    // AP 10 (Basis):
    // 1. Open modal sheets handle Back first.
    // 2. Main tabs (Scanner, Map, Meta, Intel) return to Dashboard.
    // 3. On Dashboard with no open sheet, BackHandler is disabled so system Back exits/backgrounds normally.
    BackHandler(enabled = !hasAnyTopSheet && uiState.activeDestination != AppDestination.Dashboard) {
        uiState = uiState.copy(activeDestination = AppDestination.Dashboard)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        uiState = if (granted) {
            uiState.copy(
                hasCameraPermission = true,
                cameraPermissionDenied = false,
                cameraPermissionPermanentlyDenied = false,
                cameraUnavailable = false,
                scannerRequested = true,
            )
        } else {
            val canAskAgain = context.findActivity()?.let { activity ->
                ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.CAMERA,
                )
            } ?: true
            uiState.copy(
                hasCameraPermission = false,
                cameraPermissionDenied = true,
                cameraPermissionPermanentlyDenied = !canAskAgain,
                scannerRequested = false,
            )
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        scope.launch {
            snackbarHostState.showSnackbar(
                resources.getString(
                    if (granted) R.string.snackbar_patch_notif_enabled
                    else R.string.snackbar_patch_notif_denied,
                ),
            )
        }
    }

    if (!isInPreview) {
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner, context) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    uiState = if (granted) {
                        uiState.copy(
                            hasCameraPermission = true,
                            cameraPermissionDenied = false,
                            cameraPermissionPermanentlyDenied = false,
                        )
                    } else {
                        val wasDenied = uiState.scannerRequested || uiState.cameraPermissionDenied
                        val canAskAgain = context.findActivity()?.let { activity ->
                            ActivityCompat.shouldShowRequestPermissionRationale(
                                activity,
                                Manifest.permission.CAMERA,
                            )
                        } ?: true
                        uiState.copy(
                            hasCameraPermission = false,
                            cameraPermissionDenied = wasDenied,
                            cameraPermissionPermanentlyDenied = wasDenied && !canAskAgain,
                            scannerRequested = false,
                        )
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    // Lazily bind system TTS only when the user opens TTS controls or enables TTS; never auto-plays anything.
    LaunchedEffect(uiState.showTtsSheet, uiState.tts.enabled, uiState.tts.selectedLanguageTag) {
        if (isInPreview || (!uiState.showTtsSheet && !uiState.tts.enabled)) return@LaunchedEffect

        val controller = speechController ?: RadioSpeechController(context).also { created ->
            created.onStatusChanged = { snapshot ->
                uiState = uiState.copy(
                    ttsAvailability = TtsUiAvailability(
                        status = snapshot.status,
                        targetLocale = snapshot.targetLocale,
                        availableLocales = snapshot.availableLocales,
                    ),
                )
            }
            speechController = created
        }

        val chosenLocale = uiState.tts.selectedLanguageTag
            ?.let { Locale.forLanguageTag(it) }
        controller.checkAvailability(chosenLocale) { snapshot ->
            uiState = uiState.copy(
                ttsAvailability = TtsUiAvailability(
                    status = snapshot.status,
                    targetLocale = snapshot.targetLocale,
                    availableLocales = snapshot.availableLocales,
                ),
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            speechController?.close()
            speechController = null
        }
    }

    val speakRadioText: (String) -> Unit = { announcement ->
        if (!isInPreview) {
            val controller = speechController ?: RadioSpeechController(context).also { created ->
                created.onStatusChanged = { snapshot ->
                    uiState = uiState.copy(
                        ttsAvailability = TtsUiAvailability(
                            status = snapshot.status,
                            targetLocale = snapshot.targetLocale,
                            availableLocales = snapshot.availableLocales,
                        ),
                    )
                }
                speechController = created
            }
            val ttsConfig = uiState.tts
            val chosenLocale = ttsConfig.selectedLanguageTag?.let { Locale.forLanguageTag(it) }
            val activeLocale = chosenLocale ?: uiState.ttsAvailability.targetLocale
            val localeName = activeLocale.getDisplayName(displayLocale)
            val status = controller.speak(
                text = announcement,
                locale = chosenLocale,
                radioStyle = ttsConfig.radioStyle,
                soundCues = ttsConfig.soundCues,
                volume = ttsConfig.volume,
            )
            if (status != TtsAvailabilityStatus.READY &&
                status != TtsAvailabilityStatus.INITIALIZING
            ) {
                scope.launch {
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.snackbar_tts_unavailable, localeName),
                    )
                }
            }
        }
    }

    val startOrRequestScanner: () -> Unit = {
        if (!isInPreview) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                uiState = uiState.copy(
                    hasCameraPermission = true,
                    cameraPermissionDenied = false,
                    cameraPermissionPermanentlyDenied = false,
                    cameraUnavailable = false,
                    scannerRequested = true,
                )
            } else {
                uiState = uiState.copy(
                    hasCameraPermission = false,
                    cameraPermissionDenied = false,
                    cameraPermissionPermanentlyDenied = false,
                    cameraUnavailable = false,
                    scannerRequested = false,
                )
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    val stopScanner: () -> Unit = {
        uiState = uiState.copy(
            scannerRequested = false,
            cameraUnavailable = false,
            ocrCandidate = OcrCandidateState(),
        )
    }

    val openAppSettings: () -> Unit = {
        if (!isInPreview) {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val timeFormatter = remember(displayLocale) { SimpleDateFormat("HH:mm:ss", displayLocale) }
    val focusOcrStabilizer = remember { OcrTextStabilizer() }
    val fullOcrStabilizer = remember { OcrTextStabilizer() }
    var latestFocusCandidate by remember { mutableStateOf(OcrCandidateState()) }
    var latestFullCandidate by remember { mutableStateOf(OcrCandidateState()) }

    val isScannerActive = !isInPreview &&
        uiState.scannerCameraStatus == ScannerCameraStatus.Running

    LaunchedEffect(isScannerActive) {
        if (!isScannerActive) {
            focusOcrStabilizer.reset()
            fullOcrStabilizer.reset()
            latestFocusCandidate = OcrCandidateState()
            latestFullCandidate = OcrCandidateState()
        }
    }

    val effectiveCameraSlot: (@Composable (Modifier) -> Unit)? = when {
        cameraPreviewSlot != null -> cameraPreviewSlot
        isScannerActive -> { slotModifier ->
            ScannerCameraHost(
                isActive = isScannerActive,
                onSample = { sample ->
                    mainExecutor.execute {
                        if (uiState.scannerCameraStatus != ScannerCameraStatus.Running) {
                            return@execute
                        }
                        val timestampLabel = timeFormatter.format(Date(sample.timestampMs))
                        if (sample.hadError) {
                            latestFocusCandidate = focusOcrStabilizer.failed(timestampLabel)
                            latestFullCandidate = fullOcrStabilizer.failed(timestampLabel)
                        } else {
                            latestFocusCandidate = focusOcrStabilizer.accept(
                                sample.focusedLiteralText,
                                timestampLabel,
                            )
                            latestFullCandidate = fullOcrStabilizer.accept(
                                sample.literalText,
                                timestampLabel,
                            )
                        }
                        uiState = uiState.copy(
                            ocrCandidate = when (uiState.ocrFilter) {
                                OcrScanFilter.FOCUS_FRAME -> latestFocusCandidate
                                OcrScanFilter.FULL_FRAME -> latestFullCandidate
                            },
                        )
                    }
                },
                onCameraAvailabilityError = {
                    mainExecutor.execute {
                        uiState = uiState.copy(cameraUnavailable = true)
                    }
                },
                modifier = slotModifier,
            )
        }
        else -> null
    }

    val platformShort = stringResource(uiState.platform.shortLabelRes)
    val isDashboardActive = uiState.activeDestination == AppDestination.Dashboard
    val homeCd = stringResource(R.string.cd_home_dashboard)

    ZonePulseTheme(accentPreset = uiState.accentPreset) {
        ZonePulseBackground {
            Scaffold(
                modifier = modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentColor = ZonePulseColors.text,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ZonePulseColors.raised,
                        contentColor = ZonePulseColors.text,
                        actionColor = BrandColors.primary,
                        shape = TacticalShapes.innerTile,
                    )
                }
            },
            topBar = {
                Surface(
                    color = ZonePulseColors.background,
                    tonalElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Permanent clickable Home / Dashboard trigger (AP 1)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(TacticalShapes.innerTile)
                                    .clickable {
                                        uiState = uiState.copy(activeDestination = AppDestination.Dashboard)
                                    }
                                    .semantics { contentDescription = homeCd },
                                shape = TacticalShapes.innerTile,
                                color = if (isDashboardActive) BrandColors.primaryTint.copy(alpha = 0.45f) else Color.Transparent,
                                border = if (isDashboardActive) {
                                    BorderStroke(1.dp, BrandColors.primaryBorder)
                                } else {
                                    null
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    ZonePulseBrandMark(isLive = isScannerActive)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.app_name).uppercase(),
                                                style = TacticalType.hudTitle,
                                                color = ZonePulseColors.text,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.align(Alignment.CenterVertically),
                                            )
                                            Surface(
                                                shape = TacticalShapes.pill,
                                                color = if (isDashboardActive) BrandColors.primaryTint else TacticalPalette.goldTint,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isDashboardActive) BrandColors.primaryBorder else TacticalPalette.goldBorder,
                                                ),
                                                modifier = Modifier.align(Alignment.CenterVertically),
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        if (isDashboardActive) R.string.topbar_dashboard_pill
                                                        else R.string.badge_ad_free,
                                                    ),
                                                    style = TacticalType.kicker.copy(fontSize = 9.sp),
                                                    color = if (isDashboardActive) BrandColors.primary else ZonePulseColors.gold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = stringResource(R.string.topbar_subtitle, platformShort),
                                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                                            color = ZonePulseColors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    onClick = { uiState = uiState.copy(showTtsSheet = true) },
                                    shape = TacticalShapes.innerTile,
                                    color = if (uiState.tts.enabled) TacticalPalette.signalTint else ZonePulseColors.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (uiState.tts.enabled) TacticalPalette.signalBorder else ZonePulseColors.border,
                                    ),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (uiState.tts.enabled) {
                                                Icons.AutoMirrored.Rounded.VolumeUp
                                            } else {
                                                Icons.AutoMirrored.Rounded.VolumeOff
                                            },
                                            contentDescription = stringResource(R.string.cd_tts_controls),
                                            tint = if (uiState.tts.enabled) TrustSemanticColors.verifiedGreen else ZonePulseColors.muted,
                                            modifier = Modifier.size(19.dp),
                                        )
                                        if (uiState.tts.enabled) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(5.dp)
                                                    .size(6.dp)
                                                    .align(Alignment.TopEnd)
                                                    .clip(TacticalShapes.pill)
                                                    .background(TrustSemanticColors.verifiedGreen),
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    onClick = { uiState = uiState.copy(showSettingsSheet = true) },
                                    shape = TacticalShapes.innerTile,
                                    color = ZonePulseColors.surface,
                                    border = BorderStroke(1.dp, ZonePulseColors.border),
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = stringResource(R.string.cd_settings_platform),
                                            tint = BrandColors.primary,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = ZonePulseColors.border)
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = TacticalPalette.navBar,
                    tonalElevation = 0.dp,
                ) {
                    Column {
                        HorizontalDivider(color = ZonePulseColors.border)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CompanionTab.entries.forEach { tab ->
                                val selected = uiState.selectedTab == tab
                                val tabLabel = stringResource(tab.labelRes)
                                val icon = when (tab) {
                                    CompanionTab.Scanner -> Icons.Rounded.CenterFocusStrong
                                    CompanionTab.Map -> Icons.Rounded.Map
                                    CompanionTab.Arsenal -> Icons.Rounded.Tune
                                    CompanionTab.Account -> Icons.Rounded.AccountCircle
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .clip(TacticalShapes.innerTile)
                                        .selectable(
                                            selected = selected,
                                            onClick = {
                                                uiState = uiState.copy(activeDestination = tab.toDestination())
                                            },
                                            role = Role.Tab,
                                        ),
                                    shape = TacticalShapes.innerTile,
                                    color = if (selected) BrandColors.primaryTint else Color.Transparent,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) BrandColors.primaryBorder else Color.Transparent,
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = tabLabel,
                                            tint = if (selected) BrandColors.primary else ZonePulseColors.muted,
                                            modifier = Modifier.size(19.dp),
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = tabLabel.uppercase(),
                                            style = TacticalType.kicker.copy(
                                                fontSize = 10.sp,
                                                letterSpacing = 0.6.sp,
                                            ),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) BrandColors.primary else ZonePulseColors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                Crossfade(
                    targetState = uiState.activeDestination,
                    animationSpec = tween(durationMillis = 180),
                    label = "AppDestinationCrossfade",
                ) { destination ->
                    when (destination) {
                        AppDestination.Dashboard -> DashboardScreen(
                            state = uiState,
                            onOpenContextPicker = {
                                uiState = uiState.copy(showMapPickerSheet = true)
                            },
                            onOpenScanner = {
                                uiState = uiState.copy(activeDestination = AppDestination.Scanner)
                            },
                            onOpenMap = {
                                uiState = uiState.copy(activeDestination = AppDestination.Map)
                            },
                            onOpenMeta = {
                                uiState = uiState.copy(activeDestination = AppDestination.Meta)
                            },
                            onOpenIntel = {
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Intel,
                                    intelInitialSection = IntelHubSection.KNOWLEDGE,
                                )
                            },
                            onOpenSavedScans = {
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Intel,
                                    intelInitialSection = IntelHubSection.SAVED_SCANS,
                                )
                            },
                            onOpenScanDetail = { scan ->
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Intel,
                                    intelInitialSection = IntelHubSection.SAVED_SCANS,
                                    intelFocusedScanId = scan.scanId,
                                )
                            },
                            onOpenPoiInIntel = { poi ->
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Intel,
                                    intelInitialSection = IntelHubSection.KNOWLEDGE,
                                    intelFocusedPoiId = poi.id,
                                )
                            },
                            onQuickSwitchMap = { map ->
                                updateGameContext(map.mode, map, uiState.gameContext.selectedPatchId)
                            },
                            onOpenWeaponInArsenal = { weaponId ->
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Meta,
                                    arsenalFocusedWeaponId = weaponId,
                                )
                            },
                            onOpenFavoriteBuild = { weaponId, modeId ->
                                val targetMode = when (modeId.uppercase(Locale.ROOT)) {
                                    "BATTLE_ROYALE", "BATTLE ROYALE" -> GameMode.BattleRoyale
                                    "DMZ" -> GameMode.Dmz
                                    else -> GameMode.selectableModes.firstOrNull {
                                        it.name.equals(modeId, ignoreCase = true) ||
                                            it.label.equals(modeId, ignoreCase = true)
                                    }
                                }
                                if (targetMode != null &&
                                    targetMode in GameMode.selectableModes &&
                                    targetMode != uiState.selectedMode
                                ) {
                                    val firstMapForMode = GameCatalog.maps.firstOrNull { it.mode == targetMode }
                                        ?: uiState.activeMap
                                    updateGameContext(targetMode, firstMapForMode, uiState.gameContext.selectedPatchId)
                                }
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Meta,
                                    arsenalFocusedWeaponId = weaponId,
                                )
                            },
                            onToggleEventRewardClaimed = { rewardId ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.toggleEventRewardClaimed(rewardId)
                                    }
                                }
                            },
                            onRetryCatalogSeed = {
                                if (!isInPreview && catalogSeeder != null) {
                                    scope.launch {
                                        catalogSeeder.retrySeed()
                                    }
                                }
                            },
                            onSaveBlueprint = { blueprint ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.saveBlueprint(blueprint)
                                        snackbarHostState.showSnackbar(
                                            resources.getString(
                                                R.string.event_reward_vault_saved_snackbar,
                                                blueprint.blueprintName,
                                            ),
                                        )
                                    }
                                }
                            },
                        )

                        AppDestination.Scanner -> ScannerScreen(
                            state = uiState,
                            onStartScanner = startOrRequestScanner,
                            onStopScanner = stopScanner,
                            onRetryPermission = startOrRequestScanner,
                            onOpenAppSettings = openAppSettings,
                            onRetryCamera = {
                                uiState = uiState.copy(cameraUnavailable = false)
                                startOrRequestScanner()
                            },
                            onOpenMapPicker = {
                                uiState = uiState.copy(showMapPickerSheet = true)
                            },
                            onOpenMapTab = {
                                uiState = uiState.copy(activeDestination = AppDestination.Map)
                            },
                            onOpenArsenalTab = {
                                uiState = uiState.copy(activeDestination = AppDestination.Meta)
                            },
                            onOpenProfileSettings = {
                                uiState = uiState.copy(showSettingsSheet = true)
                            },
                            onToggleOcrFilter = {
                                val nextFilter = if (uiState.ocrFilter == OcrScanFilter.FOCUS_FRAME) {
                                    OcrScanFilter.FULL_FRAME
                                } else {
                                    OcrScanFilter.FOCUS_FRAME
                                }
                                uiState = uiState.copy(
                                    ocrFilter = nextFilter,
                                    ocrCandidate = if (uiState.scannerCameraStatus == ScannerCameraStatus.Running) {
                                        when (nextFilter) {
                                            OcrScanFilter.FOCUS_FRAME -> latestFocusCandidate
                                            OcrScanFilter.FULL_FRAME -> latestFullCandidate
                                        }
                                    } else {
                                        uiState.ocrCandidate
                                    },
                                )
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.saveOcrFilter(nextFilter)
                                    }
                                }
                            },
                            onApplyMatchedContext = { matchedMode, matchedMap ->
                                val targetMode = matchedMap?.mode ?: matchedMode ?: uiState.selectedMode
                                val targetMap = matchedMap
                                    ?: GameCatalog.maps.firstOrNull { it.mode == targetMode }
                                    ?: uiState.activeMap
                                updateGameContext(targetMode, targetMap, uiState.gameContext.selectedPatchId)
                            },
                            onSaveScanSnapshot = { snapshot ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.appendScanSnapshot(snapshot)
                                        snackbarHostState.showSnackbar(
                                            resources.getString(R.string.scanner_save_scan_snackbar),
                                        )
                                    }
                                }
                            },
                            onOpenIntelSavedScans = {
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Intel,
                                    intelInitialSection = IntelHubSection.SAVED_SCANS,
                                )
                            },
                            onOpenPoiOnMap = { poi ->
                                val targetMap = GameCatalog.maps.firstOrNull { it.id == poi.mapId }
                                    ?: uiState.activeMap
                                updateGameContext(targetMap.mode, targetMap, uiState.gameContext.selectedPatchId)
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Map,
                                    mapFocusedPoiId = poi.id,
                                )
                            },
                            onOpenPoiInIntel = { poi ->
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Intel,
                                    intelInitialSection = IntelHubSection.KNOWLEDGE,
                                    intelFocusedPoiId = poi.id,
                                )
                            },
                            onSaveBlueprint = { blueprint ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.saveBlueprint(blueprint)
                                        snackbarHostState.showSnackbar(
                                            resources.getString(
                                                R.string.blueprint_saved_snackbar,
                                                blueprint.blueprintName,
                                            ),
                                        )
                                    }
                                }
                            },
                            cameraPreviewSlot = effectiveCameraSlot,
                        )

                        AppDestination.Map -> MapScreen(
                            state = uiState,
                            onSelectMode = { mode ->
                                val firstMapForMode = GameCatalog.maps.first { it.mode == mode }
                                updateGameContext(mode, firstMapForMode, uiState.gameContext.selectedPatchId)
                            },
                            onSelectMap = { map ->
                                updateGameContext(map.mode, map, uiState.gameContext.selectedPatchId)
                            },
                            onFocusInScanner = {
                                uiState = uiState.copy(activeDestination = AppDestination.Scanner)
                            },
                            onOpenPoiInIntel = { poi ->
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Intel,
                                    intelInitialSection = IntelHubSection.KNOWLEDGE,
                                    intelFocusedPoiId = poi.id,
                                )
                            },
                            onConsumeFocusTarget = {
                                uiState = uiState.copy(mapFocusedPoiId = null)
                            },
                            onUpdateChecklist = { key, checklist ->
                                uiState = uiState.copy(
                                    checklistStates = uiState.checklistStates + (key to checklist),
                                )
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.saveChecklistState(key, checklist)
                                    }
                                }
                            },
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onSpeakRadio = speakRadioText,
                        )

                        AppDestination.Meta -> ArsenalScreen(
                            selectedMode = uiState.selectedMode,
                            onSelectMode = { mode ->
                                val firstMapForMode = GameCatalog.maps.firstOrNull { it.mode == mode }
                                    ?: uiState.activeMap
                                updateGameContext(mode, firstMapForMode, uiState.gameContext.selectedPatchId)
                            },
                            watchedWeaponIds = uiState.favorites.watchedWeaponIds,
                            favoriteBuildIds = uiState.favorites.favoriteBuildIds,
                            onToggleFavoriteBuild = { buildId ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.toggleFavoriteBuild(buildId)
                                    }
                                }
                            },
                            onRecordRecentWeapon = { weaponId ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.recordRecentWeapon(weaponId)
                                    }
                                }
                            },
                            onToggleWatchedWeapon = { weaponId ->
                                if (!isInPreview && userStateRepository != null) {
                                    val isAdding = weaponId !in uiState.favorites.watchedWeaponIds
                                    val isFirstWatch = isAdding && uiState.favorites.watchedWeaponIds.isEmpty()
                                    scope.launch {
                                        userStateRepository.toggleWatchedWeapon(weaponId)
                                    }
                                    if (isFirstWatch &&
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !uiState.notificationPermissionPrompted &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS,
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        uiState = uiState.copy(notificationPermissionPrompted = true)
                                        scope.launch {
                                            userStateRepository.markNotificationPermissionPrompted()
                                        }
                                        runCatching {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                }
                            },
                            weaponPulseVotes = uiState.favorites.weaponPulseVotes,
                            onSetWeaponPulseVote = { weaponId, vote ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.setWeaponPulseVote(weaponId, vote)
                                    }
                                }
                            },
                            weaponComments = mergedWeaponComments,
                            loadingCommentWeaponIds = loadingCloudCommentWeapons,
                            cloudSessionActive = hasUsableAccountSession,
                            activeOperatorName = activeOperatorProfile?.operatorName,
                            activeOperatorAvatarId = activeOperatorProfile?.avatarId,
                            onLoadWeaponComments = loadWeaponReviews,
                            onAddWeaponComment = submitWeaponComment,
                            onToggleWeaponCommentUpvote = { weaponId, commentId ->
                                val isCloudComment = cloudCommentsByWeapon[weaponId]
                                    .orEmpty()
                                    .any { it.id == commentId }
                                if (isCloudComment) {
                                    cloudUpvotedCommentIds = if (commentId in cloudUpvotedCommentIds) {
                                        cloudUpvotedCommentIds - commentId
                                    } else {
                                        cloudUpvotedCommentIds + commentId
                                    }
                                } else if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.toggleWeaponCommentUpvote(weaponId, commentId)
                                    }
                                }
                            },
                            focusedWeaponId = uiState.arsenalFocusedWeaponId,
                            onConsumeFocusedWeapon = {
                                uiState = uiState.copy(arsenalFocusedWeaponId = null)
                            },
                            savedBlueprints = uiState.savedBlueprints,
                            onSaveBlueprint = { blueprint ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.saveBlueprint(blueprint)
                                        snackbarHostState.showSnackbar(
                                            resources.getString(
                                                R.string.blueprint_saved_snackbar,
                                                blueprint.blueprintName,
                                            ),
                                        )
                                    }
                                }
                            },
                            onDeleteBlueprint = { blueprintId ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.deleteBlueprint(blueprintId)
                                    }
                                }
                            },
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                        )

                        AppDestination.Intel -> IntelScreen(
                            state = uiState,
                            onOpenContextPicker = {
                                uiState = uiState.copy(showMapPickerSheet = true)
                            },
                            onOpenScanner = {
                                uiState = uiState.copy(activeDestination = AppDestination.Scanner)
                            },
                            onOpenPoiOnMap = { poi ->
                                val targetMap = GameCatalog.maps.firstOrNull { it.id == poi.mapId }
                                    ?: uiState.activeMap
                                updateGameContext(targetMap.mode, targetMap, uiState.gameContext.selectedPatchId)
                                uiState = uiState.copy(
                                    activeDestination = AppDestination.Map,
                                    mapFocusedPoiId = poi.id,
                                )
                            },
                            onConsumeFocusTargets = {
                                uiState = uiState.copy(
                                    intelInitialSection = IntelHubSection.KNOWLEDGE,
                                    intelFocusedPoiId = null,
                                    intelFocusedScanId = null,
                                )
                            },
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onSpeakRadio = speakRadioText,
                            onToggleEventRewardClaimed = { rewardId ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.toggleEventRewardClaimed(rewardId)
                                    }
                                }
                            },
                            onSaveBlueprint = { blueprint ->
                                if (!isInPreview && userStateRepository != null) {
                                    scope.launch {
                                        userStateRepository.saveBlueprint(blueprint)
                                        snackbarHostState.showSnackbar(
                                            resources.getString(
                                                R.string.blueprint_saved_snackbar,
                                                blueprint.blueprintName,
                                            ),
                                        )
                                    }
                                }
                            },
                        )

                        AppDestination.Account -> {
                            if (operatorAccountRepository != null) {
                                OperatorAccountScreen(
                                    repository = operatorAccountRepository,
                                    stats = operatorStats,
                                    catalogWeapons = catalogWeapons,
                                    playstyleTags = uiState.operatorPlaystyleTags,
                                    onTogglePlaystyleTag = { tag ->
                                        if (!isInPreview && userStateRepository != null) {
                                            scope.launch {
                                                userStateRepository.toggleOperatorPlaystyleTag(tag)
                                            }
                                        }
                                    },
                                    signatureWeaponId = uiState.signatureWeaponId,
                                    onSelectSignatureWeapon = { weaponId ->
                                        if (!isInPreview && userStateRepository != null) {
                                            scope.launch {
                                                userStateRepository.saveOperatorSignatureWeapon(weaponId)
                                            }
                                        }
                                    },
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.account_preview_unavailable),
                                    color = ZonePulseColors.muted,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.showMapPickerSheet) {
            MapModePickerSheet(
                gameContext = uiState.gameContext,
                onSelect = { mode, map, patchId ->
                    updateGameContext(mode, map, patchId)
                },
                onDismiss = { uiState = uiState.copy(showMapPickerSheet = false) },
            )
        }

        if (uiState.showTtsSheet) {
            TtsControlSheet(
                config = uiState.tts,
                availability = uiState.ttsAvailability,
                onConfigChange = { updated ->
                    if (!updated.enabled) {
                        speechController?.stop()
                    }
                    uiState = uiState.copy(tts = updated)
                    if (!isInPreview && userStateRepository != null) {
                        scope.launch { userStateRepository.saveTtsConfig(updated) }
                    }
                },
                onManualTestClick = { testPhrase ->
                    val ttsConfig = uiState.tts
                    val activeLocale = ttsConfig.selectedLanguageTag?.let { Locale.forLanguageTag(it) }
                        ?: uiState.ttsAvailability.targetLocale
                    val localeName = activeLocale.getDisplayName(displayLocale)

                    if (onManualTtsTest != null) {
                        onManualTtsTest.invoke(ttsConfig)
                        uiState = uiState.copy(showTtsSheet = false)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.snackbar_tts_test_started, localeName),
                            )
                        }
                    } else {
                        val controller = speechController
                        if (controller == null) {
                            uiState = uiState.copy(showTtsSheet = false)
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    resources.getString(R.string.snackbar_tts_unwired),
                                )
                            }
                        } else {
                            val status = controller.speak(
                                text = testPhrase,
                                locale = ttsConfig.selectedLanguageTag?.let { Locale.forLanguageTag(it) },
                                radioStyle = ttsConfig.radioStyle,
                                soundCues = ttsConfig.soundCues,
                                volume = ttsConfig.volume,
                            )
                            val msg = when (status) {
                                TtsAvailabilityStatus.READY,
                                TtsAvailabilityStatus.INITIALIZING,
                                -> resources.getString(R.string.snackbar_tts_test_started, localeName)

                                TtsAvailabilityStatus.VOICE_MISSING,
                                TtsAvailabilityStatus.LANGUAGE_NOT_SUPPORTED,
                                TtsAvailabilityStatus.ENGINE_UNAVAILABLE,
                                TtsAvailabilityStatus.IDLE,
                                TtsAvailabilityStatus.CLOSED,
                                -> resources.getString(R.string.snackbar_tts_unavailable, localeName)
                            }
                            if (status == TtsAvailabilityStatus.READY ||
                                status == TtsAvailabilityStatus.INITIALIZING
                            ) {
                                uiState = uiState.copy(showTtsSheet = false)
                            }
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    }
                },
                onDismiss = { uiState = uiState.copy(showTtsSheet = false) },
            )
        }

        if (uiState.showSettingsSheet) {
            SettingsProfileSheet(
                platform = uiState.platform,
                onPlatformChange = { chosen ->
                    uiState = uiState.copy(platform = chosen)
                    if (!isInPreview && userStateRepository != null) {
                        scope.launch { userStateRepository.savePlatform(chosen) }
                    }
                },
                accentPreset = uiState.accentPreset,
                onAccentPresetChange = { chosen ->
                    applyAccentPreset(chosen)
                    uiState = uiState.copy(accentPreset = chosen)
                    if (!isInPreview && userStateRepository != null) {
                        scope.launch { userStateRepository.savePersonalAccentPreset(chosen) }
                    }
                },
                reticleStyle = uiState.reticleStyle,
                onReticleStyleChange = { chosen ->
                    uiState = uiState.copy(reticleStyle = chosen)
                    if (!isInPreview && userStateRepository != null) {
                        scope.launch { userStateRepository.saveReticleStyle(chosen) }
                    }
                },
                reticleColor = uiState.reticleColor,
                onReticleColorChange = { chosen ->
                    uiState = uiState.copy(reticleColor = chosen)
                    if (!isInPreview && userStateRepository != null) {
                        scope.launch { userStateRepository.saveReticleColor(chosen) }
                    }
                },
                syncSnapshot = syncSnapshot,
                catalogVersion = catalogVersion,
                onDismiss = { uiState = uiState.copy(showSettingsSheet = false) },
            )
        }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun ZonePulseAppDashboardPreview() {
    ZonePulseTheme {
        ZonePulseApp(initialDestination = AppDestination.Dashboard)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun ZonePulseAppIntelTabPreview() {
    ZonePulseTheme {
        ZonePulseApp(initialDestination = AppDestination.Intel)
    }
}
