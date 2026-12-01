# M3c Checklist — Protective Mode & Automatic Quarantine

Spec: docs/specs/04-IMPLEMENTATION-PLAN.md §M3c (exit criteria),
docs/specs/02-AI-CORE-SPEC.md §1.1, §8.3–§8.5. Plan:
PAKAT-M3c-Plan.md (goal workspace). All criteria are checked
against evidence (CI runs, tests, code paths), not intentions.

## Scope as built

- PR #73: `ProtectionMode` + `ProtectionGate` — Protective is
  *active* only when the user opted in AND the active AI Core
  pack is eligible, evaluated at decision time. Eligibility: the
  bundled baseline is eligible (artefacts byte-identical to
  ai-v1.1.0, gate passed + app-reproduced); an installed pack's
  eligibility is recorded by the installer from the
  signature-verified index at install and on same-version
  checks, and `rollback()` clears it (fail-closed). Settings
  Protection section (§15): the Protective option is enabled
  only while eligible.
- PR #74: pure `AutoQuarantinePolicy` (every §8.3 gate a veto) +
  DB v16 `quarantinedAuto` + pipeline wiring + dashboard event
  counters. Automatic quarantine never trains the Personal AI
  Profile; a user release / not-spam of an auto-quarantined
  message keeps its normal profile learning and is counted.
- PR #75: notification suppression — the insert surfaces the new
  Provider row id end-to-end (InsertResult → receiver →
  notifier port); in Protective, the notifier analyses exactly
  that message first (`analyzeOne`) and posts nothing when it
  was auto-quarantined. Fail-open: any failure notifies normally.
- This PR: the Settings dashboard counters (auto-quarantined /
  released / reported false positives).

## Exit criteria (doc 04 §M3c)

- [x] **Auto-quarantine only behind every gate; Banking/OTP
  never.** `AutoQuarantinePolicy` requires: Protective active at
  decision time, SMS transport, ML path used, NOT
  protected-transactional, category not SERVICE/BANKING_OTP,
  sender not trusted, no user not-spam judgement, and
  P_final ≥ the active pack's T_quarantine. The domain test
  battery runs the full OTP matrix in Protective: protected
  messages at risk 0.99 with every warning flag stay in the
  inbox.
- [x] **Message-level only; no blanket sender hiding.**
  Quarantine is a per-message metadata flag (as since M3a);
  reputation counting remains verdict-based and
  quarantine-independent (§7.2), so a risky sender's ordinary
  messages still arrive, label and notify normally — the
  mixed-sender behaviour.
- [x] **Return to Advisory always possible; auto-quarantined
  messages preserved.** The mode is a user setting; switching
  back changes future decisions only — quarantined messages
  (manual or auto) stay in the quarantine view, manageable as
  before.
- [x] **Rollback to an ineligible pack reverts to Advisory
  without data loss.** `rollback()` clears the eligibility
  marker; `ProtectionGate.protectiveActive()` is consulted at
  every decision, so behaviour reverts immediately while the
  stored mode choice and all message data are untouched.
  Installing an ineligible pack has the same effect through the
  marker written at install time.
- [x] **OTP battery regression in Protective.**
  `AutoQuarantinePolicyTest` (protected × all warning flags ×
  max risk) plus the M3a `OtpGuardTest` matrix run in CI on
  every build.

## Device gates owed by Amir

- Settings → Protection shows Protective as available (if an
  older pack is installed, run the AI Core update check first —
  it refreshes eligibility from the signed index; updating to
  1.1.0 is itself an owed M3b gate).
- Enable Protective → a high-risk spam SMS arrives: it lands in
  the quarantine view with NO notification; a normal SMS from
  the same sender still notifies (mixed-sender).
- A bank OTP SMS under Protective: arrives and notifies
  normally, never quarantined.
- Release an auto-quarantined message and mark one not-spam:
  the Settings counters move (released / reported FP).
- Switch back to Advisory: new spam warns but stays in inbox.
