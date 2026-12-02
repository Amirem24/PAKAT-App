# UI Override v2 — verification record (§11/§12)

What is proven where, as of V2-10. Anything not listed as proven in CI
is listed as owed on device — nothing here is ticked on faith.

## Proven in CI (every PR, three jobs)

- **Token contrast** — `TokenContrastTest` (designsystem unit tests)
  asserts the §2 contrast pairs for light and dark tokens; the build
  fails on regression.
- **Zero provider access before the role** — `PreRoleGateTest`
  (instrumented) drives the real activity in the role-not-held state,
  including the onboarding pager shipped in V2-9e, and asserts the
  provider audit counter never moves.
- **Instrumented suite** — encrypted DB, FTS search (incl. the #114
  filtered queries), rule packs, AI Core installer, gate reproduction
  (the Kotlin path reproduces the §5.4 precision gate).
- **16 KB page size** — the ps16k emulator job runs the app on a
  16 KB-page kernel (spec R3).
- **Unit suites** — domain (incl. the §4.2 Message State Model matrix
  and the M3c auto-quarantine policy battery), data (SearchQueryBuilder),
  app ViewModels (Inbox/Conversation, #111).

## RTL audit (V2-10, code-level)

Method: grep the app + designsystem sources for physical-direction
APIs (`padding(left/right)`, `TextAlign.Left/Right`, `Alignment.Left/
Right`, `absoluteOffset`, `offset(x=…)`) and read every hit.

- No physical padding, text alignment, or alignment constants anywhere.
- Segmented-control indicator: explicitly mirrored for RTL
  (`PakatControls2.kt`) ✓.
- Slider value-bubble offset: a 1dp centring nudge, direction-neutral ✓.
- **PakatSwitch thumb: DEFECT FOUND AND FIXED in V2-10.** The thumb
  sits at the track's logical start but travelled by a physical
  `offset(x = …)`; in RTL the unchecked thumb overflowed the clipped
  track by its 3dp inset and the checked thumb slid out of the track
  entirely. The offset is now signed by layout direction. (Visual
  confirmation on device is still owed — see below.)

## Glossary spot-check (V2-10)

EN/FA string pairs for the v2 surfaces use one consistent term per
concept: Quarantine = قرنطینه, Advisory = مشورتی, Protective =
محافظتی, Junk = هرزنامه, Promotions = تبلیغات, Rules = قوانین,
Learning data = داده‌های یادگیری. No conflicting duplicates found.

## Owed on device (not CI-provable)

- Screenshot matrix (§12): light/dark × FA/EN × font scale 1.0/1.3 on
  the Tier A screens — to be eyeballed on the owner's phone.
- PakatSwitch thumb travel in FA (RTL) after the V2-10 fix.
- TalkBack pass over Inbox → thread → Smart Filter → Rules.
- Title.Large 1.5× font-scale clamp behaviour at system accessibility
  sizes (the Appearance slider covers 0.85–1.30 in-app).
- Everything in docs/STATUS.md's device column.
