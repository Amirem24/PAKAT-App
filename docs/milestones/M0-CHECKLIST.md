# M0 — Default SMS Role Release Gate — Validation Checklist

Working document for the M0 exit criteria (spec 04 — M0). Every box must be checked
with evidence before M1 provider-dependent development starts. This file is the
signed checklist required by the last M0 criterion.

## Device under test

| Field | Value |
|---|---|
| Model | (pending — fill from device Settings / adb) |
| Android version / API | (pending — status-bar UI indicates Android 13+; exact version defines the M0.7 16KB scope) |
| Build fingerprint | (pending: `adb shell getprop ro.build.fingerprint`) |
| 16KB page size enforced? | (pending — applies only if the device is Android 15+) |
| SIM | dual-SIM device (two signal indicators), active Iranian SIM, 4.5G data |
| APK | `pakat-0.1.0-m0-debug.apk` sideloaded (sha256 5ac18ac…7409), versionName `0.1.0-m0`, applicationId `com.pakat.app` |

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
| 2026-11-29 | 5 (partial) | Redacted screenshot (kept out of the repo — contains a real MSISDN): diagnostics screen shows all six runtime permissions Granted; Telephony probe reads "SMS rows: 202 total / 197 inbox" | Role inferentially held — hard-restricted READ_SMS/RECEIVE_SMS plus provider read-back are only possible while the Default SMS role is held on a real device. RoleGate "Held" capture and picker flow still pending. Owner reports the app behaves correctly. |
| 2026-11-29 | 7 (partial) | Test send to 0993••••286, body "test": first attempt failed via the sent PendingIntent with resultCode 32 ("Failed: code 32"); second attempt in flight ("Sending…") at capture | Sent-callback path verified (the failure arrived through the sent PI). resultCode 32 is outside SmsManager's documented RESULT_ERROR_* set — an OEM/radio-layer rejection, typically transient on Iranian operators. Sent(OK) and Delivered-from-report captures still needed (see #6). |
| 2026-11-29 | 6 (pending) | Receive log empty at capture ("No SMS received yet in this process") | End-to-end receive evidence still required: with the diagnostics screen open, SMS the device from another phone and expect `provider: inserted` (see #5). |

## Sign-off

- Validated by: ____________  Date: ____________
- All ten criteria checked: yes / no
- If no — M0 remains the blocking gate for provider-dependent M1 work.
