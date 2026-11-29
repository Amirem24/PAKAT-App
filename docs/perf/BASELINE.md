# Performance baseline (spec 04 M1 item 10)

The Performance gate (spec 01 §16.1, spec 04 §3): a regression of more than 10%
against the baseline recorded here blocks merge. The §16.1 budgets are
**device budgets** (mid-range device); CI numbers below are the recorded
baseline signals the regression gate compares against — they are not the
budget measurements themselves.

## Recorded baseline — 2026-11-29 (post-Hilt skeleton, main `12ae702`)

| Metric | Baseline | How it is measured | §16.1 budget |
|---|---|---|---|
| Debug APK size | **28,056,350 bytes** (26.8 MiB) | CI build job prints `PERF_APK_SIZE_BYTES` for every run; value taken from CI run 46242702232 (the rolling `m0-dev` asset of the same build) | ≤ 40 MB (incl. Base AI Pack) |
| Cold start, CI emulator | recorded per run, informational | Instrumented job prints `am start -W` TotalTime for `MainActivity` on the API 30 emulator | ≤ 2.5 s to interactive Inbox — **device** budget; emulator numbers are too noisy to gate on |
| List paging | not yet measurable | No list UI exists yet (conversation list lands in M2b) | paging is mandatory (spec 01 §16.2) |

## Status of the gate

This is the M1 **stub**: it records the signals and the baseline. The binding
>10% regression gate is **not yet enforced in CI** — enforcement needs a
stable metric, which arrives with a Macrobenchmark module later in M1 (after
`:core:data` exists). Until then, a visibly regressed `PERF_APK_SIZE_BYTES`
or cold-start line in a PR's CI log is a review blocker by convention, and
this file is updated whenever the baseline is deliberately re-recorded.
