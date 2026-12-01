import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :core:designsystem — UI Override v2 §9.1: the single home of the
// token set (§2), squircle shapes (§9.3), shared components (§3),
// PakatMotion (§7.1) and PakatHaptics (§7.5). Feature code consumes
// only this API; raw hex / RoundedCornerShape / ripple / Vibrator
// outside this module are lint failures (V2-10).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.pakat.core.designsystem"
    compileSdk = 37

    defaultConfig {
        minSdk = 30
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    testImplementation(libs.junit)
}
