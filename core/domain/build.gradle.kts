import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// :core:domain — pure Kotlin/JVM (spec 01 §4.2): entities, use cases and
// repository interfaces. No Android dependencies are allowed in this module.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
}
