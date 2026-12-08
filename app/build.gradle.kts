import java.net.URI
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

fun buildConfigString(value: String): String =
    "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

fun resolveDevOrGradleProperty(name: String): String =
    localProperties.getProperty(name)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: providers.gradleProperty(name).orNull?.trim().orEmpty()

val stagingSupabaseUrl = resolveDevOrGradleProperty("zonepulse.staging.supabaseUrl")
val stagingSupabasePublishableKey = resolveDevOrGradleProperty("zonepulse.staging.supabasePublishableKey")
val productionSupabaseUrl = providers.gradleProperty("zonepulse.production.supabaseUrl").orNull.orEmpty()
val productionSupabasePublishableKey =
    providers.gradleProperty("zonepulse.production.supabasePublishableKey").orNull.orEmpty()

listOf(
    "staging" to stagingSupabasePublishableKey,
    "production" to productionSupabasePublishableKey,
).forEach { (environment, key) ->
    if (key.isNotEmpty() && !key.startsWith("sb_publishable_")) {
        throw GradleException("$environment Supabase configuration requires an sb_publishable_ key.")
    }
}

if (productionSupabaseUrl.isNotEmpty()) {
    val productionUri = runCatching { URI(productionSupabaseUrl) }
        .getOrElse { throw GradleException("Production Supabase URL is invalid.") }
    if (productionUri.scheme != "https" || productionUri.host.isNullOrBlank()) {
        throw GradleException("Production Supabase URL must use HTTPS.")
    }
    val stagingHost = if (stagingSupabaseUrl.isEmpty()) {
        null
    } else {
        runCatching { URI(stagingSupabaseUrl) }
            .getOrElse { throw GradleException("Staging Supabase URL is invalid.") }
            .host
    }
    if (stagingHost != null && productionUri.host.equals(stagingHost, ignoreCase = true)) {
        throw GradleException("Production Supabase URL must not point at the staging project.")
    }
}

android {
    namespace = "com.zonepulse.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.zonepulse.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        val catalogManifestUrl = resolveDevOrGradleProperty("zonepulse.catalogManifestUrl")
            .replace("\"", "\\\"")
        buildConfigField("String", "CATALOG_MANIFEST_URL", "\"$catalogManifestUrl\"")
        buildConfigField("String", "SUPABASE_URL", buildConfigString(""))
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", buildConfigString(""))
        buildConfigField("String", "SUPABASE_ENVIRONMENT", buildConfigString("unconfigured"))
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "SUPABASE_URL", buildConfigString(stagingSupabaseUrl))
            buildConfigField(
                "String",
                "SUPABASE_PUBLISHABLE_KEY",
                buildConfigString(stagingSupabasePublishableKey),
            )
            buildConfigField("String", "SUPABASE_ENVIRONMENT", buildConfigString("staging"))
        }
        release {
            optimization {
                enable = true
            }
            proguardFiles("proguard-rules.pro")
            buildConfigField("String", "SUPABASE_URL", buildConfigString(productionSupabaseUrl))
            buildConfigField(
                "String",
                "SUPABASE_PUBLISHABLE_KEY",
                buildConfigString(productionSupabasePublishableKey),
            )
            buildConfigField("String", "SUPABASE_ENVIRONMENT", buildConfigString("production"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.ktor:ktor-client-android:3.4.0")
    implementation(platform("io.github.jan-tennert.supabase:bom:3.9.0"))
    implementation("io.github.jan-tennert.supabase:auth-kt")
    implementation("io.github.jan-tennert.supabase:postgrest-kt")

    implementation("com.google.dagger:hilt-android:2.61")
    ksp("com.google.dagger:hilt-compiler:2.61")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")
    implementation("androidx.hilt:hilt-work:1.4.0")
    ksp("androidx.hilt:hilt-compiler:1.4.0")
    implementation("androidx.work:work-runtime-ktx:2.12.0")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-core:1.7.0")
    implementation("androidx.camera:camera-lifecycle:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.11.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
