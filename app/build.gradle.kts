import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.pakat.app"
    compileSdk = 37

    defaultConfig {
        // Final applicationId (ADR-0006): the M0 temporary value is permanent;
        // the ADR-0001 gradle-property override is removed.
        applicationId = "com.pakat.app"
        minSdk = 30
        targetSdk = 37
        // From gradle.properties (pakatVersionName / pakatVersionCode) —
        // the single source of truth; never hard-code a version here.
        versionCode = (findProperty("pakatVersionCode") as String).toInt()
        versionName = findProperty("pakatVersionName") as String

        // First test source set in the repo (M0 criterion 4 — pre-role
        // zero-provider-access proof, run on an API 30 emulator in CI).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Per-ABI splits (owner's size directive, 2026-11-29): the universal
    // APK stays the canonical dev asset, and the arm64 split is the slim
    // candidate for real devices — it drops the x86_64/armeabi SQLCipher
    // copies a phone never loads.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    // Dev-channel signing: ONE fixed keystore for every CI build, so dev
    // updates install in place. CI decodes the keystore from a repo
    // secret and passes its path via PAKAT_SIGNING_STORE_FILE. The
    // implicit debug-keystore location (~/.android/debug.keystore) was
    // restored in CI and verified present — yet AGP did not sign with
    // it (published APK signer ≠ the fixed key, measured 2026-11-30) —
    // so the config is explicit here instead of relying on AGP's
    // default resolution. Local builds without the env var keep the
    // default debug key. The real release key strategy stays an M4
    // decision.
    val devStoreFile = System.getenv("PAKAT_SIGNING_STORE_FILE")
    if (devStoreFile != null) {
        signingConfigs {
            create("pakatDev") {
                storeFile = file(devStoreFile)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        debug {
            if (devStoreFile != null) {
                signingConfig = signingConfigs.getByName("pakatDev")
            }
        }
        release {
            // Minified + resource-shrunk: the size lever that matters (the
            // debug build ships unshrunk dex for every library).
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (devStoreFile != null) {
                signingConfigs.getByName("pakatDev")
            } else {
                signingConfigs.getByName("debug")
            }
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
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // M1 module skeleton (spec 01 §4.2, spec 04 M1 item 1).
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:telephony"))
    implementation(project(":core:designsystem"))

    // DI (ADR-0005): Hilt via KSP.
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // First :app unit-test source set (UI v2 §2.9 TokenContrastTest).
    // CI runs `testDebugUnitTest`, which includes :app's unit tests.
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.kotlinx.coroutines.android)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
