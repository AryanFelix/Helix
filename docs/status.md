# Activity history handover · Helix 2.4

**Implementation and delivery are separate.** The baseline on main is [PR #1](https://github.com/AryanFelix/Helix/pull/1). Its merge event identifies the exact main commit. See the [main verification and distribution jobs](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Amain) for each build. A skipped distribution job produces no release.

## Temporary 2.4 delivery

Verified feature/activity-history pushes can publish [PHONE-TEST and UNSIGNED-INSPECTION](signing.md#temporary-validation) for 14 days. Only PHONE-TEST is installable. Fresh runner certificates may differ. Owner signing remains deferred. See the push run for publication and download verification. No physical validation is implied.

## Implemented

The [activity projection](activity.md) adds verified daily energy and distance, start-date workout counts and private session browsing. Home surfaces available movement from noon and Trends keeps retained snapshots dated. The SQLite v3 upgrade adds session storage. Live Bluetooth and report sharing stay independent. See [privacy](history.md) and the [synthetic screens](../design/README.md).

## Physical evidence and handover · 2.4

All requested permissions granted. All queries completed without reported limits. Zepp distance had 49 records across six dates and totals MATCH. Exercise, active calories and skin temperature completed empty. Cache and sleep stages MATCH. Repeatability NOT_ASSESSED. Counts describe coverage only. Neither displayed accuracy nor wearable provenance is verified. This evidence predates the [anonymous source check](activity.md). Next compare writer categories in a private refresh report, keeping other writers outside Horizon.

## Verification and limits

- **Confirmed by automated tests.** Synthetic regression tests cover SDK read mappings, exact writer filtering, dates, paging, failures, privacy, existing projections and schema migrations, Bluetooth lifecycle and report delivery. On main the workflow exercises an in-place version change on a disposable API 35 emulator with a synthetic SQLite entry. It uses the runner’s debug key for verification only.
- **Confirmed by previous user reports.** An API 37 background trial received measurements while hidden, with battery availability, no RR intervals in received samples, clean Stop and report sharing. Earlier Zepp imports completed all then-supported queries. Cache, repeated sleep/HRV projections and stage accounting matched. Deduplication was unassessed without duplicate IDs. No clinical or vendor equivalence follows.
- **Temperature.** A permitted read completed empty. Hardware capability and Zepp export coverage remain unresolved.
- **Awaiting phone evidence.** Populated exercise and active energy, distance accuracy, anonymous writer checks, owner-signed update continuity, Horizon on the physical display and longer-term battery impact. No workout attribution, exertion score or remote strap controls.
- **Signing.** Permanent signing intentionally deferred. Only the earlier temporary test identity was verified. Owner provisioning, published owner certificate and a phone upgrade preserving data remain outstanding at integration. Historical CI builds had different certificates. Follow [owner setup and migration](signing.md).

Next, review only the private technical results of a foreground refresh. Keep all phone evidence outside Git, CI, issues and PRs. See the [feature roadmap](zepp.md) before adding any new collection.

Historical 2.3 verification ran `./gradlew --no-daemon clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 57 tests passed with no skips. Lint reported zero errors and one OldTargetApi warning for target 35. The merged manifest adds only the three intended read permissions. Two synthetic release builds (codes 129 and 130) passed certificate, version, package and checksum checks. Wrong pins, wrong versions and extra files were rejected. A local CLI simulation tested setup refusal and key reuse without accessing owner secrets.

## Activity branch verification

Local `./gradlew --offline --no-daemon clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --continue` passed. All 62 tests ran. Lint retained the target 35 warning. Synthetic cases cover v2 to v3 preservation, source and aggregate disagreement, midnight and daylight saving boundaries, duplicates, updates, permission loss, partial refreshes, deletions and real zero versus unavailable. The separate native graphics harness rendered eight synthetic states. This earlier automated run used synthetic inputs. See physical evidence above.
