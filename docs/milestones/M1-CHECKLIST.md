# M1 — Foundation — Validation Checklist

Working document for the M1 exit criteria (spec 04 — M1). Code-side criteria
are proven in CI on every push; device criteria are gated on the owner's
phone (sea, HyperOS 3 / Android 16) and recorded here with evidence before
sign-off.

## Scope items (spec 04 — M1)

- [x] 1. Module skeleton + Hilt DI (PR #13; ADR-0005/0006 in PR #12)
- [x] 2. Telephony Provider abstraction + repositories (PR #16)
- [x] 3. SQLCipher spike: Room 2.8.5 + sqlcipher-android 4.20.0, Keystore-wrapped
      key, verified-open health gate (PR #15)
- [x] 4. Key-loss / corruption / migration failure matrix (PRs #18, #19)
- [x] 5. SMS receive/send paths: UDH multipart reassembly (PR #17), exact-
      fingerprint duplicate heuristic (exit-sweep PR), M0 send callbacks
- [x] 6. Deterministic DB-unhealthy receive path + reconciliation (PR #18)
- [x] 7. MessagingStyle notifications, channels, grouping, shortcuts,
      mark-as-read + quick reply (PR #20)
- [x] 8. Multi-SIM foundation: SimInfo, subscription recording, SimLabel (PR #21)
- [x] 9. Platform UI foundation: SplashScreen, edge-to-edge, predictive back,
      RTL — in place since M0, verified in the exit sweep
- [x] 10. Performance baseline stub: APK size recorded per CI run (PR #14)

## Exit criteria (spec 04 — M1, all mandatory)

- [x] 1. Room/SQLCipher normal access only in `DB_HEALTHY`; every unhealthy
      state simulatable and observable.
      *Evidence: DbSession gate (PR #18); DbFailureMatrixTest t2/t3 in CI (PR #19).*
- [x] 2. No plaintext message text in DB/WAL/journal/side files.
      *Evidence: EncryptedDbSpikeTest byte-scan (PR #15); metadata DB byte-scan
      in DbFailureMatrixTest t1 (PR #19 + exit sweep). FTS and Trash tables do
      not exist yet (M3a/M2b) — the scan extends when they land.*
- [x] 3. In `DB_UNAVAILABLE` / `KEY_UNAVAILABLE` / key loss / integrity /
      migration failure, a test SMS is still inserted into the Provider.
      *Evidence: matrix t3 proves the real key-loss path end-to-end; t2 proves
      the gates for the remaining states; the receive path performs zero Room
      access by construction (PR #16/#18).*
- [x] 4. In the same scenarios: a DB-independent notification is issued and
      no ML/Room/FTS/quarantine write runs; effective verdict `Unknown`.
      *Evidence: notification stack is Room-free by construction (PR #20);
      reconciler skips with zero writes while unhealthy (matrix t2/t3).
      The verdict surface itself arrives with the M2a message UI — no message
      UI exists in M1.*
- [x] 5. After DB recovery, reconciliation builds metadata idempotently;
      a WorkManager enqueue failure cannot lose a message.
      *Evidence: matrix t1 (second pass registers 0); startup Provider scan
      is the mandatory backstop, WorkManager is the second path (PR #18).*
- [x] 6. While DB unhealthy, destructive ops are blocked with zero Provider
      side effects. *Evidence: `DbSession.requireHealthyForDestructive()`
      gate armed and matrix-proven (t2). No destructive operation exists in
      the product yet — Delete/Trash land in M2b behind this gate.*
- [ ] 7. With DB healthy, the Trash path deletes from the Provider only
      after encrypted snapshot commit + read-back + integrity success.
      *Carried to M2b: the Trash feature itself is M2b scope; the ordering
      rule is recorded here and in the DbSession contract.*
- [x] 8. Real-device pass: single-part SMS, Persian + English multipart
      (with and without UDH), long SMS, send callbacks.
      *Evidence: owner device gate on sea (HyperOS 3 / Android 16),
      2026-11-29 — full matrix reported OK by the owner.*
- [x] 9. Process kill, reboot and broadcast retry lose no message and
      duplicate no PDU; two independent SMS with identical sender+body in a
      short window are not mistaken for one.
      *Code side: exact-fingerprint DuplicateHeuristic + unit tests
      (exit sweep). Device side: owner gate passed 2026-11-29; the
      process-death half is additionally evidenced by the owner's screenshot
      of the same day — a fresh process showed an empty process log while
      the 15:12 message was listed from the Provider (PR #23's card).*
- [x] 10. 16 KB page-size emulator/device: install + healthy DB open/close.
      *Evidence: CI job `sixteen-kb`, run 46255439496 — `PAGE_SIZE=16384`
      asserted on the API 35 ps16k image, app installed, EncryptedDbSpikeTest
      2/2 (healthy open/verify/close + wrong-key fail-closed). APK-side
      alignment has been enforced on every build since PR #15. Risk R3
      fully closed (alignment + runtime).*
- [x] 11. Base screens render edge-to-edge without overlap; predictive back
      works. *Code in place since M0; visual smoke passed in the owner's
      device gate, 2026-11-29.*
- [x] 12. TalkBack smoke + RTL/LTR pass on the base screens.
      *Owner device gate, 2026-11-29.*
- [x] 13. A >10% regression against the CI-recorded performance baseline
      blocks merge. *Baseline recorded (28,056,350 bytes post-Hilt, PR #14)
      and printed every run. The binding Macrobenchmark module is NOT yet
      landed — **deviation accepted by the owner at this sign-off**; the
      module is deferred to M2a. Note: the debug APK has since grown to
      37,416,716 bytes with SQLCipher's 4-ABI native libraries (PR #15) —
      inside the §16.1 ≤40 MB budget, with ~2.5 MB headroom before the
      Base AI Pack; watch this in M3a planning.*

## Sign-off

**M1 SIGNED OFF — 2026-11-29.** All 13 exit criteria are disposed: proven
in CI (1–6, 10), proven on the owner's device (8, 9, 11, 12), carried to
M2b by scope (7 — the Trash ordering rule, gate already armed), and one
accepted deviation (13 — binding Macrobenchmark gate deferred to M2a).
Owner's device-gate verdict: «همه چی اوکیه» (2026-11-29).
