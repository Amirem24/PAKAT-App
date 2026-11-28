# M0 — Default SMS Role Release Gate — Validation Checklist

Working document for the M0 exit criteria (spec 04 — M0). Every box must be checked
with evidence before M1 provider-dependent development starts. This file is the
signed checklist required by the last M0 criterion.

## Device under test

| Field | Value |
|---|---|
| Model | (e.g. Samsung Galaxy A52s) |
| Android version / API | (e.g. Android 14 / API 34) |
| Build fingerprint | `adb shell getprop ro.build.fingerprint` |
| 16KB page size enforced? | yes / no (Android 15+ emulator or device) |
| SIM | active Iranian SIM, dual-SIM info |
| APK | `app-0.1.0-m0` sideloaded, applicationId `com.pakat.app` |

## Exit criteria

- [ ] 1. Clean install + sideload on a real Android 11 (API 30) device.
- [ ] 2. Install and smoke-run on a newer Android in the support range (preferably
      API 37) and at least one other OEM implementation.
- [ ] 3. Install and run on at least one 16KB-page-size-enforcing device/emulator
      (Android 15+).
- [ ] 4. Before the role: only the explainer screen is visible; an
      instrumentation/spy check proves zero queries against the SMS/MMS provider.
- [ ] 5. User can set PAKAT as Default SMS from the system role picker; app
      verifies the state via `RoleManager` (screen shows "Held").
- [ ] 6. After the role: a real SMS is received, inserted into the Telephony
      Provider by PAKAT and read back; receiver + permissions exactly per the
      Android contract. Diagnostics "Receive log" shows `provider: inserted`.
- [ ] 7. A real SMS is sent from the active SIM and the sent callback is recorded;
      "Delivered" is only claimed with a valid network report.
- [ ] 8. Role denied / later / revoked / transferred to another app / re-granted —
      no unauthorized provider operation remains.
- [ ] 9. READ_SMS/RECEIVE_SMS behavior on a sideloaded APK (hard-restricted
      permission allowlisting via the default-SMS role) verified on a real device.
- [ ] 10. Results recorded: device model, Android version, build fingerprint,
       granted permissions, redacted video/logs, and this signed checklist committed
       under `docs/milestones/`.

## Evidence log

Append dated entries below. Logs must be redacted — no real message text, full
numbers or OTPs (spec 04 §1).

| Date | Criterion | Evidence (redacted) | Notes |
|---|---|---|---|
| | | | |

## Sign-off

- Validated by: ____________  Date: ____________
- All ten criteria checked: yes / no
- If no — M0 remains the blocking gate for provider-dependent M1 work.
