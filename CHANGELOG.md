# Changelog

User-facing changes are recorded here. Version labels describe implemented app milestones. They do not imply a permanently signed release or universal phone validation. Current application version is 2.4.

## Unreleased

Future changes go here until the next implementation milestone is recorded.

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
