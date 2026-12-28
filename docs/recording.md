# Activities recorded in Helix · v1 calculations, v2 persistence

## Start and stop

Home leads with live heart rate. Use a Home quick start or open **Activities**, choose Walk, Run, Ride, Strength or Other, then **Start recording**. Recording requires a fresh standard BLE reading and finished storage recovery. The existing connectedDevice foreground service owns the timer, received measurements and 15-second checkpoint cadence. Navigation, hiding and locking do not move recording into a Compose effect. Recording requests no new sensor, location or route grant. A separate optional sharing feature requests WRITE_EXERCISE only after consent.

**Finish activity** ends the local session and keeps the live connection. Home **Stop live** and notification **Stop and save** finish it and end BLE collection. Unexpected terminal connection/service failures mark the session interrupted. Transient retries leave the elapsed timer running; missing readings contribute no observations. One active local recording is permitted. Duplicate Finish/Stop commands cannot create a second record.

## Definitions and provenance

A local activity is a user-chosen label and elapsed phone-monotonic duration. It is not proof of a strap workout mode or continuous wear. The source is the BLE device the user connected, without claiming a verified wearable identity. Keep these records separate from imported Zepp sessions, energy, distance and workout counts. Imported records are never altered or deleted, and no timestamp overlap reconciliation is inferred. Optional sharing creates Helix-written type/start/end records only; see [activity sharing](activity-sharing.md).

Average HR is the arithmetic mean of positive, structurally parsed BPM notifications received after Start at distinct, increasing phone receipt milliseconds. Repeated/out-of-order receipt times do not count twice. Minimum and maximum use the same observations. There is no RR reconstruction, time weighting, gap interpolation, calorie estimate, pace, intensity or training score. Zero accepted observations means unavailable, never zero BPM. Duration includes pauses, connection loss and periods without data.

## Private persistence and interruption

A separate private `local-activities.db` retains at most 30 sessions, including an active checkpoint. It stores only a local row key, chosen kind, start instant, elapsed duration, sample count, sum and minimum/maximum BPM, and outcome, plus a private random client key and sharing receipt/consent. Raw samples, device identifiers, workout text and routes are not stored. Universal database backup exclusions cover it. Imported dashboard SQLite v6 adds a recording-method enum, leaving metric definitions unchanged.

One FIFO worker serializes writes. Start is checkpointed; service ticks checkpoint at most once per 15 seconds when no write is in flight; Finish queues the final snapshot. Saving, loading and deletion errors are distinct and retryable. A pending failed final snapshot remains in memory. The UI shows storage errors and blocks starting another session until the outstanding save is resolved. It does not claim persistence before the write completes.

On a new process, durable RUNNING rows become INTERRUPTED with the last saved relative duration. No elapsed time is guessed from the wall clock and no recording resumes automatically. Checkpoint writes never accumulate behind a slow write. Recent progress can be lost if Android kills the process before the next durable checkpoint. Repeated recovery updates the same row. Clearing imported history leaves these explicit recordings intact; **Activities → Delete Helix activities** removes them. Deletion is disabled during a recording or pending I/O. Zepp, Health Connect and sanitized reports remain intact.

No values, schedules, local row keys, kind, package names, device IDs or fingerprints from this store enter diagnostics, notifications, logs, Git or CI. The existing sanitized BLE report still saves automatically on collection Stop. Only deliberate report sharing leaves the app.

## Strap-side workout control

**Confirmed by official source inspection, 28 December 2026.** AndroidX connect-client 1.1.0 `ExerciseSessionRecord` is a historical record with start/end times and optional fields; it is not a peripheral-control interface. History retains its read permissions. The separately consented sharing path now requests WRITE_EXERCISE, without any strap-control capability. The archive digest and licence are in [history](history.md).

**Confirmed by official source inspection.** Zepp OS [Workout sensor](https://github.com/zepp-health/zeppos-docs/blob/f0f336fd30bfab93471363d5fed990cb0e06ba39/docs/reference/device-app-api/newAPI/sensor/Workout.mdx) exposes on-device status/history APIs. Its [Workout Extension introduction](https://github.com/zepp-health/zeppos-docs/blob/f0f336fd30bfab93471363d5fed990cb0e06ba39/docs/guides/workout-extension/intro.mdx) describes JS plugins for supported watches, with a named device list excluding Helio Strap. Revision f0f336fd30bfab93471363d5fed990cb0e06ba39, Apache-2.0, no code copied. These APIs do not establish an Android remote-start contract for the strap. Other direct-access evidence is in [research](direct-access.md).

**Confirmed by Android PackageManager API contract.** `getLaunchIntentForPackage` can open the installed Zepp app. Helix uses a fixed known package, without health extras or guessed deep links, and adds only package visibility for that app. Opening it does not establish that a workout started. Absence or launch rejection produces an actionable message. No pairing, firmware or private authentication changes occur.

**Likely, not verified.** The user can use the installed Zepp version's own workout controls after this handoff. Exact Helio workout controls, mutual connection behaviour and actual record export still need phone evidence. Helix therefore labels the action **Open Zepp**, never **Start strap workout**. A true one-tap remote start remains blocked on a documented supported interface and device validation. No vendor command was guessed.
