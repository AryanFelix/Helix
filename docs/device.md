# Galaxy S25 Plus · Private phone test

**Install → Start → test → Stop → Share report (.txt)**

1. Confirm the actual OS under Settings → About phone → Software information. Android 17 is user-reported. If using ADB on a trusted computer, optionally confirm API level using `adb shell getprop ro.build.version.sdk`. Note firmware locally in Zepp. Do not share serials or screenshots.
2. Sign in to GitHub. Open [Android diagnostics](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Aphase-0%2Fdata-access+event%3Apush) and select a green **push** run on `phase-0/data-access` matching the reviewed commit. Under **Artifacts** download `helix-<commit>-apk-sha256-<digest>` within seven days.

   - **Verify**. In Samsung My Files → Downloads, select the ZIP and tap Extract. Expect only `app-debug.apk` and `app-debug.apk.sha256`. Hash the extracted APK with a trusted offline SHA-256 utility. Compare the entire result against the first 64 characters in the checksum file and the suffix of the GitHub artifact name. GitHub’s ZIP digest covers a different file. Stop on any discrepancy. On a computer, use `sha256sum -c app-debug.apk.sha256` (Linux), `shasum -a 256 -c app-debug.apk.sha256` (macOS) or compare `(Get-FileHash .\app-debug.apk -Algorithm SHA256).Hash` (PowerShell) in the extracted folder.
   - **Direct install**. Tap the verified APK. If prompted, open Settings and temporarily enable **Allow from this source** only for the file or download app opening it. Return and tap Install. Immediately search Settings for **Install unknown apps**, select that same app and switch it off, even if installation failed. Respect device security policies.
   - **Optional ADB**. With Android platform tools on a trusted computer, temporarily enable USB debugging, connect only this phone and authorize the computer. Run `adb install -r app-debug.apk` in the extracted folder. Disconnect and disable debugging afterward.
   - **Update conflicts**. CI debug signing keys may differ between runs. If Android reports incompatible signatures, uninstall Helix only (this clears its app data), then reinstall the verified APK. Keep Zepp and the strap paired. Wear the strap and confirm Zepp still works.

3. Enable **Heart Rate Push** (or **Heart Rate Broadcast**) in Zepp under Device → Helio Strap → Health Monitoring. Keep the existing pairing.
4. Open Helix, tap **Start**, allow Nearby devices if prompted and select your strap.
5. Keep Helix visible for about two minutes, then tap **Stop**. It automatically saves a technical .txt report. If the attempt fails or you leave the app, it saves that outcome too.
6. Tap **Share report (.txt)** and choose the app/chat where you want to send it. There is no checklist to type, folder to select or separate export step. Reopening Helix retains access to the latest saved report.

The report excludes heart-rate and RR values, battery percentages, device names and identifiers, wall-clock times, raw packets and free-text logs. Its fixed fields include app/Android API versions, relative duration, scan/connection/subscription outcomes, received/malformed counts, RR/battery availability, gap episodes and retries. Up to ten reports remain in private, backup-excluded storage. Sharing grants temporary access to that file; copies sent to other apps follow those apps' retention rules.

A report describes observed software outcomes. It cannot independently prove which strap was selected, whether Zepp was open, whether the peripheral released its connection, or why a reading stopped. RR is unassessed until a valid measurement arrives. Absence refers only to received packets. Battery UNTESTED means no check ran. NOT_EXPOSED means discovery found no standard battery characteristic. NO_RESULT means a request started without a completed result. Other errors are separate. PRESENT means at least one valid read, even across retries.

If saving fails, check free space and repeat the test. After reopening, the last successfully saved report can belong to an earlier attempt. Share only with a trusted recipient. Do not send raw Bluetooth or system logs. Keep reports out of the public repository.

For phone validation, cancel the share sheet once, reopen Helix and share again. Confirm that the recipient can open a .txt attachment with the original end reason. Try a denied permission or timed-out scan separately. Confirm that the new report describes the failure. Then test a visible 30-minute session, range loss/reconnection and Zepp coexistence. Overnight history, other firmware and battery impact remain later work.
