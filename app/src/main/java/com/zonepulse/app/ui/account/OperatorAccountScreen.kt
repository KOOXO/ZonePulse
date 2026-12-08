package com.zonepulse.app.ui.account

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.account.FavoriteContentType
import com.zonepulse.app.data.account.OperatorAccountEvent
import com.zonepulse.app.data.account.OperatorAccountRepository
import com.zonepulse.app.data.account.OperatorAccountSession
import com.zonepulse.app.data.account.OperatorAvatar
import com.zonepulse.app.data.account.OperatorBadgeId
import com.zonepulse.app.data.account.OperatorFavorite
import com.zonepulse.app.data.account.OperatorNamePolicy
import com.zonepulse.app.data.account.OperatorPlaystyleTag
import com.zonepulse.app.data.account.OperatorProfile
import com.zonepulse.app.data.account.OperatorProfileStats
import com.zonepulse.app.data.account.evaluateOperatorBadges
import com.zonepulse.app.ui.components.OperatorAvatarEmblem
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.visualTokens
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OperatorAccountScreen(
    repository: OperatorAccountRepository,
    modifier: Modifier = Modifier,
    stats: OperatorProfileStats = OperatorProfileStats(),
    catalogWeapons: List<WeaponEntity> = emptyList(),
    playstyleTags: Set<OperatorPlaystyleTag> = emptySet(),
    onTogglePlaystyleTag: (OperatorPlaystyleTag) -> Unit = {},
    signatureWeaponId: String? = null,
    onSelectSignatureWeapon: (String?) -> Unit = {},
) {
    val resources = LocalResources.current
    val session by repository.session.collectAsState(initial = null)
    var profile by remember { mutableStateOf<OperatorProfile?>(null) }
    var favorites by remember { mutableStateOf<List<OperatorFavorite>>(emptyList()) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var recoveryPending by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showSignatureWeaponDialog by remember { mutableStateOf(false) }
    var deletionConfirmation by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(repository) {
        repository.accountEvents.collect { event ->
            when (event) {
                OperatorAccountEvent.PasswordRecoveryRequired -> recoveryPending = true
                OperatorAccountEvent.AuthRedirectFailed -> {
                    errorMessage = resources.getString(R.string.account_err_redirect_failed)
                }
            }
        }
    }

    LaunchedEffect(repository, session?.userId, session?.emailVerified) {
        profile = null
        favorites = emptyList()
        val current = session ?: return@LaunchedEffect
        if (!current.isAnonymous && !current.emailVerified) return@LaunchedEffect
        try {
            profile = repository.loadProfile()
            favorites = repository.loadFavorites()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errorMessage = error.message ?: resources.getString(R.string.account_err_load_profile)
        }
    }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var secureEmail by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var operatorName by remember(profile?.id) { mutableStateOf(profile?.operatorName.orEmpty()) }
    var selectedAvatar by remember(profile?.avatarId) {
        mutableStateOf(OperatorAvatar.fromId(profile?.avatarId))
    }
    var registrationMode by remember { mutableStateOf(false) }

    val signatureWeapon = remember(signatureWeaponId, catalogWeapons) {
        signatureWeaponId?.let { id -> catalogWeapons.firstOrNull { it.id == id } }
    }

    suspend fun perform(action: suspend () -> Unit) {
        isBusy = true
        errorMessage = null
        statusMessage = null
        try {
            action()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errorMessage = error.message ?: resources.getString(R.string.account_err_request_failed)
        } finally {
            isBusy = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.account_screen_kicker),
            style = TacticalType.kicker,
            color = BrandColors.primary,
        )
        Text(
            text = stringResource(R.string.account_screen_title),
            style = TacticalType.hudTitle,
            color = ZonePulseColors.text,
        )
        Text(
            text = stringResource(R.string.account_screen_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = ZonePulseColors.muted,
            lineHeight = 18.sp,
        )

        LiveOperatorIdentityCard(
            draftOperatorName = operatorName,
            savedProfile = profile,
            selectedAvatar = selectedAvatar,
            session = session,
            isConfigured = repository.isConfigured,
            playstyleTags = playstyleTags,
            signatureWeapon = signatureWeapon,
            stats = stats,
        )

        OperatorLoadoutPreferencesCard(
            playstyleTags = playstyleTags,
            onTogglePlaystyleTag = onTogglePlaystyleTag,
            signatureWeapon = signatureWeapon,
            hasWeapons = catalogWeapons.isNotEmpty(),
            onOpenWeaponPicker = { showSignatureWeaponDialog = true },
            onClearSignatureWeapon = { onSelectSignatureWeapon(null) },
        )

        if (!repository.isConfigured) {
            TacticalCard(
                borderColor = TrustSemanticColors.verifiedBorder,
                bracketColor = TrustSemanticColors.verifiedGreen.copy(alpha = 0.85f),
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.account_local_mode_kicker),
                    titleColor = TrustSemanticColors.verifiedGreen,
                ) {
                    StatusPill(
                        text = stringResource(R.string.account_local_mode_badge),
                        containerColor = TrustSemanticColors.verifiedTint,
                        borderColor = TrustSemanticColors.verifiedBorder,
                        contentColor = TrustSemanticColors.verifiedGreen,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.account_local_mode_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.account_local_mode_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        R.string.account_local_mode_pill_favorites,
                        R.string.account_local_mode_pill_vault,
                        R.string.account_local_mode_pill_watchlist,
                        R.string.account_local_mode_pill_comments,
                    ).forEach { labelRes ->
                        StatusPill(
                            text = stringResource(labelRes),
                            containerColor = ZonePulseColors.raised,
                            borderColor = ZonePulseColors.borderStrong,
                            contentColor = BrandColors.primary,
                        )
                    }
                }
            }
        } else if (session == null) {
            AccountCard {
                Text(
                    stringResource(R.string.account_access_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Button(
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            perform {
                                repository.createAnonymousOperatorSession()
                                statusMessage = resources.getString(R.string.account_session_created)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.account_continue_private_btn))
                }
                OutlinedButton(
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { registrationMode = !registrationMode },
                ) {
                    Text(
                        stringResource(
                            if (registrationMode) {
                                R.string.account_hide_signin_btn
                            } else {
                                R.string.account_already_secured_btn
                            },
                        ),
                    )
                }
                if (registrationMode) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(stringResource(R.string.account_email_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(stringResource(R.string.account_password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.signIn(email, password)
                                    password = ""
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.account_signin_btn))
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.register(email, password)
                                    statusMessage = resources.getString(R.string.account_register_notice)
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.account_create_btn))
                    }
                    TextButton(
                        enabled = !isBusy,
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.requestPasswordReset(email)
                                    statusMessage = resources.getString(R.string.account_reset_notice)
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.account_forgot_password_btn))
                    }
                }
            }
        } else {
            val currentSession = requireNotNull(session)
            AccountCard {
                Text(
                    stringResource(
                        if (currentSession.isAnonymous) {
                            R.string.account_private_session_kicker
                        } else {
                            R.string.account_secured_kicker
                        },
                    ),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                if (!currentSession.isAnonymous) {
                    Text(currentSession.email, color = ZonePulseColors.muted)
                }
                if (!currentSession.isAnonymous && !currentSession.emailVerified) {
                    Text(
                        stringResource(R.string.account_verify_email_warning),
                        color = TacticalPalette.amberBorder,
                    )
                    Text(
                        stringResource(R.string.account_pending_email_warning),
                        color = TacticalPalette.amberBorder,
                    )
                } else if (profile == null) {
                    Text(stringResource(R.string.account_choose_name_prompt), color = ZonePulseColors.text)
                    OutlinedTextField(
                        value = operatorName,
                        onValueChange = { operatorName = it },
                        label = { Text(stringResource(R.string.account_operator_name_label)) },
                        singleLine = true,
                        supportingText = { Text(stringResource(R.string.account_operator_name_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AvatarCarousel(
                        selected = selectedAvatar,
                        onSelected = { selectedAvatar = it },
                    )
                    Button(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    val validation = OperatorNamePolicy.validate(operatorName)
                                    val normalized = requireNotNull(validation.normalized) {
                                        validation.error?.name ?: resources.getString(R.string.account_err_invalid_name)
                                    }
                                    profile = repository.reserveOperatorName(normalized, selectedAvatar)
                                    operatorName = requireNotNull(profile).operatorName
                                    statusMessage = resources.getString(R.string.account_profile_created)
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.account_reserve_name_btn))
                    }
                } else {
                    AvatarCarousel(
                        selected = selectedAvatar,
                        onSelected = { selectedAvatar = it },
                    )
                    OutlinedTextField(
                        value = operatorName,
                        onValueChange = { operatorName = it },
                        label = { Text(stringResource(R.string.account_operator_name_label)) },
                        singleLine = true,
                        supportingText = { Text(stringResource(R.string.account_operator_name_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    val validation = OperatorNamePolicy.validate(operatorName)
                                    val normalized = requireNotNull(validation.normalized) {
                                        validation.error?.name ?: resources.getString(R.string.account_err_invalid_name)
                                    }
                                    profile = repository.reserveOperatorName(normalized, selectedAvatar)
                                    operatorName = requireNotNull(profile).operatorName
                                    statusMessage = resources.getString(R.string.account_profile_saved)
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.account_save_profile_btn))
                    }
                    FavoritesSection(favorites)
                }
                if (currentSession.isAnonymous) {
                    Text(
                        stringResource(R.string.account_private_device_notice),
                        color = ZonePulseColors.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = secureEmail,
                        onValueChange = { secureEmail = it },
                        label = { Text(stringResource(R.string.account_secure_email_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.requestAccountSecurity(secureEmail)
                                    statusMessage = resources.getString(R.string.account_secure_email_sent)
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.account_secure_account_btn))
                    }
                } else if (currentSession.emailVerified) {
                    OutlinedButton(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { recoveryPending = true },
                    ) {
                        Text(stringResource(R.string.account_change_password_btn))
                    }
                    if (recoveryPending || newPassword.isNotEmpty()) {
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text(stringResource(R.string.account_new_password_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            enabled = (!isBusy && newPassword.length >= 12),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    perform {
                                        repository.updatePassword(newPassword)
                                        newPassword = ""
                                        recoveryPending = false
                                        statusMessage = resources.getString(R.string.account_password_updated)
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(R.string.account_set_password_btn))
                        }
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.signOut()
                                    statusMessage = resources.getString(R.string.account_signed_out)
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.account_signout_btn))
                    }
                }
                OutlinedButton(
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        deletionConfirmation = ""
                        showDeleteConfirmation = true
                    },
                ) {
                    Text(stringResource(R.string.account_delete_btn))
                }
            }
        }

        errorMessage?.let { AccountNotice(it, isError = true) }
        statusMessage?.let { AccountNotice(it, isError = false) }
        if (isBusy) CircularProgressIndicator(color = BrandColors.primary)
    }

    if (showSignatureWeaponDialog) {
        SignatureWeaponPickerDialog(
            weapons = catalogWeapons,
            selectedWeaponId = signatureWeaponId,
            onSelect = { chosenId ->
                onSelectSignatureWeapon(chosenId)
                showSignatureWeaponDialog = false
            },
            onDismiss = { showSignatureWeaponDialog = false },
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = {
                showDeleteConfirmation = false
                deletionConfirmation = ""
            },
            title = { Text(stringResource(R.string.account_delete_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.account_delete_dialog_body))
                    OutlinedTextField(
                        value = deletionConfirmation,
                        onValueChange = { deletionConfirmation = it },
                        label = { Text(stringResource(R.string.account_delete_confirm_label)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy && deletionConfirmation == "DELETE",
                    onClick = {
                        showDeleteConfirmation = false
                        scope.launch {
                            perform {
                                repository.deleteAccount()
                                profile = null
                                favorites = emptyList()
                                statusMessage = resources.getString(R.string.account_deleted_notice)
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.account_delete_forever_btn), color = ZonePulseColors.danger)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        deletionConfirmation = ""
                    },
                ) {
                    Text(stringResource(R.string.account_cancel_btn))
                }
            },
            containerColor = ZonePulseColors.raised,
            titleContentColor = ZonePulseColors.text,
            textContentColor = ZonePulseColors.muted,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveOperatorIdentityCard(
    draftOperatorName: String,
    savedProfile: OperatorProfile?,
    selectedAvatar: OperatorAvatar,
    session: OperatorAccountSession?,
    isConfigured: Boolean,
    playstyleTags: Set<OperatorPlaystyleTag>,
    signatureWeapon: WeaponEntity?,
    stats: OperatorProfileStats,
) {
    val tokens = selectedAvatar.visualTokens()
    val cleanDraft = draftOperatorName.trim()
    val displayHandle = when {
        cleanDraft.isNotEmpty() -> "@$cleanDraft"
        savedProfile != null -> "@${savedProfile.operatorName}"
        else -> stringResource(R.string.account_live_card_name_placeholder)
    }
    val statusLabel = when {
        !isConfigured || session == null -> stringResource(R.string.account_live_card_status_local)
        !session.isAnonymous && session.emailVerified -> stringResource(R.string.account_live_card_status_verified)
        else -> stringResource(R.string.account_live_card_status_private)
    }
    val isVerifiedStatus = isConfigured && session != null && !session.isAnonymous && session.emailVerified
    val earnedBadges = remember(stats) { evaluateOperatorBadges(stats) }

    TacticalCard(
        borderColor = tokens.borderColor,
        bracketColor = tokens.primaryAccent,
    ) {
        TacticalCardHeader(
            title = stringResource(R.string.account_live_card_kicker),
            titleColor = tokens.primaryAccent,
        ) {
            StatusPill(
                text = statusLabel,
                containerColor = if (isVerifiedStatus) TrustSemanticColors.verifiedTint else tokens.containerTint,
                borderColor = if (isVerifiedStatus) TrustSemanticColors.verifiedBorder else tokens.borderColor,
                contentColor = if (isVerifiedStatus) TrustSemanticColors.verifiedGreen else tokens.primaryAccent,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Glowing live avatar emblem frame
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(70.dp)
                    .clip(TacticalShapes.innerTile)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                tokens.primaryAccent.copy(alpha = 0.24f),
                                ZonePulseColors.surface1,
                            ),
                        ),
                    ),
            ) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = Color.Transparent,
                    border = BorderStroke(1.5.dp, tokens.primaryAccent),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                    ) {
                        OperatorAvatarEmblem(
                            avatar = selectedAvatar,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = displayHandle,
                    style = TacticalType.hudTitle.copy(fontSize = 18.sp),
                    color = if (cleanDraft.isNotEmpty() || savedProfile != null) {
                        ZonePulseColors.text
                    } else {
                        ZonePulseColors.muted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${selectedAvatar.label.uppercase()} · ${stringResource(R.string.account_role_label)}",
                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                    color = tokens.primaryAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = if (signatureWeapon != null) ZonePulseColors.amber else ZonePulseColors.dim,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (signatureWeapon != null) {
                            stringResource(
                                R.string.account_live_card_signature_weapon,
                                "${signatureWeapon.name} (${signatureWeapon.weaponClass})",
                            )
                        } else {
                            stringResource(R.string.account_live_card_no_signature)
                        },
                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                        color = if (signatureWeapon != null) ZonePulseColors.amber else ZonePulseColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (playstyleTags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OperatorPlaystyleTag.entries
                    .filter { it in playstyleTags }
                    .forEach { tag ->
                        StatusPill(
                            text = stringResource(tag.labelRes()),
                            containerColor = if (tag.isInputMethod) BrandColors.primaryTint else ZonePulseColors.raised,
                            borderColor = if (tag.isInputMethod) BrandColors.primaryBorder else ZonePulseColors.borderStrong,
                            contentColor = if (tag.isInputMethod) BrandColors.primary else ZonePulseColors.text,
                        )
                    }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 3-column tactical stats bar
        Surface(
            shape = TacticalShapes.innerTile,
            color = ZonePulseColors.raised,
            border = BorderStroke(1.dp, ZonePulseColors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OperatorStatCell(
                    value = stats.fieldReportsCount,
                    label = stringResource(R.string.account_stat_field_reports),
                    accent = BrandColors.primary,
                    modifier = Modifier.weight(1f),
                )
                OperatorStatDivider()
                OperatorStatCell(
                    value = stats.customLoadoutsCount,
                    label = stringResource(R.string.account_stat_loadouts),
                    accent = ZonePulseColors.amber,
                    modifier = Modifier.weight(1f),
                )
                OperatorStatDivider()
                OperatorStatCell(
                    value = stats.tacticalPinsCount,
                    label = stringResource(R.string.account_stat_tactical_pins),
                    accent = TrustSemanticColors.verifiedGreen,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Automatic earned badges
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.MilitaryTech,
                contentDescription = null,
                tint = ZonePulseColors.gold,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.account_badges_kicker),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        if (earnedBadges.isEmpty()) {
            Text(
                text = stringResource(R.string.account_badges_empty_hint),
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.dim,
                lineHeight = 16.sp,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                earnedBadges.forEach { badge ->
                    StatusPill(
                        text = stringResource(badge.labelRes()),
                        containerColor = TacticalPalette.goldTint,
                        borderColor = TacticalPalette.goldBorder,
                        contentColor = ZonePulseColors.gold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OperatorStatCell(
    value: Int,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value.toString(),
            style = TacticalType.hudTitle.copy(fontSize = 17.sp),
            color = accent,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = label,
            style = TacticalType.telemetry.copy(fontSize = 10.sp),
            color = ZonePulseColors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OperatorStatDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(ZonePulseColors.borderStrong),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OperatorLoadoutPreferencesCard(
    playstyleTags: Set<OperatorPlaystyleTag>,
    onTogglePlaystyleTag: (OperatorPlaystyleTag) -> Unit,
    signatureWeapon: WeaponEntity?,
    hasWeapons: Boolean,
    onOpenWeaponPicker: () -> Unit,
    onClearSignatureWeapon: () -> Unit,
) {
    AccountCard {
        Text(
            text = stringResource(R.string.account_playstyle_kicker),
            style = TacticalType.kicker,
            color = BrandColors.primary,
        )
        Text(
            text = stringResource(R.string.account_playstyle_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = ZonePulseColors.muted,
            lineHeight = 17.sp,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OperatorPlaystyleTag.entries.forEach { tag ->
                val selected = tag in playstyleTags
                FilterChip(
                    selected = selected,
                    onClick = { onTogglePlaystyleTag(tag) },
                    label = {
                        Text(
                            text = stringResource(tag.labelRes()),
                            maxLines = 1,
                            softWrap = false,
                            style = TacticalType.telemetry.copy(fontSize = 11.5.sp),
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    } else {
                        null
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BrandColors.primaryTint,
                        selectedLabelColor = BrandColors.primary,
                        selectedLeadingIconColor = BrandColors.primary,
                        containerColor = ZonePulseColors.raised,
                        labelColor = ZonePulseColors.muted,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = ZonePulseColors.borderStrong,
                        selectedBorderColor = BrandColors.primaryBorder,
                    ),
                )
            }
        }

        HorizontalDivider(color = ZonePulseColors.border)

        Text(
            text = stringResource(R.string.account_signature_kicker),
            style = TacticalType.kicker,
            color = ZonePulseColors.amber,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(
                    1.dp,
                    if (signatureWeapon != null) TacticalPalette.amberBorder else ZonePulseColors.border,
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(TacticalShapes.innerTile)
                    .clickable(enabled = hasWeapons, onClick = onOpenWeaponPicker),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = if (signatureWeapon != null) ZonePulseColors.amber else ZonePulseColors.muted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (signatureWeapon != null) {
                            "${signatureWeapon.name} · ${signatureWeapon.weaponClass}"
                        } else {
                            stringResource(R.string.account_signature_pick_btn)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (signatureWeapon != null) ZonePulseColors.text else ZonePulseColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (signatureWeapon != null) {
                OutlinedButton(
                    enabled = hasWeapons,
                    onClick = onOpenWeaponPicker,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.account_signature_change_btn),
                        maxLines = 1,
                        softWrap = false,
                        style = TacticalType.kicker.copy(fontSize = 10.5.sp),
                    )
                }
                Surface(
                    onClick = onClearSignatureWeapon,
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.account_signature_clear_btn),
                            tint = ZonePulseColors.muted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignatureWeaponPickerDialog(
    weapons: List<WeaponEntity>,
    selectedWeaponId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filteredWeapons = remember(weapons, query) {
        val clean = query.trim()
        val sorted = weapons.sortedBy { it.name.lowercase() }
        if (clean.isEmpty()) {
            sorted
        } else {
            sorted.filter {
                it.name.contains(clean, ignoreCase = true) ||
                    it.weaponClass.contains(clean, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.account_signature_dialog_title),
                style = TacticalType.hudTitle.copy(fontSize = 17.sp),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.account_signature_search_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item(key = "clear-signature") {
                        val isNoneSelected = selectedWeaponId.isNullOrBlank()
                        Surface(
                            onClick = { onSelect(null) },
                            shape = TacticalShapes.innerTile,
                            color = if (isNoneSelected) BrandColors.primaryTint else ZonePulseColors.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isNoneSelected) BrandColors.primaryBorder else ZonePulseColors.border,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.account_signature_none_option),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isNoneSelected) BrandColors.primary else ZonePulseColors.muted,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                    items(filteredWeapons, key = { it.id }) { weapon ->
                        val isSelected = weapon.id == selectedWeaponId
                        Surface(
                            onClick = { onSelect(weapon.id) },
                            shape = TacticalShapes.innerTile,
                            color = if (isSelected) TacticalPalette.amberTint else ZonePulseColors.surface,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) TacticalPalette.amberBorder else ZonePulseColors.border,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = weapon.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) ZonePulseColors.amber else ZonePulseColors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = weapon.weaponClass,
                                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                        color = ZonePulseColors.muted,
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Verified,
                                        contentDescription = null,
                                        tint = ZonePulseColors.amber,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.account_cancel_btn))
            }
        },
        containerColor = ZonePulseColors.raised,
        titleContentColor = ZonePulseColors.text,
        textContentColor = ZonePulseColors.muted,
    )
}

@Composable
private fun AccountCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = ZonePulseColors.surface,
        shape = TacticalShapes.card,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun AvatarCarousel(
    selected: OperatorAvatar,
    onSelected: (OperatorAvatar) -> Unit,
) {
    val avatars = OperatorAvatar.entries
    val selectedIndex = avatars.indexOf(selected).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val flingBehavior = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center,
    )
    val scope = rememberCoroutineScope()

    // Keep carousel aligned when profile loads or selected changes via tap/external state
    LaunchedEffect(selectedIndex) {
        if (!listState.isScrollInProgress) {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            val currentCenteredIndex = layoutInfo.visibleItemsInfo
                .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                ?.index
            if (currentCenteredIndex != selectedIndex) {
                listState.animateScrollToItem(selectedIndex)
            }
        }
    }

    // Update selected avatar whenever user finishes swiping to a new centered item
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { inProgress -> !inProgress }
            .collect {
                val layoutInfo = listState.layoutInfo
                if (layoutInfo.visibleItemsInfo.isNotEmpty()) {
                    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                    val centeredItem = layoutInfo.visibleItemsInfo
                        .minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }
                    val newAvatar = centeredItem?.index?.let { avatars.getOrNull(it) }
                    if (newAvatar != null && newAvatar != selected) {
                        onSelected(newAvatar)
                    }
                }
            }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.account_avatar_kicker),
                style = TacticalType.kicker,
                color = ZonePulseColors.muted,
            )
            Text(
                text = stringResource(R.string.account_avatar_swipe_hint),
                style = TacticalType.telemetry.copy(fontSize = 10.sp),
                color = BrandColors.primary,
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val itemWidth = 128.dp
            val horizontalEdgePadding = ((maxWidth - itemWidth) / 2).coerceAtLeast(16.dp)

            LazyRow(
                state = listState,
                flingBehavior = flingBehavior,
                contentPadding = PaddingValues(horizontal = horizontalEdgePadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
                itemsIndexed(avatars, key = { _, avatar -> avatar.id }) { index, avatar ->
                    val isSelected = avatar == selected
                    val tokens = avatar.visualTokens()
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1.06f else 0.90f,
                        animationSpec = tween(durationMillis = 200),
                        label = "AvatarCarouselScale",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) tokens.primaryAccent else ZonePulseColors.border,
                        animationSpec = tween(durationMillis = 200),
                        label = "AvatarCarouselBorder",
                    )

                    Box(
                        modifier = Modifier
                            .width(itemWidth)
                            .height(132.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(TacticalShapes.card)
                            .background(
                                brush = if (isSelected) {
                                    Brush.radialGradient(
                                        colors = listOf(
                                            tokens.primaryAccent.copy(alpha = 0.22f),
                                            ZonePulseColors.raised,
                                        ),
                                    )
                                } else {
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            ZonePulseColors.surface,
                                            ZonePulseColors.background,
                                        ),
                                    )
                                },
                            )
                            .clickable {
                                onSelected(avatar)
                                scope.launch { listState.animateScrollToItem(index) }
                            },
                    ) {
                        Surface(
                            shape = TacticalShapes.card,
                            color = Color.Transparent,
                            border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                OperatorAvatarEmblem(
                                    avatar = avatar,
                                    modifier = Modifier.size(56.dp),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = avatar.label.uppercase(),
                                    style = TacticalType.kicker.copy(fontSize = 11.sp),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) tokens.primaryAccent else ZonePulseColors.text,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = stringResource(avatar.subtitleRes()),
                                    style = TacticalType.telemetry.copy(fontSize = 9.5.sp),
                                    color = if (isSelected) ZonePulseColors.muted else ZonePulseColors.dim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tactile indicator dots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            avatars.forEachIndexed { index, avatar ->
                val active = avatar == selected
                val tokens = avatar.visualTokens()
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(6.dp)
                        .width(if (active) 20.dp else 6.dp)
                        .clip(TacticalShapes.pill)
                        .background(if (active) tokens.primaryAccent else ZonePulseColors.borderStrong)
                        .clickable {
                            onSelected(avatar)
                            scope.launch { listState.animateScrollToItem(index) }
                        },
                )
            }
        }
    }
}

private fun OperatorAvatar.subtitleRes(): Int = when (this) {
    OperatorAvatar.SIGNAL -> R.string.account_avatar_signal_desc
    OperatorAvatar.RECON -> R.string.account_avatar_recon_desc
    OperatorAvatar.MEDIC -> R.string.account_avatar_medic_desc
    OperatorAvatar.BREACH -> R.string.account_avatar_breach_desc
}

private fun OperatorPlaystyleTag.labelRes(): Int = when (this) {
    OperatorPlaystyleTag.CONTROLLER -> R.string.account_tag_controller
    OperatorPlaystyleTag.MNK -> R.string.account_tag_mnk
    OperatorPlaystyleTag.AGGRESSIVE -> R.string.account_tag_aggressive
    OperatorPlaystyleTag.LONG_RANGE -> R.string.account_tag_long_range
    OperatorPlaystyleTag.DMZ_SOLO -> R.string.account_tag_dmz_solo
}

private fun OperatorBadgeId.labelRes(): Int = when (this) {
    OperatorBadgeId.FIRST_FIELD_REPORT -> R.string.account_badge_first_field_report
    OperatorBadgeId.FIELD_REPORTER -> R.string.account_badge_field_reporter
    OperatorBadgeId.LOADOUT_TINKERER -> R.string.account_badge_loadout_tinkerer
    OperatorBadgeId.ARMORY_ARCHITECT -> R.string.account_badge_armory_architect
    OperatorBadgeId.TACTICAL_SCOUT -> R.string.account_badge_tactical_scout
    OperatorBadgeId.ALL_ROUNDER -> R.string.account_badge_all_rounder
}

@Composable
private fun FavoritesSection(favorites: List<OperatorFavorite>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.account_collection_kicker), style = TacticalType.kicker, color = BrandColors.primary)
        if (favorites.isEmpty()) {
            Text(stringResource(R.string.account_collection_empty), color = ZonePulseColors.muted)
            return@Column
        }
        FavoriteContentType.entries.forEach { type ->
            val items = favorites.filter { it.contentType == type.databaseValue }
            if (items.isNotEmpty()) {
                Text("${type.name.replace('_', ' ')} · ${items.size}", color = ZonePulseColors.text)
                items.forEach { favorite ->
                    Text("  ${favorite.contentId}", color = ZonePulseColors.muted)
                }
            }
        }
    }
}

@Composable
private fun AccountNotice(message: String, isError: Boolean) {
    val color = if (isError) ZonePulseColors.danger else BrandColors.primary
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = TacticalShapes.innerTile,
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
    ) {
        Text(message, modifier = Modifier.padding(12.dp), color = color)
    }
}
