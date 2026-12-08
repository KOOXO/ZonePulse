package com.zonepulse.app.data.sync

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

interface CatalogSyncStateStore {
    val syncState: StateFlow<CatalogSyncSnapshot>
    fun getEtag(): String?
    fun saveEtag(etag: String?)
    fun getLastAttemptEpochMs(): Long
    fun updateSnapshot(
        status: CatalogSyncStatus,
        catalogVersion: Int,
        attemptEpochMs: Long,
        successEpochMs: Long? = null,
        errorCode: String? = null,
    )
}

@Singleton
class CatalogSyncPreferences @Inject constructor(
    @ApplicationContext context: Context,
) : CatalogSyncStateStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _syncState = MutableStateFlow(readSnapshot())
    override val syncState: StateFlow<CatalogSyncSnapshot> = _syncState.asStateFlow()

    override fun getEtag(): String? = prefs.getString(KEY_ETAG, null)

    override fun saveEtag(etag: String?) {
        prefs.edit { putString(KEY_ETAG, etag) }
    }

    override fun getLastAttemptEpochMs(): Long = prefs.getLong(KEY_LAST_ATTEMPT_MS, 0L)

    override fun updateSnapshot(
        status: CatalogSyncStatus,
        catalogVersion: Int,
        attemptEpochMs: Long,
        successEpochMs: Long?,
        errorCode: String?,
    ) {
        val currentSuccess = prefs.getLong(KEY_LAST_SUCCESS_MS, 0L)
        val resolvedSuccess = successEpochMs ?: currentSuccess
        val resolvedVersion = if (catalogVersion > 0) catalogVersion else prefs.getInt(KEY_CATALOG_VERSION, 0)
        prefs.edit {
            putString(KEY_STATUS, status.name)
            putInt(KEY_CATALOG_VERSION, resolvedVersion)
            putLong(KEY_LAST_ATTEMPT_MS, attemptEpochMs)
            putLong(KEY_LAST_SUCCESS_MS, resolvedSuccess)
            putString(KEY_ERROR_CODE, errorCode)
        }
        _syncState.value = CatalogSyncSnapshot(
            status = status,
            catalogVersion = resolvedVersion,
            lastAttemptEpochMs = attemptEpochMs,
            lastSuccessEpochMs = resolvedSuccess,
            errorCode = errorCode,
        )
    }

    private fun readSnapshot(): CatalogSyncSnapshot {
        val statusName = prefs.getString(KEY_STATUS, CatalogSyncStatus.NOT_SEEDED.name)
        val status = runCatching { CatalogSyncStatus.valueOf(statusName.orEmpty()) }
            .getOrDefault(CatalogSyncStatus.NOT_SEEDED)
        return CatalogSyncSnapshot(
            status = status,
            catalogVersion = prefs.getInt(KEY_CATALOG_VERSION, 0),
            lastAttemptEpochMs = prefs.getLong(KEY_LAST_ATTEMPT_MS, 0L),
            lastSuccessEpochMs = prefs.getLong(KEY_LAST_SUCCESS_MS, 0L),
            errorCode = prefs.getString(KEY_ERROR_CODE, null),
        )
    }

    companion object {
        private const val PREFS_NAME = "zonepulse_catalog_sync"
        private const val KEY_ETAG = "etag"
        private const val KEY_STATUS = "status"
        private const val KEY_CATALOG_VERSION = "catalog_version"
        private const val KEY_LAST_ATTEMPT_MS = "last_attempt_ms"
        private const val KEY_LAST_SUCCESS_MS = "last_success_ms"
        private const val KEY_ERROR_CODE = "error_code"
    }
}
