# ADR-0003: M0 toolchain pins require first-CI verification

- **Status:** Accepted — pins verified by the first CI build (2026-11-28): AGP 8.13.1 / Gradle 8.14 / Kotlin 2.2.20 / Compose BOM 2025.09.00 built `:app:assembleDebug` against compileSdk 37 (BUILD SUCCESSFUL). The compileSdk warning is suppressed via `android.suppressUnsupportedCompileSdk=37,37.0`.
- **Date:** 2026-11-28
- **Milestone:** M0
- **Related spec sections:** spec 01 §3 SDK baseline (compileSdk/targetSdk 37, minSdk 30)

## Context

The spec fixes `compileSdk = 37` / `targetSdk = 37` as the baseline. The scaffold pins
AGP 8.13.1 / Gradle 8.14 / Kotlin 2.2.20 / Compose BOM 2025.09.00. Toolchain releases
move faster than this document; the exact compatibility of these pins with API 37
must be proven by a real build, not assumed.

## Decision

1. CI builds the debug APK on every push with these pins — the first green CI run is
   an M0 work item ("Toolchain verification"), not a formality.
2. `android.suppressUnsupportedCompileSdk=37` is set in `gradle.properties` as a
   belt-and-braces for AGP releases that know a newer SDK is coming but warn.
3. Bumping pins (AGP/Kotlin/BOM/Gradle) is routine maintenance and does not require a
   spec Change Log entry; changing the SDK baseline (min/compile/target) does.

## Consequences

- If the first CI run fails on pin resolution, fixing the pins is the top M0 issue
  before any device work.
- The 16KB-page-size requirement (spec 01 §3.1) is trivially satisfied in M0 because
  no native libraries are used yet — SQLCipher/LiteRT/Argon2id arrive in M1/M3 and
  re-open this ADR's topic at that point.
