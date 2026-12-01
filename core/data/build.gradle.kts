import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :core:data — Room/SQLCipher, repositories, migrations, preferences
// (spec 01 §4.2). M1 spike: encrypted DB stack (spec 04 M1 item 3).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.pakat.core.data"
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

    // Encrypted local DB (spec 01 §4.1.1): Room over SQLCipher; the passphrase
    // is a random key wrapped by Android Keystore (DatabaseKeyManager).
    // room-runtime is `api`: PakatDatabase's public supertype is RoomDatabase,
    // so consumers (app, tests) need it on their compile classpath.
    api(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)

    implementation(libs.kotlinx.coroutines.android)

    // DI bindings for this module (ADR-0005).
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // JVM unit tests: JUnit + a real org.json (the android.jar stub
    // throws), so the strict parsers can be exercised off-device —
    // including the M3b gate-reproduction test over the bundled
    // model assets and the frozen evaluation split.
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
