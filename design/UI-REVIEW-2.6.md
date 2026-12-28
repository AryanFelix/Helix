# Native UI review · 2.6

Scope is the Android phone experience in Dashboard.kt, Trends.kt, Horizon.kt, LaunchScreen.kt and the launcher drawable. Preserve Horizon's charcoal performance identity, verified metric definitions, navigation, source isolation and private reporting. Operate mode. The user's private screenshot supplied evidence of excessive default text; no screenshot or readings from it are committed or sent to skill queries.

## Method and sources

Impeccable native Assessment A, inline, using critique, distill, clarify, Android, animate and polish guidance plus the craft floor. Native Assessment B/browser markup detection does not apply. No sub-agents or web detector were run. The context launcher failed because its engine cache could not be created under the read-only user home; per its fallback, no retry was made. Existing README/DESIGN and source were read directly. Engine snapshot/slug/trend persistence is unavailable; this project-owned report is the review record. No live server or browser overlay was started.

Inspected 28 December 2026, pinned revisions and licences

| Source | Revision | Licence | Use |
|---|---|---|---|
| [Impeccable](https://github.com/pbakaus/impeccable/tree/4216d6b1d942f86182a098b63badabaff4019138/plugin/skills/impeccable) | 4216d6b1d942f86182a098b63badabaff4019138 | Apache-2.0 | Design lead, native heuristic review and progressive disclosure |
| [UI UX Pro Max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill/tree/336a501bafa5d34c3d91f39b45d35636d410252b) | 336a501bafa5d34c3d91f39b45d35636d410252b | MIT | Local generic queries, touch targets, hierarchy, plain copy and native stack guidance |
| [Google Android skills](https://github.com/android/skills/tree/c3391a1fd07434c7d4e4b34838cbca26e5f569d0) | c3391a1fd07434c7d4e4b34838cbca26e5f569d0 | Apache-2.0 | Compose animation/layout/state references and explicit Intent routing |

These are actively maintained upstream projects with broad GitHub adoption, not a certification of Helix. Current SDK compatibility takes precedence over generic advice targeting newer Compose versions. No design code/assets were copied, no telemetry was enabled, and no personal data entered a skill query.

## Findings and disposition

| ID | Priority | Where | Problem | Change |
|---|---|---|---|---|
| F1 | P1 | Home | Live HR was below the main content and secondary controls | First signal below the masthead, clear fresh/unavailable state and connect/stop action |
| F2 | P1 | All metric details | Values competed with long method, advice, window and timezone paragraphs | Compact average/reference and two-column week comparison; Sleep/Data details and About sections start collapsed |
| F3 | P1 | Launch | Linear direction changes, per-frame composition/layout work and abrupt content switch | 900 ms eased logo/wordmark trajectory, draw-layer transforms, underlying content prepared before fade; disabled motion skips the sequence |
| F4 | P2 | Launcher | Mark crowded the adaptive icon | Foreground scale reduced from 2.7 to 2.0 with centered inset, including monochrome |
| F5 | P2 | Home/Diagnostics | Unequal value columns, crowded switches and a wall of settings | Trailing values, text-first weighted switch row, common disclosure and spacing controls |
| F6 | P1 | Metric/workout detail | A new import time reset the inspected date or opened workout | Date state keyed to the date window and workout state to actual session contents |
| F7 | P2 | Trends | Month mini-plots were too dense at 80 dp | Week mini-plots only; month detail remains a full dated chart with gaps |
| F9 | P2 | Empty Trends | Repeated the same recovery instructions under each empty group | One empty state with explicit energy-source and missing-data explanations |
| F8 | P2 | Activities | No explicit local recording path; no verified strap start contract | Dedicated local flow and honest Open Zepp handoff, separate data and source labels |

The inherited identity, actual-date/gap charts and explicit Stop/report actions are strengths. The main problem was information hierarchy, not the palette. Cognitive-load review initially failed focus, chunking, hierarchy and disclosure in metric detail. Reducing default content addresses those failures without removing the definitions.

Subjective pre-change Nielsen heuristic scores, source and supplied visual evidence, 0–4 each: status 3, real-world language 1, user control 3, consistency 2, error prevention 3, recognition 2, efficiency 2, minimalism 1, error recovery 3, help 2. Total 22/40. These are review judgments, not measured usability or clinical results. F1 improves status, F2 language/recognition/minimalism/help, F5 consistency, F6 efficiency, F8 control/recovery. No post-change perfect score or independent assessment is claimed.

Personas reviewed are a returning user checking a reading quickly, a tired user interpreting sleep, and a user with enlarged text. Live HR now needs no scroll. Metric interpretation does not require reading the calculation first. Larger text reflows and retains action labels. Empty/retained/permission states remain distinct. Technical results stay optional and do not reveal health values in reports.

Questions skipped because the user already specified the review/fix scope and answered the sole material ambiguity with Both for activity recording and strap control. No second design-selection or permission gate was added.

## Evidence and limits

The committed previews use production Compose with synthetic data and Robolectric API 35 native graphics. Home uses the actual navigation shell; detail, activity, Diagnostics and Trends scenes use the production components in a native test host. Normal and 150% text, missing/stale and denied/retained states are reviewed. These are simulations, not emulator screenshots, phone captures or an accessibility certification. The optional harness is outside the regression source set. Reproduction is in design/README.md.

The boot GIF is an explicitly simulated frame sequence using the production overlay with deterministic progress. It shows the trajectory and fade, not frame times or actual 60/120 Hz performance. The disabled-animation path is tested separately. A real phone release-profile trace, gestures, TalkBack, Samsung icon masks, landscape/tablet layouts and interaction latency remain unmeasured. Debug APK performance is not a release benchmark. No claim that synthetic renders prove smooth phone animation is made.
