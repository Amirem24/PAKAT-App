# ADR-0004: M0 device-matrix criteria are best-effort; the gate closes on real-device + emulator evidence

- **Status:** Accepted
- **Date:** 2026-11-29
- **Milestone:** M0
- **Related spec sections:** spec 04 — M0 exit checklist items 1–3 and 10

## Context

The M0 exit checklist asks for three device-matrix runs: a clean install on an
Android 11 (API 30) device (item 1), a run on a newer Android version and a
second OEM (item 2), and an install/run on a 16 KB page-size device (item 3).
The project's hardware reality is a single physical phone (cross-flashed
HyperOS 2.0 / Android 15), which has already produced the behavioural evidence
for items 5–8: role grant and transfer, receive with Provider insert and
read-back, send with an explicit in-app SIM choice through Sent and Delivered,
and the role gate on transfer.

No second physical device exists, and none is planned for M0. Holding the
blocking M0 gate open indefinitely for hardware that is not coming would stall
M1 without adding evidence. Two of the three matrix items also have strong
non-device evidence available now:

- **API 30 (item 1):** the instrumented suite (M0 criterion 4 proof) runs the
  real app on a stock API 30 emulator in CI on every push — clean install,
  role gate, role grant, and Provider probe are all exercised at the exact
  minSdk floor.
- **16 KB page size (item 3):** the shipped APK was verified directly on
  2026-11-29: its only native library (`libandroidx.graphics.path.so`, from
  Compose, all four ABIs) is stored uncompressed at a 16 KB-aligned zip
  offset (offset mod 16384 = 0) and every ELF `PT_LOAD` segment has
  `p_align = 16384`. PAKAT ships no native code of its own in M0.

## Decision

M0 sign-off (checklist item 10) proceeds on: the owner's real-device evidence
for the behavioural criteria (5–8), the CI API 30 emulator suite for item 1's
floor behaviour and item 4's zero-access proof, and the APK-side verification
for item 3. Physical-device runs for items 1–3 are deferred as **best-effort**:
they are to be captured opportunistically if a suitable device becomes
available, and the full matrix is revisited at the M4 release gate, where it
belongs to release validation rather than a role-contract milestone.

## Consequences

- M0 can close and M1 can start; the gate's purpose (proving the Default SMS
  role contract on a real device) is fully met.
- Residual risk is explicit: OEM variance beyond HyperOS and real 16 KB
  hardware behaviour remain unproven until a second device is tested. Any
  future crash report from another OEM reopens this ADR's deferral.
- The CI emulator job becomes a permanent part of the gate: if it goes red,
  M0's item 1/4 evidence is stale and must be treated as such.
