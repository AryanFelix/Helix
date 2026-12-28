# Live-first interface and activities · Helix 2.6

Development branch `feature/everyday-history` starts from main `0ed10945d6bd15f477bae32831295640d1541180`, the merge of [PR #2](https://github.com/AryanFelix/Helix/pull/2). Remote main matched at resumption. This work continues the open review PR #3, with no automatic merge. Implementation, CI publication and physical validation remain separate.

## Current refinement

Continues PR #3 from inspected remote/local head 0475b97d1702a5e63b879f99064ca914daa36406. No later remote work was present. PR remains open; no merge authorization applies to this milestone.

Live HR now leads Home. Metric methods/stages/source windows use progressive disclosure with plain-language summaries. Measurement/session age remains separate from history update time. Same-window imports retain the selected chart date. Smaller icon, 900 ms eased draw-layer brand motion and fewer layout transitions address specific source-level issues without claiming phone frame-rate validation. See [native review](../design/UI-REVIEW-2.6.md).

[Local activity recording](recording.md) is explicit, separate from imported Zepp history, privately checkpointed and bounded to 30 records. The existing service owns timer/samples. Both Stop paths finish once. Load/save/deletion errors are distinct and retryable. Interrupted recovery uses only durable elapsed progress. No new permissions, Internet, routes, upstream writes or vendor commands. Open Zepp is a handoff, with remote strap start still unverified.

Local verification passed `./gradlew --offline :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:lintDebug`, all 97 synthetic tests with no failures/errors/skips, and lint with zero errors and the existing target-35 warning. The 14-scene native preview and deterministic boot-frame sequence were reviewed, including 150% text, retained permissions, stale/disconnected states, activity UI and the smaller icon. Regression coverage includes distinct/absent observations, bounded checkpoint I/O, idempotent finish, storage retries, interrupted recovery, retention/deletion, service-owned hidden timing, notification Stop privacy and disabled animations. Exact-head CI and its downloaded artifact comparison must pass before delivery. Permanent signing stays deferred. Protected distribution is unchanged; the existing branch validation channel now packages 2.6 (13). Synthetic frames are not phone performance or hardware validation.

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
