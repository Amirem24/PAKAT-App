import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :core:telephony — Telephony Provider access, receivers, SmsManager,
// subscriptions (spec 01 §4.2). M1 skeleton: the M0 telephony code still lives
// in :app and moves here with the Provider-abstraction step (spec 04 M1 item 2).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "com.pakat.core.telephony"
    compileSdk = 37

    defaultConfig {
        minSdk = 30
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
    implementation(project(":core:domain"))
}
