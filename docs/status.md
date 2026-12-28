# Activity history handover · Helix 2.4

**Implementation and delivery are separate.** The integration record is [PR #2](https://github.com/AryanFelix/Helix/pull/2). Its merge state and merge commit identify the main-branch outcome after final-head verification. PR #1 is the earlier 2.3 baseline. See the [main verification and distribution jobs](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Amain) for each build. A skipped distribution job produces no release.

## Temporary 2.4 delivery

Verified feature/activity-history pushes can publish [PHONE-TEST and UNSIGNED-INSPECTION](signing.md#temporary-validation) for 14 days. Only PHONE-TEST is installable. Fresh runner certificates may differ. Owner signing remains deferred. See the push run for publication and download verification. No physical validation is implied.

## Implemented

The [activity projection](activity.md) adds verified daily energy and distance, start-date workout counts and private session browsing. Home surfaces available movement from noon and Trends keeps retained snapshots dated. SQLite v3 added session storage and v4 isolates the selected energy writer. Live Bluetooth and report sharing stay independent. See [privacy](history.md) and the [synthetic screens](../design/README.md).

## Physical evidence and handover · 2.4

Latest private phone evidence predates source selection. The all-writer exercise read completed empty in every category. Active energy completed with ZEPP 0, OTHER 641 and UNKNOWN 0. These are record observations. Zepp distance had 50 records over six dates with totals MATCH. Skin temperature completed empty. Display accuracy, device provenance, writer labels and selected energy totals remain unverified.

Earlier refresh. All requested permissions granted. All queries completed without reported limits. Zepp distance had 49 records across six dates and totals MATCH. Exercise, active calories and skin temperature completed empty. Cache and sleep stages MATCH. Repeatability NOT_ASSESSED. Counts describe coverage only. Neither displayed accuracy nor wearable provenance is verified. This evidence predates the [anonymous source check](activity.md). The optional picker in Trends now controls only active energy. Confirm local label resolution and daily aggregate availability in a future phone refresh.

## Verification and limits

- **Confirmed by automated tests.** Synthetic regression tests cover SDK read mappings, exact writer filtering, dates, paging, failures, privacy, existing projections and schema migrations, Bluetooth lifecycle and report delivery. On main the workflow exercises an in-place version change on a disposable API 35 emulator with a synthetic SQLite entry. It uses the runner’s debug key for verification only.
- **Confirmed by previous user reports.** An API 37 background trial received measurements while hidden, with battery availability, no RR intervals in received samples, clean Stop and report sharing. Earlier Zepp imports completed all then-supported queries. Cache, repeated sleep/HRV projections and stage accounting matched. Deduplication was unassessed without duplicate IDs. No clinical or vendor equivalence follows.
- **Temperature.** A permitted read completed empty. Hardware capability and Zepp export coverage remain unresolved.
- **Awaiting phone evidence.** Populated exercise and active energy, distance accuracy, selected writer aggregation, owner-signed update continuity, Horizon on the physical display and longer-term battery impact. No workout attribution, exertion score or remote strap controls.
- **Signing.** Permanent signing intentionally deferred. Only the earlier temporary test identity was verified. Owner provisioning, published owner certificate and a phone upgrade preserving data remain outstanding at integration. Historical CI builds had different certificates. Follow [owner setup and migration](signing.md).

Next, review only the private technical results of a foreground refresh. Keep all phone evidence outside Git, CI, issues and PRs. See the [feature roadmap](zepp.md) before adding any new collection.

Historical 2.3 verification ran `./gradlew --no-daemon clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 57 tests passed with no skips. Lint reported zero errors and one OldTargetApi warning for target 35. The merged manifest adds only the three intended read permissions. Two synthetic release builds (codes 129 and 130) passed certificate, version, package and checksum checks. Wrong pins, wrong versions and extra files were rejected. A local CLI simulation tested setup refusal and key reuse without accessing owner secrets.

## Activity branch verification

Previous baseline `./gradlew --offline --no-daemon clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --continue` passed. All 62 tests ran. Lint retained the target 35 warning. Synthetic cases cover v2 to v3 preservation, source and aggregate disagreement, midnight and daylight saving boundaries, duplicates, updates, permission loss, partial refreshes, deletions and real zero versus unavailable. The separate native graphics harness rendered eight synthetic states. This earlier automated run used synthetic inputs. See physical evidence above.

Source selection verification ran `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 70 tests passed. Lint retained the target SDK warning. Synthetic checks include duplicate and missing labels, writer isolation, aggregate mismatches, v3 migration, selection persistence, revocation and disappearance. See the [native graphics renders](../design/energy.png). No physical writer identity or selected total is established.

## Everyday UX revision

The app previously had no persistent strap memory and required pressing Refresh history. One verified address now survives restart in private backup-excluded storage. Automatic stale-history reads run after opening with existing grants. Barlow Condensed and Inter replace the system-only typography. Home, chart inspection and Diagnostics have a tighter visual hierarchy. See the [UI study](../design/WHOOP-REVIEW.md) for actual reference-access limits. These changes have no physical-device validation yet.

Metric detail also adds descriptive personal context, educational habit guidance and system-aware selection animation. An original minimal H replaces the launcher mark. Live official WHOOP screenshots could not be fetched, so visual parity with the current WHOOP app is unverified. These UI changes are included in PR #2.

Everyday UX verification ran `./gradlew --offline clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 78 synthetic tests passed, with no skipped tests. Lint reported zero errors and the existing OldTargetApi warning. Ten native Compose scenes were rendered with synthetic records, including morning, afternoon, evening, chart context, Diagnostics, large text, empty and retained states, and the adaptive icon. Permissions were compared with the previous manifest and are unchanged. The reconnect and automatic import tests simulate Android API 35, not a real strap or API 37 device.

The supplied WHOOP aesthetic brief is now captured in DESIGN.md. The current styling uses Inter text, Barlow Condensed tabular metrics, electric teal controls, performance blue movement, slate sleep and flat bordered dark surfaces. Final rendering and the existing 78 tests passed after this styling update. APK validation downloads have one bounded retry for GitHub publication visibility, while checksum and file comparisons remain mandatory.

## Documentation and integration

README now includes current native synthetic screenshots, candid project motivation, compatibility evidence, installation guidance and FAQs. CHANGELOG.md records 2.4 and the historical 2.3 milestone, with an Unreleased section for future work. llms.txt links canonical main-branch documentation for retrieval. Discovery metadata describes actual functionality without promising search placement. The temporary validation workflow stays limited to the retained feature branch. Protected main distribution stays gated while permanent signing is deferred. The PR merge event and main Actions run are the authoritative integration and verification records.

Repository About-description and topic updates were rejected with HTTP 403 by the integration. Prepared metadata is in discovery.md. README and llms.txt improvements are committed independently of that repository-settings limitation.
