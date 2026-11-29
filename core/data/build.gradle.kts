import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :core:data — Room/SQLCipher, repositories, migrations, preferences
// (spec 01 §4.2). M1 skeleton: the encrypted DB lands in the next M1 step.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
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
}
