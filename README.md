# PAKAT (پاکت) — Android Application

**Repository:** `PAKAT-App` — **Private** during personal development (spec 01 §14.1).
Public release is a separate, explicit owner decision.

Privacy-first native Android SMS/MMS app for Iran. Kotlin + Jetpack Compose + Material 3.
The Telephony Provider stays the source of truth for messages; a SQLCipher-encrypted
Room database holds PAKAT metadata only (M1+). AI spam/phishing detection runs on-device
and is updated independently through the public [PAKAT-AI-Core](https://github.com/Amirem24/PAKAT-AI-Core) repository.

## Status

| Milestone | Scope | State |
|---|---|---|
| **M0** | Default SMS Role Release Gate — minimal APK, role flow, real-device telephony proof | **In progress** |
| M1 | Secure infrastructure + basic messaging (SQLCipher/Room, UDH, fail-open/fail-closed, SIM foundation) | Blocked by M0 gate |
| M2a/M2b/M2c | MMS/groups/SIM UX · conversation management · search/contacts/notifications | Planned |
| M3a/M3b/M3c | Rule engine + OTP Guard + Advisory mode (v1 AI) · ML + calibration · Protective mode | Planned |
| M4 | Backup/restore, release readiness | Planned |

Full milestone plan with exit criteria: [`docs/specs/04-IMPLEMENTATION-PLAN.md`](docs/specs/04-IMPLEMENTATION-PLAN.md).

## What is in this repo right now (M0)

- Minimal single-module Gradle project (`minSdk 30`, `compileSdk/targetSdk 37`) with a
  **temporary, swappable applicationId** (`gradle.properties` → `pakat.applicationId`, ADR-0001).
- Complete Default-SMS manifest contract (spec 01 §5.2): `SMS_DELIVER` and
  `WAP_PUSH_DELIVER` receivers with protected permissions, `SENDTO` activity,
  `RESPOND_VIA_MESSAGE` service, `ACTION_DEFAULT_SMS_PACKAGE_CHANGED` handling.
- Role gate screen: explainer + CTA only, **zero provider access before the role is held**
  (spec 01 §5.1). States: Granted / Denied / Later / Revoked.
- Diagnostics screen (post-role): runtime permission checks, provider read probe,
  real SMS send with sent/delivered callbacks, receive log fed by the receiver.
- Receive path: fail-open provider insert with conservative duplicate check, basic notification.
- Send path: the SMS subscription is explicit — the sender's SIM choice when
  given (the diagnostics screen carries a minimal picker; the product picker is
  M2a), otherwise the default SMS subscription, else the single active
  subscription. An SMS app must not depend on a system default SIM: inside
  `SmsManager` an unresolved subscription fails the send with
  `RESULT_NO_DEFAULT_SMS_APP` before it reaches the radio. Then sent via `SmsManager`
  (`getSmsManagerForSubscriptionId` on API 31+, `getDefault()` on API 30),
  UCS-2 multipart via `divideMessage`;
  Delivered is reported only from a valid network delivery report (product principle 12).
- Platform compliance: edge-to-edge + `WindowInsets`, predictive back flag, standard
  SplashScreen, 16KB-page-size-clean (no native libs in M0).

## Build

Requirements: JDK 17, Android SDK with platform 37.

```bash
./gradlew :app:assembleDebug
```

The Gradle wrapper (8.14, distribution SHA-256 pinned) is committed, and CI builds
with the same `./gradlew` (see `.github/workflows/ci.yml`).

**Toolchain pins** (AGP / Kotlin / Compose BOM in `gradle/libs.versions.toml`) are the
M0 scaffold baseline, verified by the first green CI run — see ADR-0003.

## Versioning

The app version lives in exactly one place: `pakatVersionName` / `pakatVersionCode`
in `gradle.properties`. CI names the rolling `m0-dev` assets from it
(`pakat-<versionName>-…apk`) — never hard-code a version anywhere else.

- Minor (`0.X.0`) bumps per milestone generation (M0 = 0.1 … M3/UI era = 0.4);
  patch (`0.X.Y`) per step or fix.
- `versionCode` increases with every published build and is bumped in the same PR
  that changes user-visible behaviour.
- `1.0.0` is reserved for the M4 release.

## Repository rules (enforced)

- No real SMS content, OTPs, phone numbers or contact data in code, fixtures, CI or docs —
  synthetic test data only (spec 04 §1).
- No signing keys, PATs or credentials ever (spec 01 §14.3/§14.5) — `.gitignore` blocks them.
- Releases are tagged `app-vX.Y.Z` (this repo only; AI Core releases are `ai-vX.Y.Z`
  in the AI Core repo).
- Every architecture decision gets an ADR in [`docs/adr/`](docs/adr/README.md);
  every spec change lands in the spec Change Log.

## Documentation

- Specification pack v1.3.0: [`docs/specs/`](docs/specs/)
- Architecture Decision Records: [`docs/adr/`](docs/adr/README.md)
- M0 exit checklist (device validation evidence): [`docs/milestones/M0-CHECKLIST.md`](docs/milestones/M0-CHECKLIST.md)

## License

Not decided yet — tracked as open item 4 in the spec README. No code from this repo
may be redistributed until a license is chosen.
