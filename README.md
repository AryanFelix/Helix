# Helix · Android companion 2.4

[Everyday interface and native previews](design/README.md) · [Metric and device roadmap](docs/zepp.md) · [Protected signing setup](docs/signing.md)

Horizon shows available metrics in Trends. Open **Why are some metrics missing?** for empty results, permission issues and refresh failures. Older data stays dated.

**Open Helix → View summaries and trends**

History updates automatically on opening when older than 15 minutes or from another local date or zone. Grant access once with **Connect history**. A manual refresh remains available. Sync Zepp normally because it supplies the upstream records. Stay in Helix while a read completes.

After one successful live connection, **Start** finds the saved strap without another selection. The private reconnect hint survives app restarts. If the strap is missing or its Bluetooth address changes, Helix offers selection. Use **Diagnostics → Forget saved strap** to replace it. Reinstalling erases this private memory.

- **Home** follows local time. Before noon, Horizon leads with the latest dated main sleep. From noon it leads with today’s Zepp steps so far or another available activity summary. From 18:00 the recap adds yesterday’s recorded steps if both dates are available in the same import. The comparison is a partial day against a prior day. It does not estimate exertion. Tap the headline or any metric row to open the seven-day detail. Scroll down for optional live heart rate. Sync Zepp before **Refresh history**, approve reads if asked and keep Helix visible while refreshing.
- **Trends** lets you select a metric and tap a day in its seven-day window. The overview uses bars for totals and durations and lines for readings. Each detail dot represents one available summary. A dash means unavailable. Read **How is this calculated?** for the definition. A previous snapshot retains its original dates and import age.
- **Diagnostics** shows exercise, active calorie and distance coverage after refresh, permission guidance, refresh outcomes, separate history and Bluetooth report buttons, and the cache deletion control.

Today’s step total covers only the current local date through the last successful step refresh. Refresh after a time zone change. Sleep dates follow the session end in the import zone. A Zepp writer does not establish which wearable produced a record. See [metric definitions and limits](docs/history.md).

Helix stores daily health summaries, selected sleep windows, stage durations and session HRV medians in a private, backup-excluded SQLite cache. **Clear local dashboard data** removes that cache without changing Health Connect or Zepp. Technical reports stay separate. A failed metric retains its previous snapshot. An empty successful refresh removes old entries.

The dashboard separates latest HRV from the [Helix main-session median](docs/sleep.md). Session span and recorded sleep are different. Missing staging or observations can leave a summary unavailable. Automatic checks compare projections with cache readback and repeated inputs when available. Share only the technical report privately.

## Activity history

During **Refresh history**, choose which Health Connect reads to allow. From noon, tap a movement row on Home or use **Trends → Workouts → Show details** at any time. Sessions appear once on the start date with elapsed time including pauses. Active energy and distance are separate daily totals. A dash can indicate a gap or overlapping records that prevent a reliable total. Tap a date to inspect. See [activity definitions](docs/activity.md) and [privacy and permissions](docs/history.md).

The private cache includes workout type and start/end times. The technical report excludes these details and all activity amounts. A phone refresh demonstrated Zepp distance access. Zepp remains the default. To use another app for active energy only, choose **Refresh history → Trends → Choose source → select a writer → Home → Refresh history**. Selecting a writer clears the prior energy series and updates automatically while Helix is visible. Helix never blends writers or guesses the wearable. App labels stay on this phone. See [source handling](docs/activity.md) and [synthetic previews](design/energy.png). Permanent signing is intentionally deferred. The temporary validation channel below is separate from protected releases.

## Temporary Samsung test · 2.4

Sign in to GitHub and open a successful [feature branch push](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Afeature%2Factivity-history+event%3Apush). Under Artifacts download **PHONE-TEST** within 14 days. Extract in My Files, check the APK against its SHA-256 file, then open `helix-2.4-debug.apk`. Temporarily allow My Files under **Install unknown apps** and revoke that permission afterward. Sync Zepp → Refresh history → Diagnostics → Share history report (.txt) privately.

Fresh runners may use different debug certificates. If installation reports an incompatible signature, save needed reports privately before choosing to uninstall Helix and reinstall. Uninstalling erases the local dashboard and reports. Leave Zepp paired. No update continuity is guaranteed.

**UNSIGNED-INSPECTION** contains an unsigned release variant. Android cannot install it. Both ZIPs include BUILD.txt and NOTICE.txt. See [validation details](docs/signing.md).

## Protected Samsung distribution after provisioning

After [owner setup](docs/signing.md), sign in to GitHub and open [main runs](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Amain). Choose a successful **distribute** job and download `helix-<commit>-release` within seven days. Verification-only runs have no installable artifact.

   - Extract the ZIP with My Files. Expect only `helix.apk` and `helix.apk.sha256`. Compare all 64 SHA-256 digits using a trusted offline tool or run `sha256sum -c helix.apk.sha256` on Linux. Stop on mismatch. Confirm the signing certificate against the owner pin as described in the signing guide.
   - Open the verified APK, temporarily permit installation from the chosen file app and revoke **Install unknown apps** for that app immediately afterward. Optional ADB alternative on a trusted computer with USB debugging temporarily enabled — `adb install -r helix.apk`.
   - If an old runner-signed build is installed, the first protected release requires a one-time reinstall. This erases local data. Save needed reports privately first. Keep Zepp paired. For later signature conflicts stop and check the certificate before touching local data.

## Build locally

Use JDK 17 and an Android SDK with command-line tools. Set ANDROID_HOME to its directory or specify sdk.dir in local.properties. From the repository root, with the SDK licences accepted locally, run

```sh
sdkmanager "platforms;android-36" "build-tools;35.0.0" "platform-tools"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The local APK is `app/build/outputs/apk/debug/app-debug.apk`. Follow the [phone test](docs/device.md). Debug builds are for personal testing only. Never publish device output.

Gradle 8.11.1 (checksum pinned), Android Gradle plugin 8.9.2 and Kotlin/Compose compiler 2.1.20 use Java 17, compile SDK 36 and target SDK 35. API 33+ keeps the value-bearing BLE callbacks and descriptor write API on a single code path. Activity Compose 1.10.1 hosts Material 3 1.3.2. Android handles BLE directly. JUnit 4.13.2 is test-only.

## Test and share the result

Enable Heart Rate Push in Zepp, open Helix, tap Start and select your strap. Once connected, switch apps or lock the phone. Return to Helix and tap **Stop**, or use **Stop and save** in the notification. A plain-text diagnostic report saves automatically. Open **Diagnostics** and tap **Share report (.txt)** and choose the app or chat where you want to send it. No typed checklist, storage permission, folder picker or manual export is needed. Failed attempts also save a report. An interrupted process can leave a clearly marked partial report from its last checkpoint. The latest report remains available after reopening Helix.

Reports contain app/Android API versions, relative elapsed times, technical outcome codes, counts, gaps/retries and whether RR/battery data was available. They exclude health readings, RR values, battery percentages, device names and identifiers, wall-clock times, packets and free-text logs. The reports cannot automatically establish Zepp coexistence or the selected device's identity.

Nearby devices access is required for live BLE only. A connected-device foreground service runs during the test. Notification permission is optional and makes the Stop action accessible outside Helix. No location inference, Internet permission, account or analytics. Backups and screenshots are disabled. Stop clears live readings from memory after recording the technical outcomes. Up to ten sanitized .txt reports remain in private app storage, excluded from backups; sharing grants temporary read access to the chosen receiver. Uninstalling Helix removes its local reports, but cannot retract copies already shared. Do not use as a medical monitor.

[Evidence and capability matrix](docs/research.md) · [Architecture and roadmap](docs/architecture.md) · [Handover](docs/status.md)

The everyday interface uses bundled Barlow Condensed and Manrope under the SIL Open Font License. Metric details include a weekly average, descriptive recent-range context and practical habit guidance. These comparisons describe the available records and do not assign recovery scores. See [calculation definitions](docs/history.md#on-screen-recent-context) and the [design review](design/WHOOP-REVIEW.md).
