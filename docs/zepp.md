# Zepp feature map

Confirmed by private top-level UI review. These are product labels only. Visibility in Zepp establishes neither an export contract nor controllability by another app. No personal readings, screenshots or device identifiers are included.

| Area | Current Helix coverage | Candidates for investigation |
|---|---|---|
| Overview | Zepp-written steps, heart rate, RHR, HRV, SpO₂ and respiratory measurements when available | Distance, active and total energy, weight, stress and PAI. Check writer and semantics separately for each type. |
| Sleep | Main session, recorded sleep, staging details and Helix session HRV | Nap browsing, regularity and sleep timing. Keep journals, mood and tags separate from measured data. |
| Daily effort | Today's steps and prior-day context | Exertion, intensity, training load and balance, fitness and fatigue. HybridCharge and Zepp scores have no verified import path. |
| Workout | Live standard heart rate, separate from history | Sessions, sport types, pace, VO₂ max, running lactate threshold and calendar views. |
| Strap | Standard heart-rate notifications and battery read when available | Find Device, alarms, health monitoring, workout detection, heart-rate zones and broadcast controls. Keep these in Zepp until a documented, safe control path is verified. |

## Next evidence

Prioritize a read-only availability check for exercise sessions, active calories and distance before designing an evening effort metric. Separate active energy from resting or total energy, verify writer, units, overlap and date coverage, and keep missing values empty. No new permissions in this release. Step volume alone cannot represent workout intensity.

For device features, first identify public APIs and firmware support, then test coexistence with Zepp without changing pairing. Standard heart-rate subscription requires the user to enable broadcast in Zepp. It establishes no ability to change that setting from Helix.
