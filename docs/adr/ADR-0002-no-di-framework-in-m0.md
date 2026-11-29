# ADR-0002: No DI framework in M0; Hilt vs Koin deferred to M1

- **Status:** Superseded by ADR-0005
- **Date:** 2026-11-28
- **Milestone:** M0 → M1
- **Related spec sections:** spec 01 §3 (stack table: "Hilt یا Koin؛ انتخاب نهایی در ADR پیاده‌سازی"); spec 04 M1 scope item 1

## Context

The spec leaves the DI framework choice open and expects the decision to be recorded
in an ADR at implementation time (M1). M0 is a single-module validation build with
~10 classes and no repositories yet. Pulling in a DI framework now would add
build-time cost and KSP/kapt constraints for zero benefit, and could bias the M1
decision.

## Decision

M0 ships with manual construction only (a lazy `SmsRoleManager`, singletons for the
receive log and sender). The Hilt-vs-Koin ADR is a mandatory M1 work item, tracked
as an issue; it must be decided before the multi-module skeleton lands (spec 04 M1
scope item 1).

## Consequences

- M0 stays trivially buildable with the smallest possible toolchain surface.
- The M1 ADR decides with real code and real module boundaries in hand.
- Any M0 code that looks like it wants DI (e.g. `ReceivedSmsLog` singleton) is
  explicitly marked as M0-only and gets replaced in M1.
