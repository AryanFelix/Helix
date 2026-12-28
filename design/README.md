# Live-first interface and activities · 2.6

[Native review, pinned skills and limits](UI-REVIEW-2.6.md) · [Home/details/Diagnostics](polish-overview.png) · [Activities/Trends/icon](polish-activities.png) · [150% text](polish-large.png) · [Missing and retained states](polish-states.png) · [Simulated boot frames](boot-motion.gif)

All data is synthetic. Production Compose components run in Robolectric API 35 native graphics. Home includes the actual navigation shell; other scenes use a native host. The GIF drives the production overlay through deterministic progress, not measured phone frame times. System-disabled motion is tested independently. No phone screenshot or reading is committed.

Reproduce with the harness procedure below using PolishRender instead of ConceptRender. It writes /tmp/polish-0.png through /tmp/polish-13.png and /tmp/boot-frame-00.png through /tmp/boot-frame-30.png. Scenes cover Home, sleep/HRV details, Diagnostics, local activities, Trends, larger text, the launcher mark, retained permissions, stale and disconnected/empty states. Remove the temporary test-source copy afterward. Only this optional harness renders frames; the regression suite contains no screenshot recording.

The earlier 2.5 and original design records follow.

# Everyday launch and month context · 2.5

![Native synthetic logo sequence and first-run project and privacy introduction](everyday-launch.png)

![Native synthetic grouped month trends, asleep heart rate, baseline context and session HRV](everyday-month.png)

[150% text permission explanation](everyday-large.png). These are actual production Compose renders at API 35 with invented values and tokens, not phone captures. The month chart preserves missing-day gaps and dates. Its accessible date strip follows the selected date. Launch keyframes are static and cannot establish motion quality. The larger text state scrolls and retains the action.

To reproduce, use the harness procedure below with EverydayRender in place of ConceptRender. It writes /tmp/everyday-0.png through /tmp/everyday-8.png. Scenes 0–3 are logo/wordmark, introduction and privacy; 4–6 are grouped Trends, sleep HR mean and descriptive context; 7 is 150% text and 8 is session HRV. Keep the harness out of the regression source set afterward. All preview files are synthetic. Font and metric definitions stay those of production.

The earlier screens and design sources follow as historical context.

# Everyday Horizon

[UI study and reference limits](WHOOP-REVIEW.md) · [Home screens](daily-home.png) · [Charts and Diagnostics](daily-detail.png) · [Context and identity](daily-context.png) · [Empty and stale](daily-states.png)

Run the existing rendering procedure with DailyRender for ten synthetic states. It writes /tmp/daily-0.png through /tmp/daily-7.png. Screens 0–2 show morning, afternoon and evening. Screens 3–5 show HRV detail, Diagnostics and large text. Screens 6–7 show empty and retained data. Screens 8–9 show context and the native adaptive icon. Previous renders below are archived.

# Helix · Horizon

## Energy sources

[Synthetic selector, movement and active energy detail](energy.png) use production Compose components and invented labels at API 35. Run the harness below with EnergyRender replacing ConceptRender. Combine /tmp/energy0.png through /tmp/energy2.png horizontally.

## Synthetic activity screens

[Morning, afternoon, evening and workout detail](activity-0.png) · [Empty, retained, denied and 150% text](activity-4.png)

Robolectric API 35 native graphics at 411 × 890 dp. These exercise MainActivity with synthetic SQLite data and the production workout detail composable in a separate host. No phone evidence. To reproduce locally follow the harness procedure below with ActivityRender in place of ConceptRender. It writes /tmp/activity0.png through /tmp/activity7.png. Group four adjacent images at 411 px per screen. Dates depend on the simulation clock.

[Previous Horizon renders](horizon.png) and the alternatives below are archived.

## Original native Android direction

Static design selection only. All five artboards use synthetic values, Android Jetpack Compose, a 412 × 892 dp phone viewport and Robolectric API 35 native graphics. Nothing here enters the APK. Neither proposal changes calculations. The availability screen illustrates independent cases.

| A · Horizon | B · Daily signals |
|---|---|
| ![Sleep-led overview](0.png) | ![Four equal signal panels](1.png) |

**Recommend A.** It answers the morning question first, pairs the session median with its sleep context and leaves room for individual measurement ages. The abstract folded line texture is decorative. It carries no sensor information. B gives equal emphasis to four seven-day patterns and fits frequent daytime comparison, but uses more space for charts with sparse coverage.

| Trends | Day detail | Availability examples |
|---|---|---|
| ![Trend rows](2.png) | ![Session HRV inspection](3.png) | ![Explanations and next actions](4.png) |

## Native design system

- Charcoal #101216, raised surface #1B1E24, text #F6F7FA and supporting text #ABB3BE. Ice identifies sleep, lilac identifies session HRV, coral identifies pulse, lime marks movement and primary actions. Repeat meaning in text and units.
- Condensed, tabular numerals. Use the system sans for labels. Keep 20–22 dp margins, 48 dp touch targets and Material navigation semantics. For production, reflow into a single column at larger font scales and preserve selected date and scroll across resizing.
- Bars represent duration and totals from zero. Points represent observations and session medians. A dash breaks the series. Open a metric to inspect the dated value and measurement window. Animate only the selection highlight over 160 ms, respecting motion settings. Static artboards do not demonstrate interactions, dynamic type or performance.
- Keep readings private. A hidden optional metric belongs in the availability explanation until there is a usable observation. Offer the existing Bluetooth start/stop control independent of import state.

## Sources inspected 2026-12-23 UTC

Local instruction review and generic design queries only. No telemetry or personal data. No third-party design code, assets or fonts copied.

- [Impeccable](https://github.com/pbakaus/impeccable/tree/e5dff61ece40654c2c8e7eb0b8149eab3c3b25f7/skill) · Apache-2.0. Design lead. Applied new-work, Operate, Android and craft-floor references for hierarchy, contrast and rendered review. The launcher engine was unavailable.
- [UI UX Pro Max](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill/tree/da1055ec70df4e4945eb4250e13aeacc01411ae7) · MIT. Local design system search and explicit jetpack-compose stack guidance. Used contrast, typography and UI state guidance. Omitted marketing layout suggestions.
- [Android skills](https://github.com/android/skills/tree/8e780adf75c24cefcd8d0f239c4b9cd0a4227724/jetpack-compose) · Apache-2.0. Compose performance and adaptive guidance inform state ownership and the production reflow plan. No Navigation 3 migration or performance benchmark.
- [Public third-party WHOOP UI interpretation](https://github.com/MaybeTarun/WhoopUIClone/tree/dd678c3900bff7e33a6968c63363dde07237609f/components) · no licence declared. Reviewed visual hierarchy only. Dense domain rows, high contrast labels and clear drill-down affordances informed the brief. WHOOP’s official website and Play listing were inaccessible from this workspace, so current first-party visual parity is unverified.

## Reproduce

With the README toolchain on Linux and a clean test source directory, run from the repository root. The render harness writes five PNGs to /tmp. Keep it separate from the regression suite.

```bash
(
  set -eu
  target=app/src/test/java/dev/helix/ConceptRender.kt
  test ! -e "$target"
  cp design/ConceptRender.kt "$target"
  trap 'rm -f "$target"' EXIT
  ./gradlew :app:testDebugUnitTest --tests '*ConceptRender' --rerun-tasks
)
```

## Activities · 2.7

[Home quick starts, recent sessions and sharing](activity-hub.png) · [automatic/supported/denied states](activity-hub-states.png) · [150% text](activity-hub-large.png). Actual production Compose with synthetic data, Robolectric API 35. [Review, pinned skills and reproduction](UI-REVIEW-2.7.md). No phone or provider compatibility is inferred.
