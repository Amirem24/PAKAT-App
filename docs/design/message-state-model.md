# Message State Model — UI Override v2 §4.2 over the PAKAT baseline

Status: formalised in V2-6 (2026-12-01). Code:
`core/domain/.../model/MessageState.kt` (pure), pinned by
`MessageStateModelTest` (the membership matrix). This document is
the mapping record: where the baseline already implements §4.2,
where its vocabulary differs, and the deviations that stand until
the owner decides otherwise.

## Category mapping

| §4.2 category | Baseline verdict category (`MessageCategory`) |
| --- | --- |
| Personal | PERSONAL |
| Transactions | BANKING_OTP, SERVICE |
| Promotions | PROMOTION |
| Junk | SCAM, PHISHING |
| Unknown | UNKNOWN |

## Location mapping

| §4.2 location | Baseline fact |
| --- | --- |
| inbox | message in the Provider, thread not archived, not quarantined |
| quarantine | `message_metadata.quarantined` (manual, any mode) or `quarantinedAuto` (Protective, M3c) |
| blocked | sender in `blocked_senders` / system-blocked (M2a) |
| archive | thread-level `thread_metadata.archived` (M2b) |
| deleted | Trash snapshot (§7.4) or Provider-deleted |

## Standing deviations (named, not silent)

1. **No separate terminal Junk location.** In Protective mode the
   baseline sends every policy-passing high-risk message — Junk
   category included — to *quarantine* (pending review), not to a
   terminal junk folder as the §4.2 mode table draws it. This is
   the M3c behaviour as specified by baseline doc 02 §8.3/§8.4 and
   shipped; quarantine's release / not-spam review is the safer
   default for a first release. Splitting a terminal Junk location
   out of quarantine is a functional change for the owner to
   approve, not a restyle.
2. **No "Off" mode.** The mode table's Off row (everything in
   inbox, unlabeled) has no baseline counterpart: Advisory is the
   floor, and v2 itself deletes the fake master AI switch (§6.3
   honesty rule). Sender rules do apply in every shipped mode.
3. **Allow vs manual quarantine.** §4.2's precedence puts the
   allow rule above the manual override; the baseline lets a
   deliberate per-message manual quarantine stand over a sender's
   trusted status (the act is later and more specific), while the
   allow rule fully exempts the sender from *auto*-quarantine
   (§8.3.5). Recorded in `MessageStateModel.effectiveLocation`.
4. **Archive is thread-level** in the baseline, message-level in
   the spec's attribute table; the model treats it as the
   thread's location contribution, outranked by quarantine.

## Badge rules (§4.2)

- Inbox badge = unread with location = inbox.
- Category chip badges = unread in that category's (inbox) list.
- Quarantine badge = pending items regardless of read state —
  this is the `quarantineCount` the inbox already surfaces on its
  Quarantine entry row; the pinned Quarantine chip arrives with
  the V2-9 Inbox rework.
