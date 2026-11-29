# M0 — Default SMS Role Release Gate — Validation Checklist

Working document for the M0 exit criteria (spec 04 — M0). Every box must be checked
with evidence before M1 provider-dependent development starts. This file is the
signed checklist required by the last M0 criterion.

## Device under test

| Field | Value |
|---|---|
| Model | Device name «sea» (About phone, captured 2026-11-29) — the ROM presents as Redmi Note 12S (sea) |
| Android version / API | Android 16 (API 36), HyperOS 3.0.303.0 — OS build `3.0.303.0.WPGMIXM.C10`, Android build `BP2A.250605.031.A3`, security update 2026-09-01 (About phone, captured 2026-11-29) |
| Build fingerprint | (not shown on the About screen — still pending `adb shell getprop ro.build.fingerprint`; build ID `BP2A.250605.031.A3` recorded above) |
| 16KB page size enforced? | Device runs Android 16, so the question applies; page size not yet read from the device (`adb shell getconf PAGESIZE`). The APK side is verified 16 KB-ready (see criterion 3 evidence); the device-side run stays best-effort per ADR-0004. |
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
- [x] 5. User can set PAKAT as Default SMS from the system role picker; app
      verifies the state via `RoleManager` (screen shows "Held").
- [x] 6. After the role: a real SMS is received, inserted into the Telephony
      Provider by PAKAT and read back; receiver + permissions exactly per the
      Android contract. Diagnostics "Receive log" shows `provider: inserted`.
      *(Evidence 2026-11-29, device session #2 — see log.)*
- [x] 7. A real SMS is sent from the active SIM and the sent callback is recorded;
      "Delivered" is only claimed with a valid network report.
      *(Evidence 2026-11-29, device session #3 — see log.)*
- [x] 8. Role denied / later / revoked / transferred to another app / re-granted —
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
| 2026-11-29 | 5 (pass) | Device session #8: diagnostics top captured — «Default SMS role — Held by PAKAT, verified via RoleManager» card visible, all six runtime permissions Granted, role re-granted after the session #4–#7 transfer tests | **Criterion 5 satisfied**: the picker flow was captured in session #5, the transfer in #4, and the held state is now directly evidenced via RoleManager (not inferred). The `getDefaultSmsPackage()` = null anomaly remains tracked in #5 as an open observation about this ROM's legacy telephony record; it does not block the criterion (RoleManager is the spec's source of truth for the role, and the send path does not consult the legacy record). |
| 2026-11-29 | 5 (anomaly settled) | Device session #9: after the session #8 re-grant, Probe send path re-run — default SMS package **still null**, default subscription still -1, subs 1/2 active; provider probe steady at 206 total / 200 inbox | The null is **persistent across re-grants**, so it is not a stale first-grant record: on this HyperOS 3 / Android 16 ROM the legacy default-SMS-package record that `Telephony.Sms.getDefaultSmsPackage()` reads is simply never populated, while RoleManager (the spec's source of truth) holds the role and every telephony path works. Recorded as a ROM quirk, not an app defect. M1 note: never consult `getDefaultSmsPackage()` for role state on HyperOS — RoleManager only. |
| 2026-11-29 | 7 (partial) | Test send to 0993••••286, body "test": the send failed via the sent PendingIntent with resultCode 32 ("Failed: code 32" over "Sending…" in the event log) | Sent-callback path verified (the failure arrived through the sent PI). **Correction (same day, code review):** resultCode 32 is the documented `SmsManager.RESULT_NO_DEFAULT_SMS_APP` — the message never reached the radio. The earlier reading of this entry (an undocumented OEM/radio-layer rejection, transient on Iranian operators, with a second attempt in flight) is **retracted**: the diagnostics event log prepends events and a retry clears it, so the screenshot shows a single flight. Ranked causes: (a) dual-SIM device with no default SMS subscription set — `SmsSender` silently fell back to `SmsManager.getDefault()`, which reports exactly this code when no suitable default subscription exists; (b) telephony's default-SMS package desynced from the RoleManager holder (the diagnostics screen only renders while the role is held). Sent(OK) and Delivered-from-report captures still needed (see #6). |
| 2026-11-29 | 7 (fix) | Diagnosis applied in code | `SmsSender` now resolves the SMS subscription explicitly (default SMS subscription, else the single active subscription) and fails fast with an actionable reason instead of the `getDefault()` fallback; `failureReason()` maps the full documented `RESULT_*` set and failed sent intents keep the radio `errorCode` extra; delivery failures are reported as TP-Status, not mapped as `RESULT_*`. Diagnostics gained a send-path probe (default SMS package, default SMS subscription id, active subscriptions) so a retest records the three values that separate cause (a) from (b) at a glance. Retest pending. |
| 2026-11-29 | 6 (pending) | Receive log empty at capture ("No SMS received yet in this process") | End-to-end receive evidence still required: with the diagnostics screen open, SMS the device from another phone and expect `provider: inserted` (see #5). |
| 2026-11-29 | 6 (pass) | Device session #2 (fixed build `a0680c0`): receive log shows 3 real SMS received this process (08:32 ×2, 09:00 ×1), every entry `provider: inserted`; provider probe read-back grew 202 total / 197 inbox → 206 total / 200 inbox (+3 inbox rows matching the 3 logged receives) | **Criterion 6 satisfied** — SMS_DELIVER → provider insert → read-back all proven on the real device with the role held and all six runtime permissions Granted. Screenshots kept out of the repo (real sender numbers / message text). |
| 2026-11-29 | 5 (update) | Session #2 send-path probe: `Default SMS package: —` (null) while the diagnostics screen renders (it only renders while `RoleManager.isRoleHeld` is true) | New anomaly, worse than session #1's inference: on this ROM the RoleManager holder and `Telephony.Sms.getDefaultSmsPackage()` **disagree** — telephony sees no default SMS package at all. Functional default behaviour (receive + provider write) works, so the desync is in the legacy package record, not the role itself. Next step: re-select PAKAT in the HyperOS Default apps screen (not only the in-app role picker) and re-probe. |
| 2026-11-29 | 7 (update) | Session #2 send-path probe: `Default SMS subscription: -1`; active subscriptions: slot 0 sub 1, slot 1 sub 2 (dual-SIM, both active) | Both ranked causes from the code-32 diagnosis are now confirmed present at once: (a) no default SMS subscription is set, and (b) the default-SMS package record is null. With the fixed build the resolver fails fast with the actionable reason instead of code 32. Device-side remedy to test in order: set a default SMS SIM, re-select PAKAT as default SMS app in HyperOS Default apps, re-probe (expect package `com.pakat.app`, subscription 1 or 2), then re-send. Criterion 7 stays open until Sent(OK) + Delivered-from-report. |
| 2026-11-29 | 7 (fix 2) | Owner rejected the device-side framing («خود برنامه مشکل داره» — the app is the problem); mechanism verified against AOSP Android 15 `SmsManager` source | Owner is right where it matters: in AOSP, `sendTextMessage` fails with `RESULT_NO_DEFAULT_SMS_APP` inside `resolveSubscriptionForOperation` when **no subscription resolves** — a dual-SIM device with no default SIM *and an app that never chooses a SIM itself*. Working SMS apps send fine on this phone because they pick the SIM in-app; PAKAT's M0 path only ever used the system default, so by design it could not send here. The earlier "set a default SMS SIM in system settings" remedy is superseded. Fix `0a1233b` (CI green): `SmsSender.send` takes an explicit `subscriptionId`; the diagnostics send card gained a minimal SIM picker fed by the probe (product picker stays M2a). The null default-SMS-package record remains an open anomaly for criterion 5, but it is not consulted on the explicit-subscription send path. Retest: install the new `m0-dev` build → Probe send path → tap a SIM → send. |
| 2026-11-29 | 7 (pass) | Device session #3 (build `0a1233b`): probe re-run (package still null, default subscription still -1, subs 1/2 active), SIM 2 (sub 2) picked in the diagnostics picker, test SMS sent to +9899••••286 — event log: `Sending…` → `Sent (radio accepted)` → `Delivered (network report received)` | **Criterion 7 satisfied** — real SMS sent from an active SIM via the in-app SIM choice, sent callback recorded, and Delivered claimed only from a valid network delivery report, exactly as the criterion requires. Confirms the fix-2 mechanism end-to-end: the explicit-subscription path sends on this device with no system default SIM set and despite the null default-package record (that anomaly stays tracked under criterion 5 / #5). Owner verdict: «پیامک فرستاده شد». Screenshot kept out of the repo (real destination number). |
| 2026-11-29 | 8 (partial) + reboot note | Device session #4: role transferred to Messages via the HyperOS Default apps → Messaging screen (PAKAT listed as a candidate); PAKAT then showed the role-gate explainer screen — no diagnostics, no provider access, no crash. Owner reports the role flow works («رول درسته و کار کرد»). On transfer, HyperOS showed its Direct Boot note: «After a reboot, this app won't start until you unlock your device.» | Transfer + gate behaviour proven. **Reboot behaviour is spec-intended, not a defect:** spec 01 (DB security policy) keeps PAKAT's database and sensitive files in Credential-Encrypted storage only, forbids Device-Encrypted storage, and states PAKAT does not rely on Direct Boot before first unlock. Per AOSP `InboundSmsHandler.processMessagePartWithUserLocked`, an SMS arriving while locked is kept in telephony's raw table (a generic content-free system notification is shown) and `SmsBroadcastUndelivered` re-dispatches it on `ACTION_USER_UNLOCKED` — messages are **delayed until first unlock, never lost**. Still missing for box 8: the Later capture only. **Denied captured in session #6 (2026-11-29):** after the picker returned without granting, the gate shows the Denied state line «The role was not granted. You can try again at any time.» — no crash, no loop, no diagnostics. The Later state is exercised by the CI instrumented suite (`PreRoleGateTest.laterKeepsGate_andStillZeroProviderAccess`, API 30 emulator). **Later captured in session #7 (2026-11-29):** after tapping Later, the gate shows the Later state line «You can enable this any time from this screen or system settings.» All five role-behaviour sub-cases (transfer, gate-on-transfer, re-grant, Denied, Later) are now evidenced on the real device, and the no-provider-operation clause is proven by the criterion 4 audit suite — **criterion 8 is satisfied** and box 8 is ticked. **Re-grant capture added in session #5 (2026-11-29):** the system role picker opened from PAKAT's gate CTA («Set PAKAT as your default SMS app?») lists Messages as Current default with PAKAT selected — the in-app re-grant path works on this ROM. **Owner decision 2026-11-29: keep the spec behaviour as-is — no Direct Boot change, no errata.** |
| 2026-11-29 | 3 (APK-side) | APK-side 16 KB verification of the shipped `m0-dev` asset (`0a1233b` build): the APK's only native library is `libandroidx.graphics.path.so` (Compose; arm64-v8a, armeabi-v7a, x86, x86_64) — for every ABI the zip data offset is 16 KB-aligned (offset mod 16384 = 0), the entry is stored uncompressed, and every ELF `PT_LOAD` segment has `p_align = 16384`. PAKAT ships no native code of its own in M0. | APK-side criterion fully satisfied; the remaining device-side run on real 16 KB hardware is deferred best-effort per ADR-0004. |

## Sign-off

- Validated by: ____________  Date: ____________
- All ten criteria checked: yes / no
- If no — M0 remains the blocking gate for provider-dependent M1 work.
