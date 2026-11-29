# ADR-0001: Temporary, swappable applicationId for M0

- **Status:** Superseded by ADR-0006
- **Date:** 2026-11-28
- **Milestone:** M0
- **Related spec sections:** spec README open item 1; spec 04 M0 scope item 1

## Context

The final owner/namespace and `applicationId` are an explicit open item in the
specification ("موارد باز پیش از شروع پیاده‌سازی", item 1). M0 requires a buildable
APK before that decision is made. Renaming an applicationId later is cheap; renaming
it across source packages is not.

## Decision

1. The applicationId is read from the `pakat.applicationId` Gradle property
   (in `gradle.properties`), defaulting to `com.pakat.app`.
   Changing the property swaps the applicationId with zero code changes.
2. The internal `namespace` stays `com.pakat.app` permanently — it is not
   user-visible and does not need to track the applicationId.
3. The final applicationId decision is tracked as an open item and must be closed
   before the first public/private release tag.

## Consequences

- M0 sideload installs can coexist with any future id if needed.
- Backup/restore and role grants are per-applicationId; changing it later means a
  fresh install from Android's perspective (acceptable — M0 is a validation build,
  no user data exists yet).
- CI builds use the default property value.
