package com.zonepulse.app.data.sync

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Verifies catalog manifest ECDSA P-256 signatures and raw catalog SHA-256 digests.
 * Fail-closed: any malformed key, signature, or digest mismatch returns false.
 */
@Singleton
class CatalogSignatureVerifier(
    private val trustedPublicKeysBase64: List<String>,
) {
    @Inject
    constructor() : this(TRUSTED_PUBLIC_KEYS_BASE64)

    fun canonicalManifestPayload(manifest: CatalogManifest): ByteArray {
        val sortedRevoked = manifest.revokedBuildIds
            .map(String::trim)
            .filter(String::isNotEmpty)
            .sorted()
            .joinToString(",")
        return listOf(
            "zonepulse-catalog-manifest-v1",
            "schemaVersion=${manifest.schemaVersion}",
            "catalogVersion=${manifest.catalogVersion}",
            "patchId=${manifest.patchId}",
            "patchLabel=${manifest.patchLabel}",
            "publishedAtUtc=${manifest.publishedAtUtc}",
            "minAppVersionCode=${manifest.minAppVersionCode}",
            "catalogUrl=${manifest.catalogUrl}",
            "catalogSha256=${manifest.catalogSha256.lowercase()}",
            "revokedBuildIds=$sortedRevoked",
        ).joinToString("\n").toByteArray(Charsets.UTF_8)
    }

    fun verifyManifestSignature(manifest: CatalogManifest): Boolean {
        if (!manifest.signatureAlg.equals(SIGNATURE_ALG, ignoreCase = false)) return false
        if (manifest.signature.isBlank()) return false

        val signatureBytes = runCatching {
            Base64.getDecoder().decode(manifest.signature.trim())
        }.getOrNull() ?: return false
        val payloadBytes = canonicalManifestPayload(manifest)

        return trustedPublicKeysBase64.any { keyBase64 ->
            verifyWithKey(keyBase64, payloadBytes, signatureBytes)
        }
    }

    fun verifyCatalogDigest(catalogBytes: ByteArray, expectedSha256Hex: String): Boolean {
        val normalizedExpected = expectedSha256Hex.trim().lowercase()
        if (normalizedExpected.length != 64) return false
        val expectedBytes = decodeHex(normalizedExpected) ?: return false
        val actualDigest = MessageDigest.getInstance("SHA-256").digest(catalogBytes)
        return MessageDigest.isEqual(actualDigest, expectedBytes)
    }

    private fun verifyWithKey(
        publicKeyBase64: String,
        payloadBytes: ByteArray,
        signatureBytes: ByteArray,
    ): Boolean = runCatching {
        val keyBytes = Base64.getDecoder().decode(publicKeyBase64.trim())
        val publicKey: PublicKey = KeyFactory.getInstance("EC")
            .generatePublic(X509EncodedKeySpec(keyBytes))
        val sig = Signature.getInstance(SIGNATURE_ALG)
        sig.initVerify(publicKey)
        sig.update(payloadBytes)
        sig.verify(signatureBytes)
    }.getOrDefault(false)

    private fun decodeHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { index ->
                hex.substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    companion object {
        const val SIGNATURE_ALG = "SHA256withECDSA"

        /**
         * Pinned ZonePulse ECDSA P-256 (secp256r1) SPKI public key(s).
         * Supports multiple keys to allow zero-downtime key rotation.
         */
        val TRUSTED_PUBLIC_KEYS_BASE64 = listOf(
            "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEk2sVoXod8op/sEdH3o0EoYGERh6a2Vn/4nUwywtaifzHo47dWQd90w2Rhj0Dkgzi6GkqNa2z5w8gH/P+U2t1rA==",
        )
    }
}
