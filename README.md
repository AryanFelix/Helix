# Helix · Phase 1A

**Install → Start → select strap → switch apps or lock phone → return → Stop → Share report (.txt)**

Can the Amazfit Helio Strap deliver usable heart rate to an Android phone while Zepp stays installed? One user trial demonstrated background delivery. That does not establish universal screen-off reliability or historical coverage.

## Read-only history check

**Check history → approve Android permissions → wait → Share history report (.txt)**

No Bluetooth session is required. Keep the app visible during the seven-day audit. Only counts, coverage, broad writer categories and technical results are stored. Empty results describe what this phone made available. [Interpreting coverage](docs/history.md)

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

Enable Heart Rate Push in Zepp, open Helix, tap Start and select your strap. Once connected, switch apps or lock the phone. Return to Helix and tap **Stop**, or use **Stop and save** in the notification. A plain-text diagnostic report saves automatically. Tap **Share report (.txt)** and choose the app or chat where you want to send it. No typed checklist, storage permission, folder picker or manual export is needed. Failed attempts also save a report. An interrupted process can leave a clearly marked partial report from its last checkpoint. The latest report remains available after reopening Helix.

Reports contain app/Android API versions, relative elapsed times, technical outcome codes, counts, gaps/retries and whether RR/battery data was available. They exclude health readings, RR values, battery percentages, device names and identifiers, wall-clock times, packets and free-text logs. The reports cannot automatically establish Zepp coexistence or the selected device's identity.

Nearby devices access is required for live BLE only. A connected-device foreground service runs during the test. Notification permission is optional and makes the Stop action accessible outside Helix. No location inference, Internet permission, account, health database or analytics. Backups and screenshots are disabled. Stop clears health readings from memory after recording the technical outcomes. Up to ten sanitized .txt reports remain in private app storage, excluded from backups; sharing grants temporary read access to the chosen receiver. Uninstalling Helix removes its local reports, but cannot retract copies already shared. Do not use as a medical monitor.

[Evidence and capability matrix](docs/research.md) · [Architecture and roadmap](docs/architecture.md) · [Handover](docs/status.md)
