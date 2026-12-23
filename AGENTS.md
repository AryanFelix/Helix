# Helix contributor instructions

Helix is a personal, local-first Android companion for Amazfit Helio Strap. Phase 1C adds a local dashboard. Keep Zepp usable. No private authentication, pairing changes, scoring or medical claims.

Use the current checkout and a phase branch. With JDK 17 and Android SDK 36, run
`./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
Use synthetic packets only. Review staged files and the merged manifest before publishing. Never commit, upload, log or attach personal records, screenshots, device IDs, captures, key material or local configuration to this public project, issues, CI or artifacts. Keep APKs local except that successful Android diagnostics CI on phase-0/data-access may publish only the protected, certificate-verified helix.apk built from public source without personal data or secrets and its SHA-256 checksum as a seven-day Actions artifact. Never publish keystores, logs, caches or build directories. Never force push or auto-merge.

Record source URL, access date, code SHA and licence. Label evidence Confirmed (include method), Likely, not verified (include test), or Assumption (include failure consequence). Separate family features from strap results. Never promote simulated evidence to phone evidence. Update docs/status.md with checks, limitations and the next decision. Carry forward only a sanitized outcome from docs/device.md.

The user authorized automatic local .txt diagnostics on Stop and a user-driven Share button. Allow only fixed-schema technical outcomes, counters, relative timings, outcome codes, Android API/app version and availability flags. Exclude health readings, device names/identifiers, wall-clock timestamps, raw packets and free-text logs. Keep at most ten reports in private, backup-excluded storage. Report persistence is an explicit exception to the earlier memory-only diagnostic design. Real phone reports stay out of this public repository and CI. Use synthetic tests only.

Phase 0.3 permits a user-started connectedDevice foreground service and one atomic, private sanitized checkpoint. Keep BLE, freshness monitoring and retries independent of the Activity. Track visibility counts only. Never auto-resume after process death. Keep reports and checkpoints out of CI and backups. Robolectric simulates lifecycle behavior and cannot establish screen-off data delivery.

Phase 1C authorizes a foreground seven-day read-only Health Connect refresh and private, backup-excluded SQLite storage of daily Zepp dashboard summaries and timing. Keep incomplete metric snapshots out of the cache and preserve the previous successful version. Keep live data separate. No health values, timestamps, raw origins or record IDs in logs, reports, tests using real data, Git or CI. No upstream writes, extended history or background health access.

Keep metric definitions versioned. Never derive a session median from daily last readings. Only complete same-refresh dependencies may replace derived tiles. Export only allowlisted technical counts and consistency flags. Never export input fingerprints or selected windows.
