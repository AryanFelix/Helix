# Helix · Phase 0

Can the Amazfit Helio Strap deliver usable heart rate to an Android phone while Zepp stays installed? This foreground diagnostic tests that question. **No phone or strap results yet.**

## Build locally

Use JDK 17 and an Android SDK with command-line tools. Set ANDROID_HOME to its directory or specify sdk.dir in local.properties. From the repository root, with the SDK licences accepted locally, run

```sh
sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The local APK is `app/build/outputs/apk/debug/app-debug.apk`. Follow the [phone test](docs/device.md). Debug builds are for personal testing only. Never publish device output.

Gradle 8.11.1 (checksum pinned), Android Gradle plugin 8.9.2 and Kotlin/Compose compiler 2.1.20 target Java 17 and SDK 35. API 33+ keeps the value-bearing BLE callbacks and descriptor write API on a single code path. Activity Compose 1.10.1 hosts Material 3 1.3.2. Android handles BLE directly. JUnit 4.13.2 is test-only.

Only Nearby devices scanning and connection are requested. No location inference, Internet permission, account, database, analytics, export or background service. Backups and screenshots are disabled. Stop clears session memory. Do not use as a medical monitor.

[Evidence and capability matrix](docs/research.md) · [Architecture and roadmap](docs/architecture.md) · [Handover](docs/status.md)
