# Handover · Phase 0

PHASE_0_AWAITING_DEVICE_VALIDATION

2026-12-22 UTC. Initial checkout and remote had no commits or AGENTS.md. Empty baseline on main for review. All implementation belongs on phase-0/data-access.

**Confirmed** by local software checks: the machine initially had Java 21 runtime only. Provisioned checksum-verified Temurin JDK 17.0.21.1, Gradle 8.11.1, Android 35 r2, Build Tools 35.0.0 and Platform Tools 37.0.4. Cloud-specific paths and proxy settings are outside version control. Rebuild elsewhere via README.

- `./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` succeeded, 52 tasks executed. JUnit XML reports four synthetic tests, zero failures/errors/skips. Lint reports no issues. Earlier compiler target and missing javac failures resolved with JDK 17 and explicit Java 17 target. Added extraction exclusions and icon after first lint.
- `apksigner verify app/build/outputs/apk/debug/app-debug.apk` succeeded. `aapt dump permissions app/build/outputs/apk/debug/app-debug.apk` showed scan, connect and AndroidX's app-private receiver permission only. No personal data in the build.
- `adb devices` found zero devices. No emulator executable or KVM device. No UI, radio, strap, coexistence or Health Connect runtime validation. Hosted CI is a separate run.

Next: follow [phone validation](device.md) and bring back only the sanitized checklist. Resolve any Push or reconnect failures before history work. Recheck blocked primary documentation in [research](research.md) with permitted network access. Do not enable companion replacement. Use [the history decision](architecture.md) to gate a later read-only trial.

## Phase 0.1 · APK delivery

The local offline Gradle build, test and lint tasks succeeded. The checksum step accepted the built APK and rejected a missing file. Use the successful branch push run for the reviewed commit to obtain the seven-day ZIP per [phone instructions](device.md). PR checks run without publication. Verify each download independently because CI signs each build with a temporary debug key. No application changes or physical results.
