# Galaxy S25 Plus · Private phone test

For temporary 2.4 testing follow the [PHONE-TEST installation guide](../README.md#temporary-samsung-test--24). Skip the protected installation steps below. Runner signatures may change between builds. Android cannot install UNSIGNED-INSPECTION.

**Open Helix → Refresh if needed → View summaries and trends**

Try switching tabs and rotating with live collection running. Horizon uses a charcoal theme. Check larger text, a missing date in Trends and today’s step label after midnight. Inspect values privately.

**Install → Home → Start → select strap → switch apps or lock phone → return → Stop → Diagnostics → Share report (.txt)**

1. Confirm the actual OS under Settings → About phone → Software information. Android 17 is user-reported. If using ADB on a trusted computer, optionally confirm API level using `adb shell getprop ro.build.version.sdk`. Note firmware locally in Zepp. Do not share serials or screenshots.
2. After [owner setup](signing.md), sign in to GitHub and open the [main runs](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Amain). Choose a successful **distribute** job and download `helix-<commit>-release` within seven days. Verification-only runs have no installable artifact.

   - Extract the ZIP with My Files. Expect only `helix.apk` and `helix.apk.sha256`. Compare all 64 SHA-256 digits using a trusted offline tool or run `sha256sum -c helix.apk.sha256` on Linux. Compare the certificate with the owner pin using the signing guide. Stop on mismatch.
   - Open the verified APK, temporarily permit installation from the chosen file app and revoke **Install unknown apps** for that app immediately afterward. Optional ADB alternative on a trusted computer with USB debugging temporarily enabled — `adb install -r helix.apk`.
   - Only users migrating from the old runner key need to reinstall once. This erases local data. Save needed reports privately first. Keep Zepp paired. For later signature conflicts stop and check the certificate before touching local data.

3. Enable **Heart Rate Push** (or **Heart Rate Broadcast**) in Zepp under Device → Helio Strap → Health Monitoring. Keep the existing pairing.
4. Open Helix, tap **Start**, allow Nearby devices if prompted and select your strap.
5. Allow notifications for convenient controls, or stop inside Helix if denied. Wait for Connected before locking the phone. Use another app or lock the screen for a few minutes. Return to Helix and tap **Stop**, or tap **Stop and save** in the notification. Wait for the saved message.
6. Open Diagnostics and tap **Share report (.txt)** and choose the app/chat where you want to send it. There is no checklist to type, folder to select or separate export step. Reopening Helix retains access to the latest saved report.

The report excludes heart-rate and RR values, battery percentages, device names and identifiers, wall-clock times, raw packets and free-text logs. Its fixed fields include app/Android API versions, relative duration, scan/connection/subscription outcomes, received/malformed counts, RR/battery availability, gap episodes and retries. Up to ten reports remain in private, backup-excluded storage. Sharing grants temporary access to that file; copies sent to other apps follow those apps' retention rules.

A report describes observed software outcomes. It cannot independently prove which strap was selected, whether Zepp was open, whether the peripheral released its connection, or why a reading stopped. RR is unassessed until a valid measurement arrives. Absence refers only to received packets. Battery UNTESTED means no check ran. NOT_EXPOSED means discovery found no standard battery characteristic. NO_RESULT means a request started without a completed result. Other errors are separate. PRESENT means at least one valid read, even across retries.

If saving fails, free space and tap **Retry report storage** before closing Helix. The latest saved file is private and appears inside Helix, not in Downloads. Share only with a trusted recipient. Do not send raw Bluetooth or system logs. Keep reports out of the public repository.

For phone validation, cancel the share sheet once, reopen Helix and share again. Confirm that the recipient can open a .txt attachment with the original end reason. Try a denied permission or timed-out scan separately. Confirm that the new report describes the failure. Then test a 30-minute background session, range loss/reconnection and Zepp coexistence. Overnight history, other firmware and battery impact remain later work.

## What to expect

The technical report includes visibility transitions and counts of valid notifications processed while Helix was hidden. These do not distinguish locking from switching apps or prove continuous delivery. Try the second Stop option in a separate session. To check interruption recovery, optionally use Android Settings → Apps → Helix → Force stop during a separate test after at least 20 seconds. Reopen Helix and expect an incomplete report and no automatic scan. Uninstalling or clearing app data deletes local reports.

Samsung sleeping-app policies, radio loss and Android process termination can interrupt delivery. Start with default battery settings. No exemption is required. With notification permission denied, Android may show the service only in the active apps manager. Its system Stop control can kill the process without a final save. Use Helix Stop for a complete report.

## Activity evidence and update continuity

Optional active energy source — after Refresh history, open Trends and choose one writer, then refresh on Home. Switching clears only cached energy. Other metrics stay on Zepp. Do not share writer names or screenshots.

Explore **Trends → Workouts → Show details** and the separate active energy and distance dates when available. Confirm local dates around midnight, gaps and partial labels. Private results can establish export coverage for that window only. No readings or screenshots are needed.

**Sync Zepp → Refresh history → choose read permissions → Diagnostics → Share history report (.txt)**. No manual transcription. Keep Helix visible during refresh. The current session shows coverage in Diagnostics. After reopening, the last saved report remains shareable. Check exercise, active calories and distance independently. A denied or capped read cannot establish absence. A complete empty temperature read leaves hardware and export coverage unresolved.

For a protected update, install a higher version with the same verified certificate over the first protected build. Open Helix before refreshing and verify the local dashboard and prior reports remain accessible. Record only success or failure privately. Never post readings, reports or screenshots. A runner-to-owner reinstall cannot demonstrate preservation.

## Dashboard regression

Sync Zepp normally. **Refresh history → approve reads if asked → view dashboard → Diagnostics → Share history report (.txt)**. Leave Helix visible. Check the dates, step source, latest sleep and the age of measurements privately. Refresh twice with unchanged upstream data and check for inflation. Cancel another refresh and verify previous values are labelled. Reopen Helix and confirm the cache survives. Test during live BLE collection and confirm it stays connected. Share only the technical import report privately if needed.

In Diagnostics use **Clear local dashboard data** and confirm Health Connect entries remain available, then refresh. Leave Zepp paired.

Refresh twice with Helix still open to exercise the comparison. No manual transcription is needed. Check that the selected session, stage coverage, window and observation count make sense privately. A changed upstream record or clipped window can make repeat comparison unavailable. Share the technical file only.

## Everyday flow

Open Helix after granting history access once. A stale cache updates automatically while the app remains visible. Manual refresh still works. After a successful strap subscription, Stop and reopen Helix. Start should find the remembered strap. If its address changed or it is unavailable, selection remains possible. Forget saved strap in Diagnostics clears the private hint. Temporary APK reinstalls erase app memory. These changes await physical phone validation. No manual transcription is required.
