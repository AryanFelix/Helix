# Direct Zepp and strap access · Research update

Accessed 28 December 2026. Research only. No credentials, keys, personal files or phone captures were collected. The user’s existing Zepp pairing remains intact. No vendor authentication, key extraction or private protocol implementation is part of this milestone.

## Current conclusion

**Confirmed by earlier phone reports.** Helix receives standard Bluetooth heart-rate notifications directly from the strap and can read battery information when exposed. RR intervals were absent in the observed measurements. Historical HRV remains a distinct Health Connect RMSSD input.

**Confirmed by AndroidX 1.1.0 API documentation.** Health Connect is an on-device record and permission broker in this architecture. Helix requests no Internet permission or Google Health cloud API. Zepp may synchronize through its own services, whose privacy policy is independent of Helix.

The wearable contains more information than the standard Heart Rate service exposes. Availability inside Zepp’s UI does not establish an external interface or sensor stream. The defensible next direct-access milestone would verify documented supported endpoints and coexistence separately, without disrupting pairing.

## Sources and scope

| Primary source | Inspected revision and licence | What it establishes |
|---|---|---|
| [Home Assistant Helio integration README](https://github.com/ciaran-png/ha-amazfit-helio-ble/tree/abacbd7682bb5cfca3b85d0e54ed8beab077a9da) | abacbd7682bb5cfca3b85d0e54ed8beab077a9da, MIT | Its author documents a key-free mode for heart rate and battery. The broader mode requires a device key and claims steps, distance, active energy, stress, wearing/charging state and nightly data. Those claims are source documentation, not Helix device validation. Continuous vendor streaming is documented as contending with Zepp synchronization. |
| [Official Zepp REST API](https://github.com/zepp-health/rest-api/tree/eb1a033c9a05dd306829188a77a81652224dbcef) | eb1a033c9a05dd306829188a77a81652224dbcef, latest commit 29 December 2020. No licence file returned by GitHub’s licence endpoint. No code copied. | api-doc.html lists user activity, sleep, heart rate and sports routes. No Helio or HRV contract was found in that file. It predates Helio Strap. Current registration, authorization and Helio export compatibility remain unverified. A cloud integration would change the current account-free, local-only scope. |
| [Official Zepp OS documentation](https://github.com/zepp-health/zeppos-docs/tree/f0f336fd30bfab93471363d5fed990cb0e06ba39) | f0f336fd30bfab93471363d5fed990cb0e06ba39, Apache-2.0 | The repository documents Zepp OS development and a device list. No Helio entry was found in the inspected device-list.mdx. Sensor APIs for apps running on supported watches cannot be assumed available to an Android app or installable on this screenless strap. |
| [HelioBar](https://github.com/TirthCodes/HelioBar/tree/01b8b9c5b780dc96ab3e75358476dc0e82b97598) | 01b8b9c5b780dc96ab3e75358476dc0e82b97598. Prior README says MIT, standalone licence endpoint still returned 404. No code copied. | Earlier inspection supports standard Heart Rate Push as a practical direct route. It does not establish full historical access. |
| [Earlier Gadgetbridge and other leads](research.md) | Revisions and licences in the capability matrix | Zepp-family feature flags and exporters remain useful research leads. They do not establish every Helio firmware capability. No AGPL implementation was adapted into Helix. |

The hosted docs.zepp.com page returned proxy HTTP 403, so the official GitHub documentation source was used. No current official, complete Helio health-export contract was verified.

## Discovery and identity

**Confirmed by Android Bluetooth API contract and source inspection.** An unfiltered BLE scan can expose an advertised local name, followed by normal GATT service discovery. A name is a discoverability hint, not proof of device identity.

**Assumption.** A fresh scan with exactly one advertised “Amazfit Helio Strap” or “Amazefit Helio Strap” candidate may connect automatically after the 15-second discovery window. The spelling variant was suggested by the user and is not a verified firmware naming contract. Multiple matching candidates require selection. Other names remain selectable. A previously verified saved address takes precedence and never silently falls back to a different named device. HR service and notification capability are checked before the device is remembered. A spoofed name or changed address can invalidate the assumption, so selection and forgetting remain available.

## Deferred routes

- Official cloud OAuth access needs current vendor documentation, explicit account consent and a revised privacy design before implementation.
- Vendor-specific local services need a separate documented compatibility study. This work does not copy the third-party authentication flow.
- Device-side Zepp OS sensor APIs need evidence that a deployable app is supported on Helio Strap.
- Official user exports could support a future local file importer if the actual schema and export settings are verified.
- Raw PPG, accelerometer streams, proprietary BioCharge/readiness and training scores remain unproven external inputs.

The current implementation adds a clearly labelled mean of observed heart-rate samples during confirmed sleeping stages. It uses already-imported Zepp heart-rate and sleep records. It is neither provider resting heart rate nor a new direct sensor.

The [activity-start investigation](recording.md#strap-side-workout-control) inspected the official Zepp Workout sensor and Workout Extension documentation. Neither establishes an Android remote-start API for Helio Strap. A private Helix recorder and explicit Open Zepp handoff are implemented. No private command, key extraction or pairing change is attempted.

The 2.7 [activity sharing investigation](activity-sharing.md#amazfit-and-replacement-roadmap) distinguishes Health Connect exercise insertion from Amazfit ingestion. No vendor workout write or remote-start contract was established. No additional vendor protocol is implemented.
