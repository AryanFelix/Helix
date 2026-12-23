# Helix · Phase 2A

**Open Helix → Refresh if needed → View summaries and trends**

- **Home** shows the latest main sleep, recorded time asleep, same-session HRV median, provider resting heart rate and today's Zepp steps. Scroll down for optional live heart rate. Sync Zepp before **Refresh history**, approve reads if asked and keep Helix visible while refreshing.
- **Trends** lets you select a metric and tap a day in its seven-day window. Each dot represents one available summary. A dash means unavailable. Read **How is this calculated?** for the definition. A previous snapshot retains its original dates and import age.
- **Diagnostics** has permission guidance, refresh outcomes, separate history and Bluetooth report buttons, and the cache deletion control.

Today’s step total covers only the current local date through the last successful step refresh. Refresh after a time zone change. Sleep dates follow the session end in the import zone. A Zepp writer does not establish which wearable produced a record. See [metric definitions and limits](docs/history.md).

Helix stores daily health summaries, selected sleep windows, stage durations and session HRV medians in a private, backup-excluded SQLite cache. **Clear local dashboard data** removes that cache without changing Health Connect or Zepp. Technical reports stay separate. A failed metric retains its previous snapshot. An empty successful refresh removes old entries.

The dashboard separates latest HRV from the [Helix main-session median](docs/sleep.md). Session span and recorded sleep are different. Missing staging or observations can leave a summary unavailable. Automatic checks compare projections with cache readback and repeated inputs when available. Share only the technical report privately.

## Install on Samsung without building

Sign in to GitHub and open [Android diagnostics runs](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Aphase-0%2Fdata-access+event%3Apush). Pick the successful **push** for the intended commit. In **Artifacts**, download `helix-<commit>-apk-sha256-<digest>` within seven days. PR checks only verify the app.

1. Extract the ZIP with My Files. Check that it contains only `app-debug.apk` and `app-debug.apk.sha256`. Use a trusted offline SHA-256 tool on the APK and compare all 64 hex characters with the checksum file and the artifact name suffix. On Linux, run `sha256sum -c app-debug.apk.sha256` in the extracted folder. Stop on mismatch.
2. Open the APK. When prompted, temporarily allow **Install unknown apps** for the app opening it, such as My Files. Install Helix, then search Settings for **Install unknown apps** and turn that source off. Alternatively use `adb install -r app-debug.apk` from the extracted folder with USB debugging temporarily enabled.
3. CI debug keys can change between runs. For an incompatible signature, uninstall only Helix (clears its app data), then install the verified APK again. Leave Zepp paired. See the [phone runbook](docs/device.md).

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
