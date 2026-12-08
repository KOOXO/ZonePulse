package com.zonepulse.app.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.account.OperatorPlaystyleTag
import com.zonepulse.app.ui.arsenal.AttachedLoadoutSetup
import com.zonepulse.app.ui.arsenal.CommunityComment
import com.zonepulse.app.ui.map.TacticalChecklist
import com.zonepulse.app.ui.state.GamingPlatform
import com.zonepulse.app.ui.state.OcrScanFilter
import com.zonepulse.app.ui.state.ScannerReticleColor
import com.zonepulse.app.ui.state.ScannerReticleStyle
import com.zonepulse.app.ui.state.TtsUiConfig
import com.zonepulse.app.ui.theme.TacticalAccentPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keys matching legacy SharedPreferences (`zonepulse_companion_prefs`) where applicable so
 * `SharedPreferencesMigration` transfers existing user choices losslessly.
 */
object UserPreferenceKeys {
    val ACCENT_PRESET = stringPreferencesKey("accent_preset")
    val RETICLE_STYLE = stringPreferencesKey("reticle_style")
    val RETICLE_COLOR = stringPreferencesKey("reticle_color")
    val GAMING_PLATFORM = stringPreferencesKey("gaming_platform")
    val OCR_FILTER = stringPreferencesKey("ocr_filter")

    val CONTEXT_MODE_ID = stringPreferencesKey("context_mode_id")
    val CONTEXT_MAP_ID = stringPreferencesKey("context_map_id")
    val CONTEXT_PATCH_ID = stringPreferencesKey("context_patch_id")

    val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
    val TTS_RADIO_STYLE = booleanPreferencesKey("tts_radio_style")
    val TTS_SOUND_CUES = booleanPreferencesKey("tts_sound_cues")
    val TTS_VOLUME = floatPreferencesKey("tts_volume")
    val TTS_LANGUAGE_TAG = stringPreferencesKey("tts_language_tag")

    val FAVORITE_POI_IDS = stringPreferencesKey("favorite_poi_ids")
    val FAVORITE_BUILD_IDS = stringPreferencesKey("favorite_build_ids")
    val WATCHED_WEAPON_IDS = stringPreferencesKey("watched_weapon_ids")
    val WEAPON_PULSE_VOTES = stringPreferencesKey("weapon_pulse_votes")
    val WEAPON_COMMENTS_JSON = stringPreferencesKey("weapon_comments_json")
    val NOTIFICATION_PERMISSION_PROMPTED = booleanPreferencesKey("notification_permission_prompted")
    val RECENT_MAP_IDS = stringPreferencesKey("recent_map_ids")
    val RECENT_WEAPON_IDS = stringPreferencesKey("recent_weapon_ids")
    val SCAN_HISTORY_JSON = stringPreferencesKey("scan_history_json")
    val SAVED_BLUEPRINTS_JSON = stringPreferencesKey("saved_blueprints_json")
    val CLAIMED_EVENT_REWARD_IDS = stringPreferencesKey("claimed_event_reward_ids")
    val CHECKLIST_STATES_JSON = stringPreferencesKey("checklist_states_json")
    val OPERATOR_PLAYSTYLE_TAGS = stringPreferencesKey("operator_playstyle_tags")
    val OPERATOR_SIGNATURE_WEAPON_ID = stringPreferencesKey("operator_signature_weapon_id")
}

interface UserStateRepository {
    val userState: Flow<PersistedUserState>

    suspend fun saveGameContext(mode: GameMode, mapId: String, patchId: String?)
    suspend fun savePlatform(platform: GamingPlatform)
    suspend fun savePersonalAccentPreset(preset: TacticalAccentPreset)
    suspend fun saveReticleStyle(style: ScannerReticleStyle)
    suspend fun saveReticleColor(color: ScannerReticleColor)
    suspend fun saveOcrFilter(filter: OcrScanFilter)
    suspend fun saveTtsConfig(config: TtsUiConfig)
    suspend fun toggleFavoritePoi(poiId: String)
    suspend fun toggleFavoriteBuild(buildId: String)
    suspend fun toggleWatchedWeapon(weaponId: String)
    suspend fun setWeaponPulseVote(weaponId: String, vote: Int)
    suspend fun addWeaponComment(
        weaponId: String,
        author: String,
        text: String,
        tags: List<String>,
        createdAtEpochMs: Long = System.currentTimeMillis(),
        attachedSetup: AttachedLoadoutSetup? = null,
    )
    suspend fun toggleWeaponCommentUpvote(weaponId: String, commentId: String)
    suspend fun markNotificationPermissionPrompted()
    suspend fun recordRecentMap(mapId: String)
    suspend fun recordRecentWeapon(weaponId: String)
    suspend fun appendScanSnapshot(snapshot: HistoricalScanSnapshot)
    suspend fun deleteScanSnapshot(scanId: String)
    suspend fun clearScanHistory()
    suspend fun saveBlueprint(blueprint: SavedWeaponBlueprint)
    suspend fun deleteBlueprint(id: String)
    suspend fun toggleEventRewardClaimed(rewardId: String)
    suspend fun saveChecklistState(checklistKey: String, checklist: TacticalChecklist)
    suspend fun toggleOperatorPlaystyleTag(tag: OperatorPlaystyleTag)
    suspend fun saveOperatorSignatureWeapon(weaponId: String?)
}

@Singleton
class DataStoreUserStateRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : UserStateRepository {

    override val userState: Flow<PersistedUserState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPreferencesToState(prefs) }

    override suspend fun saveGameContext(mode: GameMode, mapId: String, patchId: String?) {
        val validated = PersistedGameContext.validated(
            modeName = mode.name,
            mapId = mapId,
            patchId = patchId,
        )
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.CONTEXT_MODE_ID] = validated.selectedMode.name
            prefs[UserPreferenceKeys.CONTEXT_MAP_ID] = validated.selectedMapId
            if (validated.selectedPatchId != null) {
                prefs[UserPreferenceKeys.CONTEXT_PATCH_ID] = validated.selectedPatchId
            } else {
                prefs.remove(UserPreferenceKeys.CONTEXT_PATCH_ID)
            }
        }
    }

    override suspend fun savePlatform(platform: GamingPlatform) {
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.GAMING_PLATFORM] = platform.name
        }
    }

    /**
     * Updates ONLY the decorative personal UI accent preset.
     * Never mutates reticle style, reticle color, brand colors, or semantic trust colors.
     */
    override suspend fun savePersonalAccentPreset(preset: TacticalAccentPreset) {
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.ACCENT_PRESET] = preset.id
        }
    }

    override suspend fun saveReticleStyle(style: ScannerReticleStyle) {
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.RETICLE_STYLE] = style.id
        }
    }

    override suspend fun saveReticleColor(color: ScannerReticleColor) {
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.RETICLE_COLOR] = color.id
        }
    }

    override suspend fun saveOcrFilter(filter: OcrScanFilter) {
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.OCR_FILTER] = filter.name
        }
    }

    override suspend fun saveTtsConfig(config: TtsUiConfig) {
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.TTS_ENABLED] = config.enabled
            prefs[UserPreferenceKeys.TTS_RADIO_STYLE] = config.radioStyle
            prefs[UserPreferenceKeys.TTS_SOUND_CUES] = config.soundCues
            prefs[UserPreferenceKeys.TTS_VOLUME] = config.volume.coerceIn(0f, 1f)
            val cleanTag = config.selectedLanguageTag?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanTag != null) {
                prefs[UserPreferenceKeys.TTS_LANGUAGE_TAG] = cleanTag
            } else {
                prefs.remove(UserPreferenceKeys.TTS_LANGUAGE_TAG)
            }
        }
    }

    override suspend fun toggleFavoritePoi(poiId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeIdSet(prefs[UserPreferenceKeys.FAVORITE_POI_IDS])
            val updated = UserStateCodec.toggleFavorite(current, poiId)
            prefs[UserPreferenceKeys.FAVORITE_POI_IDS] = UserStateCodec.encodeIdSet(updated)
        }
    }

    override suspend fun toggleFavoriteBuild(buildId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeIdSet(prefs[UserPreferenceKeys.FAVORITE_BUILD_IDS])
            val updated = UserStateCodec.toggleFavorite(current, buildId)
            prefs[UserPreferenceKeys.FAVORITE_BUILD_IDS] = UserStateCodec.encodeIdSet(updated)
        }
    }

    override suspend fun toggleWatchedWeapon(weaponId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeIdSet(prefs[UserPreferenceKeys.WATCHED_WEAPON_IDS])
            val updated = UserStateCodec.toggleFavorite(current, weaponId)
            prefs[UserPreferenceKeys.WATCHED_WEAPON_IDS] = UserStateCodec.encodeIdSet(updated)
        }
    }

    override suspend fun setWeaponPulseVote(weaponId: String, vote: Int) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeWeaponPulseVotes(prefs[UserPreferenceKeys.WEAPON_PULSE_VOTES])
            val updated = UserStateCodec.applyWeaponPulseVote(current, weaponId, vote)
            prefs[UserPreferenceKeys.WEAPON_PULSE_VOTES] = UserStateCodec.encodeWeaponPulseVotes(updated)
        }
    }

    override suspend fun addWeaponComment(
        weaponId: String,
        author: String,
        text: String,
        tags: List<String>,
        createdAtEpochMs: Long,
        attachedSetup: AttachedLoadoutSetup?,
    ) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeWeaponComments(prefs[UserPreferenceKeys.WEAPON_COMMENTS_JSON])
            val updated = UserStateCodec.addWeaponComment(
                current = current,
                weaponId = weaponId,
                author = author,
                text = text,
                tags = tags,
                createdAtEpochMs = createdAtEpochMs,
                attachedSetup = attachedSetup,
            )
            prefs[UserPreferenceKeys.WEAPON_COMMENTS_JSON] = UserStateCodec.encodeWeaponComments(updated)
        }
    }

    override suspend fun toggleWeaponCommentUpvote(weaponId: String, commentId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeWeaponComments(prefs[UserPreferenceKeys.WEAPON_COMMENTS_JSON])
            val updated = UserStateCodec.toggleWeaponCommentUpvote(
                current = current,
                weaponId = weaponId,
                commentId = commentId,
            )
            prefs[UserPreferenceKeys.WEAPON_COMMENTS_JSON] = UserStateCodec.encodeWeaponComments(updated)
        }
    }

    override suspend fun markNotificationPermissionPrompted() {
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.NOTIFICATION_PERMISSION_PROMPTED] = true
        }
    }

    override suspend fun recordRecentMap(mapId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeRecentList(prefs[UserPreferenceKeys.RECENT_MAP_IDS])
            val updated = UserStateCodec.appendRecent(current, mapId)
            prefs[UserPreferenceKeys.RECENT_MAP_IDS] = UserStateCodec.encodeRecentList(updated)
        }
    }

    override suspend fun recordRecentWeapon(weaponId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeRecentList(prefs[UserPreferenceKeys.RECENT_WEAPON_IDS])
            val updated = UserStateCodec.appendRecent(current, weaponId)
            prefs[UserPreferenceKeys.RECENT_WEAPON_IDS] = UserStateCodec.encodeRecentList(updated)
        }
    }

    override suspend fun appendScanSnapshot(snapshot: HistoricalScanSnapshot) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeScanHistory(prefs[UserPreferenceKeys.SCAN_HISTORY_JSON])
            val updated = UserStateCodec.appendScanSnapshot(current, snapshot)
            prefs[UserPreferenceKeys.SCAN_HISTORY_JSON] = UserStateCodec.encodeScanHistory(updated)
        }
    }

    override suspend fun deleteScanSnapshot(scanId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeScanHistory(prefs[UserPreferenceKeys.SCAN_HISTORY_JSON])
            val updated = current.filterNot { it.scanId == scanId }
            prefs[UserPreferenceKeys.SCAN_HISTORY_JSON] = UserStateCodec.encodeScanHistory(updated)
        }
    }

    override suspend fun clearScanHistory() {
        dataStore.edit { prefs ->
            prefs.remove(UserPreferenceKeys.SCAN_HISTORY_JSON)
        }
    }

    override suspend fun saveBlueprint(blueprint: SavedWeaponBlueprint) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeSavedBlueprints(prefs[UserPreferenceKeys.SAVED_BLUEPRINTS_JSON])
            val updated = UserStateCodec.upsertSavedBlueprint(current, blueprint)
            prefs[UserPreferenceKeys.SAVED_BLUEPRINTS_JSON] = UserStateCodec.encodeSavedBlueprints(updated)
        }
    }

    override suspend fun deleteBlueprint(id: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeSavedBlueprints(prefs[UserPreferenceKeys.SAVED_BLUEPRINTS_JSON])
            val updated = UserStateCodec.removeSavedBlueprint(current, id)
            prefs[UserPreferenceKeys.SAVED_BLUEPRINTS_JSON] = UserStateCodec.encodeSavedBlueprints(updated)
        }
    }

    override suspend fun toggleEventRewardClaimed(rewardId: String) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeIdSet(
                raw = prefs[UserPreferenceKeys.CLAIMED_EVENT_REWARD_IDS],
                maxSize = UserStateCodec.MAX_CLAIMED_EVENT_REWARDS,
            )
            val updated = UserStateCodec.toggleFavorite(
                current = current,
                targetId = rewardId,
                maxSize = UserStateCodec.MAX_CLAIMED_EVENT_REWARDS,
            )
            prefs[UserPreferenceKeys.CLAIMED_EVENT_REWARD_IDS] = UserStateCodec.encodeIdSet(
                ids = updated,
                maxSize = UserStateCodec.MAX_CLAIMED_EVENT_REWARDS,
            )
        }
    }

    override suspend fun saveChecklistState(checklistKey: String, checklist: TacticalChecklist) {
        val cleanKey = checklistKey.trim()
        if (cleanKey.isEmpty()) return
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodeChecklistStates(
                raw = prefs[UserPreferenceKeys.CHECKLIST_STATES_JSON],
            )
            val updated = UserStateCodec.upsertChecklistState(
                current = current,
                key = cleanKey,
                checklist = checklist,
            )
            prefs[UserPreferenceKeys.CHECKLIST_STATES_JSON] = UserStateCodec.encodeChecklistStates(updated)
        }
    }

    override suspend fun toggleOperatorPlaystyleTag(tag: OperatorPlaystyleTag) {
        dataStore.edit { prefs ->
            val current = UserStateCodec.decodePlaystyleTags(prefs[UserPreferenceKeys.OPERATOR_PLAYSTYLE_TAGS])
            val updated = UserStateCodec.togglePlaystyleTag(current, tag)
            prefs[UserPreferenceKeys.OPERATOR_PLAYSTYLE_TAGS] = UserStateCodec.encodePlaystyleTags(updated)
        }
    }

    override suspend fun saveOperatorSignatureWeapon(weaponId: String?) {
        val cleanId = weaponId?.trim()?.takeIf { it.isNotEmpty() }
        dataStore.edit { prefs ->
            if (cleanId != null) {
                prefs[UserPreferenceKeys.OPERATOR_SIGNATURE_WEAPON_ID] = cleanId
            } else {
                prefs.remove(UserPreferenceKeys.OPERATOR_SIGNATURE_WEAPON_ID)
            }
        }
    }

    companion object {
        internal fun mapPreferencesToState(prefs: Preferences): PersistedUserState {
            val context = PersistedGameContext.validated(
                modeName = prefs[UserPreferenceKeys.CONTEXT_MODE_ID],
                mapId = prefs[UserPreferenceKeys.CONTEXT_MAP_ID],
                patchId = prefs[UserPreferenceKeys.CONTEXT_PATCH_ID],
            )
            val platform = GamingPlatform.entries.firstOrNull {
                it.name == prefs[UserPreferenceKeys.GAMING_PLATFORM]
            } ?: GamingPlatform.UNSET
            val accent = TacticalAccentPreset.fromId(prefs[UserPreferenceKeys.ACCENT_PRESET])
            val reticleStyle = ScannerReticleStyle.fromId(prefs[UserPreferenceKeys.RETICLE_STYLE])
            val reticleColor = ScannerReticleColor.fromId(prefs[UserPreferenceKeys.RETICLE_COLOR])
            val ocrFilter = OcrScanFilter.fromId(prefs[UserPreferenceKeys.OCR_FILTER])
            val tts = TtsUiConfig(
                enabled = prefs[UserPreferenceKeys.TTS_ENABLED] ?: false,
                radioStyle = prefs[UserPreferenceKeys.TTS_RADIO_STYLE] ?: true,
                soundCues = prefs[UserPreferenceKeys.TTS_SOUND_CUES] ?: true,
                volume = (prefs[UserPreferenceKeys.TTS_VOLUME] ?: 0.80f).coerceIn(0f, 1f),
                selectedLanguageTag = prefs[UserPreferenceKeys.TTS_LANGUAGE_TAG],
            )
            val favorites = PersistedFavorites(
                favoritePoiIds = UserStateCodec.decodeIdSet(prefs[UserPreferenceKeys.FAVORITE_POI_IDS]),
                favoriteBuildIds = UserStateCodec.decodeIdSet(prefs[UserPreferenceKeys.FAVORITE_BUILD_IDS]),
                watchedWeaponIds = UserStateCodec.decodeIdSet(prefs[UserPreferenceKeys.WATCHED_WEAPON_IDS]),
                weaponPulseVotes = UserStateCodec.decodeWeaponPulseVotes(prefs[UserPreferenceKeys.WEAPON_PULSE_VOTES]),
            )
            val recentMaps = UserStateCodec.decodeRecentList(prefs[UserPreferenceKeys.RECENT_MAP_IDS])
            val recentWeapons = UserStateCodec.decodeRecentList(prefs[UserPreferenceKeys.RECENT_WEAPON_IDS])
            val scanHistory = UserStateCodec.decodeScanHistory(prefs[UserPreferenceKeys.SCAN_HISTORY_JSON])
            val savedBlueprints = UserStateCodec.decodeSavedBlueprints(prefs[UserPreferenceKeys.SAVED_BLUEPRINTS_JSON])
            val claimedEventRewardIds = UserStateCodec.decodeIdSet(
                raw = prefs[UserPreferenceKeys.CLAIMED_EVENT_REWARD_IDS],
                maxSize = UserStateCodec.MAX_CLAIMED_EVENT_REWARDS,
            )
            val weaponComments = UserStateCodec.decodeWeaponComments(
                raw = prefs[UserPreferenceKeys.WEAPON_COMMENTS_JSON],
            )
            val notificationPermissionPrompted =
                prefs[UserPreferenceKeys.NOTIFICATION_PERMISSION_PROMPTED] ?: false
            val checklistStates = UserStateCodec.decodeChecklistStates(
                raw = prefs[UserPreferenceKeys.CHECKLIST_STATES_JSON],
            )
            val operatorPlaystyleTags = UserStateCodec.decodePlaystyleTags(
                raw = prefs[UserPreferenceKeys.OPERATOR_PLAYSTYLE_TAGS],
            )
            val signatureWeaponId = prefs[UserPreferenceKeys.OPERATOR_SIGNATURE_WEAPON_ID]
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            return PersistedUserState(
                context = context,
                settings = PersistedSettings(
                    platform = platform,
                    personalAccentPreset = accent,
                    reticleStyle = reticleStyle,
                    reticleColor = reticleColor,
                    ocrFilter = ocrFilter,
                    tts = tts,
                ),
                favorites = favorites,
                recentMapIds = recentMaps,
                recentWeaponIds = recentWeapons,
                scanHistory = scanHistory,
                savedBlueprints = savedBlueprints,
                claimedEventRewardIds = claimedEventRewardIds,
                weaponComments = weaponComments,
                notificationPermissionPrompted = notificationPermissionPrompted,
                checklistStates = checklistStates,
                operatorPlaystyleTags = operatorPlaystyleTags,
                signatureWeaponId = signatureWeaponId,
            )
        }
    }
}
