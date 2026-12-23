# Main handover · Helix 2.3

**Implementation and delivery are separate.** The integration record for this revision on main is [PR #1](https://github.com/AryanFelix/Helix/pull/1). Its merge event identifies the exact main commit. See the [main verification and distribution jobs](https://github.com/AryanFelix/Helix/actions/workflows/android.yml?query=branch%3Amain) for each build. A skipped distribution job produces no release.

## Implemented

Horizon, private SQLite summaries, separate live foreground collection and sanitized report sharing remain in place. Refresh history checks exercise, active calories and distance for Zepp coverage on the same seven dates. These three types have no dashboard values or database rows. See [read semantics](history.md), [calculation definitions](sleep.md) and [permissions and phone flow](device.md).

## Verification and limits

- **Confirmed by automated tests.** Synthetic regression tests cover SDK read mappings, exact writer filtering, dates, paging, failures, privacy, existing projections and v2 migration, Bluetooth lifecycle and report delivery. The workflow exercises an in-place version change on a disposable API 35 emulator with a synthetic SQLite entry. It uses the runner’s debug key for verification only.
- **Confirmed by previous user reports.** An API 37 background trial received measurements while hidden, with battery availability, no RR intervals in received samples, clean Stop and report sharing. Earlier Zepp imports completed all then-supported queries. Cache, repeated sleep/HRV projections and stage accounting matched. Deduplication was unassessed without duplicate IDs. No clinical or vendor equivalence follows.
- **Temperature.** A permitted read completed empty. Hardware capability and Zepp export coverage remain unresolved.
- **Awaiting phone evidence.** Exercise sessions, active energy and distance coverage, owner-signed update continuity, Horizon on the physical display and longer-term battery impact. No workout attribution, exertion score or remote strap controls.
- **Signing.** Temporary test identity verified. Owner provisioning, published owner certificate and a phone upgrade preserving data remain outstanding at integration. Historical CI builds had different certificates. Follow [owner setup and migration](signing.md).

Next, review only the private technical results of a foreground refresh. Keep all phone evidence outside Git, CI, issues and PRs. See the [feature roadmap](zepp.md) before adding any new collection.

Local 2.3 verification ran `./gradlew --no-daemon clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. All 57 tests passed with no skips. Lint reported zero errors and one OldTargetApi warning for target 35. The merged manifest adds only the three intended read permissions. Two synthetic release builds (codes 129 and 130) passed certificate, version, package and checksum checks. Wrong pins, wrong versions and extra files were rejected. A local CLI simulation tested setup refusal and key reuse without accessing owner secrets.
