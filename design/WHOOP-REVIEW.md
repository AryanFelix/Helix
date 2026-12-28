# Everyday interface study · 28 December 2026

The brief is a premium performance app with the selected Horizon identity. Operate mode. Morning stays sleep-led, afternoon prioritizes recorded movement, and evening gives a dated recap. The user subsequently supplied a concrete WHOOP aesthetic brief, summarized in the project DESIGN.md, which now leads the styling. Keep provider attribution and missing-data semantics visible.

## Reference access and evidence

WHOOP’s [official site](https://www.whoop.com/us/en/), [app support](https://support.whoop.com/s/article/Navigating-the-WHOOP-App), [Apple listing](https://apps.apple.com/us/app/whoop/id933944389) and [Android listing](https://play.google.com/store/apps/details?id=com.whoop.android) returned network proxy 403 in this workspace. No current official screenshot was visually verified. Public image attachment downloads were blocked too. The designs below are Helix’s interpretation of the requested direction. They are not a pixel comparison with the current WHOOP release.

Public design discussions inspected on this date include [WHOOP reference summary](https://github.com/ribhupanwar/whoop-mg-client/issues/58) describing consistent metric colours, large numeric hierarchy and a compact header during scrolling, and [activity flow reference](https://github.com/ribhupanwar/whoop-mg-client/issues/185) describing dark surfaces, discrete task flows and grouped controls. These are secondary accounts and cannot establish current official layouts. No third-party screenshots, health values, proprietary typefaces or design assets were copied.

## Applying the direction to Helix

- Use Barlow Condensed for readings and the wordmark and Inter for headings, controls and explanations. Bundle licensed fonts so rendering works offline. Keep the primary number distinct from its date, unit and freshness.
- Tighten charcoal surfaces to 16 dp corners and a consistent 16 dp content inset. Replace the large decorative ribbon with a real seven-day preview.
- Give sleep its slate ice blue, HRV teal, movement performance blue and energy amber. Use text alongside colour. No health classification follows from colour.
- Give charts a numeric scale, restrained grid and selected-date inspection. Totals and durations use bars from zero. Readings use straight segments only across adjacent available days. Gaps stay visible. A constant or single observation remains readable.
- Make Diagnostics a useful product destination. History and Bluetooth have separate report actions, connection help, permission links and local storage controls. Put technical counters behind View technical results.
- Remove repeated chores. A granted foreground history refresh runs on opening when stale. A verified strap is remembered privately and matched on the next user Start.

[Native synthetic screens](daily-home.png) · [Charts, Diagnostics and large text](daily-detail.png). These renders verify appearance in Robolectric API 35. They do not verify phone, Bluetooth or Health Connect behaviour. A direct review against the latest official WHOOP screens remains outstanding because of the network restriction.

## Font licences and design guidance

Font source is [google/fonts](https://github.com/google/fonts/tree/d50d12f162efc7bde4ce60f64b03949c56c9f317/ofl), inspected at that immutable revision. Barlow Condensed and Inter use the SIL Open Font License 1.1. Original licence files are bundled under res/raw and the fonts under res/font. No WHOOP font assets are used.

Impeccable guidance at e5dff61ece40654c2c8e7eb0b8149eab3c3b25f7, Apache-2.0, informed the hierarchy and rendered critique. Its launcher was unavailable, so the checked-out craft and critique references were read directly. Existing Android guidance is pinned in the design README. These are local design inputs and receive no user data.

## Context, motion and identity

Detail views explain the average of daily summaries and a personal middle range. The UI avoids universal good/bad labels for metrics such as HRV because individual ranges and measurement context differ. The sleep note uses the general adult 7–9 hour guideline ([NHS sleep guidance](https://www.nhs.uk/live-well/sleep-and-tiredness/)); it does not score the user. Other tips encourage sustainable habits without workout prescriptions.

Chart selection moves its highlight over 180 ms, panels expand with Compose animation and the existing Home gradient follows the time of day. Motion uses system-aware Compose primitives. Values remain faithful to their records. No animated fictitious heartbeat or score ring.

The original [logo concept](helix-mark.png) led to a crisp native vector H with a restrained helix curve. An adaptive launcher icon, themed monochrome icon and transparent notification mark use the same form. Native vectors preserve small-size sharpness. The original generated concept is included for design review.

## User-supplied aesthetic brief

The supplied DESIGN.md description replaces the earlier discretionary palette. Current tokens use obsidian #0A0C0E, slate #161A1E, 8% white hairlines, electric teal #00F19F actions and performance blue #37B3FF movement. Inter is the licensed prose fallback and Barlow Condensed is the licensed numeric fallback. Numerals explicitly enable tnum. Section labels and controls use uppercase tracking. Teal indicates an action or metric identity, never a fabricated recovery grade. The brief provides a concrete design specification without establishing an official screenshot audit.
