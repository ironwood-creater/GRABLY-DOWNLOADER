import com.android.build.api.variant.BuildConfigField

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Download server address. The live Grably site on Vercel unless -Pgrably.apiBaseUrl=... says otherwise
// (CI passes the stand-in server for the device test).
val defaultApiBaseUrl = "https://grably-downloader-server.vercel.app"
val apiBaseUrl: String = (findProperty("grably.apiBaseUrl") as String?).orEmpty().trim().trimEnd('/')
    .ifEmpty { defaultApiBaseUrl }

// Google Play needs a higher versionCode for every upload: CI passes the run number.
val appVersionCode = (findProperty("grably.versionCode") as String?)?.toIntOrNull() ?: 1
val appVersionName = (findProperty("grably.versionName") as String?)?.ifBlank { null } ?: "1.4.0"

// Google AdMob. The IDs come from gradle.properties (grably.admobAppId, grably.admobBannerId and
// grably.admobInterstitialId) or -P...; until they are set, Google's sample IDs are used, which only ever
// show test ads. Debug builds always use the test ad units: tapping real ads while testing can get the
// AdMob account suspended. -Pgrably.ads=off leaves the ads out (the CI device tests and store screenshots).
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"
val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"
fun property(name: String): String? = (findProperty(name) as String?)?.trim()?.ifEmpty { null }
fun admobId(name: String, test: String, pattern: Regex): String {
    val value = property(name) ?: return test
    require(pattern.matches(value)) { "$name should look like ${test.replace(Regex("[0-9]"), "0")}, not \"$value\"" }
    return value
}
val adsEnabled = property("grably.ads") != "off"
val admobAppId = admobId("grably.admobAppId", testAdmobAppId, Regex("ca-app-pub-[0-9]{16}~[0-9]{10}"))
val admobBannerId = admobId("grably.admobBannerId", testBannerId, Regex("ca-app-pub-[0-9]{16}/[0-9]{10}"))
val admobInterstitialId = admobId("grably.admobInterstitialId", testInterstitialId, Regex("ca-app-pub-[0-9]{16}/[0-9]{10}"))

// Upload key for Google Play, from environment variables (GitHub secrets in CI) or gradle properties.
// Without it, release builds are unsigned and have to be signed before uploading.
fun secret(name: String): String? =
    (System.getenv(name) ?: findProperty(name.lowercase().replace('_', '.')) as String?)?.ifBlank { null }
val keystorePath = secret("GRABLY_KEYSTORE_FILE")
val keystorePassword = secret("GRABLY_KEYSTORE_PASSWORD")
val keyAliasName = secret("GRABLY_KEY_ALIAS")
val keyPasswordValue = secret("GRABLY_KEY_PASSWORD") ?: keystorePassword
val canSignRelease = keystorePath != null && keystorePassword != null && keyAliasName != null && file(keystorePath).isFile

android {
    // The app is called Grably, but its ID keeps the double b: Google Play locks an app's ID once a
    // bundle has been uploaded (version code 22 was), so it can never change for this listing.
    namespace = "com.grabbly.downloader"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.grabbly.downloader"
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("boolean", "ADS_ENABLED", "$adsEnabled")
        buildConfigField("String", "ADMOB_APP_ID", "\"$admobAppId\"")
        manifestPlaceholders["admobAppId"] = admobAppId
        // HTTPS only; debug and benchmark builds also allow the local test server (see onVariants below)
        manifestPlaceholders["networkSecurityConfig"] = "@xml/network_security_default"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (canSignRelease) {
            create("upload") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = keyAliasName
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            if (canSignRelease) signingConfig = signingConfigs.getByName("upload")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// The benchmark builds the Baseline Profile plugin adds (nonMinifiedRelease, benchmarkRelease) run on the
// CI emulator: debug-signed so they install there
val benchmarkBuildTypes = setOf("nonMinifiedRelease", "benchmarkRelease")

androidComponents {
    onVariants { variant ->
        // Grably's real ad units only in the release build; Google's test ones everywhere else
        val real = variant.buildType == "release"
        variant.buildConfigFields?.put(
            "ADMOB_BANNER_ID",
            BuildConfigField("String", "\"${if (real) admobBannerId else testBannerId}\"", "AdMob banner ad unit"),
        )
        variant.buildConfigFields?.put(
            "ADMOB_INTERSTITIAL_ID",
            BuildConfigField("String", "\"${if (real) admobInterstitialId else testInterstitialId}\"", "AdMob full-screen ad unit"),
        )
        if (variant.buildType in benchmarkBuildTypes) {
            variant.signingConfig.setConfig(android.signingConfigs.getByName("debug"))
        }
        // Plain HTTP to 10.0.2.2 for the emulator tests, in every build but the real release. Set here
        // because the benchmark build types (made by the Baseline Profile plugin) skip src/<buildType>.
        if (!real) variant.manifestPlaceholders.put("networkSecurityConfig", "@xml/network_security_local_server")
    }
}

// The Baseline Profile: the code users run first and most, compiled ahead of time when the app is
// installed, so it starts faster and scrolls without the hitches of code still being compiled.
// Made on an emulator by the "Performance" workflow (baselineprofile/) and saved in
// src/release/generated/baselineProfiles.
baselineProfile {
    saveInSrc = true
    automaticGenerationDuringBuild = false
    dexLayoutOptimization = true
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.ads.mobile.sdk)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))
    implementation(libs.ump)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.compose.ui.test.manifest)
}
