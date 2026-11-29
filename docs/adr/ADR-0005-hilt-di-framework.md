# ADR-0005: Hilt is the DI framework for M1

- **Status:** Accepted
- **Date:** 2026-11-29
- **Milestone:** M1
- **Related spec sections:** spec 01 §3 (stack table); spec 04 M1 scope item 1 ("تصمیم Hilt/Koin با ADR ثبت شود")
- **Supersedes:** the deferral in ADR-0002

## Context

ADR-0002 deferred the DI decision to M1, where the spec (04, M1 item 1) makes it a
mandatory recorded decision before the multi-module skeleton lands. The candidates
were Hilt and Koin. M1 introduces the multi-module Clean Architecture skeleton,
Room/SQLCipher, repositories and WorkManager-based reconciliation — the wiring
surface is large and long-lived.

## Decision

M1 adopts **Hilt** (with KSP). Owner decision 2026-11-29, accepting Muse's
recommendation.

Rationale:
- Compile-time wiring errors instead of runtime failures — a mis-wired graph
  fails the build, not the user's phone.
- First-class support for the exact M1 stack: Compose, Room, WorkManager
  (`@HiltWorker`), multi-module graphs, and instrumentation testing
  (`@HiltAndroidTest`), which the M1 exit criteria lean on heavily.
- It is the Android platform's standard; documentation, tooling and hiring-grade
  familiarity all favour it for a project expected to live through M4.

Koin's advantages (lighter setup, pure-Kotlin DSL, no codegen) were weighed and
set aside: its reflection/service-locator model defers wiring errors to runtime,
which is the wrong failure mode for a fail-closed security-sensitive app.

## Consequences

- M1 build gains KSP and Hilt's compiler; build times grow modestly.
- M0's manual construction (lazy `SmsRoleManager`, singletons such as
  `ReceivedSmsLog`) is replaced by injected bindings as code moves behind
  repositories in M1; `ProviderAccessAudit` stays a plain object (it is a
  proof mechanism, not a service).
- Test source sets standardise on Hilt's testing support from M1 onward.
