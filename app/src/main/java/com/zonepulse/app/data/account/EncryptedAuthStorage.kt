package com.zonepulse.app.data.account

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import io.github.jan.supabase.auth.CodeVerifierCache
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class EncryptedAuthStorage(context: Context) : SessionManager, CodeVerifierCache {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun saveSession(session: UserSession) = withContext(Dispatchers.IO) {
        writeEncrypted(SESSION_KEY, json.encodeToString(UserSession.serializer(), session))
    }

    override suspend fun loadSession(): UserSession = withContext(Dispatchers.IO) {
        val stored = readEncrypted(SESSION_KEY) ?: throw NoSessionFoundException()
        try {
            json.decodeFromString(UserSession.serializer(), stored)
        } catch (exception: SerializationException) {
            deleteEncrypted(SESSION_KEY)
            throw NoSessionFoundException()
        }
    }

    override suspend fun deleteSession() = withContext(Dispatchers.IO) {
        deleteEncrypted(SESSION_KEY)
    }

    override suspend fun saveCodeVerifier(codeVerifier: String) = withContext(Dispatchers.IO) {
        writeEncrypted(CODE_VERIFIER_KEY, codeVerifier)
    }

    override suspend fun loadCodeVerifier(): String? = withContext(Dispatchers.IO) {
        readEncrypted(CODE_VERIFIER_KEY)
    }

    override suspend fun deleteCodeVerifier() = withContext(Dispatchers.IO) {
        deleteEncrypted(CODE_VERIFIER_KEY)
    }

    private fun writeEncrypted(storageKey: String, value: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val committed = preferences.edit()
            .putString(storageKey, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .commit()
        if (!committed) throw IOException("Could not persist encrypted authentication state")
    }

    private fun readEncrypted(storageKey: String): String? {
        val stored = preferences.getString(storageKey, null) ?: return null
        val encrypted = Base64.decode(stored, Base64.NO_WRAP)
        if (encrypted.size <= GCM_IV_LENGTH) {
            deleteEncrypted(storageKey)
            throw NoSessionFoundException()
        }
        val iv = encrypted.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = encrypted.copyOfRange(GCM_IV_LENGTH, encrypted.size)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (exception: AEADBadTagException) {
            deleteEncrypted(storageKey)
            throw NoSessionFoundException()
        }
    }

    private fun deleteEncrypted(storageKey: String) {
        if (!preferences.edit().remove(storageKey).commit()) {
            throw IOException("Could not clear encrypted authentication state")
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return keyGenerator.generateKey()
    }

    private companion object {
        const val PREFERENCES_NAME = "zonepulse_auth_secure"
        const val SESSION_KEY = "session"
        const val CODE_VERIFIER_KEY = "pkce_verifier"
        const val KEY_ALIAS = "zonepulse.supabase.auth.v1"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
