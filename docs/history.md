# History, privacy and dashboard semantics

**Confirmed by source inspection, 2026-12-22 UTC.** The [official AndroidX 1.1.0 source and API documentation](https://dl.google.com/dl/android/maven2/androidx/health/connect/connect-client/1.1.0/connect-client-1.1.0-sources.jar) describe ReadRecordsRequest pagination, AggregateRequest origin filters, nullable aggregation metrics and HealthConnectClient changes tokens including expiry. The [sync](https://developer.android.com/health-and-fitness/health-connect/sync-data) and [aggregation](https://developer.android.com/health-and-fitness/health-connect/aggregate-data) guides returned HTTP 403 here. Online guidance needs rechecking.

## Reconciliation

Freeze the phone zone and end instant once per refresh. Use local midnight 29 dates ago through that instant, end exclusive. Zone rules handle daylight saving. Group instants in that zone regardless of original travel offsets. Cache dates and the zone together. Today's bucket is partial. Sleep reads request lookback for sessions starting before the window, clamped with all reads to no earlier than 30 elapsed days before the refresh. Only intersecting portions contribute. A session starting before that permitted lookback may be missed or clipped.

Filter dashboard data to the exact selected writer and recheck origins. Only active energy permits an explicit departure from Zepp. The separate [writer investigation](activity.md) discovers choices. This identifies a writer, never a specific wearable. The writer mapping is consistent with [OpenCircuit's Android source reference](https://github.com/perezjuanj/OpenCircuit/tree/bfe9773f56c074bd0df9e71306be56d4ea2de2e6). Live BLE never enters the cache. Zepp sync and Health Connect visibility determine freshness.

Read pages of 1,000 until no token remains. Limit to 50 pages per type, 500,000 source observations overall and two minutes overall. Stop on a repeated token. A recognized rate limit halts further reads. Other provider errors may mask quotas. Wait before manual retry. Only completed types replace their entire projection in one SQLite transaction. Record ID within type and writer selects the latest modified copy in memory. Complete re-reads reconcile changes and deletions. Private Changes API tokens detect when reconciliation is needed; see [month synchronization](month-history.md). Concurrent upstream edits during paging may require another refresh. Empty completed types clear prior data. Failed or denied types retain their older dated snapshot until replaced or cleared. Process death before commit leaves prior state. Restart from page one. Technical report counts describe returned observations, never physiological totals.

## Horizon and Trends

- Recorded HR, resting HR, HRV (RMSSD in ms), oxygen saturation, respiratory rate and skin temperature delta show the last available sample per date. HR uses the last in-window sample per record. Skin deltas are relative to a baseline. HRV is not restricted to sleep. No inferred RR or scores. The distinct sleep HR mean v1 uses full same-refresh observations, not these daily latest points; see [definitions](month-history.md#sleep-heart-rate-definition-v1).
- [Main sleep, recorded time asleep and session HRV](sleep.md) use version 2 definitions. The latest provider readings remain independent.
- Steps use Health Connect COUNT_TOTAL once per local day filtered to Zepp. The provider resolves intervals. Helix never adds raw overlapping records or other writers. The last available date is labelled because an aggregate has no single measurement time. Provider-specific duplicate handling needs phone comparison.
- Home uses dated main sleep before noon, today’s available movement until 18:00 and a recap with yesterday’s recorded steps when both dates are present. Trends rows show the latest available dated value. Open a row to inspect individual dates. Dashes mean missing. Import age refers to cache refresh, independent of measurement age.

## Availability and skin temperature

Confirmed by user report. The Zepp-filtered temperature read completed with permission and no records. That describes this query window. Device support and Zepp export policy remain open questions.

Confirmed by [AndroidX source inspection](https://github.com/androidx/androidx/blob/92a57906e313d9d88fa6a6563620aee20071a796/health/connect/connect-client/src/main/java/androidx/health/connect/client/records/SkinTemperatureRecord.kt) on 2026-12-23 UTC, Apache-2.0. SkinTemperatureRecord carries changes from a baseline. Even when the baseline is omitted, deltas are relative to an unspecified baseline. Helix uses only the latest in-window Zepp delta per day. An absolute body temperature, a baseline alone and a relative change have different meanings. No additional permission or conversion is appropriate. No verified Zepp export mapping was found. If Zepp later writes matching deltas they will appear on refresh without pairing changes.

The dashboard distinguishes usable readings, completed queries without usable readings, missing access, unavailable Health Connect features, incomplete imports and retained snapshots. No earlier snapshot is inferred for an unchecked type. Retained data keeps the failure reason. Empty optional series disappear from the Trends list. Measured zero and a missing day remain distinct. A successful empty window still replaces earlier history, in keeping with bounded source reconciliation.

## Foreground permissions and activity coverage

Refresh history launches Android's read permission contract from a visible Activity. Helix requests heart rate, resting heart rate, RMSSD, sleep (including stages), steps, SpO₂, respiration, skin temperature where supported, and the three reads below. It checks actual grants before querying. Deny an individual read to skip it. Revocation during paging leaves results incomplete. History requests no location, routes, write, background Health Connect or extended history permission. Separate optional activity sharing uses only WRITE_EXERCISE; see below.

| SDK type | Read permission suffix | What Helix uses |
|---|---|---|
| ExerciseSessionRecord | READ_EXERCISE | Completed sessions by start date, sport and elapsed span |
| ActiveCaloriesBurnedRecord | READ_ACTIVE_CALORIES_BURNED | Verified daily active energy, excluding basal metabolism |
| DistanceRecord | READ_DISTANCE | Verified daily distance |

[Activity v1](activity.md) verifies daily totals and counts completed workouts. Workout type and start/end instants are private SQLite data alongside daily counts and totals. Only the selected energy origin is retained privately. Raw energy and distance intervals, discovery labels, other origins and record IDs stay transient. No titles, notes or routes are retained. Diagnostics counts returned single-writer records starting within the requested dates before deduplication, including potentially incomplete sessions. Lookback records outside these dates do not increase coverage. Additional checks report duplicate counts, withheld date counts and aggregate agreement flags. Reports contain no workout times, sport types, amounts, identifiers or fingerprints.

Diagnostics shows this refresh's activity outcomes in memory. The automatically saved private history report survives relaunch. Each row gives support, permission, completion, outcome, presence, observed count, distinct date count, safe sources and limit flag. Only a complete zero means empty. A capped, interrupted or failed read can show partial evidence. Check permission and completion together. Reports are separate from the dashboard cache. Up to ten technical reports are retained across both report types. Share deliberately with trusted recipients only.

**Confirmed by SDK inspection, 2026-12-23 UTC.** AndroidX [connect-client 1.1.0 source and API documentation](https://dl.google.com/dl/android/maven2/androidx/health/connect/connect-client/1.1.0/connect-client-1.1.0-sources.jar), Apache-2.0, archive SHA-256 `f80f4869872d8480e0e55aa76dd7a8bd6de556cc21d77cb483aae0fa42e00da2`. Reviewed HealthPermission mappings, TimeRangeFilter and the three record classes. Build and mapping tests use the repository's pinned 1.1.0 client. The [Android data types web guide](https://developer.android.com/health-and-fitness/health-connect/data-types) returned HTTP 403. New 30-date imports and activity selection still await phone evidence.

Automatic updates reuse existing grants after cache restoration. Visible entry and each foreground minute check private change tokens. Day, zone, source, permission or definition changes force reconciliation. Unchanged checks advance tokens without altering measurement/import age or reports. Hiding cancels queries and timers. Errors, quotas and unavailable change tracking back off for 15 minutes. Cancellation does not impose that backoff. Manual refresh forces a full read. Missing grants require the visible permission flow. No background or extended-history grant is added.

## On-screen recent context

The weekly average is the arithmetic mean of available daily dashboard summaries in the retained snapshot, never an all-observation average. Its count is shown. For totals and workout counts, the last partial date is excluded. Missing dates do not become zero. A real recorded zero contributes. Sleep context keeps the existing recorded-time and span definitions separate. Session HRV averages the existing daily session medians, without recomputing a weekly RMSSD.

The selected-day comparison uses at least four earlier comparable daily summaries in that snapshot. The recent middle range is their 25th through 75th percentiles, using linear interpolation at (n−1)p. It is a personal descriptive range. It is not a clinical normal range or a readiness score. Partial daily totals do not receive a range comparison. Provider isolation and the original snapshot freshness labels remain in effect. General improvement tips are educational and do not interpret a reading as a diagnosis. None of these values or comparisons enter reports.

## Separate local recordings and detail presentation

Explicitly recorded Helix activities have separate storage and deletion described in recording.md. They do not change the imported source or its totals. Universal database backup exclusions cover both databases. None of the new session data enters reports.

The 2.6 detail UI uses compact average/reference and week comparisons with expandable definitions, stages and source timing. Existing calculations are unchanged. Measurement/session age and import age remain separate. An inspected date survives a refresh of the same date window. A retained partial date is described as partly recorded, without calling it Today.

## Optional outward activity sharing · 2.7

Historical reads and source definitions remain unchanged. The separate user-consented WRITE_EXERCISE path writes only completed Helix sessions, never imported Zepp records, HR summaries or daily energy. Android/provider settings control readers of those copies. Local deletion is not upstream deletion. [Fields, consent, privacy and retry semantics](activity-sharing.md).
