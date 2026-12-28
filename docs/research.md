# Capability matrix and evidence

## Current paths · 2026-12-23 UTC

| Capability | Implemented route | Device evidence |
|---|---|---|
| Live pulse, battery | User-started standard Bluetooth collection | Confirmed by earlier phone report including background receipts. RR absent in observed samples. |
| Sleep and stages, HR, resting HR, HRV, SpO₂, respiration, steps | Zepp-filtered Health Connect history | Confirmed by earlier user reports. Counts establish coverage only. Mixed step writers prompted filtering. |
| Skin temperature change | Optional Health Connect delta read | Confirmed complete empty query. Sensor and export coverage unresolved. |
| Exercise sessions | READ_EXERCISE · session history and elapsed spans | Confirmed by phone report. All-writer query complete, all categories empty. Session export unresolved. |
| Active calories | READ_ACTIVE_CALORIES_BURNED · one selected writer, verified daily aggregate, excludes basal energy | Confirmed by phone report. Complete across writers. ZEPP 0, OTHER 641, UNKNOWN 0. Counts do not establish totals, source devices or writer count. |
| Distance | READ_DISTANCE · independent verified daily aggregate | Confirmed by phone report. 50 Zepp records across six dates, totals MATCH. Display accuracy and device unverified. |
| Exertion, readiness, proprietary summaries and device controls | No implemented external access | Zepp screens alone cannot establish an API |

[SDK evidence and permission scope](history.md) · [Device roadmap](zepp.md). All history is read on demand. Zepp identifies the writer only.

## Historical feasibility research · 2026-12-22 UTC

**Confirmed** here means documentation or source inspection as specified below. There were no Helix hardware tests at this earlier research stage. Third-party observations describe their setups only. Dates are the cloud machine's access date. Links pin inspected code. No wearable implementation or assets were copied or adapted.

## Sources

- **H** [Home Assistant](https://github.com/ciaran-png/ha-amazfit-helio-ble/tree/95541a4d289bb5abb33d72afaadd48039af2d175), MIT. README, coordinator.py and docs/01 and 02. Reports Helio Strap A2445 firmware 3.3.6.5, concurrent second central receiving standard HR and battery with a phone connected. README explicitly says BPM only on that firmware. An RR parser is insufficient evidence of RR delivery.
- **B** [HelioBar](https://github.com/TirthCodes/HelioBar/tree/01b8b9c5b780dc96ab3e75358476dc0e82b97598), README says MIT, no standalone licence found. README gives Zepp toggle path. HeartRateMonitor.swift and HeartRatePacket.swift support standard macOS notifications, optional RR and battery. No firmware guarantee.
- **O** [OpenCircuit](https://github.com/perezjuanj/OpenCircuit/tree/bfe9773f56c074bd0df9e71306be56d4ea2de2e6), PolyForm Noncommercial 1.0.0 with required notice. Helio section of README and ios/OpenCircuit/Helio/HelioSession.swift describe authenticated iOS history. Ring capabilities excluded. Apple Health writes do not establish Android exports.
- **E** [Zepp OS ESPHome](https://github.com/kevdagoat/zepp-os-esphome/tree/64eaecf36eb1561b9ae2e90b8d1c9847d75f5f25), no explicit licence found, assume no reuse rights. README and scripts/zepp_all_legacy.py describe family-level fetch types including HRV and SpO₂. README says firmware unflashed. No Helio validation inferred.
- **G** [Gadgetbridge fork](https://github.com/isarrider/Gadgetbridge/tree/d9a29ba4998e0969dec368c11782fb06cc4c23cd/app/src/main/java/nodomain/freeyourgadget/gadgetbridge), AGPLv3 per README. Under devices/huami/zeppos, straps/AmazfitHelioStrapCoordinator is experimental. ZeppOsCoordinator enables sleep respiration, SpO₂, HRV and temperature for a displayless device. These are capability flags. Under util/healthconnect, HealthConnectUtils dispatches to syncers. NewDataReceiver queues work. The [older GitHub tree](https://github.com/Freeyourgadget/Gadgetbridge/tree/a0948ee1cbc2a870f91d313f8e37df5f524465f7) predates this evidence. Verify against the installed upstream release.
- **Android** [SDK 35 r2](https://dl.google.com/android/repository/platform-35_r02.zip) android-stubs-src.jar API documentation for BluetoothLeScanner, BluetoothGatt, BluetoothGattCallback (scan/connect, neverForLocation filtering caveat, API 33 byte arrays). [Health Connect client 1.1.0 docs](https://dl.google.com/dl/android/maven2/androidx/health/connect/connect-client/1.1.0/connect-client-1.1.0-sources.jar) HealthPermission and HealthConnectClient (history permission and token expiry). Versioned archives, no Git SHA. Official Apache 2.0 examples [BluetoothLeGatt](https://github.com/android/connectivity-samples/tree/ba641234cd947f799dcd7a7797fad1dc0df253f1/BluetoothLeGatt) (deprecated, discovery only as reference) and [HealthConnectManager](https://github.com/android/health-samples/tree/3203527180aea09022b274eee1cb0a6e3fffc3f2/health-connect) illustrate notification setup and record reads.
- **Confirmed** by network checks on the same date: proxy 403 blocked [Amazfit support](https://support.amazfit.com/en/), [Amazfit list](https://gadgetbridge.org/gadgets/wearables/amazfit/), [Zepp OS](https://gadgetbridge.org/basics/topics/zeppos/), [export guide](https://gadgetbridge.org/basics/integrations/health-connect/), [upstream](https://codeberg.org/Freeyourgadget/Gadgetbridge), [BLE guide](https://developer.android.com/develop/connectivity/bluetooth/ble/find-ble-devices) and [HC guide](https://developer.android.com/health-and-fitness/health-connect/read-data). Recheck these, especially official Heart Rate Push naming, before claiming vendor confirmation.

## Historical third-party matrix

**Confirmed** by source inspection only for the evidence and G exporter columns. “None found” scopes the search to these sources. **Likely, not verified** for transfer to this particular strap where an implementation exists. The final column describes verification. H carries the firmware above, O/B have no firmware attributed here. L = live, Hx = historical. Standard = Push enabled, no private key reported. Private = authenticated companion required, excluded from Helix. G → Health Connect (HC) additionally requires permissions and actual samples. Unspecified cadence was not established.

|Metric|Route, timing and evidence|G → HC generic writer|Remaining device test|
|---|---|---|---|
|Heart rate|Standard 180D/2A37 L, H reports 1 Hz mode, B. Private Hx minute averages H|HeartRateRecord, historical|Measure cadence, gaps and Zepp contention|
|RR intervals|Standard L only if flag 4 set, units 1/1024 s. H reports absent, B can parse|None found for RR|Observe actual flags via RR display across sessions|
|HRV|Private Hx O, E family. O labels RMSSD, verify semantics|HeartRateVariabilityRmssdRecord, G filters outside 1–200 ms|Check overnight presence, definition and timestamps|
|Steps/activity|Private Hx minute bins and daily total H|Steps, distance, active calories and recorded workouts if present|Compare one walk and day boundary|
|Resting HR|Private H baseline. O also derives a resting value from HR|RestingHeartRateRecord|Check provenance and daily coverage|
|Sleep times/stages|Private Hx O stages, H minute sleep state|SleepSessionRecord with stages|Compare night boundaries, gaps, REM/light/deep|
|SpO₂|Private Hx O, E family|OxygenSaturationRecord|Check spot vs overnight entries|
|Respiratory rate|Private Hx sleep O|RespiratoryRateRecord|Check sleep-only coverage and units|
|Skin temperature|Private Hx O filters worn sleep minutes|SkinTemperatureRecord where supported, verify baseline/deltas|Check sensor availability and baseline handling|
|Stress|Private Hx H reports five-minute scores|None found|Check native history separately|
|Training load|No score route established, private workout history a candidate input only|No load writer found|Check whether workout records have usable effort inputs|
|Battery|Standard 180F/2A19 L snapshot H/B|None found|Read after subscribe and reconnect|
|Wearing state|Private H minute activity category. Standard contact bits optional, distinct from wear state|None found|Check on/off wrist independently later|
|BioCharge/readiness|No direct route established. G display references do not prove readable scores|None found|Check authorized export schema only|
|Raw PPG|No established route or sample rate|None found|Require documented authorized waveform interface|
|Raw acceleration/gyro|No established stream or rate. H minute movement index is derived|None found|Require documented axis samples and clock|

**Assumption** for planning: unavailable fields stay empty. If new supported interfaces emerge, revisit the matrix and privacy scope before collecting. Never reconstruct beat intervals from BPM or equate historical HRV with live beat data.

## December 28 update

The current [direct-access research](direct-access.md) pins newer primary documentation and records licence/access limits. Helix 2.5 adds no additional direct sensor protocol. Its 30-date history, foreground change checks and derived asleep HR mean use existing read grants and remain awaiting new phone evidence. The historical matrix above is scoped to its inspected revisions, not universal current support.

## Local activity and remote start · 2.6

Confirmed by source inspection and synthetic tests only. Helix can label/time its own live-BLE activity and keep a private HR summary, with no added data access route. [Official workout API review](recording.md#strap-side-workout-control) does not verify a remotely controllable Helio workout mode. Open Zepp opens the installed app only. Firmware-specific workout controls, coexisting connections, new local-recording behaviour and export still await phone evidence. No actual report or screenshot is committed.

## Activities and outward sync · 2.7

Confirmed by official AndroidX 1.1.0 source inspection and synthetic tests only: exercise write permission and immutable client-ID/version inserts support an explicit Helix-written session path. No routes, HR values or calories are written. Automatic metadata includes uncertain initiation and is not proof of detection. [Sources, pins and limitations](activity-sharing.md).

Likely, not verified: authorized Health Connect consumers may read those sessions; verify with the provider/consumer on a phone. Amazfit ingestion, remote strap start and selected-provider workout calories remain unestablished. Latest physical evidence remains complete-empty all-writer exercise and Zepp energy, populated other-writer energy and Zepp distance, and complete-empty temperature. No new health/device evidence is inferred from this implementation.
