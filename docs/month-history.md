# Thirty-day history and foreground synchronization

## Window and storage

Helix 2.5 reads the last 30 local calendar dates through the frozen refresh instant. Android’s ordinary history grant is sufficient for this bounded recent window. Extra sleep/activity lookback is clamped to no earlier than 30 elapsed days before the read, without requesting extended history. Clipping and missing portions remain explicit.

SQLite v5 retains existing seven-slot snapshots until a complete replacement. Successful types replace their entire window, including empty slots, source updates and deletions. Failed types retain their previous dated snapshot and status. Cache size stays bounded to at most 30 summaries per metric and the completed session list from that window. Live BLE samples remain separate. Clearing the dashboard deletes the sync state too. Selected energy source isolation remains enforced.

## Minute checks

While the Activity is visible, one serialized check is eligible each minute and on returning to the foreground. Hiding cancels history work. There is no background Health Connect worker. Overlapping checks are skipped. Known quotas and failed full reads back off for 15 minutes, with manual retry still available. User cancellation does not impose that backoff.

A successful import checkpoints opaque Changes API tokens and a private source/permission scope in the same SQLite transaction as the projection. Tokens are acquired before the scan so edits during import remain visible on the next check. Unchanged polls advance tokens without claiming a newer measurement or rewriting report files.

Each source group uses explicit origin filters. A separate change subscription observes permitted exercise/active-energy writer changes for discovery only. Other writers never enter the dashboard without the existing explicit energy selection. Token expiry, scope/grant changes, day/zone changes, changed records, deletions, repeated tokens or a five-page change safety limit trigger bounded full reconciliation. Changes-token support failures fall back to full reads with a longer retry interval. Partial reads never checkpoint tokens.

These checks detect provider changes, not actual strap synchronization. Zepp can still hold data upstream. Provider pages are not a globally atomic snapshot. Concurrent edits may require the next check.

## Personal context and groups

Home stays concise and uses the latest seven dates. Trends and detail offer one-week and one-month views. Sleep, Heart & vitals, and Movement groups organize existing definitions. Provider RHR stays distinct from heart rate during sleep.

The personal reference for HRV, session HRV, provider RHR and the sleep HR mean is the median of at least 14 earlier recorded daily summaries within 28 dates. It is descriptive and uses no future dates relative to the inspected day. The original middle-range view and sample count remain visible. Missing dates contribute no value.

Week-to-week means compare the recent seven-date period with the prior seven dates from the same source snapshot. Totals exclude the current partial date and require all seven dates in both periods. Observation metrics require at least four recorded dates in each period and show counts. No clinical grades or fitness scores follow.

## Sleep heart rate definition v1

Use the existing selected main session. Resolve stage intervals with the existing sweep and awake precedence. Retain only confirmed Sleeping, Light, Deep and REM segments. Average unique-timestamp provider HR observations within those segments. Conflicting values at a timestamp withhold the result. Awake, unknown and gaps add no samples. It is an observation mean, not a time-weighted mean or provider resting HR. Sleep and HR must complete in the same refresh. Store only its daily summary, window and count, not the raw HR series. No source observations are reconstructed from daily last values.

## Evidence

Confirmed by source inspection of AndroidX connect-client 1.1.0, Apache-2.0, archive digest recorded in history.md. ChangesTokenRequest supports record-type and origin filtering. HealthConnectClient documents changes, deletion events, pagination and token expiry after 30 days. ReadRecordsRequest supports paginated bounded reads. Automated tests use synthetic records and tokens. Physical behaviour, battery efficiency and Zepp freshness still require phone evidence.

Private token strings, scopes, origins, record IDs, values and windows never enter technical reports. No hash of health inputs is exported.

The 2.6 UI puts calculations behind labelled explanations and keeps concise comparisons, date, coverage and freshness visible. Date selection survives same-window refreshes. No context, baseline or synchronization definition changed.

The 2.7 projection migration to v6 stores exercise recording-method metadata, default unknown for older rows. A definitions-v4 scope invalidates old Changes checkpoints and forces full source reconciliation with existing grants. Sleep/HRV and aggregate definitions remain unchanged. Optional outward writes are isolated from this import path.
