package com.zonepulse.app.data.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class CatalogSignatureVerifierTest {

    private fun generateKeyPair(): Pair<String, PrivateKey> {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        val pair = kpg.generateKeyPair()
        val pubBase64 = Base64.getEncoder().encodeToString(pair.public.encoded)
        return pubBase64 to pair.private
    }

    private fun sign(verifier: CatalogSignatureVerifier, manifest: CatalogManifest, privateKey: PrivateKey): CatalogManifest {
        val sig = Signature.getInstance(CatalogSignatureVerifier.SIGNATURE_ALG)
        sig.initSign(privateKey)
        sig.update(verifier.canonicalManifestPayload(manifest))
        return manifest.copy(signature = Base64.getEncoder().encodeToString(sig.sign()))
    }

    private fun sampleManifest(sha256: String = "a".repeat(64)): CatalogManifest = CatalogManifest(
        schemaVersion = 1,
        catalogVersion = 5,
        patchId = "season-1-reloaded",
        patchLabel = "Season 1 Reloaded",
        publishedAtUtc = "2026-12-05T12:00:00Z",
        minAppVersionCode = 1,
        catalogUrl = "https://zonepulse.example.com/catalog-v5.json",
        catalogSha256 = sha256,
        signatureAlg = CatalogSignatureVerifier.SIGNATURE_ALG,
        signature = "",
        revokedBuildIds = listOf("build-z", "build-a"),
    )

    @Test
    fun validEcdsaP256SignatureVerifiesAndTamperingFailsClosed() {
        val (pubKey, privKey) = generateKeyPair()
        val verifier = CatalogSignatureVerifier(listOf(pubKey))
        val signed = sign(verifier, sampleManifest(), privKey)

        assertTrue(verifier.verifyManifestSignature(signed))
        assertFalse(verifier.verifyManifestSignature(signed.copy(catalogVersion = 6)))
        assertFalse(verifier.verifyManifestSignature(signed.copy(catalogUrl = "https://evil.example.com/c.json")))
        assertFalse(verifier.verifyManifestSignature(signed.copy(patchId = "season-2")))
        assertFalse(verifier.verifyManifestSignature(signed.copy(revokedBuildIds = listOf("build-a"))))
        assertFalse(verifier.verifyManifestSignature(signed.copy(signatureAlg = "Ed25519")))

        val (otherPubKey, _) = generateKeyPair()
        val wrongKeyVerifier = CatalogSignatureVerifier(listOf(otherPubKey))
        assertFalse(wrongKeyVerifier.verifyManifestSignature(signed))
    }

    @Test
    fun catalogSha256VerificationIsExact() {
        val verifier = CatalogSignatureVerifier()
        val payload = "{\"catalogVersion\":4}".toByteArray(Charsets.UTF_8)
        val digestHex = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        assertTrue(verifier.verifyCatalogDigest(payload, digestHex))
        assertTrue(verifier.verifyCatalogDigest(payload, digestHex.uppercase()))
        assertFalse(verifier.verifyCatalogDigest(payload + ' '.code.toByte(), digestHex))
        assertFalse(verifier.verifyCatalogDigest(payload, "short"))
        assertFalse(verifier.verifyCatalogDigest(payload, "z".repeat(64)))
    }
}
