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
        versionCode = 1
        versionName = "0.1.0-m0"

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

    buildTypes {
        release {
            // Minified + resource-shrunk: the size lever that matters (the
            // debug build ships unshrunk dex for every library). Signed
            // with the debug key on the dev channel only, so it upgrades
            // in place over existing installs; the real release key
            // strategy stays an M4 decision.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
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

    // DI (ADR-0005): Hilt via KSP.
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.kotlinx.coroutines.android)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
