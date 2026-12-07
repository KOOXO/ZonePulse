package com.zonepulse.app.data.account

import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.handleDeeplinks
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.net.URI
import javax.inject.Inject

interface OperatorAccountRepository {
    val isConfigured: Boolean
    val session: Flow<OperatorAccountSession?>
    val accountEvents: SharedFlow<OperatorAccountEvent>

    fun handleAuthRedirect(intent: Intent)
    suspend fun createAnonymousOperatorSession()
    suspend fun requestAccountSecurity(email: String)
    suspend fun register(email: String, password: String)
    suspend fun signIn(email: String, password: String)
    suspend fun signOut()
    suspend fun requestPasswordReset(email: String)
    suspend fun updatePassword(password: String)
    suspend fun loadProfile(): OperatorProfile?
    suspend fun reserveOperatorName(name: String, avatar: OperatorAvatar): OperatorProfile
    suspend fun updateAvatar(avatar: OperatorAvatar): OperatorProfile
    suspend fun loadFavorites(): List<OperatorFavorite>
    suspend fun setFavorite(type: FavoriteContentType, contentId: String, isFavorite: Boolean)
    suspend fun submitCommunityReview(
        contentType: String,
        contentId: String,
        rating: Int?,
        comment: String?,
    ): String
    suspend fun submitCommunityReport(
        reviewId: String,
        reasonCategory: String,
        details: String?,
    ): String
    suspend fun submitCommunityAppeal(
        reviewId: String,
        statement: String,
    ): String
    suspend fun decideCommunityAppeal(
        appealId: String,
        decision: String,
        reason: String? = null,
    )
    suspend fun deleteAccount()
}

sealed interface OperatorAccountEvent {
    data object PasswordRecoveryRequired : OperatorAccountEvent
    data object AuthRedirectFailed : OperatorAccountEvent
}

enum class FavoriteContentType(val databaseValue: String) {
    WEAPON("WEAPON"),
    BLUEPRINT("BLUEPRINT"),
    ATTACHMENT("ATTACHMENT"),
    BUILD("BUILD"),
    LOADOUT("LOADOUT"),
    META_RECOMMENDATION("META_RECOMMENDATION"),
    POI("POI"),
}

@Serializable
data class OperatorFavorite(
    @SerialName("user_id") val userId: String,
    @SerialName("content_type") val contentType: String,
    @SerialName("content_id") val contentId: String,
    @SerialName("created_at") val createdAt: String = "",
)

class SupabaseOperatorAccountRepository @Inject constructor(
    @ApplicationContext context: Context,
) : OperatorAccountRepository {
    private val secureStorage = EncryptedAuthStorage(context)
    private val supabase: SupabaseClient? = configuredClient(secureStorage)
    private val mutableAccountEvents = MutableSharedFlow<OperatorAccountEvent>(extraBufferCapacity = 1)

    override val isConfigured: Boolean
        get() = supabase != null

    override val accountEvents: SharedFlow<OperatorAccountEvent> = mutableAccountEvents.asSharedFlow()

    override val session: Flow<OperatorAccountSession?> = supabase?.auth?.sessionStatus
        ?.map { status ->
            val user = (status as? SessionStatus.Authenticated)?.session?.user
            user?.let {
                OperatorAccountSession(
                    userId = it.id,
                    email = it.email.orEmpty(),
                    emailVerified = it.emailConfirmedAt != null,
                    isAnonymous = it.isAnonymous == true,
                )
            }
        } ?: flowOf(null)

    override fun handleAuthRedirect(intent: Intent) {
        val client = supabase ?: return
        val uri = intent.data ?: return
        if (uri.scheme != AUTH_SCHEME || uri.host != AUTH_HOST) return

        val isRecovery = uri.isPasswordRecoveryRedirect()
        client.handleDeeplinks(
            intent = intent,
            onSessionSuccess = {
                if (isRecovery) mutableAccountEvents.tryEmit(OperatorAccountEvent.PasswordRecoveryRequired)
            },
            onError = {
                mutableAccountEvents.tryEmit(OperatorAccountEvent.AuthRedirectFailed)
            },
        )
    }

    override suspend fun createAnonymousOperatorSession() {
        requireClient().auth.signInAnonymously()
    }

    override suspend fun requestAccountSecurity(email: String) {
        validateEmail(email)
        val client = requireClient()
        val user = requireCurrentUser(client)
        require(user.isAnonymous == true) { "This account already has a permanent sign-in method." }
        client.auth.updateUser {
            this.email = email.trim()
        }
    }

    override suspend fun register(email: String, password: String) {
        validateEmail(email)
        validatePassword(password)
        requireClient().auth.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    override suspend fun signIn(email: String, password: String) {
        validateEmail(email)
        require(password.isNotEmpty()) { "Enter your password." }
        requireClient().auth.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    override suspend fun signOut() {
        requireClient().auth.signOut()
    }

    override suspend fun requestPasswordReset(email: String) {
        validateEmail(email)
        requireClient().auth.resetPasswordForEmail(
            email = email.trim(),
            redirectUrl = "$AUTH_SCHEME://$AUTH_HOST",
        )
    }

    override suspend fun updatePassword(password: String) {
        validatePassword(password)
        requireClient().auth.updateUser {
            this.password = password
        }
    }

    override suspend fun loadProfile(): OperatorProfile? {
        val client = requireClient()
        val userId = requireOperatorUserId(client)
        return client.postgrest.from("operator_profiles")
            .select(columns = Columns.list("id", "operator_name", "avatar_id")) {
                filter {
                    eq("id", userId)
                }
            }
            .decodeList<OperatorProfile>()
            .singleOrNull()
    }

    override suspend fun reserveOperatorName(name: String, avatar: OperatorAvatar): OperatorProfile {
        val validated = OperatorNamePolicy.validate(name)
        val normalized = requireNotNull(validated.normalized) {
            validated.error?.name ?: "Invalid operator name."
        }
        val client = requireClient()
        requireOperatorUserId(client)
        return client.postgrest.rpc(
            function = "reserve_operator_name",
            parameters = ReserveOperatorNameRequest(
                requestedName = normalized,
                requestedAvatarId = avatar.id,
            ),
        ).decodeSingle()
    }

    override suspend fun updateAvatar(avatar: OperatorAvatar): OperatorProfile {
        val client = requireClient()
        requireOperatorUserId(client)
        return client.postgrest.rpc(
            function = "set_operator_avatar",
            parameters = SetOperatorAvatarRequest(avatar.id),
        ).decodeSingle()
    }

    override suspend fun loadFavorites(): List<OperatorFavorite> {
        val client = requireClient()
        requireOperatorUserId(client)
        return client.postgrest.from("operator_favorites")
            .select()
            .decodeList()
    }

    override suspend fun setFavorite(
        type: FavoriteContentType,
        contentId: String,
        isFavorite: Boolean,
    ) {
        val client = requireClient()
        val userId = requireOperatorUserId(client)
        require(contentId.isNotBlank()) { "Content id cannot be blank." }
        val table = client.postgrest.from("operator_favorites")
        if (isFavorite) {
            table.upsert(
                OperatorFavorite(
                    userId = userId,
                    contentType = type.databaseValue,
                    contentId = contentId,
                ),
            )
        } else {
            table.delete {
                filter {
                    eq("content_type", type.databaseValue)
                    eq("content_id", contentId)
                }
            }
        }
    }

    override suspend fun submitCommunityReview(
        contentType: String,
        contentId: String,
        rating: Int?,
        comment: String?,
    ): String {
        val client = requireClient()
        requireOperatorUserId(client)
        return client.postgrest.rpc(
            function = "submit_community_review",
            parameters = SubmitCommunityReviewRequest(
                requestedContentType = contentType,
                requestedContentId = contentId,
                requestedRating = rating,
                requestedComment = comment,
            ),
        ).decodeSingle()
    }

    override suspend fun submitCommunityReport(
        reviewId: String,
        reasonCategory: String,
        details: String?,
    ): String {
        val client = requireClient()
        requireOperatorUserId(client)
        return client.postgrest.rpc(
            function = "submit_community_report",
            parameters = SubmitCommunityReportRequest(
                targetReviewId = reviewId,
                reasonCategory = reasonCategory,
                details = details,
            ),
        ).decodeSingle()
    }

    override suspend fun submitCommunityAppeal(
        reviewId: String,
        statement: String,
    ): String {
        val client = requireClient()
        requireOperatorUserId(client)
        return client.postgrest.rpc(
            function = "submit_community_appeal",
            parameters = SubmitCommunityAppealRequest(
                targetReviewId = reviewId,
                appealStatement = statement,
            ),
        ).decodeSingle()
    }

    override suspend fun decideCommunityAppeal(
        appealId: String,
        decision: String,
        reason: String?,
    ) {
        val client = requireClient()
        requireOperatorUserId(client)
        client.postgrest.rpc(
            function = "decide_community_appeal",
            parameters = DecideCommunityAppealRequest(
                targetAppealId = appealId,
                decision = decision,
                statementReason = reason,
            ),
        )
    }

    override suspend fun deleteAccount() {
        val client = requireClient()
        requireCurrentUser(client)
        client.postgrest.rpc(function = "request_account_deletion")
        client.auth.signOut()
    }

    private fun requireClient(): SupabaseClient =
        requireNotNull(supabase) { "ZonePulse account service is not configured for this build." }

    private fun requireOperatorUserId(client: SupabaseClient): String {
        val user = requireCurrentUser(client)
        require(user.isAnonymous == true || user.emailConfirmedAt != null) {
            "Verify your email address before using this operator account."
        }
        return user.id
    }

    private fun requireCurrentUser(client: SupabaseClient) =
        requireNotNull(client.auth.currentSessionOrNull()?.user) {
            "Create or sign in to a ZonePulse operator account first."
        }

    private fun validateEmail(email: String) {
        val trimmed = email.trim()
        require(trimmed.length <= 254 && EMAIL_PATTERN.matches(trimmed)) { "Enter a valid email address." }
    }

    private fun validatePassword(password: String) {
        require(password.length >= 12) { "Use at least 12 characters for your password." }
        require(password.length <= 128) { "Password must be 128 characters or fewer." }
    }

    private fun Uri.isPasswordRecoveryRedirect(): Boolean =
        getQueryParameter("type") == "recovery" ||
            encodedFragment?.contains("type=recovery", ignoreCase = true) == true

    private companion object {
        const val AUTH_SCHEME = "zonepulse"
        const val AUTH_HOST = "auth-callback"
        val EMAIL_PATTERN = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

        fun configuredClient(secureStorage: EncryptedAuthStorage): SupabaseClient? {
            val url = com.zonepulse.app.BuildConfig.SUPABASE_URL.trim()
            val publishableKey = com.zonepulse.app.BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()
            if (url.isEmpty() || publishableKey.isEmpty()) return null

            require(publishableKey.startsWith("sb_publishable_")) {
                "Only a Supabase publishable key may be included in the Android app."
            }
            val parsedUrl = URI(url)
            val environment = com.zonepulse.app.BuildConfig.SUPABASE_ENVIRONMENT
            require(
                parsedUrl.scheme == "https" ||
                    (environment == "staging" && parsedUrl.host in setOf("localhost", "127.0.0.1", "10.0.2.2")),
            ) {
                "Supabase URL must use HTTPS except for a local development server."
            }
            require(parsedUrl.host != null && parsedUrl.userInfo == null) {
                "Supabase URL is invalid."
            }
            when (environment) {
                "staging" -> require(
                    parsedUrl.host.equals("jyacprayhgokkeofqaxs.supabase.co", ignoreCase = true) ||
                        parsedUrl.host in setOf("localhost", "127.0.0.1", "10.0.2.2"),
                ) {
                    "Staging builds must use the ZonePulse staging project."
                }

                "production" -> require(
                    !parsedUrl.host.equals("jyacprayhgokkeofqaxs.supabase.co", ignoreCase = true),
                ) {
                    "Production builds must not connect to the staging project."
                }

                else -> error("Supabase environment is not explicitly configured.")
            }

            return createSupabaseClient(
                supabaseUrl = url.trimEnd('/'),
                supabaseKey = publishableKey,
            ) {
                install(Auth) {
                    flowType = FlowType.PKCE
                    scheme = AUTH_SCHEME
                    host = AUTH_HOST
                    sessionManager = secureStorage
                    codeVerifierCache = secureStorage
                    autoLoadFromStorage = true
                    autoSaveToStorage = true
                    alwaysAutoRefresh = true
                }
                install(Postgrest)
            }
        }
    }
}

@Serializable
private data class ReserveOperatorNameRequest(
    @SerialName("requested_name") val requestedName: String,
    @SerialName("requested_avatar_id") val requestedAvatarId: String,
)

@Serializable
private data class SetOperatorAvatarRequest(
    @SerialName("requested_avatar_id") val requestedAvatarId: String,
)

@Serializable
private data class SubmitCommunityReviewRequest(
    @SerialName("requested_content_type") val requestedContentType: String,
    @SerialName("requested_content_id") val requestedContentId: String,
    @SerialName("requested_rating") val requestedRating: Int?,
    @SerialName("requested_comment") val requestedComment: String?,
)

@Serializable
private data class SubmitCommunityReportRequest(
    @SerialName("target_review_id") val targetReviewId: String,
    @SerialName("reason_category") val reasonCategory: String,
    @SerialName("details") val details: String?,
)

@Serializable
private data class SubmitCommunityAppealRequest(
    @SerialName("target_review_id") val targetReviewId: String,
    @SerialName("appeal_statement") val appealStatement: String,
)

@Serializable
private data class DecideCommunityAppealRequest(
    @SerialName("target_appeal_id") val targetAppealId: String,
    @SerialName("decision") val decision: String,
    @SerialName("statement_reason") val statementReason: String?,
)
