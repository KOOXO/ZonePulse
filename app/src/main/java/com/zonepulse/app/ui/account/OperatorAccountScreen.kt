package com.zonepulse.app.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.account.FavoriteContentType
import com.zonepulse.app.data.account.OperatorAccountEvent
import com.zonepulse.app.data.account.OperatorAccountRepository
import com.zonepulse.app.data.account.OperatorAvatar
import com.zonepulse.app.data.account.OperatorFavorite
import com.zonepulse.app.data.account.OperatorNamePolicy
import com.zonepulse.app.data.account.OperatorProfile
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OperatorAccountScreen(
    repository: OperatorAccountRepository,
    modifier: Modifier = Modifier,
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
        mutableStateOf(OperatorAvatar.entries.firstOrNull { it.id == profile?.avatarId } ?: OperatorAvatar.SIGNAL)
    }
    var registrationMode by remember { mutableStateOf(false) }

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
                    Text(stringResource(R.string.account_choose_name_prompt))
                    OutlinedTextField(
                        value = operatorName,
                        onValueChange = { operatorName = it },
                        label = { Text(stringResource(R.string.account_operator_name_label)) },
                        singleLine = true,
                        supportingText = { Text(stringResource(R.string.account_operator_name_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AvatarChoices(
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
                    OperatorIdentity(profile = profile!!, selectedAvatar = selectedAvatar) {
                        selectedAvatar = it
                    }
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

@Composable
private fun AccountCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = ZonePulseColors.surface,
        shape = TacticalShapes.card,
        border = androidx.compose.foundation.BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
private fun AvatarChoices(selected: OperatorAvatar, onSelected: (OperatorAvatar) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.account_avatar_kicker), style = TacticalType.kicker, color = ZonePulseColors.muted)
        OperatorAvatar.entries.forEach { avatar ->
            val label = "${if (selected == avatar) "●" else "○"}  ${avatar.label}"
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSelected(avatar) },
            ) {
                Text(label, color = if (selected == avatar) BrandColors.primary else ZonePulseColors.text)
            }
        }
    }
}

@Composable
private fun OperatorIdentity(
    profile: OperatorProfile,
    selectedAvatar: OperatorAvatar,
    onAvatarSelected: (OperatorAvatar) -> Unit,
) {
    Surface(
        color = ZonePulseColors.raised,
        shape = TacticalShapes.innerTile,
        border = androidx.compose.foundation.BorderStroke(1.dp, BrandColors.primaryBorder),
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(selectedAvatar.label.uppercase(), style = TacticalType.kicker, color = BrandColors.primary)
            Text("@${profile.operatorName}", style = TacticalType.hudTitle, color = ZonePulseColors.text)
            Text(stringResource(R.string.account_role_label), style = TacticalType.telemetry, color = ZonePulseColors.muted)
        }
    }
    AvatarChoices(selected = selectedAvatar, onSelected = onAvatarSelected)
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
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.55f)),
    ) {
        Text(message, modifier = Modifier.padding(12.dp), color = color)
    }
}
