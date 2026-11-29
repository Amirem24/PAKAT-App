# M2a checklist — MMS, groups and the SIM experience (spec v1.3.1 doc 04)

Implementation complete 2026-11-29. Dispositions are honest about what
proves what: CI proves construction, the owner's phone proves behaviour,
and surface-dependent evidence is carried into M2b explicitly rather than
claimed here.

## Scope items

| # | Item | Disposition |
|---|------|-------------|
| 1 | SIM data foundation: ThreadMetadata (DB v4), SimPreferences, `SimChoiceResolver` (§6.5 precedence, StoredSimGone — never a silent switch), `SimDisplayName` | **Landed** PR #25, CI green, unit-tested |
| 2 | System Block: `SystemBlockService` (explicit confirmation only — no automatic path exists by construction), `BlockedNumbersGateway` over `BlockedNumberContract`, `blocked_senders` records (DB v5) | **Landed** PR #26, CI green, unit-tested |
| 3 | MMS spike → decision: adopt `org.fossify:mmslib` (Fossify's maintained fork of the Klinker library) instead of an in-house PDU parser | **Done** — spike note in the goal workspace (`PAKAT-M2a-MMS-Spike.md`) |
| 4 | MMS receive: library PushReceiver + TransactionService, `MmsReceiver` as the MMS_RECEIVED policy callback (System Block screening, notification via preview reader) | **Landed** PR #29, CI green. Owner could not test MMS and accepted it on trust (2026-11-29) — **carrier E2E remains unverified in fact** |
| 5 | MMS send | **Deferred to M2b step 5** — the composer is the first send surface; wiring it earlier would ship ungateable code |
| 6 | SIM label / SIM-choice UX surfaces (conversation, composer, settings) | **Carried to M2b step 1** — the APIs landed here; the surfaces are M2b's foundation step |

## Defect found and fixed during M2a

A long Persian carrier multipart landed as 4 separate Provider rows.
Root cause: the §6.1.2 UDH-validated assembler could not parse usable
concatenation fields from this stack's `getUserData()` bytes. Per the
owner's direction (mainstream pattern over spec-literal invention), the
receiver now joins each SMS_DELIVER broadcast's parts into one message —
the QKSMS/Fossify approach (PR #28, after the PR #27 diagnostics build).
**Device gate PASSED** by the owner 2026-11-29. Spec deviation recorded
in the receiver's class documentation.

## APK size (owner directive)

The §16.1 ≤40 MB budget was dropped by the owner (2026-11-29). PR #30
enabled R8 minify + resource shrink and per-ABI splits: the slim arm64
release APK is **4,965,616 bytes** (vs the 38,625,039-byte universal
debug build) and is **device-verified by the owner** — it is now the
default delivery asset on the rolling `m0-dev` release.

## Exit criteria (doc 04)

- E2E SMS/MMS on ≥2 OEMs: **best-effort per ADR-0004** — one owner
  device; group MMS on the owner's carrier untested (recorded gap).
- Dual-SIM real-device matrix: send via SIM 2 proven in M0/M1 gates;
  per-conversation memory + SIM-removal behaviour **carried to M2b**
  (needs the composer surface).
- SIM label visible in conversation/notification/composer/settings:
  **carried to M2b** (surfaces).
- System Block explicit-only: **by construction + unit tests (CI)**;
  on-device effect + in-app unblock **carried to M2b** (needs the
  blocked-senders surface).
- MMS data path ready for the M3a Rule Engine: receive writes go to the
  Provider and metadata registers through reconciliation — **design +
  CI level**, engine itself is M3a.
- Contacts never mutated: **by construction** — no Contacts write path
  exists in the codebase.

## Carried into M2b (explicit)

MMS send wiring; SIM label/choice surfaces; per-conversation SIM device
matrix; System Block device effect + unblock; blocked-senders UI.
See the M2b plan (goal workspace, `PAKAT-M2b-Plan.md`).
