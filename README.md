# Helix — Android companion for the Amazfit Helio Strap

**The Amazfit Helio Strap is awesome. The Zepp app’s interface? For my everyday use, it sucks.**

Helix is my attempt to give that hardware the interface I actually want to open. It is an independent, local-first Android companion with a performance-focused dashboard, sleep and HRV trends, Health Connect history and optional live Bluetooth heart rate. Built with Kotlin and Jetpack Compose.

Zepp still does important work here. Keep it installed and keep your strap paired. Helix currently relies on Zepp’s upstream history exports and Heart Rate Push. It does not replace every device control or proprietary Zepp metric.

[Install a test APK](#install-a-test-apk) · [Features](#what-helix-does) · [Compatibility](#compatibility-and-device-evidence) · [Changelog](CHANGELOG.md) · [Documentation](#documentation)

## Screenshots

**Live heart rate first, with a dedicated Activities destination and quick starts.**

![Synthetic native Helix Home quick activity starts, activity history, and optional Health Connect sharing](design/activity-hub.png)

[Automatic and supported activity states](design/activity-hub-states.png) · [150% text](design/activity-hub-large.png) · [Activities, calculations and sync limits](docs/activity-sharing.md)

**Clearer detail pages.** Calculation notes stay accessible without taking over the screen.

![Synthetic native Helix live-first Home, concise sleep and HRV detail, and organized Diagnostics](design/polish-overview.png)

[Activity recording and launcher previews](design/polish-activities.png) · [Large text](design/polish-large.png) · [Simulated boot sequence](design/boot-motion.gif) · [UI review and evidence limits](design/UI-REVIEW-2.6.md)

The earlier Horizon screens below preserve the design history.


**Morning sleep, afternoon movement and an evening recap.** Horizon changes focus with local time while keeping the dates and freshness of the underlying records visible.

![Helix Android dashboard for Amazfit Helio Strap showing morning sleep, afternoon steps and evening movement summaries](design/daily-home.png)

**Readable trends and useful diagnostics.** Inspect a day, compare available summaries and share a sanitized technical report without transcribing health readings.

![Helix HRV trend with personal range shading, organized Diagnostics page and accessible large-text sleep summary](design/daily-detail.png)

**First launch and a month of context.** The short brand sequence leads into the project and permission explanation. Grouped month trends retain real gaps.

![Helix native synthetic launch introduction and local privacy permission explanation](design/everyday-launch.png)

![Helix synthetic month trends and personal sleep heart rate and HRV context](design/everyday-month.png)

All screenshots are native Jetpack Compose renders with **synthetic data**, produced using Robolectric API 35. They are design previews, not screenshots of someone’s health records. [More previews and the design brief](design/README.md).

## What Helix does

| Feature | Current behaviour |
|---|---|
| Time-aware Home | Live heart rate leads. Below it, Horizon prioritizes the latest main sleep in the morning, available movement from noon and an evening recap. |
| Recent history | Imports up to 30 local dates into private SQLite storage, with pagination, reconciliation, Changes API checks and source attribution. |
| Sleep and HRV | Keeps session span separate from recorded time asleep. Shows the selected main-session HRV RMSSD median alongside independent latest readings. |
| Dated trends | Shows actual dates, units, missing days, partial totals and retained older data. Sleep, Heart & vitals and Movement groups offer 1W/1M views. Detail uses compact comparisons and expandable explanations. It includes descriptive ranges, a prior-28-date personal reference when enough data exists, and week-to-week context. |
| Automatic refresh | Checks provider changes on opening and every minute while visible after setup. Unchanged checks skip the full import. Errors and unavailable change tracking back off. No hidden history work. |
| Live heart rate | Uses the standard Bluetooth LE Heart Rate service in a foreground service, started on visible launch after setup consent or with Start. Collection can continue while using other apps or locking the phone. |
| Remembered strap | Saves one verified reconnect hint privately. Later launches look for that strap. A unique advertised Helio name can connect after discovery, with manual selection when ambiguous or unavailable. |
| Optional calorie source | Zepp remains the default. Explicitly select another locally discovered active-energy writer in Trends. Other metrics remain Zepp-filtered. |
| Activities | Its own tab: recent Helix/Zepp sessions, cautiously labelled provider automatic flags, supported local types and four recent/suggested Home quick starts. Timer and HR summary reuse the existing live connection. |
| Optional workout sharing | With explicit opt-in, shares completed Helix type/start/end to Health Connect as Helix-written records. Stable private keys make retries idempotent. Amazfit import and remote strap start remain unverified. |
| Active energy | Today’s selected-provider movement energy and dated trend, distinct from basal/total burn and workout calories. No unsupported calorie estimate. |
| Local ownership | No account, backend, analytics, advertising or Internet permission. Backups are disabled. Clear Helix’s cache without deleting upstream records. |
| Shareable diagnostics | Stop saves a local Bluetooth report automatically. History refreshes save their own technical reports. Share deliberately from Diagnostics or the activity sharing section. Reports contain no health values. |

**Normal flow — Sync Zepp → Open Helix → View summaries and trends.** First launch introduces the MIT project, explains privacy and requests the reads and Bluetooth access you choose to allow. Subsequent fresh launches begin work during the short brand animation. Manual refresh remains available. For another calorie writer, use **Trends → Choose source**. Switching clears only the previous energy series and starts a foreground refresh.

Live collection stays optional. Enable Heart Rate Push in Zepp. Setup offers connect-on-launch, also adjustable in Diagnostics. Helix uses one saved, verified address first, or a unique matching advertised name after the discovery window. You can always use **Connect** and select the strap. After a successful subscription, Helix remembers it. Use **Diagnostics → Forget saved strap** to replace it. A changing Bluetooth address can require selecting again. **Stop live** stays stopped across tab switches, sharing and return to the same Activity. A later fresh app entry can start again if connect-on-launch remains enabled.

**Activity flow — Quick start on Home or Activities → Start → Finish.** For optional Android sharing, open **Activities → Sharing & connections → Enable Health Connect sharing**. Approve exercise sharing once. This is a local Health Connect path, not confirmed Zepp/Amazfit synchronization. The app still depends on Zepp for current history/device controls.

## Compatibility and device evidence

Helix targets **Android 13 and later (API 33+)** and uses AndroidX Health Connect client 1.1.0. The project’s phone evidence comes from a Samsung Galaxy S25 Plus reported as Android API 37. Automated Android lifecycle and rendering checks use API 35.

| Data path | What has been demonstrated |
|---|---|
| Standard Bluetooth heart rate | Earlier phone trials received valid live measurements, including one roughly 33-minute background session. Battery information was available. RR intervals were absent in those samples. |
| Zepp-written history | Earlier phone imports populated heart rate, resting heart rate, HRV, sleep, steps, SpO₂ and respiration. Internal cache and stage checks matched. |
| Distance | A complete Zepp query returned 50 records over six dates with aggregate checks matching. This establishes access, not displayed accuracy or wearable provenance. |
| Active calories | Zepp was empty. An all-writer query found 641 observations from other writers. The optional source picker and selected-source totals still need phone validation. |
| Exercise sessions | The observed all-writer query completed empty. Helix supports importing sessions when a provider supplies them. |
| Skin temperature | A permitted query completed empty. Hardware capability and export coverage remain unresolved. |

A writer identifies an application, not necessarily a wearable. Empty results do not prove zero activity or missing hardware. The new automatic refresh, remembered-device flow and redesigned UI await physical-device validation. [Full capability matrix](docs/research.md) · [Current status](docs/status.md).

## Install a test APK

**Helix 2.7 is under development. Permanent signing is deferred.** Temporary debug-signed APKs are available through [successful validation runs](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Afeature%2Feveryday-history+event%3Apush). This channel currently runs on the retained `feature/everyday-history` branch. Merging into main does not create a protected release.

1. Sign in to GitHub, open a successful run and download its **PHONE-TEST** artifact within 14 days.
2. Extract the ZIP. It contains `helix-2.7-debug.apk`, its SHA-256 checksum, `BUILD.txt` and `NOTICE.txt`. Check the checksum with a trusted offline tool. On Linux, use `sha256sum -c helix-2.7-debug.apk.sha256` from the extracted folder.
3. Open the APK on your phone. Temporarily permit installation from the chosen download or file app, then revoke its **Install unknown apps** permission afterward.
4. Sync Zepp, open Helix and approve the Health Connect reads you want to use.

Optional ADB installation from a trusted computer uses `adb install -r helix-2.7-debug.apk`.

**Temporary certificates can change between builds.** If Android reports an incompatible signature, uninstalling and reinstalling Helix may be necessary. Uninstalling erases its local cache, recorded activities, reports, source choice, setup and strap memory. Save needed reports privately first and keep Zepp paired. These builds do not fix permanent update continuity.

**UNSIGNED-INSPECTION** is a separate artifact for inspection. Android cannot install its unsigned APK. After owner provisioning, protected main-branch releases use a pinned certificate and increasing version codes. [Signing and update instructions](docs/signing.md) · [Phone runbook](docs/device.md).

## Privacy and calculations

Helix keeps health values, timestamps, workout details, the selected writer and a verified Bluetooth address in private app storage or memory. Optional activity sharing deliberately writes type and start/end to Android Health Connect, where other authorized apps may read copies. Reports exclude health readings, device identifiers, raw source packages, exact timestamps, raw packets, credentials and free-text logs. At most ten sanitized reports are retained. Sharing grants temporary read access to the chosen recipient. Personal reports and screenshots never belong in Git, CI or public issues.

Historical imports are read-only. A separate opt-in requests only exercise write access for completed Helix sessions. Helix requests no location, routes, extended history or background Health Connect access. Nearby devices permissions support live Bluetooth. Notification permission makes its Stop action convenient. Backups are disabled. Screenshots are allowed and may contain health data. Review them before sharing; they do not belong in this public repository.

[Activity recording](docs/recording.md) retains at most 30 local sessions with bounded checkpoints and honest interrupted recovery. Delete them from Activities, independently of imported history. They never enter technical reports. Optional sharing writes session type/timing only, never HR summaries or routes. Turning it off stops future writes; local deletion leaves previously shared Health Connect copies. [Sharing boundaries](docs/activity-sharing.md).

Metric definitions are explicit. Daily steps, distance and active energy remain distinct. Overlapping or boundary-crossing activity records can make totals unavailable. Personal ranges describe recent records and are not clinical normal ranges. Helix does not provide recovery, readiness, BioCharge or strain scores, medical alerts or training prescriptions. It is not a medical device.

[Thirty-day context and sync](docs/month-history.md) · [Direct access research](docs/direct-access.md) · [History and privacy](docs/history.md) · [Sleep and HRV definitions](docs/sleep.md) · [Activity calculations](docs/activity.md).

## Build and verify

Use JDK 17 and the Android SDK. Set `ANDROID_HOME` or `sdk.dir` in an untracked `local.properties`, accept SDK licences locally, then run from the repository root.

```sh
sdkmanager "platforms;android-36" "build-tools;35.0.0" "platform-tools"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The local APK is `app/build/outputs/apk/debug/app-debug.apk`. Tooling is pinned to Gradle 8.11.1, Android Gradle plugin 8.9.2 and Kotlin 2.1.20, with compile SDK 36 and target SDK 35. The current checks and synthetic test results are recorded in [status](docs/status.md). Lint retains the target SDK warning. CI checks each new commit independently. [Contributor instructions](AGENTS.md).

## Frequently asked questions

### Can Helix replace Zepp for the Amazfit Helio Strap?

It provides another Android interface for available data. Zepp currently remains necessary for the existing pairing, upstream history synchronization and enabling Heart Rate Push. Device controls stay in Zepp.

### Does Helix read live HRV or raw PPG?

Live Bluetooth uses standard heart-rate measurements. Optional RR intervals are parsed only when present. Historical HRV comes from Health Connect RMSSD records. Helix does not derive beat intervals from BPM or expose a raw PPG stream.

### Why are workouts, calories or temperature missing?

A read grant does not guarantee records. The writer may not have exported that type in the requested window. Diagnostics distinguishes empty, denied, unsupported, failed, capped and retained-data states. Another calorie writer is used only after explicit selection.

### Is Helix a Zepp OS app or an official Amazfit app?

Helix is an independent native Android app. It is not a Zepp OS watch app and is not affiliated with Amazfit, Zepp Health or WHOOP. Its performance-focused visual brief does not reproduce proprietary WHOOP metrics. A local Helix activity does not start the strap’s workout mode. **Open Zepp** is a handoff to that app, not a claim of remote control.

## Documentation

- [Changelog](CHANGELOG.md) — user-facing changes by implementation milestone.
- [Architecture](docs/architecture.md) — collection, storage and synchronization boundaries.
- [Capability matrix](docs/research.md) — source research, licences and device evidence.
- [Roadmap](docs/zepp.md) — future metrics and device functionality.
- [Status and handover](docs/status.md) — verification, limitations and next steps.
- [Design system](DESIGN.md) — native styling and the supplied aesthetic brief.
- [Machine-readable project guide](llms.txt) — concise facts and canonical documentation links for retrieval tools.

Helix source is licensed under [MIT](LICENSE), as selected by the project owner. Bundled Inter and Barlow fonts retain their SIL Open Font License notices. Dependency licences remain independent.
