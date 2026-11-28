// PAKAT — root build script (M0 scaffold)
// Module layout grows per spec 01 §4.2 with M1 (:core:*, :feature:*) — M0 ships a single :app module.

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
