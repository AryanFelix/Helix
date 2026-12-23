# Decision 0001 · Separate live access and history

Goal: a private, useful Android companion with locally owned history and eventually explainable exertion and recovery. Keep the current Zepp setup usable. Evidence keys refer to [research](research.md).

## Phase 0 · Decide whether the live channel works

**Confirmed** by source inspection (H, B, Android): other clients implement standard BLE HR. Helix uses an unfiltered 15 s scan because service UUIDs can be missing in advertisements. Android may still filter beacons with neverForLocation. Selection starts a monotonic session clock. Discover 180D, enable local 2A37 notifications, write CCCD 2902, then optionally read 180F/2A19 once. Accept only structurally valid packets. Timestamp at phone receipt, age by elapsed time. Drop the displayed reading after 10 s or immediately on disconnect. Retry link loss twice per session after 3 and 6 s with a 20 s setup deadline each. The user starts a connectedDevice foreground service while visible. It owns BLE and a one-second monitor independent of Compose. Hiding or recreating the Activity changes visibility counters only. Health readings remain memory-only. Both Stop paths and failed attempts freeze a technical snapshot, release BLE and serialize a private save before notification removal. Reports are private, backup-excluded and retained up to ten files. The user can share the latest through a FileProvider scoped to reports/ with temporary read permission; no storage permission or folder picker is required. No health values, device identifiers, wall-clock timestamps or free-text logs enter the report. Lifecycle stops after sharing do not overwrite the completed report.

**Assumption**: ten seconds distinguishes a gap from a normal notification interval. A slower strap will show false stale periods. Measure cadence before changing this threshold. If no connection is possible alongside Zepp, report the conflict and keep Zepp intact.

### Phase 0.3 recovery and platform constraints

The UI observes a process-local session reference without binding. A single FIFO worker writes sanitized checkpoints at major transitions and roughly every 15 seconds of running time. The worker syncs a staging file then atomically renames it. A checkpoint records the previous report filename privately. If the latest committed sequence advanced before cleanup, discard the stale checkpoint. Otherwise recover it as interrupted/incomplete. No Bluetooth work restarts. A process kill before the first durable write, unavailable storage or suspended timers can lose recent progress. A failed final write retains the snapshot for retry in memory. Shared URIs cover only the chosen report.

**Confirmed** by [official Android 37 SDK source and API comments](https://dl.google.com/android/repository/source-37.0_r02.zip) inspected 2026-12-22 UTC. ServiceInfo documents connectedDevice foreground permissions and the Bluetooth runtime prerequisite. Service documents foreground start restrictions. BluetoothLeScanner documents screen-off suspension of unfiltered scans. Notification documents immediate foreground display requests. Start from visible UI after Nearby devices grants. Always supply a service notification, independently of the optional notification display grant. The network returned 403 for the [BLE guide](https://developer.android.com/develop/connectivity/bluetooth/ble/background), [service type guide](https://developer.android.com/develop/background-work/services/fgs/service-types) and [notification guide](https://developer.android.com/develop/ui/compose/notifications/notification-permission). Recheck those pages when available.

## Phase 1 candidate · Conditional history import

**Confirmed** by documented Android client and G source: Health Connect stores records written by apps. It has no active GATT session with the strap. G queues WorkManager jobs on new data and supports manual sync. Lag includes strap collection, companion synchronization, scheduled work and Helix reads. No fixed latency bound. See the matrix for actual writer types and gaps, including RR, stress, load, battery, wear, readiness and raw signals.

**Likely, not verified**: strap → Gadgetbridge → Health Connect → Helix could supply useful history. Defer adoption. First inspect Health Connect's connected apps and recent data sources for an existing Zepp or trusted writer. If present, check its actual coverage first. Do not install a second manager just for Phase 0. G has experimental Helio support and may require private provisioning or exclusive control. H's second-central report does not establish coexistence of two companion managers on one phone. Reject any trial that disrupts Zepp.

Before implementing an importer, verify release support and permissions, compare one walk and one night locally across source and HC, measure first appearance after manual and automatic sync, then check repeat sync for duplicates, gaps, changed stages and time-zone shifts. Record coverage by type, never assume one successful type proves the rest.

**Confirmed** by HealthPermission documentation: plan for other-app reads back to 30 days before first grant unless the history feature is available and extra access granted. This is an access window, not a deletion schedule. Check user auto-delete settings, source deletions and strap overwrite horizon separately. Changes tokens expire after 30 days. Plan bounded rescan on expiry. Background read access is separate and out of scope.

**Assumption**: a chosen writer provides stable identifiers. Index by data origin package, type and record ID, track client ID/version where supplied and honor updates/deletions. If IDs change, reconcile overlapping time windows before aggregation. Prefer one writer per signal and interval, preserve provenance and offsets, and never sum overlapping steps or merge live receipts into imported HR blindly.

## Later gates

After demonstrated history coverage, design opt-in local retention and deletion, then trends with missing-data indicators. Validate battery cost, background constraints and multiple firmware versions separately. Only consider transparent non-medical metrics once definitions, baselines and completeness are defensible.

## Phase 1A · Audit before import

[History check](history.md) reads only existing Health Connect records in the foreground. A separate ViewModel cancels reads on hiding, without controlling the Bluetooth service. The two reports share a synchronized private store limited to ten files, preserving the latest of each kind. Only the latest Bluetooth filename participates in checkpoint recovery. No raw health data enters the audit output.

## Phase 1B · Local projection supersedes the audit-only boundary

Read-only Health Connect remains the source of truth. Store only daily dashboard summaries in app-private SQLite, excluded from cloud backup and device transfer. Live samples remain transient. Keep import and Bluetooth reports independent and sanitized. The [refresh contract](history.md) documents replacement, aggregation, writer filtering and safety bounds. Defer scoring, background Health Connect access and additional writers.

## Phase 1C · Derived metrics

The importer separates source Metric outcomes from versioned dashboard Tile projections. Assemble complete, deduplicated observations in memory before projecting [sleep and HRV](sleep.md). Never combine cached observations with fresh data. No change to BLE ownership, upstream permissions or share scope.
