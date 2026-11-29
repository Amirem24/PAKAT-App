# ADR-0006: Final applicationId is com.pakat.app

- **Status:** Accepted
- **Date:** 2026-11-29
- **Milestone:** M1
- **Related spec sections:** spec 04 M1 scope item 1; ADR-0001 (temporary applicationId)

## Context

ADR-0001 made `com.pakat.app` a temporary, gradle-property-swappable
applicationId for M0 so the gate could proceed before the final identity was
chosen. M1 builds the persistent data layer (Room/SQLCipher database, Keystore
wrappers, backups) on top of the application identity; from M1 onward, changing
the applicationId means a new app install identity — lost update path and
stranded encrypted data. The decision therefore has to land before M1 code.

## Decision

The final applicationId is **`com.pakat.app`** — the M0 temporary value becomes
permanent. Owner decision 2026-11-29 (proposed by Muse with the M1 kickoff
decisions; accepted without change).

Rationale:
- It is clean, product-named, and matches the repository/namespace already in
  use (`com.pakat.app` is also the Kotlin namespace).
- Keeping the M0 value preserves the install/update path and the on-device
  state accumulated during the M0 gates.
- No branding or store-listing requirement favours any alternative.

## Consequences

- The `pakat.applicationId` gradle property override is removed in M1; the
  value is pinned in `defaultConfig`.
- ADR-0001 is closed out (its swappability served its purpose in M0).
- Signing identity remains a separate decision (release key strategy, M4
  release workflow); this ADR covers only the application identity.
