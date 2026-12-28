# Activities and optional sharing · Helix 2.7

PR [#3](https://github.com/AryanFelix/Helix/pull/3) remains open on `feature/everyday-history`. This milestone continues verified local/remote head 5fa22b095424756b4f2a8313463e6816d8e27079 without later remote changes. No merge authorization applies. Main remains the earlier PR #2 merge. Signing is intentionally deferred; only the authorized temporary debug/unsigned validation channel is used.

## Implemented for review

- Home, Activities, Trends and Diagnostics destinations; live HR first and four distinct recent activity-type shortcuts with explicitly labelled fallback suggestions.
- Recent Helix and Zepp sessions stay separate. Automatic shows only provider-marked passive/uncertain recording, never asserts Helix detection. Supported lists five local timer/HR types, not strap modes.
- Today's selected-provider active energy with dated source/freshness/status and trend entry. No association to a workout, basal/total burn or fabricated calorie estimate.
- Explicit opt-in and separate WRITE_EXERCISE consent for completed positive-duration local sessions. Only type/start/end are written as Helix. No HR values, routes, calories, titles or notes. Private stable random keys, durable acknowledgements, bounded foreground retries, interruption and save-failure handling are in [sharing definitions](activity-sharing.md).
- Local DB v2 preserves sessions and introduces retry keys/consent/receipts. Dashboard v6 adds provider recording metadata, old entries unknown until reconciliation. Versioned sync scope forces full refresh. Existing sleep/HRV, source-filtered aggregates and BLE behavior stay intact.
- Separate automatic sanitized sharing reports, ten-file global retention preserving latest per category, explicit text MIME and read-only report provider. Local deletion leaves copies already shared to Health Connect. Other authorized Android readers can consume those copies.
- Amazfit workout ingestion and remote strap start are not implemented: inspected official contracts do not establish them. Open Zepp remains a handoff. Complete Zepp replacement is a roadmap goal, not a current capability.

## Verification and delivery

Local verification passed `./gradlew --offline :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug`: 111 synthetic tests, zero failures/errors/skips; both APK variants built; lint zero errors with the existing target-35 warning. Eight production Compose native frames were rendered, including 150% Home/navigation and Activities, source flags, supported modes, missing permissions and sharing explanation. The first fixture/provider test failures were corrected and the full suite rerun. Coverage includes explicit consent, revocation, safe crash/retry identity, interrupted/zero-duration exclusion, save errors, local/dash migrations, report privacy/retention/read sharing and concurrent BLE ownership. Fast return before a cancelled report save finishes cannot block the new foreground retry. Outbound time precision matches SQLite on first write and retry, preventing a sub-millisecond snapshot difference after process recovery. Exact-head workflow/artifact links are maintained in PR #3; publication requires the separate validation job and downloaded-content comparison, not just local builds. The optional native harness uses synthetic records only and is outside the regression suite. No new physical validation is claimed. Temporary bundles target 2.7 (14), application ID dev.helix; protected main signing/environment controls remain unchanged. Fresh runner certificates can differ, so these test builds do not guarantee in-place updates. See [signing](signing.md).

## Handover

Keep PR #3 open for review. Final exact-head CI and its PHONE-TEST/UNSIGNED-INSPECTION publication must succeed before claiming an APK is available. Normal flow: Open → Refresh if needed → Activities/quick start → Finish; optional Sharing & connections enables Health Connect writes and provides a sanitized report. No manual health transcription. Device evidence is still needed for Android provider writes/consumer visibility, source automatic flags, UI/navigation, new migrations and foreground sharing across return. Keep Zepp paired and do not infer Amazfit success from a Health Connect receipt. Permanent owner signing can wait for laptop access; no substitute key was provisioned.

## Historical foundation and evidence

## Previous 2.5 foundation

- MIT licence approved by the owner, first-run project/privacy explanation and native brand sequence. Returning-entry work can run during the animation. Rotation preserves setup and launch state.
- Optional visible-entry live collection after setup consent, adjustable in Diagnostics. Saved subscribed addresses take priority. Unique-name discovery is a heuristic with manual fallback, not an identity guarantee. Stop does not restart merely on tab changes, sharing or return to the same Activity.
- Up to 30 local dates of source-filtered history, SQLite v5 migration retaining existing snapshots, private atomic Changes API checkpoints, one check per foreground minute and on return. Unchanged polls do not rewrite reports or measurement/import age. Hiding cancels history work while the existing BLE foreground service continues. Partial failures retain earlier dated data.
- Sleep, Heart & vitals and Movement groups, 1W/1M views, prior-28-date median references after 14 prior recorded points, coverage-aware week comparisons and sleep HR mean v1. Existing sleep/HRV v2 definitions remain unchanged.
- Screenshots allowed at the user’s request. Real captures may contain health data and remain excluded from this public repository and CI. No Internet, new health permissions, write, background history, extended access or pairing changes.

Read [month synchronization and definitions](month-history.md), [privacy](history.md), [sleep](sleep.md), [activity](activity.md), [architecture](architecture.md) and [direct-access research](direct-access.md). Zepp remains the upstream history writer and the place for device controls. Health Connect is local Android storage, not a Google Health cloud connection. Broader third-party device claims and old REST documentation do not establish a current Helio API for Helix. No private authentication was implemented.

## Previous 2.5 verification

`./gradlew --offline :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug` is the required local check. The completed run passed 89 tests with no failures/errors/skips, debug and unsigned release assembly, and lint with zero errors. Only the existing target-35 warning remains after documented explicit-commit handling. Final-head CI must independently pass before delivery. Synthetic tests cover parser, service/report lifecycle, bounded paging, source isolation, permission loss, updates/deletions, date boundaries, metric calculations, v4-to-v5 preservation and atomic sync invalidation. New foreground tests exercise minute cadence, cancellation, unchanged-report preservation and launch/recreation/Stop state. Review fixed the fast prepare/read job handoff so hiding cancels the active read, and rapid return waits for cancellation finalization before checking again. These are simulations at API 35, not physical API 37 validation.

The [native synthetic launch and month previews](../design/README.md) use production Compose and invented values, including large text. Static renders do not prove animation smoothness, battery cost or phone behaviour. The render harness stays outside the regression suite.

Temporary PHONE-TEST/UNSIGNED-INSPECTION publication is restricted to verified pushes on feature/everyday-history, with exact file allowlists, checksums, package/version/certificate inspection and a mandatory CI download comparison. Four-file bundles expire after 14 days. Only PHONE-TEST is installable. Permanent signing is intentionally deferred. No permanent key was generated or accessed. Protected main distribution and environment controls remain unchanged. Temporary runner certificates can differ and may require a destructive reinstall. See [signing](signing.md) and [simple phone flow](device.md).

## Sanitized physical evidence · historical baseline

- One user-reported app 0.3/API 37 session ran 1,957 seconds with 1,953 valid measurements, 1,921 while the Activity was hidden, seven hidden and seven visible transitions. No malformed packets, reported link losses/retries or silence periods of at least ten seconds. Longest silence 2,880 ms. Battery available, RR absent, clean Stop and report sharing. This is one successful background trial, not universal screen-off reliability or battery efficiency.
- Later Zepp-filtered seven-date imports populated HR, RHR, HRV, sleep/stages, steps, SpO₂ and respiration. Cache, stage accounting and repeat-derived sleep/HRV checks matched. Dedup was NOT_ASSESSED without duplicate IDs. These flags are internal consistency, not clinical accuracy or agreement with Zepp’s proprietary summaries.
- Most recent source investigation completed with all requested grants and no reported limits. All-writer exercise was empty in every category. Active energy showed ZEPP=0, OTHER=641, UNKNOWN=0. Zepp distance had 50 records across six dates with totals=MATCH. Temperature completed empty. An earlier report had 49 distance records, cache/stages=MATCH and repeat=NOT_ASSESSED. Counts establish coverage only; displayed accuracy, exact wearable and selected other-writer totals remain unverified.

Original phone reports, readings and screenshots are not committed. The new 30-date window, Changes API behaviour, startup permissions/auto-connect, optional writer labels, source totals, new sleep HR mean and real-display quality still await phone evidence. Firmware, Samsung background policy, battery cost and permanent update continuity remain open.

## Next steps

Review the new PR and its exact-head CI/artifacts. Use the normal open-and-view flow when convenient; no manual health transcription is needed. Owner signing can wait for laptop access using the existing setup script. Preserve the current branch until review. Future work can investigate documented additional inputs, nap browsing and device controls independently, retaining pairing and the privacy boundary.

Historical checkpoints remain in CHANGELOG.md and the merged PRs. Earlier milestones passed 57, 62, 70 and 78 synthetic tests as scope grew. API 35 emulator upgrades exercised synthetic local data only, not owner-certificate continuity or a physical upgrade. Repository About/topics updates previously returned integration HTTP 403; prepared metadata remains in discovery.md.
