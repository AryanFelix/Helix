# Changelog

User-facing changes are recorded here. Version labels describe implemented app milestones. They do not imply a permanently signed release or universal phone validation. Current application version is 2.7.

## Unreleased

### Added for 2.7 (implementation under review)

- Activities bottom destination with separate recent Helix/Zepp sessions, cautious provider-marked automatic section and a local activity catalogue.
- Four recent activity-type Home shortcuts, filling unrecorded slots with labelled suggestions. Fresh live data starts immediately; otherwise choose/connect explicitly.
- Opt-in Health Connect exercise sharing of completed Helix type and start/end only, with a separate write grant, stable retry keys, durable acknowledgement and automatic sanitized reports. No Amazfit import claim.
- Today's selected-provider active energy and trend entry in Activities, distinct from workout calories and total daily expenditure.
- Private local DB v2 and dashboard v6 migrations preserve data, keep historical automatic status unknown and refresh source metadata safely. Bluetooth, sleep/HRV definitions, source filtering and existing delivery protections remain intact.
- Temporary validation bundles are 2.7 (14). Permanent signing remains deferred; no new signing identity provisioned.


### Added for 2.6 (implementation under review)

- Live heart rate becomes the first Home signal, with a direct activity entry point.
- Private Helix activity sessions, elapsed timer, live-HR mean/min/max, 15-second checkpoints, interrupted recovery and 30-session retention. Finish keeps BLE connected; collection Stop finishes both.
- Explicit Open Zepp handoff. A remote strap workout-start interface remains unverified.
- Native UI review with pinned Impeccable, UI UX Pro Max and official Android skills, plus synthetic large-text, missing/retained and recording previews.

### Changed for 2.6

- Shorter eased draw-layer boot motion, a fade into prepared content and fewer layout animations. Real-phone frame timing remains unmeasured.
- Smaller adaptive/monochrome launcher mark. Compact metric comparisons and expandable details/help retain calculation definitions and freshness labels.
- Grouped Diagnostics settings and plainer language. Imported-history refresh no longer resets an inspected date solely because the import timestamp changes.
- Temporary validation bundles are named for 2.6 (13). Permanent signing remains deferred.


### Added for 2.5 (implementation under review)

- MIT licence, first-run project/privacy introduction and a short native logo/wordmark launch sequence honoring disabled system animations.
- Optional visible-launch live collection, saved-strap priority and bounded unique-name discovery, with manual selection and explicit Stop preserved.
- Thirty-date history cache, 1W/1M trends grouped into Sleep, Heart & vitals and Movement.
- Private Changes API checkpoints and serialized foreground minute checks; unchanged checks preserve prior reports and import age.
- Personal prior-28-date median references after 14 observations, coverage-aware week comparisons and explicitly defined heart rate during recorded sleep.
- Screenshots enabled with privacy guidance. Temporary 2.5 phone-test and unsigned inspection artifacts use the new reviewed feature branch.

These changes have synthetic verification only until new phone evidence. Permanent signing remains deferred. No new cloud account, vendor authentication, history grant or proprietary score.

## 2.4 — 2026-12-28

### Added

- Seven-day workout history, daily active energy and distance with bounded pagination and conservative aggregate verification.
- Optional active-energy writer discovery and explicit selection, with locally resolved names and anonymous report categories.
- Automatic foreground history refresh after opening with existing read grants.
- Private memory of a successfully subscribed strap for subsequent user-started scans, plus a Forget saved strap action.
- Metric detail with weekly averages, descriptive personal middle ranges, coverage counts and general habit guidance.
- Original adaptive and monochrome Helix launcher icon.
- Temporary PHONE-TEST and UNSIGNED-INSPECTION artifacts with checksums, build metadata and 14-day retention.

### Changed

- Refined Horizon with the supplied performance aesthetic, Inter text, Barlow Condensed tabular readings, teal actions and dated charts.
- Reorganized Diagnostics around report sharing, connection help, permissions and expandable technical results.
- SQLite v4 isolates the selected energy writer. Source switching evicts only the previous energy snapshot and status.
- Added native synthetic screenshots, an expanded project README and a retrieval guide for documentation tools.

### Fixed

- Repeated strap selection after app restarts when the remembered Bluetooth address remains available.
- Mandatory manual history refresh for already-authorized stale data on opening.
- Briefly unavailable GitHub artifact downloads receive a bounded retry before mandatory verification.

### Verification and limits

- 78 synthetic tests, build and lint passed before this documentation update. CI verifies each final commit.
- Phone reports demonstrated Zepp distance access. Exercise and temperature queries completed empty. Active calories appeared only under other writers.
- Selected calorie-source totals, the new reconnect and refresh flow and the redesigned UI await physical validation.
- Permanent signing remains deferred. Fresh-runner certificates can differ, and reinstalling erases app data.

## 2.3 — 2026-12-23

### Added

- Read-only exercise-session, active-calorie and distance availability audits with source filtering and sanitized reports.
- Protected main-branch distribution configuration with certificate pinning and owner setup instructions.

### Changed

- Continued the local Horizon dashboard, source-aware history import and optional metric availability work integrated through PR #1.

### Verification and limits

- Historical verification recorded 57 passing tests, build and lint, plus synthetic signing and upgrade checks.
- Permanent owner signing and physical update continuity were not established by that milestone.

[2.4]: https://github.com/AryanFelix/Helix/pull/2
[2.3]: https://github.com/AryanFelix/Helix/pull/1
