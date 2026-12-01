# M3b Checklist — ML Model, Calibrator, Personal AI Profile

Spec: docs/specs/04-IMPLEMENTATION-PLAN.md §M3b (exit criteria),
docs/specs/02-AI-CORE-SPEC.md §5 (model + precision gate), §6
(personalisation), §8 (fusion/calibration). Plan:
PAKAT-M3b-Plan.md (goal workspace). All criteria are checked
against evidence (CI runs, tests, published artefacts), not
intentions. Mode stays **Advisory** throughout M3b; M3b decides
only whether the package may declare `protection.eligible=true`.
Protective activation is M3c.

## Scope as built

- PR #65: shared feature schema v1 (hashed word/char n-grams +
  structural features, FNV-1a into 2^18 buckets) implemented
  identically in Kotlin (`FeatureExtractor`) and Python
  (`tools/features.py`), locked by golden vectors on both sides.
- PAKAT-AI-Core: synthetic dataset `2026-12-fa-v1` (114 templates,
  ~6,000 messages; splits by template AND sender with both
  asserted; dataset card in the dataset directory), trainer
  (`tools/train.py`, numpy, deterministic) producing two
  independent heads (multinomial category LR + binary risk LR),
  a trained logistic calibrator, and validation-picked thresholds;
  pipeline CI regenerates + retrains + asserts the gate.
- PR #66: app fusion — `LinearModel`/`ModelScorer`,
  `RiskCalibrator`, `VerdictFusion` in :core:domain;
  `P_final = clamp(P_calibrated + delta_personal, 0.01, 0.99)`
  replaces the M3a heuristic risk for SMS; thresholds ship in the
  package and act only on P_final (§8.5); the trained artefacts
  are bundled as the app baseline.
- PR #67: package format v2 — installer allowlist grows by the
  model set (all-or-nothing, strict-parser smoke tests at install
  time); reproducible fixture builder
  (`app/src/androidTest/tools/build_fixtures.py`).
- PR #68: Personal AI Profile — FTRL-Proximal learner over the
  shared feature space, DB v15 accumulator store, bounded delta
  wired into the fusion, feedback from quarantine / un-quarantine
  / not-spam (protected messages excluded), Settings stats +
  SAF export/import + reset.
- PR #69: app-side gate reproduction test (below).
- PAKAT-AI-Core release `ai-v1.1.0` published — package
  `pakat-ai-core-1.1.0.pakat-ai` (445,820 B, SHA-256 `02af67f0…`),
  signed index at `updates/stable/ai-core.json` (+ `.sig`) with
  `protection.eligible=true` generated from the real evaluation
  report by `tools/build_release.py`. The private key is
  owner-held outside both repositories.

## The precision gate (§5.4) — evidence

- Frozen test split: 1,633 samples, 764 risky (≥ ~750 required).
- Trainer (Python, shipped pruned artefacts): precision at
  T_quarantine = 0.93 is **98.87%** (95% Wald CI ±0.78%, lower
  bound 98.10% ≥ 98% required), recall 91.9%, 710 predicted
  positives, **Banking/OTP FP 0, Service FP 0**.
- App reproduction (PR #69, `GateReproductionTest` in :core:data):
  the same frozen split through the app's real Kotlin path
  (OtpGuard → RuleEngine → FeatureExtractor → ModelScorer →
  calibrator → VerdictFusion) over the bundled assets reproduces
  precision ≥ 0.98 with zero Banking/Service FPs — in CI.
- The dataset is synthetic (template-authored; no real user
  messages in any repo). The gate number is therefore the
  laboratory metric §5.4 defines, not a real-world guarantee —
  stated in the model card (`ai-core/model-cards/2026-12-v1.md`).

## Exit criteria (doc 04 §M3b)

- [x] **Model runs fully on-device; no native runtime.** The
  chosen architecture is §5.2's linear/fastText-like option:
  sparse dot products in pure Kotlin — zero native dependencies,
  zero 16 KB risk, JVM-testable end to end. Runtime id
  `pakat-linear-1`.
- [x] **Two independent heads (§5.1/§8.1).** Category (softmax,
  7 classes; UNKNOWN is the app fallback, never trained) and
  binary risk, sharing one hashed feature space. Category
  precedence in fusion: protected > threat rules > model ≥ 0.60
  > rules > UNKNOWN.
- [x] **Calibrator trained, not hand-picked (§8.2).** Logistic
  regression on the validation split with monotonicity clips;
  coefficients and thresholds ship inside the signed package.
  The sender-risk calibrator term is **masked in schema v1**
  (documented deviation, declared in the shipped params):
  senders never cross dataset splits, so the coefficient is not
  estimable offline; reputation keeps its evidence/reason-code
  role in the engine.
- [x] **Precision gate passed before eligibility.** Evidence
  above; `protection.eligible=true` appears only in the 1.1.0
  index, generated from the evaluation report by the release
  script, which refuses to build when the gate fails.
- [x] **Personal profile (§6).** FTRL-Proximal over the same
  features; state = sparse (z, n) accumulators in the encrypted
  DB (DB v15) — no raw text stored; delta bounded by the
  package's D_max (0.15) and clamped again in fusion; protected
  messages excluded from training; schema-incompatible profiles
  are frozen and preserved, never silently discarded (§6.4);
  export/import via SAF JSON with strict validation; reset in
  Settings.
- [x] **MMS never enters ML (§5.3).** The analysis pipeline
  fuses model scores for SMS only; MMS keeps the rule-only path.
  Only the sender's *kind* is a feature — never the address.
- [x] **Fail-open throughout (§8.3.6).** Missing/corrupt model
  set ⇒ rule-only verdicts; profile failures ⇒ delta 0; analysis
  failures leave messages untouched with verdict Unknown.

## Known weaknesses (from the model card, kept honest)

- Category head: SERVICE precision/recall ≈ 0.60; SCAM recall
  ≈ 0.53 (scams often labelled phishing); PHISHING precision
  ≈ 0.68. The *risk* path — the one the gate measures — is the
  strong one; category labels remain advisory and rule-led.
- Calibrator rule-feature coefficients trained to ≈ 0 for the
  weak baseline rules (the model subsumes them on this data);
  threat rules exist only in signed packs, so the threat
  coefficient is likewise ≈ 0 until a threat pack ships.

## Device gates owed by Amir

- Fusion labels/warnings on real messages (this build).
- AI Core update 1.0.0 → 1.1.0 end to end (consent on, Wi-Fi,
  Settings → check) — also retests the PR #64 INTERNET fix.
- Personal profile effect: quarantine a few spam messages /
  mark a few «اسپم نیست», then watch similar messages' warnings.
- All M3a/M2c gates still owed (see M3A-CHECKLIST) remain open.
