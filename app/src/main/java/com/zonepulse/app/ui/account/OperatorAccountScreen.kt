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
                OperatorAccountEvent.AuthRedirectFailed -> errorMessage = "The secure sign-in link could not be verified."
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
            errorMessage = error.message ?: "Could not load your operator profile."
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
            errorMessage = error.message ?: "The request could not be completed."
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
                    "OPERATOR ACCESS",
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
                                statusMessage = "Private operator session created on this device."
                            }
                        }
                    },
                ) {
                    Text("Continue privately without email")
                }
                OutlinedButton(
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { registrationMode = !registrationMode },
                ) {
                    Text(if (registrationMode) "Hide account sign-in" else "I already secured an account")
                }
                if (registrationMode) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password · 12 characters minimum") },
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
                        Text("Sign in")
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.register(email, password)
                                    statusMessage = "Check your inbox to verify your email."
                                }
                            }
                        },
                    ) {
                        Text("Create account")
                    }
                    TextButton(
                        enabled = !isBusy,
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.requestPasswordReset(email)
                                    statusMessage = "If the address is registered, a password reset link is on its way."
                                }
                            }
                        },
                    ) {
                        Text("Forgot password?")
                    }
                }
            }
        } else {
            val currentSession = requireNotNull(session)
            AccountCard {
                Text(
                    if (currentSession.isAnonymous) "PRIVATE OPERATOR SESSION" else "SECURED ACCOUNT",
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                if (!currentSession.isAnonymous) {
                    Text(currentSession.email, color = ZonePulseColors.muted)
                }
                if (!currentSession.isAnonymous && !currentSession.emailVerified) {
                    Text(
                        "Verify your email before using profile and favorites.",
                        color = TacticalPalette.amberBorder,
                    )
                    Text(
                        "A pending email change has not been verified yet. Keep this app installed and open " +
                            "the verification link to finish securing the account.",
                        color = TacticalPalette.amberBorder,
                    )
                } else if (profile == null) {
                    Text("Choose your unique operator name and avatar. Your private profile syncs under this account.")
                    OutlinedTextField(
                        value = operatorName,
                        onValueChange = { operatorName = it },
                        label = { Text("Operator name") },
                        singleLine = true,
                        supportingText = { Text("3–20 letters, numbers or underscores") },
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
                                        validation.error?.name ?: "Enter a valid operator name."
                                    }
                                    profile = repository.reserveOperatorName(normalized, selectedAvatar)
                                    operatorName = requireNotNull(profile).operatorName
                                    statusMessage = "Operator profile created."
                                }
                            }
                        },
                    ) {
                        Text("Reserve operator name")
                    }
                } else {
                    OperatorIdentity(profile = profile!!, selectedAvatar = selectedAvatar) {
                        selectedAvatar = it
                    }
                    OutlinedTextField(
                        value = operatorName,
                        onValueChange = { operatorName = it },
                        label = { Text("Operator name") },
                        singleLine = true,
                        supportingText = { Text("3–20 letters, numbers or underscores") },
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
                                        validation.error?.name ?: "Enter a valid operator name."
                                    }
                                    profile = repository.reserveOperatorName(normalized, selectedAvatar)
                                    operatorName = requireNotNull(profile).operatorName
                                    statusMessage = "Operator profile saved."
                                }
                            }
                        },
                    ) {
                        Text("Save profile")
                    }
                    FavoritesSection(favorites)
                }
                if (currentSession.isAnonymous) {
                    Text(
                        "This private account is tied to this device until you add and verify an email. " +
                            "Secure it to recover the same operator profile and favorites on another device.",
                        color = ZonePulseColors.muted,
                    )
                    OutlinedTextField(
                        value = secureEmail,
                        onValueChange = { secureEmail = it },
                        label = { Text("Email to secure this account") },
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
                                    statusMessage =
                                        "Check your email and open the verification link on this device. " +
                                            "Then return here to set a password."
                                }
                            }
                        },
                    ) {
                        Text("Add email and secure account")
                    }
                } else if (currentSession.emailVerified) {
                    OutlinedButton(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { recoveryPending = true },
                    ) {
                        Text("Change password")
                    }
                    if (recoveryPending || newPassword.isNotEmpty()) {
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text("New password · 12 characters minimum") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            enabled = !isBusy && newPassword.length >= 12,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                scope.launch {
                                    perform {
                                        repository.updatePassword(newPassword)
                                        newPassword = ""
                                        recoveryPending = false
                                        statusMessage = "Password updated."
                                    }
                                }
                            }
                        ) {
                            Text("Set password")
                        }
                    }
                    OutlinedButton(
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            scope.launch {
                                perform {
                                    repository.signOut()
                                    statusMessage = "Signed out."
                                }
                            }
                        },
                    ) {
                        Text("Sign out")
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
                    Text("Delete account and personal data")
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
            title = { Text("Permanently delete account?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Your operator profile, favorites and community contributions will be deleted. " +
                            "This action cannot be undone.",
                    )
                    OutlinedTextField(
                        value = deletionConfirmation,
                        onValueChange = { deletionConfirmation = it },
                        label = { Text("Type DELETE to confirm") },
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
                                statusMessage = "Account and associated personal data deleted."
                            }
                        }
                    },
                ) {
                    Text("Delete permanently", color = ZonePulseColors.danger)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        deletionConfirmation = ""
                    },
                ) {
                    Text("Cancel")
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
        Text("OPERATOR AVATAR", style = TacticalType.kicker, color = ZonePulseColors.muted)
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
            Text("ZONEPULSE OPERATOR", style = TacticalType.telemetry, color = ZonePulseColors.muted)
        }
    }
    AvatarChoices(selected = selectedAvatar, onSelected = onAvatarSelected)
}

@Composable
private fun FavoritesSection(favorites: List<OperatorFavorite>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("PERSONAL COLLECTION", style = TacticalType.kicker, color = BrandColors.primary)
        if (favorites.isEmpty()) {
            Text("No synced favorites yet.", color = ZonePulseColors.muted)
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
