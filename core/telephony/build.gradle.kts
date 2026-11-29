import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :core:telephony — Telephony Provider access, receivers, SmsManager,
// subscriptions (spec 01 §4.2). M1 item 2: the M0 telephony code lives here
// now, behind the TelephonyRepository abstraction (spec 01 §4.3).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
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
    // api: this module's public surface (TelephonyRepository, probe results)
    // is expressed in :core:domain types.
    api(project(":core:domain"))

    // api: MmsReceiver's public supertype (MmsReceivedReceiver) comes from
    // mmslib; the MMS mechanics (download, PDU parse, Provider insert) are
    // the library's, per the M2a spike decision.
    api(libs.fossify.mmslib)

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)

    // DI bindings + the receiver EntryPoint (ADR-0005).
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
}
