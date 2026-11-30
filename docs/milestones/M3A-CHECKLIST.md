# M3a Checklist — Rule Engine, OTP Guard, Advisory Mode

Spec: docs/specs/04-IMPLEMENTATION-PLAN.md §M3a (exit criteria),
docs/specs/02-AI-CORE-SPEC.md §3–4, §7–11. Plan:
PAKAT-M3a-Plan.md (goal workspace). All criteria are checked against
evidence (CI runs, tests, code paths), not intentions.

## Scope as built

- PRs #56–#62: verdict model + declarative rule-pack format with a
  strict parser; pure RuleEngine (weak-signal caps, threat floor);
  OtpGuard (protected gate + warning flags); sender reputation
  (DB v13); the analysis pipeline (DB v14 verdict storage, worker,
  backfill, idempotent reputation counting); Advisory UX (labels,
  warning + why-dialog from real reason codes, manual per-message
  quarantine, not-spam feedback); AI Core package chain (pure-Kotlin
  Ed25519, installer with atomic staging/rollback, consent-gated
  Wi-Fi-first updater, Settings surface).
- PAKAT-AI-Core: release `ai-v1.0.0` published — signed index at
  `updates/stable/ai-core.json` (+ detached `.sig`), package
  `pakat-ai-core-1.0.0.pakat-ai` (SHA-256 `ec2effdb…41376`),
  key-id `pakat-ai-2026-1`, `protection.eligible=false`. The private
  key is owner-held outside both repositories.

## Exit criteria (doc 04 §M3a)

- [x] **All inference on-device; no network before onboarding
  consent.** Analysis is local code over Provider text; the only
  networking code in the app is `AiCoreUpdater` (verified by grep:
  no other `HttpURLConnection`/`URL(` call sites), and it returns
  before any fetch unless the user's consent setting is on. Its
  requests are body-less GETs of a fixed index/package — no SMS
  text, numbers or profile data can leave the device through it.
- [x] **No executable payloads in AI packages.** The installer
  accepts an exact four-path allowlist (manifest, rules, signature,
  digests); any other entry rejects the archive. Declarative JSON
  only, parsed by the strict `RulePackJson` (caps on size, rule
  count, pattern/regex length; unknown keys tolerated, unknown
  match types rejected).
- [x] **OTP test battery.** `OtpGuardTest` (11 tests) implements the
  spec matrix: valid bank OTP; OTP from an unknown sender; a promo
  from the same sender as a protected OTP (not protected); sender-ID
  content mismatch (spoof signal); USSD action with no URL; call
  request; OTP-sharing request; warnings on protected messages.
  `OtpDetectorTest` covers extraction incl. the sentence-period case.
- [x] **Protected gate is not overridable.** `protectedTransactional`
  is a first-class verdict field set by OtpGuard before the engine
  runs; the engine cannot clear it, reputation counting excludes
  protected verdicts (`ReputationCalculatorTest`), and no UI path
  moves a protected message automatically.
- [x] **No automatic quarantine in Advisory; manual quarantine is
  message-level and feedback is recorded.** `setQuarantined` is only
  called from the thread screen's long-press actions; not-spam is
  stored on the metadata row and dismisses the warning while the
  verdict stays on record. (On-device spot-check joins Amir's gate
  list.)
- [x] **Reputation counting is quarantine-independent.** Counting
  happens at analysis time from the verdict alone
  (`MessageAnalysisRepository`), in Advisory, with burst (≥5 risky /
  10 min) and sustained (≥10 risky / 24 h) windows unit-tested in
  `ReputationCalculatorTest`.
- [x] **MMS text gets labels/warnings only.** MMS candidates are
  analysed from subject + text parts and stored identically to SMS;
  nothing in the pipeline moves or hides an MMS.
- [x] **AI/DB failure never deletes, blocks or quarantines; the
  effective verdict is Unknown.** Analysis runs after Provider
  insert; every analysis repository path is fail-soft
  (runCatching → no verdict stored → UI shows nothing); the M1
  `DbFailureMatrixTest` covers the DB side.
- [x] **Package security tests: corrupt / incomplete / old /
  tampered.** `AiCoreInstallerTest` on the API 30 emulator:
  stage+activate, anti-downgrade rejection, rollback restore,
  wrong-key signature, stale digests (tampered rules), wrong
  package hash; missing manifest/signature/digests/rules each
  reject in `stagePackage`. `RulePackTest` covers schema limits.
  Ed25519 itself is vector-tested (RFC 8032 vectors 1+3 and an
  OpenSSL-generated vector) in `Ed25519Test`.
- [x] **No personal data in the public repo or release assets.**
  The published pack contains only the generic baseline rules; the
  test fixtures are synthetic (openssl-generated keys, the baseline
  rules); no user SMS/numbers appear anywhere in either repo.

## Deviations and carried items (named, not silent)

- **Macrobenchmark binding gate (deferred at M1, re-evaluated
  here): still not implemented.** Doc 04 §(performance) asks from
  M3a for a light CI benchmark of the AI fast path with a >10%
  regression merge block. Building a stable emulator benchmark gate
  is its own work item; the analysis path is asynchronous and off
  the receive path, so user-visible latency risk is low. Carried to
  M4 (release readiness, where performance is an exit theme) as an
  accepted deviation.
- **CI test-gap found and fixed in this milestone:** `:core:domain`
  is a pure-JVM module whose tests never ran under
  `testDebugUnitTest`; PR #62 added `:core:domain:test` to CI. The
  first real run surfaced and fixed three latent defects
  (OtpDetector sentence-period codes, categorizer bulk-sender
  handling, a corrupt hand-typed test vector). All domain suites
  from M2b–M3a now run and pass in CI.
- **Baseline pack ships an empty `transactionalSenders` list on
  purpose** — entries arrive via signed packs, never invented
  locally. OTP-pattern criteria protect real bank OTPs without it.
- **Onboarding consent surface** is the Settings switch in M3a (the
  updater is inert while it is off); a first-run onboarding flow is
  part of the later design pass.
- **Device gates still owed by Amir** (CI cannot prove these):
  advisory labels/warnings on real inbox messages; manual
  quarantine + not-spam on device; the AI Core update check
  end-to-end (consent → check → pack 1.0.0 installs); plus the
  carried M2b/M2c gates (MMS send E2E, tapback spot-check,
  notification matrix, scheduled-across-reboot, search on the real
  inbox).

## Verdict

M3a is implementation-complete against doc 04's exit criteria, with
the one named deviation above (macrobenchmark gate → M4). v1 is
shippable from the AI side in Advisory mode once Amir's device gates
pass; M3b (ML + calibration) and M3c (Protective) follow their own
gates and ship through AI Core releases without an APK change.
