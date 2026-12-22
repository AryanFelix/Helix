# Phase 1B · Dashboard semantics

**Confirmed by source inspection, 2026-12-22 UTC.** The [official AndroidX 1.1.0 source and API documentation](https://dl.google.com/dl/android/maven2/androidx/health/connect/connect-client/1.1.0/connect-client-1.1.0-sources.jar) describe ReadRecordsRequest pagination, AggregateRequest origin filters, nullable aggregation metrics and HealthConnectClient changes tokens including expiry. The [sync](https://developer.android.com/health-and-fitness/health-connect/sync-data) and [aggregation](https://developer.android.com/health-and-fitness/health-connect/aggregate-data) guides returned HTTP 403 here. Online guidance needs rechecking.

## Reconciliation

Freeze the phone zone and end instant once per refresh. Use local midnight six dates ago through that instant, end exclusive. Zone rules handle daylight saving. Group instants in that zone regardless of original travel offsets. Cache dates and the zone together. Today's bucket is partial. Sleep reads allow seven extra dates of lookback for sessions starting before the window. Only intersecting portions contribute. A session starting before that lookback may be missed.

Filter to the exact Zepp writer and recheck origins. This identifies a writer, never a specific wearable. The writer mapping is consistent with [OpenCircuit's Android source reference](https://github.com/perezjuanj/OpenCircuit/tree/bfe9773f56c074bd0df9e71306be56d4ea2de2e6). Live BLE never enters the cache. Zepp sync and Health Connect visibility determine freshness.

Read pages of 1,000 until no token remains. Limit to 50 pages per type and two minutes overall. Stop on a repeated token. A recognized rate limit halts further reads. Other provider errors may mask quotas. Wait before manual retry. Only completed types replace their entire projection in one SQLite transaction. Record ID within type and writer selects the latest modified copy in memory. Complete re-reads reconcile changes and deletions without a persistent changes token. Concurrent upstream edits during paging may require another refresh. Empty completed types clear prior data. Failed or denied types retain their older dated snapshot until replaced or cleared. Process death before commit leaves prior state. Restart from page one. Technical report counts describe returned observations, never physiological totals.

## Cards

- Recorded HR, resting HR, HRV (RMSSD in ms), oxygen saturation, respiratory rate and skin temperature delta show the last available sample per date. HR uses the last in-window sample per record. Skin deltas are relative to a baseline. HRV is not restricted to sleep. No inferred RR or scores.
- Sleep shows the most recently ending session span per wake date, including awake time. No summing overlapping sessions. Stage durations are clipped to the visible span and earlier-starting stages take precedence on overlap. Whole minutes truncate. Missing stages remain unavailable. Stage dates and session end dates can differ.
- Steps use Health Connect COUNT_TOTAL once per local day filtered to Zepp. The provider resolves intervals. Helix never adds raw overlapping records or other writers. The last available date is labelled because an aggregate has no single measurement time. Provider-specific duplicate handling needs phone comparison.
- The large value is the latest nonmissing day. The seven smaller values show dated daily points rounded for display. Dashes mean missing. Import age refers to cache refresh, independent of measurement age.
