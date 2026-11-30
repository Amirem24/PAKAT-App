# M2c checklist — search, contacts, advanced notifications, scheduled send

Spec: docs/specs/04 (M2c), 01 §8–§11, 03 §2. Dispositions are honest:
CI = proven by the CI gate, DEVICE = proven on the owner's phone,
PENDING = built and CI-green, awaiting the owner's device gate,
CARRIED = explicitly moved to a later milestone.

## Step 1 — encrypted FTS index + indexing (PR #48)
- DB v10 `message_fts` (FTS4) inside the SQLCipher DB — the index is
  never a plaintext file: CI (instrumented FtsIndexTest runs inside the
  encrypted DB on the emulator).
- Pure SearchNormalizer (Arabic-Indic/Persian digits → Latin, ي/ك/ى/ة
  folding, ZWNJ/ZWJ → space) + column-scoped prefix MATCH queries that
  user input cannot inject into: CI (unit tests).
- Scan-based incremental sync: Provider keys diffed against index keys,
  chunked inserts (500), stale-key cleanup, idempotent and resumable —
  a second sync adds 0 rows and duplicates nothing: CI (FtsIndexTest).
- Triggered from role grant + search-screen open via WorkManager
  (unique, KEEP): CI.

## Step 2 — search UI (PR #49)
- Global search screen: debounced query, indexed-count line, result
  rows opening their thread; opening the screen kicks an incremental
  sync: CI. Device spot-check on the owner's real inbox: PENDING.
- Sender post-filter (AddressMatch): CI.
- Voice search via RecognizerIntent, shown only when a speech service
  exists; otherwise an explanatory unavailable note (exit criterion):
  CI; the no-service branch is DEVICE-dependent by nature.
- In-chat search: normalized contains-match with match counter and
  prev/next jump: CI.
- CARRIED: date-range / attachment / text-location filters (spec 04
  scope item 2 names full filters; only the sender filter shipped).
  The repository surface supports them; UI + wiring are a named
  follow-up, not silently dropped.

## Step 3 — contacts (PR #50)
- READ_CONTACTS read-only device contacts, grouped by lookup key with
  all numbers: CI. **No create/edit/delete of Android Contacts data
  exists** — verified by inspection: the contacts implementation holds
  exactly one `contentResolver.query` and no insert/update/delete call
  (exit criterion, by construction).
- PAKAT profile layer (DB v11): alias / favorite / category / trusted /
  notification preference per address, in the encrypted DB; editor in
  the Contacts screen; permission requested in context and never
  gating the SMS role: CI.
- Conversation titles resolve custom title → profile alias → device
  contact name → raw addresses, concurrently with the list loads and
  fail-soft without the permission: CI.

## Step 4 — notification controls (PR #51; base from M1)
- Already present from M1: MessagingStyle conversations, grouping +
  summary, mark-as-read and inline-reply actions, lazy conversation
  shortcuts: CI.
- Per-contact preference (Default/Silent/Priority, editable in the
  Contacts editor) routes SILENT to a new low-importance channel: CI.
- Lock-screen privacy FULL / SENDER_ONLY / HIDDEN via public versions,
  summary covered under HIDDEN too; Settings picker: CI.
- Open-conversation suppression via a process-level tracker set by the
  conversation screen: CI.
- The full notification matrix on the owner's phone: PENDING (device
  gate, together with the MMS build).

## Step 5 — scheduled send (PR #52)
- DB v12 `scheduled_messages`: durable intent = local wall time + zone;
  the epoch instant is derived. Pure ScheduledSendTime with unit tests
  (zone recompute preserves the wall clock): CI.
- Firing: one unique WorkManager job per message (minute-precision
  tolerant window; exact alarms are restricted and unnecessary here),
  sent through the standard SmsSender path and recorded in the
  Provider: CI.
- Defined behaviours: role lost at fire time → BLOCKED_ROLE + user
  notified, fires from the role-grant requeue, never sent by another
  app; stored SIM gone → BLOCKED_SIM behind an explicit re-pick
  (cancel + re-schedule), never a silent SIM switch; send failure →
  FAILED row with reason, no silent retry: CI (logic), DEVICE gate
  for the reboot case still owed.
- Reboot: WorkManager persists its own jobs; the role-grant requeue in
  ReconciliationCoordinator is the backstop and also recomputes
  instants after a timezone change: CI; reboot DEVICE gate pending.
- Composer Schedule action (date + time pickers) and in-thread
  scheduled list with state + cancel: CI. Scope: 1:1 SMS without
  attachment — groups/attachments are MMS and are not schedulable in
  this step (CARRIED if MMS scheduling is ever wanted).

## Step 6 — OTP copy action (PR #53)
- Pure OtpDetector, unit-tested incl. Persian digits, amounts, dates,
  tracking codes and phone-number negatives: conservative by design
  (strong-keyword proximity, or weak keyword + exactly one candidate).
- Detected code → Copy action on the conversation notification and a
  one-tap copy button under the in-thread bubble: CI.
- Text feature only — no verdict (M3a owns OTP Guard rules).

## Step 7 — Jalali/Gregorian dates (PR #54)
- JalaliCalendar: table-driven port of the jalaali/Birashk algorithm,
  unit-tested against Nowruz pairs and the leap-Esfand boundary
  (1403-12-30 vs 1404-12-29): CI.
- MessageDateFormat is the single entry point; Persian renders Jalali
  with Persian digits + month names, other locales Gregorian; data
  stays epoch everywhere: CI.
- All four former SimpleDateFormat call sites (list, thread bubbles,
  search results, scheduled caption) route through it. The old list
  helper claimed Jalali in a comment while rendering Gregorian — fixed
  and recorded here.

## Exit criteria (spec 04, M2c) — disposition
- FTS inside the encrypted DB; consistent after rebuild/recovery; no
  plaintext index: **CI** (sync is diff-based and idempotent; a rebuilt
  DB re-indexes through the same path).
- 50k-message initial indexing with progress display, cancel/resume
  without duplicates, no ANR: **PARTIAL / CARRIED** — the mechanism is
  chunked, background (WorkManager, no UI-thread path), resumable and
  duplicate-free (proven at CI scale), and the search screen shows the
  indexed count; but no 50k-scale run has been executed and there is
  no progress bar or explicit cancel control. Named follow-up:
  50k synthetic-inbox instrumented run + indexing progress UI.
- Search with Persian/Arabic/Latin digits and ZWNJ passes; voice
  search explained-disabled without a speech service: **CI** +
  device spot-check PENDING.
- Notification privacy, inline reply, mark read, open-conversation
  suppression, grouping, shortcuts tested on target versions:
  **CI**; DEVICE matrix PENDING.
- Scheduled send behaves as defined across reboot / timezone change /
  role loss / SIM removal: **CI** (logic + unit tests); DEVICE reboot
  gate PENDING.
- Dates Jalali in FA, Gregorian in EN, data stays epoch: **CI**.
- No contact operation creates/edits/deletes Android Contacts data:
  **CI by construction** (see step 3 verification note).

## Carried items out of M2c
- 50k indexing evidence + indexing progress/cancel UI (above).
- Search date-range / attachment / text-location filters.
- MMS scheduling (only if wanted; SMS scheduling shipped).
- Device gates: search on the real inbox, notification matrix,
  scheduled send across a reboot — all owed by the owner's phone.
