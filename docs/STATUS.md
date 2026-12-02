# PAKAT — Project Status

Live status record, reconciled against the merged code and the
milestone checklists on 2026-12-02 (issue #107). The README is
intentionally minimal by owner decision (2026-12-02) and carries no
status detail; this file is the contributor-facing source of truth
for what is implemented, what is test-covered, and what has actually
been validated on a physical device. Nothing below is marked
device-validated without an owner device gate on record.

## Architecture (as built)

Multi-module Gradle build (`settings.gradle.kts`):

| Module | Contents |
|---|---|
| `:app` | Application shell, Compose UI, workers, notifications |
| `:core:domain` | Pure Kotlin/JVM domain: models, rule engine, OTP guard, fusion, message state model |
| `:core:data` | Room-on-SQLCipher stores, repositories, AI Core installer/updater, FTS index |
| `:core:telephony` | Telephony Provider access, SMS/MMS send/receive, system block gateway |
| `:core:designsystem` | UI Override v2 tokens, squircle shapes, motion/haptics, shared components, Vazirmatn |

DI is Hilt (ADR-0005); applicationId `com.pakat.app` (ADR-0006).
Version: single source in `gradle.properties` (currently 0.4.0);
every user-visible PR bumps `pakatVersionCode`.

## Milestone status

Legend: **Implemented** = merged to main · **Tests** = automated
coverage in CI · **Device** = validated on the owner's phone
(Redmi/sea, HyperOS 3 / Android 16) with evidence recorded.

| Milestone | Implemented | Tests | Device | Notes |
|---|---|---|---|---|
| M0 role gate | Yes | Yes (instrumented zero-provider-access proof) | **Signed off 2026-11-29** | Criteria 5–9 passed on device, 4 in CI; 1–3 deferred best-effort per ADR-0004. See M0-CHECKLIST.md. |
| M1 secure foundation | Yes | Yes | **Signed off 2026-11-29** | Owner gate passed in full. |
| M2a MMS/groups/SIM | Yes | Yes | Partial | MMS receive is carrier-unverified in fact; MMS send E2E still owed. The §7.5 blocked-senders screen was built later (UI v2 Rules page). |
| M2b conversation management | Yes | Yes | **Gate passed 2026-11-30** | Folders, trash, reactions, MMS send wiring. |
| M2c search/contacts/notifications | Yes | Yes | Partial | Device gates still owed: search on the real inbox, notification matrix, scheduled send across reboot. Carried: 50k-message indexing evidence, MMS scheduling. Search filters completed later via issue #114. |
| M3a rules + Advisory | Yes | Yes | Partial | Device round-1 defects fixed in PR #64; owner retest owed. |
| M3b ML model + personalization | Yes | Yes (§5.4 precision gate reproduced through the app path) | Partial | Device gates owed: fusion labels on real messages, AI Core update 1.0.0 → 1.1.0, personal-profile effect. |
| M3c Protective mode | Yes | Yes | Not yet | All Protective device gates owed (auto-quarantine, suppression, OTP exemption, counters). |
| M4 release readiness | No | — | — | Blocked on the owner's formal signing-key decision; carries the macrobenchmark gate (#112), the device matrix (#113) and encrypted backup (#115). |

UI: the v1 TextSentry pass completed 2026-12-01 and was superseded
the same day by UI Override v2.0. v2 steps V2-1…V2-8, V2-9a/V2-9b,
the compose-new-message flow and the Appearance settings group are
implemented and published; V2-9 remainder (Contacts, Settings,
Onboarding) and V2-10 (platform/a11y/verification) are pending.

## Feature matrix

| Feature | Source | Automated tests | Device status |
|---|---|---|---|
| Default-SMS role gate | `app/ui/RoleGateScreen.kt`, telephony | PreRoleGateTest | Validated (M0) |
| Inbox + conversation UI | `app/ui/ConversationListScreen.kt`, `ConversationScreen.kt` | unit (ordering/categorizer) | Validated (M2b gate) |
| Live inbox/thread sync (#110) | `app/ui/ProviderObserver.kt` | CI compile + suites | Check owed |
| Inbox pagination (#108), history paging (#109) | repository `limit` contracts | CI suites | Check owed |
| FTS search + filters (#114) | `:core:data` SearchIndexRepositoryImpl, SearchQueryBuilder | FtsIndexTest (instrumented), SearchQueryBuilderTest | Check owed on real inbox |
| Folders / trash / reactions | `:core:data` repositories | unit + instrumented | Validated (M2b gate) |
| MMS send/receive | `:core:telephony` (Fossify mmslib) | instrumented compile | Send E2E owed; receive carrier-unverified |
| Scheduled messages | `:core:data`, ScheduledSendWorker | unit (time model) | Reboot check owed |
| Rule engine + OTP Guard | `:core:domain` | JVM suites incl. OTP matrix | Advisory labels check owed |
| ML model + calibration | `:core:domain` LinearModel/RiskCalibrator | §5.4 gate reproduction test | Check owed |
| Personal AI Profile | `:core:domain` FtrlProfile, `:core:data` | JVM suites | Effect check owed |
| Protective auto-quarantine | `:core:domain` AutoQuarantinePolicy | JVM veto-matrix tests | All gates owed |
| AI Core signed updates | `:core:data` AiCoreInstaller/Updater | instrumented installer suite | Update E2E owed |
| Rules (Allow/Block) | `app/ui/RulesScreen.kt`, SystemBlockService | CI suites | Check owed |

## Known deviations and open risks

- **Sender-risk calibrator term masked** in feature schema v1
  (spec 02 §8.2 mask rule; not estimable from the offline dataset).
- **Model architecture is linear/fastText-like**, one of the
  candidates spec 02 §5.2 lists; LiteRT was not adopted.
- **Trash refuses threads containing MMS** (`ContainsMms`) until
  AEAD attachment capture exists.
- **MMS scheduling** is not built (SMS-only scheduling shipped).
- **Search SIM/media filters** are not built: the index holds SMS
  text only, so such filters could only fake results (issue #114).
- **No master AI on/off switch or sensitivity slider**: the
  baseline has no such state; fake controls are refused by policy,
  and UI v2 deletes those v1 items itself.
- **[F-1] Promotions→Junk switch** and **[F-2] guided-setup
  onboarding page 4** await owner decisions (UI v2 plan).
- **Protective mode has no terminal Junk location**: policy-passing
  high-risk messages go to pending-review quarantine
  (`docs/design/message-state-model.md` records the mapping).
- **Baseline pack `transactionalSenders` is intentionally empty**;
  entries arrive via signed packs only.
- **Macrobenchmark binding gate** carried from M1 to M4 (#112).
- **Formal release signing key**: owner decision open (keep the
  fixed dev key or generate a separate release key); gates M4.
- **Diagnostics screen removed** by owner decision 2026-12-01
  (PR #82); the ProviderAccessAudit used by PreRoleGateTest remains.
- **Issue #3** (SENDTO resolution + RESPOND_VIA_MESSAGE on device)
  remains open pending a guided device session.
