import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    // Built-in Kotlin (AGP 9): do NOT apply org.jetbrains.kotlin.android.
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

/**
 * Where the backend is.
 *
 * `local.properties` is untracked, so every machine keeps its own address without a code
 * change: `hawraa.baseUrl=http://192.168.1.111:1407`. `-Phawraa.baseUrl=…` overrides it for a
 * one-off build (useful in CI, where `local.properties` does not exist).
 *
 * The default is the emulator's host loopback. It is deliberately **not** `localhost`:
 * `localhost` on the device is the device itself, which is the single most common way to
 * spend an hour debugging a server that is running fine.
 */
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

/**
 * Release signing.
 *
 * One keystore for every store (CafeBazaar, Myket, Google Play, …) and every future release:
 * losing it or changing it means the app can never be updated on any of them. Credentials come
 * from (in order) environment variables — for CI — or the untracked `keystore.properties` in the
 * repo root. Both the keystore and that file are gitignored; see docs/RELEASE.md.
 */
val signingProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(env: String, key: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: signingProperties.getProperty(key)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("HAWRAA_KEYSTORE_FILE", "storeFile")?.let { file(it) }
val releaseSigningConfigured = releaseStoreFile != null && releaseStoreFile.exists()

val serverUrl: String = (
    providers.gradleProperty("hawraa.baseUrl").orNull
        ?: localProperties.getProperty("hawraa.baseUrl")
        ?: "http://10.0.2.2:1407"
    ).trimEnd('/')

android {
    namespace = "ir.hawraa.quran"
    compileSdk = 37

    defaultConfig {
        applicationId = "ir.hawraa.quran"
        minSdk = 29
        targetSdk = 36
        versionCode = 3
        versionName = "0.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        // Scheme + host + port, no path. `LesanClient` appends `/lesan` (the server rejects
        // anything else — see the comment there) and download URLs resolve against it.
        buildConfigField("String", "SERVER_URL", "\"$serverUrl\"")
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = signingValue("HAWRAA_KEYSTORE_PASSWORD", "storePassword")
                keyAlias = signingValue("HAWRAA_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("HAWRAA_KEY_PASSWORD", "keyPassword")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            // Never fall back to the debug key: a release APK signed with the debug keystore can
            // not be updated once the real key is used, and stores reject it. Without credentials
            // the APK stays unsigned and build_release.sh refuses to ship it.
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // The app ships three locales (fa default, en, ar). AndroidX/Compose/Material carry
    // translations for dozens more, which is pure weight in a single-language-per-install
    // app; dropping the rest also trims the resource table.
    androidResources {
        localeFilters += listOf("fa", "en", "ar")
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST",
                "META-INF/*.kotlin_module",
                "META-INF/*.version",
                "kotlin-tooling-metadata.json",
                "DebugProbesKt.bin",
            )
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // The full bundled mushaf (now two translations, ~6.6 MB) is parsed by Robolectric
                // suites that also render native-graphics screenshots; AGP's default fork heap OOMs.
                it.maxHeapSize = "2048m"
            }
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// The full bundled mushaf (now two translations, ~6.6 MB) is parsed by Robolectric suites that also
// render native-graphics screenshots; AGP's default 512 MB fork heap OOMs. Set after AGP has
// configured the tasks so the value is not overwritten.
afterEvaluate {
    tasks.withType<Test>().configureEach {
        maxHeapSize = "1536m"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.session)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.client.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    // Linear-time regex for search (plan 29): no backtracking, so ReDoS cannot freeze the app.
    implementation(libs.re2j)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // JVM-side Compose screenshots (Robolectric native graphics): lets the mushaf
    // layout and the two-layer Quran text be verified without a device.
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
