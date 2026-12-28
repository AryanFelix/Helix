# Galaxy S25 Plus · Private phone validation

**Install → Open Helix → allow the reads you want → view Home and Trends.**

For temporary 2.7 builds use the [PHONE-TEST installation guide](../README.md#install-a-test-apk). Extract the ZIP and verify `helix-2.7-debug.apk.sha256`, then open the APK. Temporarily allow installation from that file app and revoke **Install unknown apps** afterward. Optional trusted-computer alternative is `adb install -r helix-2.7-debug.apk`. Android cannot install UNSIGNED-INSPECTION. Certificates may differ between temporary builds. A signature conflict can require reinstalling, which removes Helix’s cache, recorded activities, reports, setup and saved strap. Keep Zepp paired.

## Normal use

First launch introduces the MIT project and GitHub, explains local privacy and offers connect-on-launch. Android then asks for Health Connect reads and Nearby devices/notification access. You may deny individual reads and still use available features. Missing Health Connect provider access does not grant or deny Bluetooth access. Notifications make Stop accessible outside Helix; their denial does not mean Bluetooth permission was denied.

Sync Zepp normally. On later fresh entries Helix checks history and optionally starts live collection while the short brand sequence plays. Every visible minute checks provider changes. Full imports may take longer and are serialized, cancellable and bounded. Errors and unsupported change tracking back off. Hiding cancels history work; returning checks again. Upstream freshness still depends on Zepp.

**Sync Zepp → Open Helix → View summaries and trends → Diagnostics → Share history report (.txt).** No typed checklist, readings or folder selection. Use manual Refresh history when you want a complete reconciliation/report, including a repeat consistency check. An unchanged automatic poll preserves the previous report and import time. The check time is separate.

Trends groups Sleep, Heart & vitals and Movement with 1W/1M views. Inspect a date for its definition, measurement/session age, source and coverage. New personal references require at least 14 earlier recorded dates. Missing temperature remains unavailable. Another active energy writer enters the dashboard only after explicit selection in Movement; other types stay Zepp-filtered.

## Live collection

In Zepp enable **Heart Rate Push** or **Heart Rate Broadcast**, under Device → Helio Strap → Health Monitoring where offered. The exact label is firmware-dependent. Keep the existing pairing. Helix prioritizes its privately remembered subscribed address. With no saved address, it may connect after a 15-second scan if exactly one advertised Helio name matches. A name is not verified device identity. Multiple or differently named candidates require selection. **Start** remains available from Home, **Connect on app launch** is optional in Diagnostics, and **Forget saved strap** removes the local hint.

**Start or launch → connect → switch apps/lock phone → return → Stop → Diagnostics → Share Bluetooth report (.txt).** Stop saves automatically. Opening a share sheet or rotating does not stop an active service. Stop remains stopped across return to the same Activity; a later fresh entry may start again when the preference is enabled. System process termination can interrupt delivery. On reopening, a persisted checkpoint is recovered as incomplete before any newly authorized launch attempt. No service silently resumes itself.

The latest saved file is inside Helix, not Downloads. A failed save shows Retry report storage. Reports exclude heart rate, RR values, battery percentages, names/identifiers, wall-clock times, packets, writer packages and logs. They include relative duration, technical outcomes, availability, counters and visibility transitions. Up to ten remain in private backup-excluded storage. Sharing grants temporary read-only access; recipients control their copies. Keep actual reports out of Git, CI and public issues. Screenshots are now permitted and can contain health data; keep them private too.

## Remaining evidence boundaries

One earlier API 37 trial demonstrated roughly 33 minutes of background measurements and sharing, with battery available and RR absent. Earlier history and source-coverage findings are in [status](status.md). None establishes this release’s onboarding, minute changes polling, 30-date coverage, automatic discovery, selected energy totals or new sleep HR mean on the phone.

Physical validation can use the normal flows above and share only automatic sanitized reports privately. Range loss, Zepp coexistence, longer screen-off use, Samsung sleeping-app policies, other firmware and battery impact remain separate device-specific work. Default battery settings are sufficient for initial use; no exemption is required. The Android active-app Stop control may kill the process without final callbacks; use Helix Stop for a complete report. Visibility counters cannot distinguish screen lock from switching apps.

Actual phone upgrades preserving cache and reports remain unverified. After later [owner signing setup](signing.md), main release artifacts contain only `helix.apk` and its checksum and must match the public certificate pin. Transition from a runner certificate requires one migration reinstall. Later protected updates should use a higher version with that same certificate and preserve local data. Do not uninstall to force an unexplained protected-signature conflict.

## Live-first interface and activities

Live heart rate now appears first on Home. **Connect → Start an activity → choose type → Start recording → use other apps → return → Finish activity.** Finish keeps live collection on. Stop live on Home or Stop and save in the notification ends both the activity and BLE collection. A timer can include gaps; HR averages include only received readings. No calorie or distance estimate is added. Recent Helix activities and their deletion action are on this page, separate from imported Zepp sessions.

For the strap’s own workout controls use **Activities → Start on the strap → Open Zepp**, then operate Zepp. The handoff does not prove a workout started and exact firmware controls remain unverified. Keep pairing intact. No checklist or health transcription is needed. Sanitized Bluetooth/history sharing remains in Diagnostics and contains no local activity values or schedules.

Details now show short comparisons and expandable Sleep/Data details and About sections. The icon mark is smaller and boot movement is shorter/eased. Synthetic previews do not establish real-phone motion smoothness, activity checkpoint reliability, Samsung screen-off behaviour or battery efficiency. A process interruption recovers the last activity checkpoint as incomplete and never restarts the workout.

## Optional activity flow · 2.7

Home quick start (or Activities → choose type) → Start → use phone normally → Finish. No manual transcription. Live heart rate must be fresh to start. Recent lists Helix and Zepp separately. Automatic means provider-marked recording, not proven detection.

Optional: Activities → Sharing & connections → Enable Health Connect sharing → approve exercise writing. Completed saved Helix sessions share automatically while open; per-session status appears in Recent. Share activity report (.txt) sends technical counts/outcomes only. History and Bluetooth report buttons retain their separate roles. Health Connect settings control access and deletion of copies. Amazfit sync is not verified; Open Zepp is a handoff only. Today’s active energy is the selected provider’s daily movement total, not calories attributed to the Helix session.

Provider-write acceptance/consumer visibility, revoked permission recovery, passive metadata, new UI navigation and new migrations need physical evidence. No new phone evidence is claimed by native renders or fake gateway tests.
