# Zepp feature map

Confirmed by private top-level UI review. These are product labels only. Visibility in Zepp establishes neither an export contract nor controllability by another app. No personal readings, screenshots or device identifiers are included.

| Area | Current Helix coverage | Candidates for investigation |
|---|---|---|
| Overview | Zepp-written steps, heart rate, RHR, HRV, SpO₂ and respiratory measurements when available | Total energy, weight, stress and PAI. Check writer and semantics separately for each type. |
| Sleep | Main session, recorded sleep, staging details and Helix session HRV | Nap browsing, regularity and sleep timing. Keep journals, mood and tags separate from measured data. |
| Daily effort | Steps, daily active energy and distance where verifiable | Exertion, intensity, training load and balance, fitness and fatigue. HybridCharge and Zepp scores have no verified import path. |
| Workout | Independent live heart rate and Zepp sessions with sport labels and elapsed spans | Additional sport labels, pace, VO₂ max, running lactate threshold and calendar views. |
| Strap | Standard heart-rate notifications and battery read when available | Find Device, alarms, health monitoring, workout detection, heart-rate zones and broadcast controls. Keep these in Zepp until a documented, safe control path is verified. |

## Next evidence

Use anonymous writer counts to investigate gaps. Separate active energy from resting or total energy, verify writer, units, overlap and date coverage, and keep missing values empty. Exercise and active energy export remain unverified. Step volume alone cannot represent workout intensity.

For device features, first identify public APIs and firmware support, then test coexistence with Zepp without changing pairing. Standard heart-rate subscription requires the user to enable broadcast in Zepp. It establishes no ability to change that setting from Helix.

## Sync evidence · 2026-12-23 UTC

**Confirmed by phone report.** Distance reached Health Connect from the Zepp writer. Exercise was empty across visible writers. Active energy appeared only outside Zepp. A writer can now be selected locally for this type alone. The result establishes no universal export list.

**Confirmed by [AndroidX SDK inspection](history.md).** HealthConnectClient exposes Android Health Connect settings. A Helix read grant is separate from a writer’s authorization. The relevant controls are Health Connect app permissions for Zepp writes and Helix reads. Helix neither inspects another app’s grants nor changes settings.

**Likely, not verified.** Upstream sync timing, per-type write settings, absence of recorded sessions in the window or a Zepp export limitation could explain the gaps. A connected-service integration in Zepp, where offered, may expose additional sync controls. The [source comparison](activity.md) narrows these possibilities without changing pairing. A vendor type list and exact Zepp menu path could not be verified. The network proxy returned 403 for [Amazfit support](https://support.amazfit.com/en/), [Helio Strap product documentation](https://www.amazfit.com/products/helio-strap), the [Zepp listing](https://play.google.com/store/apps/details?id=com.huami.watch.hmwatchmanager) and [Google support](https://support.google.com/android/answer/12201227). Apple Health, Zepp Life, Google Fit and CSV exports do not document this Android write path.

## Everyday history milestone

The 2.5 implementation adds onboarding, optional visible-launch connection, foreground minute change checks, 30-date views, grouped Trends and descriptive personal references. The separate [direct-access review](direct-access.md) distinguishes supported standard Bluetooth, old official cloud documentation and third-party claims. Next candidates are nap/session browsing and carefully evidenced trend context. No new proprietary score or control path is implied.

The 2.6 activity path records locally from live HR or hands off to Zepp. A true remote strap start remains pending a documented supported interface. No private protocol investigation is included. Future activity work can evaluate phone results, individual session management and defensible source association before any new dashboard totals.

## Replacement milestones · 2.7

Activities/local recording and opt-in Health Connect outward sharing are implemented for review, with synthetic evidence only. Keep Zepp for its upstream exports, Heart Rate Push setup and device controls. [Activity sharing research](activity-sharing.md) finds no verified Helio remote-start or workout-ingestion contract. Next separate documented device controls, activity export coverage, direct supported inputs and permanent update continuity; do not treat dashboard breadth as full replacement. No scores or private protocols are introduced.
