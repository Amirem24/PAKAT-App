# M2b checklist — conversation UI, organisation, Trash, reactions, MMS send

Spec: docs/specs/04 (M2b), 01 §7.1–7.4, §9. Dispositions are honest:
CI = proven by the CI gate, DEVICE = proven on the owner's phone,
PENDING = built and CI-green, awaiting the owner's device gate,
CARRIED = explicitly moved to a later milestone.

## Step 1 — conversation UI foundation (PRs #32, #33)
- Conversation list (Classic) + conversation screen + composer: CI.
- Drafts in the encrypted DB (DB v6), debounced autosave, restore: CI;
  device spot-checks passed as part of the 2026-11-30 gate round.
- SIM chip + resolver wiring, StoredSimGone send block: CI.
- Sent SMS written to the Provider sent box by the app: CI; device
  behaviour confirmed in the gate rounds.
- Gate defects found and fixed: empty list on HyperOS (Threads provider
  serves no rows → SMS-table fallback, PR #35), per-run ephemeral signing
  (fixed keystore, PR #35; explicit pakatDev signing config after the
  measured round-2 diagnosis, PR #38), cold-start overlay flash
  (DbSession.awaitDatabase at all read sites, PR #36), first-load latency
  (integrity-check marker + concurrent loads + one-shot canonical book,
  PR #39). DEVICE: the combined build passed the owner's gate
  2026-11-30 («این بیلد پاسه»).

## Step 2 — organisation, layouts, folders (PRs #34, #40, #41)
- Pin / Archive / Mute incl. mute wired to notifications: CI + DEVICE
  (pin/archive confirmed by the owner 2026-11-29).
- Three inbox modes (Classic / Categorized / Combined), persisted mode,
  quarantine entry + counter in Classic: CI + DEVICE (2026-11-30 gate).
- Custom + smart folders (DB v7), membership, folder view: CI + DEVICE.
- Categorized view's per-thread quarantine flags await M3a labels —
  the categorizer runs with flags=false until then (CARRIED to M3a).

## Step 3 — Trash (PRs #42, #43)
- Snapshot → read-back verify → Provider delete, health-gated (§7.4),
  restore with duplicate prevention, retention (default 30 days):
  CI + DEVICE (2026-11-30 gate).
- MMS threads are REFUSED (ContainsMms) until restorable attachment
  capture (AEAD) exists — CARRIED (attachment-capture work).

## Step 4 — reactions (PRs #44, #45)
- Local reactions (DB v9), six-verb picker on long-press, badge: CI +
  DEVICE (2026-11-30 gate).
- Tapback SMS send behind the Settings switch (default OFF), 1:1 only:
  CI; DEVICE spot-check pending with the MMS build.
- Incoming Tapback intake with confident-link rule only: CI.

## Step 5 — MMS send (PR #46)
- MmsSender over mmslib (Fossify's send shape; API verified against the
  1.0.1 AAR), resolved SIM, group flag; composer attachments
  (OpenDocument + persistable grant); group threads send as MMS;
  draft attachment references honoured (§9): CI.
- DEVICE: PENDING — MMS E2E on the owner's carrier (Irancell), incl.
  group MMS and MMS receive rendering, cannot be proven in CI.

## Carried out of M2b
- MMS Trash attachment capture (unblocks ContainsMms).
- System Block device effect + §7.5 confirmation dialog / blocked
  senders screen (from M2a).
- Per-thread quarantine/category flags (M3a supplies labels).
- MMS part rendering in bubbles (subject/placeholder today) — UI pass.
- Macrobenchmark binding gate — deferred again; revisit at M3a exit.
- TalkBack content descriptions beyond defaults — UI/design pass
  (owner's order: functions first, design last, 2026-11-29).
