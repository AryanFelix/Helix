# Decision 0001 · Separate live access and history

Goal: a private, useful Android companion with locally owned history and eventually explainable exertion and recovery. Keep the current Zepp setup usable. Evidence keys refer to [research](research.md).

## Live collection

**Confirmed** by source inspection (H, B, Android): other clients implement standard BLE HR. Helix uses an unfiltered 15 s scan because service UUIDs can be missing in advertisements. Android may still filter beacons with neverForLocation. Selection starts a monotonic session clock. Discover 180D, enable local 2A37 notifications, write CCCD 2902, then optionally read 180F/2A19 once. Accept only structurally valid packets. Timestamp at phone receipt, age by elapsed time. Drop the displayed reading after 10 s or immediately on disconnect. Retry link loss twice per session after 3 and 6 s with a 20 s setup deadline each. The user starts a connectedDevice foreground service while visible. It owns BLE and a one-second monitor independent of Compose. Hiding or recreating the Activity changes visibility counters only. Health readings remain memory-only. Both Stop paths and failed attempts freeze a technical snapshot, release BLE and serialize a private save before notification removal. Reports are private, backup-excluded and retained up to ten files. The user can share the latest through a FileProvider scoped to reports/ with temporary read permission. No storage permission or folder picker is required. No health values, device identifiers, wall-clock timestamps or free-text logs enter the report. Lifecycle stops after sharing do not overwrite the completed report.

**Assumption**: ten seconds distinguishes a gap from a normal notification interval. A slower strap will show false stale periods. Measure cadence before changing this threshold. If no connection is possible alongside Zepp, report the conflict and keep Zepp intact.

### Interruption recovery and platform constraints

The UI observes a process-local session reference without binding. A single FIFO worker writes sanitized checkpoints at major transitions and roughly every 15 seconds of running time. The worker syncs a staging file then atomically renames it. A checkpoint records the previous report filename privately. If the latest committed sequence advanced before cleanup, discard the stale checkpoint. Otherwise recover it as interrupted/incomplete. No Bluetooth work restarts. A process kill before the first durable write, unavailable storage or suspended timers can lose recent progress. A failed final write retains the snapshot for retry in memory. Shared URIs cover only the chosen report.

**Confirmed** by [official Android 37 SDK source and API comments](https://dl.google.com/android/repository/source-37.0_r02.zip) inspected 2026-12-22 UTC. ServiceInfo documents connectedDevice foreground permissions and the Bluetooth runtime prerequisite. Service documents foreground start restrictions. BluetoothLeScanner documents screen-off suspension of unfiltered scans. Notification documents immediate foreground display requests. Start from visible UI after Nearby devices grants. Always supply a service notification, independently of the optional notification display grant. The network returned 403 for the [BLE guide](https://developer.android.com/develop/connectivity/bluetooth/ble/background), [service type guide](https://developer.android.com/develop/background-work/services/fgs/service-types) and [notification guide](https://developer.android.com/develop/ui/compose/notifications/notification-permission). Recheck those pages when available.

## Historical path

Zepp → Health Connect → Helix is the working history route confirmed by earlier user reports. Keep Zepp paired. Health Connect exposes records written by apps. It has no live GATT connection. Freshness depends on upstream export and the next manual refresh. No fixed synchronization latency is established. A second companion could contend for the strap and is unnecessary.

Foreground reads require per-type grants. Health Connect ordinarily limits other-app history to 30 days before the initial grant. Provider retention and source deletions are separate. Helix requests seven calendar dates, with extra lookback for clipping sleep and detecting activity boundary conflicts. It uses a bounded full refresh to reconcile updates and deletions. See [window and provenance](history.md) and [calculations](sleep.md).

SQLite v4 adds one private energy choice with Zepp as the implicit default for existing databases. Changing the writer atomically evicts only the previous energy snapshot and status. A mismatched refresh cannot commit. Clearing the dashboard restores Zepp. The database keeps the seven-day projection and status tables. Upgrades from v2 add a private workout table keyed by local display order. v1 also runs the existing legacy sleep migration. Completed session reads replace the list and counts atomically. Energy and distance reconcile independently. Only completed reads replace snapshots. Clearing the dashboard removes workout times and types too. Reports and Health Connect stay intact. See [activity definitions](activity.md).

## Delivery and roadmap

[Protected releases](signing.md) come only from reviewed main commits. Verification, signing, device access and phone update continuity are independent evidence. Next evaluate [activity coverage and device controls](zepp.md) without changing pairing. Firmware, battery cost, multi-day reliability and coexisting Bluetooth centrals still need device-specific evidence.

## Everyday access

A confirmed subscription stores one private Bluetooth address in noBackupFilesDir with an atomic file. Start scans normally and connects only when that exact hint is seen. Failed scans keep the hint and allow manual selection. No pairing change or silent service startup. A rotating BLE address can require choosing again. Reinstalling removes the hint. Notifications and reports contain no address.

MainActivity reports visibility to HistoryCheck. After restoring the cache, the view model checks freshness on entry. Automatic reads use existing per-type grants, never launch a permission dialog, and share the existing two-minute cancellation and report path. A 15-minute attempt cooldown suppresses repeated work during recreation, share sheets or rapid return. A fresh cache skips the read. Foreground-only Health Connect queries stop on hiding. BLE remains owned by the foreground service.
