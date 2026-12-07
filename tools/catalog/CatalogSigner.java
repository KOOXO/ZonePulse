import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Self-contained JDK 17+ ZonePulse catalog signer & validator (zero external dependencies).
 *
 * Commands:
 *   java tools/catalog/CatalogSigner.java keygen
 *   java tools/catalog/CatalogSigner.java sign <catalog.json> <manifest-out.json> <catalogUrl> <privateKeyBase64>
 *   java tools/catalog/CatalogSigner.java verify <manifest.json> <catalog.json> <publicKeyBase64>
 */
public final class CatalogSigner {
    private static final String SIGNATURE_ALG = "SHA256withECDSA";

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            printUsage();
            System.exit(1);
        }
        switch (args[0]) {
            case "keygen" -> generateKeyPair();
            case "sign" -> {
                if (args.length < 5) {
                    printUsage();
                    System.exit(1);
                }
                signCatalog(Path.of(args[1]), Path.of(args[2]), args[3], args[4]);
            }
            case "verify" -> {
                if (args.length < 4) {
                    printUsage();
                    System.exit(1);
                }
                verifyManifest(Path.of(args[1]), Path.of(args[2]), args[3]);
            }
            default -> {
                printUsage();
                System.exit(1);
            }
        }
    }

    private static void printUsage() {
        System.err.println("Usage:");
        System.err.println("  java tools/catalog/CatalogSigner.java keygen");
        System.err.println("  java tools/catalog/CatalogSigner.java sign <catalog.json> <manifest-out.json> <catalogUrl> <privateKeyBase64>");
        System.err.println("  java tools/catalog/CatalogSigner.java verify <manifest.json> <catalog.json> <publicKeyBase64>");
    }

    private static void generateKeyPair() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(new ECGenParameterSpec("secp256r1"));
        KeyPair pair = kpg.generateKeyPair();
        String pub = Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
        String priv = Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded());
        System.out.println("PUBLIC_KEY_SPKI_BASE64=" + pub);
        System.out.println("PRIVATE_KEY_PKCS8_BASE64=" + priv);
    }

    private static void signCatalog(
        Path catalogPath,
        Path manifestOutPath,
        String catalogUrl,
        String privateKeyBase64
    ) throws Exception {
        byte[] catalogBytes = Files.readAllBytes(catalogPath);
        String catalogText = new String(catalogBytes, StandardCharsets.UTF_8);

        int schemaVersion = extractInt(catalogText, "schemaVersion");
        int catalogVersion = extractInt(catalogText, "catalogVersion");
        String patchId = extractString(catalogText, "patchId");
        String patchLabel = extractString(catalogText, "patchLabel");
        List<String> revokedBuildIds = extractStringArray(catalogText, "revokedBuildIds");
        Collections.sort(revokedBuildIds);

        String publishedAtUtc = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        int minAppVersionCode = 1;
        String sha256 = sha256Hex(catalogBytes);

        String canonicalPayload = buildCanonicalManifestPayload(
            schemaVersion,
            catalogVersion,
            patchId,
            patchLabel,
            publishedAtUtc,
            minAppVersionCode,
            catalogUrl,
            sha256,
            revokedBuildIds
        );

        byte[] keyBytes = Base64.getDecoder().decode(privateKeyBase64.trim());
        PrivateKey privateKey = KeyFactory.getInstance("EC")
            .generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
        Signature sig = Signature.getInstance(SIGNATURE_ALG);
        sig.initSign(privateKey);
        sig.update(canonicalPayload.getBytes(StandardCharsets.UTF_8));
        String signatureBase64 = Base64.getEncoder().encodeToString(sig.sign());

        StringBuilder revokedJson = new StringBuilder("[");
        for (int i = 0; i < revokedBuildIds.size(); i++) {
            if (i > 0) revokedJson.append(", ");
            revokedJson.append("\"").append(escapeJson(revokedBuildIds.get(i))).append("\"");
        }
        revokedJson.append("]");

        String manifestJson = """
            {
              "schemaVersion": %d,
              "catalogVersion": %d,
              "patchId": "%s",
              "patchLabel": "%s",
              "publishedAtUtc": "%s",
              "minAppVersionCode": %d,
              "catalogUrl": "%s",
              "catalogSha256": "%s",
              "signatureAlg": "%s",
              "signature": "%s",
              "revokedBuildIds": %s
            }
            """.formatted(
            schemaVersion,
            catalogVersion,
            escapeJson(patchId),
            escapeJson(patchLabel),
            escapeJson(publishedAtUtc),
            minAppVersionCode,
            escapeJson(catalogUrl),
            sha256,
            SIGNATURE_ALG,
            signatureBase64,
            revokedJson
        );

        if (manifestOutPath.getParent() != null) {
            Files.createDirectories(manifestOutPath.getParent());
        }
        Files.writeString(manifestOutPath, manifestJson, StandardCharsets.UTF_8);
        System.out.println("Signed catalogVersion=" + catalogVersion + " sha256=" + sha256 + " -> " + manifestOutPath);
    }

    private static void verifyManifest(
        Path manifestPath,
        Path catalogPath,
        String publicKeyBase64
    ) throws Exception {
        String manifestText = Files.readString(manifestPath, StandardCharsets.UTF_8);
        byte[] catalogBytes = Files.readAllBytes(catalogPath);

        int schemaVersion = extractInt(manifestText, "schemaVersion");
        int catalogVersion = extractInt(manifestText, "catalogVersion");
        String patchId = extractString(manifestText, "patchId");
        String patchLabel = extractString(manifestText, "patchLabel");
        String publishedAtUtc = extractString(manifestText, "publishedAtUtc");
        int minAppVersionCode = extractInt(manifestText, "minAppVersionCode");
        String catalogUrl = extractString(manifestText, "catalogUrl");
        String catalogSha256 = extractString(manifestText, "catalogSha256");
        String signatureBase64 = extractString(manifestText, "signature");
        List<String> revokedBuildIds = extractStringArray(manifestText, "revokedBuildIds");
        Collections.sort(revokedBuildIds);

        String actualSha256 = sha256Hex(catalogBytes);
        if (!actualSha256.equalsIgnoreCase(catalogSha256)) {
            throw new IllegalStateException("Catalog SHA-256 mismatch: expected=" + catalogSha256 + " actual=" + actualSha256);
        }

        String canonicalPayload = buildCanonicalManifestPayload(
            schemaVersion,
            catalogVersion,
            patchId,
            patchLabel,
            publishedAtUtc,
            minAppVersionCode,
            catalogUrl,
            catalogSha256.toLowerCase(),
            revokedBuildIds
        );

        PublicKey publicKey = KeyFactory.getInstance("EC")
            .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(publicKeyBase64.trim())));
        Signature sig = Signature.getInstance(SIGNATURE_ALG);
        sig.initVerify(publicKey);
        sig.update(canonicalPayload.getBytes(StandardCharsets.UTF_8));
        if (!sig.verify(Base64.getDecoder().decode(signatureBase64.trim()))) {
            throw new IllegalStateException("ECDSA signature verification failed");
        }
        System.out.println("Verified OK: catalogVersion=" + catalogVersion + " patchId=" + patchId);
    }

    static String buildCanonicalManifestPayload(
        int schemaVersion,
        int catalogVersion,
        String patchId,
        String patchLabel,
        String publishedAtUtc,
        int minAppVersionCode,
        String catalogUrl,
        String catalogSha256,
        List<String> sortedRevokedBuildIds
    ) {
        return String.join(
            "\n",
            "zonepulse-catalog-manifest-v1",
            "schemaVersion=" + schemaVersion,
            "catalogVersion=" + catalogVersion,
            "patchId=" + patchId,
            "patchLabel=" + patchLabel,
            "publishedAtUtc=" + publishedAtUtc,
            "minAppVersionCode=" + minAppVersionCode,
            "catalogUrl=" + catalogUrl,
            "catalogSha256=" + catalogSha256.toLowerCase(),
            "revokedBuildIds=" + String.join(",", sortedRevokedBuildIds)
        );
    }

    private static String sha256Hex(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static int extractInt(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(\\d+)").matcher(json);
        if (!m.find()) throw new IllegalArgumentException("Missing integer field: " + key);
        return Integer.parseInt(m.group(1));
    }

    private static String extractString(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        if (!m.find()) throw new IllegalArgumentException("Missing string field: " + key);
        return m.group(1);
    }

    private static List<String> extractStringArray(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\\[(.*?)]", Pattern.DOTALL).matcher(json);
        List<String> items = new ArrayList<>();
        if (!m.find()) return items;
        Matcher itemMatcher = Pattern.compile("\"([^\"]*)\"").matcher(m.group(1));
        while (itemMatcher.find()) {
            items.add(itemMatcher.group(1));
        }
        return items;
    }

    private static String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
