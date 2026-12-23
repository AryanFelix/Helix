# Handover · Signing, availability and design selection

See the latest entry below for current verification and phone checks.

2026-12-22 UTC. Initial checkout and remote had no commits or AGENTS.md. Empty baseline on main for review. All implementation belongs on phase-0/data-access.

**Confirmed** by local software checks: the machine initially had Java 21 runtime only. Provisioned checksum-verified Temurin JDK 17.0.21.1, Gradle 8.11.1, Android 35 r2, Build Tools 35.0.0 and Platform Tools 37.0.4. Cloud-specific paths and proxy settings are outside version control. Rebuild elsewhere via README.

- `./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` succeeded, 52 tasks executed. JUnit XML reports four synthetic tests, zero failures/errors/skips. Lint reports no issues. Earlier compiler target and missing javac failures resolved with JDK 17 and explicit Java 17 target. Added extraction exclusions and icon after first lint.
- `apksigner verify app/build/outputs/apk/debug/app-debug.apk` succeeded. `aapt dump permissions app/build/outputs/apk/debug/app-debug.apk` showed scan, connect and AndroidX's app-private receiver permission only. No personal data in the build.
- `adb devices` found zero devices. No emulator executable or KVM device. No UI, radio, strap, coexistence or Health Connect runtime validation. Hosted CI is a separate run.

Next: follow [phone validation](device.md) and share the automatically saved diagnostic .txt report. Resolve any Push or reconnect failures before history work. Recheck blocked primary documentation in [research](research.md) with permitted network access. Do not enable companion replacement. Use [the history decision](architecture.md) to gate a later read-only trial.

## Phase 0.1 · APK delivery

The local offline Gradle build, test and lint tasks succeeded. The checksum step accepted the built APK and rejected a missing file. Use the successful branch push run for the reviewed commit to obtain the seven-day ZIP per [phone instructions](device.md). PR checks run without publication. Verify each download independently because CI signs each build with a temporary debug key. No application changes or physical results.

## Phase 0.2 · Automatic technical reports

User requested Stop → saved .txt → Share with no manual checklist. App 0.2 saves allowlisted counters, relative event timing, protocol outcome codes and availability flags before clearing health readings. Failed attempts and lifecycle stops also save, once per attempt. Reports persist across app restarts, with at most ten retained; the latest is shared using a narrowly scoped FileProvider and temporary read permission. No new storage or Internet permissions. No health values, names, IDs, wall-clock timestamps, packets or free-text errors are serialized. Zepp coexistence and peripheral release remain unverified.

Added synthetic JVM tests for report content, no-sample interpretation, gap episodes, reconnect summaries, bounded events, private-file persistence/retention, ordering and storage failure.

## Independent review of 7116154

Schema 2 freezes technical outcomes once before clearing the session. A later lifecycle stop cannot replace that snapshot. Connection failures and discovery errors have distinct events. Battery checks distinguish unavailable, untested, pending, failure and observed success. A delayed packet no longer implies fresh data. Subscription setup cancels only its timeout. Storage listing and pruning errors fail explicitly. See [phone validation](device.md) for sharing and recovery.

Confirmed locally with JDK 17 and Android SDK 35 after resolving the AndroidX dependency online. `./gradlew --offline clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed with 18 synthetic tests (14 diagnostic, four measurement), zero skips and clean lint. Local APK signature and permissions checked. Source and merged manifest review confirm a private reports-only FileProvider, temporary URI read grant, backup exclusions and no Internet or storage permission. No connected devices. Android chooser delivery, process restart, storage pressure, BLE behavior and Zepp coexistence still require device testing.

## Phase 0.3 · Background trial handover

The earlier short user trial supports live notification feasibility only. No user report or raw measurements belong here. The next gate is [the Samsung background and report trial](device.md).

**Confirmed** by review of 0108073. Activity.onStop finalized the attempt, and the Activity owned BLE and freshness monitoring. A successful file could be hidden by an active scan or scrolled device list. A failed save dropped the frozen snapshot. Neither condition establishes the cause of the user's missing report. Synthetic tests now separate a failed write from a durable file awaiting UI delivery, verify retry, restore the latest file, and simulate interruption on either side of report publication.

The started service owns the session and notification. The Activity observes that same state and reports visibility only. Share and storage retry controls sit outside the device list. Local tests use Robolectric API 35 for simulated Android lifecycle, Stop actions, foreground removal and provider attachment access. The service is non-sticky. A recovered checkpoint is incomplete and should never be treated as a clean Stop.

Device checks remain for Samsung screen-off continuity, notification controls and denial, delivery to a real receiver, force-stop recovery and Zepp coexistence. Keep current pairing and default power settings. Do not infer continuous sampling from hidden counts alone.

Local verification ran `./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` with 25 tests passed, zero failures or skips and no lint issues. APK signature and manifest permissions checked. ADB found zero devices.

## Phase 1A · Read-only history audit

**Confirmed** by a user-reported app 0.3 trial on API 37. In one roughly 33-minute session, valid notifications continued while Helix was hidden across multiple visibility changes. No malformed notifications, long gaps, retries or link losses were reported. Battery read succeeded. RR was absent in those measurements. User Stop and sharing succeeded. This does not establish universal screen-off reliability, battery efficiency or historical access. No user file is included.

Clean build with JDK 17 and compile SDK 36, 30 synthetic and simulated tests passed, no lint issues. The APK has eight Health Connect read permissions. No Internet, history-extension, background health, write or delete access. Check actual grants, source attribution and availability on the phone using [the audit guide](history.md). Verify both saved reports after reopening. Defer import and scoring until provenance and coverage are known.

## Phase 1B · Dashboard handover

**Confirmed by user-reported Phase 1A audit.** Zepp wrote resting HR, sleep sessions and stages, oxygen saturation and records for HR, HRV and respiration. The latter three reached the old cap, so their full coverage was unknown. Steps had mixed writers. Skin temperature returned no records. Record counts do not establish totals, durations or measured values. Different day coverage for sleep and stages is possible. No phone report is included.

The dashboard imports a seven-date projection. Verify repeated refresh after normal Zepp sync, compare only Zepp step totals, check overnight sleep and stage coverage, cancel a refresh, reopen offline and clear local data. Retest BLE and both report buttons. See [definitions](history.md) and [phone flow](device.md). No Phase 1B phone results yet.

Local verification ran `./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 36 synthetic and simulated tests passed with zero skips, lint found no issues and the debug APK signature verified.

## Phase 1C · Handover

Confirmed by user report for 1B. All nine Zepp-filtered checks completed, including previously capped signals. The import observed sleep sessions and stages, HRV, heart and respiratory data, oxygen saturation and step records. Skin temperature was empty. A separate brief BLE attempt received valid notifications without reported malformed packets, link losses or retries. These results do not validate displayed values, step totals or repeatability. No phone reports were committed.

Use [the phone flow](device.md) and [definitions v2](sleep.md). Retest a repeated refresh and the two independent report buttons. No Phase 1C phone validation yet.

Local verification ran `./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 43 tests passed, none skipped. Lint reported zero errors and one OldTargetApi warning for the retained target SDK 35. APK signature and merged backup rules verified.

## Phase 2A · Everyday interface

**Confirmed by user report on the preceding build.** History queries completed. Cache readback, repeated derived sleep/HRV summaries and stage checks returned MATCH. No duplicate source IDs appeared, so deduplication was NOT_ASSESSED. Earlier testing demonstrated background Bluetooth collection. These internal checks cannot establish clinical accuracy or agreement with Zepp.

Home selects steps only for the current calendar date with matching time zone rules. It withholds a previous session median when either dependency is incomplete. Trends retains dated prior snapshots, including gaps. Diagnostics contains technical outcomes and sharing. Metric definitions, storage, BLE ownership and pairing are unchanged.

**Confirmed by simulation.** Reviewed all three screens with synthetic data in light and dark Robolectric API 35 renders. No personal files or screenshots were added. Next, use the [phone runbook](device.md) to check large text, rollover and a partial refresh, then navigate, rotate and share during collection. Phase 2A has no physical validation yet.

Local verification ran `./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 46 tests passed with zero skips. Lint found zero errors and one OldTargetApi warning for target 35. The APK signature verified. The merged manifest disables backups and has no Internet or health write permission.

## Corrective milestone · protected updates and useful metrics

Confirmed by historical APK inspection. Two recent CI releases had different Android debug certificates. See [migration and owner setup](signing.md). GitHub rejected Actions secret access. Publishing remains disabled until a trusted owner configures a restricted environment, backs up the key and enables distribution. Never publish another ephemeral debug build.

Confirmed locally with synthetic inputs. Two release builds (codes 8 and 9) passed certificate verification with the same disposable identity. Missing secrets failed closed. Exercised the setup script twice with a local mock CLI and verified the generated key was reused. The protected production key and real phone upgrade remain unverified.

The command `./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed 49 tests without failures or skips. Lint reported one existing OldTargetApi warning. The merged manifest still excludes backups and Internet access. Empty Zepp skin-temperature results now have an optional explanation. No new mapping, permission or pairing change.

Next decision — [select a native Home design](../design/README.md). Five synthetic API 35 renders were inspected, including both Home proposals and shared metric views. They stay outside production. Confirm the chosen responsive layout with larger text and TalkBack during implementation. No design or owner-signed update has been tested on the phone.

## Horizon 2.2 · time-aware Home

Concept A is implemented in Compose. Before noon the lead shows dated main sleep, from noon today’s step total, and from 18:00 an evening recap with the previous date when available. The local clock updates on resume and at minute boundaries. Only same-zone calendar buckets qualify for step comparisons. A missing sleep breakdown falls back to a labelled session span. The evening view makes no exertion claim. See [synthetic native renders](../design/horizon.png) and the [feature map](zepp.md).

Confirmed by synthetic tests and simulation. Local debug assembly and all 52 tests passed, including DST boundaries, missing days, zone changes and incomplete staging. Lint reported the existing target SDK 35 warning. No permission, BLE service, database or calculation changes. Physical UI, accessibility and owner-signed upgrades remain unverified. Prioritize a read-only activity availability study before adding intensity metrics. Device controls remain in Zepp. Protected distribution still needs [owner provisioning](signing.md).
