# Activities interface review · 2.7

Native Operate mode, preserving Horizon. Reuses the pinned Impeccable design lead, UI UX Pro Max system and Google Android skills from [2.6 review](UI-REVIEW-2.6.md), inspected 28 December 2026. Revisions respectively 4216d6b1d942f86182a098b63badabaff4019138 (Apache-2.0), 336a501bafa5d34c3d91f39b45d35636d410252b (MIT), c3391a1fd07434c7d4e4b34838cbca26e5f569d0 (Apache-2.0). Re-read the native craft floor. The prior context-launcher failure fallback remains in effect; no retry, telemetry, browser detector or delegation. Existing DESIGN and product/privacy definitions supply context. No health data entered skill queries.

## Review and corrections

- Added Activities to the persistent bottom navigation. Recording remains visible at its top, Recent/Automatic/Supported labels partition browsing and connection/sharing details stay disclosed.
- Home retains live HR first. Four compact two-column shortcuts identify real recent types versus fallback suggestions. There is no stale deferred start; a disconnected tap opens the explicit recording flow.
- Local and Zepp sessions have source labels and remain separate. Automatic copy preserves the SDK's uncertainty. Supported means local recording, not strap control. No fake score or calorie ring.
- Active energy uses the existing domain amber, provider, import age, unavailable/revoked and retained states. This is not a workout calorie estimate.
- The first 150% render showed Diagnostics wrapping poorly in four-item navigation. Barlow Condensed navigation labels keep the full words on one line in the reviewed 411 dp, 150% frame. Body and values still scale; no global font scaling cap. Horizontal type/section controls remain scrollable with touch targets at least 48 dp. Two-column shortcuts retain readable labels. Larger sizes, TalkBack, landscape and Samsung gestures remain phone review work.
- Sharing copy precedes Android permission, names the exact fields and saved-session scope, distinguishes Health Connect from Amazfit and offers off/retry/settings. Off can cancel an in-flight batch. No label claims Amazfit sync succeeded.

## Render evidence

[Home, recent and connections](activity-hub.png), [automatic, supported, denied and large text](activity-hub-states.png), [150% Home and Activities](activity-hub-large.png). All use actual production Compose components with synthetic records and Robolectric API 35 native graphics. Home includes the production Scaffold/navigation; Activities scenes use the production body in a native host. Connections captures the contents of the actual disclosure opened for review. These are not phone captures, animation benchmarks, provider write acceptance or proof of strap modes/detection. Screens are scrollable; a viewport does not contain the full catalogue/history.

Optional reproduction, from the repository root with the README toolchain:

```bash
(
  set -eu
  target=app/src/test/java/dev/helix/ActivityHubRender.kt
  test ! -e "$target"
  cp design/ActivityHubRender.kt "$target"
  trap 'rm -f "$target"' EXIT
  ./gradlew :app:testDebugUnitTest --tests '*ActivityHubRender'
)
```

Eight frames are written to /tmp/activity-hub-0.png through -7.png. This harness stays outside the regular test source set and CI artifact allowlists. The montage keeps the same 411 dp proportions; no personal screenshots or readings were used.
