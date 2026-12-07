# HANDOFF — DashPilot (daily branch `comma-via-dashkit`)

For the next agent or model picking this up with no history.

Last updated: 2026-12-07 15:05Z. Times are UTC (YYYY-MM-DD HH:MMZ), taken from GitHub; "≈" marks times taken from session logs or relayed by the Dispatcher.

Read `AGENTS.md` first: it holds the step-by-step coding guide, the branch table and the "adding a car signal" checklist. This file covers what happened and what is left.

## Branches

- `comma-via-dashkit`: the daily branch. Each push builds the Android APK ("Build Android App"). iOS builds run only on PRs and on `main`.
- Work goes on `feat/…`, `fix/…` or `perf/…` from daily, opened as a PR against daily, and merged only with the owner's go-ahead in the session doing the work.
- `ccr-42a70bfe-3hkk7o` is for work on the Sport page alone.
- `main` mirrors upstream.
- Sessions cannot delete GitHub branches; the owner deletes merged ones.

## What was done (this session)

| PR | Merged (UTC) | What and why |
|---|---|---|
| #21 | 2026-12-04 17:44Z | `[android]` One shared CAN state stream with no idle timer (battery). |
| #22 | 2026-12-04 17:44Z | `[android]` Keep the Activity out of the connection session (leak). Incomplete: the lambda still captured it, fixed in #26. |
| #23 | 2026-12-04 17:44Z | `[android]` Bind the speed-camera distance once. |
| #24 | 2026-12-04 17:44Z | `[android]` Pause the dashboard WebView while the app is off screen (battery). |
| #25 | 2026-12-04 17:44Z | `[android]` Read the phone battery only while the app is on screen. |
| #26 | 2026-12-04 18:03Z | `[android]` Convert to the application context *before* the launch, so the coroutine cannot capture the Activity. |
| #27 → #28 | 2026-12-04 18:29Z → 18:46Z | LeakCanary in debug builds, reverted: the "debug" variant here is non-debuggable and minified, and LeakCanary crashed it on every launch. |
| #29 | 2026-12-05 00:45Z | `[android]` Home Assistant help text says 3, 4 or 5 fingers. |
| #30 | 2026-12-05 00:57Z | `[ios]` Demo Assist argument order (fixed red iOS CI after a Sport commit). |
| #31 | 2026-12-05 00:57Z | `[ios]` Home Assistant webhooks on 3–5 finger taps. Port of the Android feature: Keychain storage (this device only, not synced), masked URLs, ephemeral URLSession with no redirects, 1.5 s lockout, DashKit sessions only. Files: `Util/HomeAssistantWebhooks.swift`, `UI/HomeAssistantSection.swift`, `MultiTouchSection.swift`, `ConnectionViewModel.swift`. Bridge fields `gestureFingers` and `gestureSeq`. |
| #34 | 2026-12-07 02:42Z (`a8fbf73`) | Charging "Limited by" from the battery's own signals. Details below. |

### #34 — Charging "Limited by" (Sport page `renderCharge`, bridge `tesla.h` `updateDrive`)

- **Timeline:**
  - Raised ≈2026-12-07 02:15Z.
  - PR opened 02:33Z (`a9f5a4e`).
  - Limit-mode refinement `7c8f9ac` at 02:36Z.
  - Merged 02:42Z; daily APK built ≈02:46Z.
- **Bug.** At a Supercharger the car said "Battery Temperature Low", but the page said "Limited by: Charger · Up to 259 kW".
  - The pack, at 21–26 °C, was above the page's 20 °C cold cut-off.
  - 259 kW is `BMS_chgPowerAvailable`, which is not a live limit.
- **New CarState fields** (legacy Model Y vehicle DBC only; 0 or −1 elsewhere), carried through Android, iOS and the web bridges:
  - `chargeCurrentTarget`: `BMS_chargeInfo.BMS_voltageRegCurrentTarget`, 0x472, bus 1, fresh within 5 s.
  - `heatTargetT`: `BMS_thermalStatus` page 1 `BMS_activeHeatCellTargetT`, 0x312. Mux is bits 0|2, signal 41|9 ×0.25 −25. Converted to °F with the other temperatures.
  - `chargeLimitMode`: `BMS_chargeCurrentLimitMode`, 0x472, bits 35|5.
  - FIELD_COUNT is now 106.
- **Rule order:**
  1. `chargeStationLimited` (0x27D) → **Charger**.
  2. Pack current within max(3 A, 2%) of the target → the battery sets the rate:
     - **Cold battery** when cold, judged by the first source available: `chargeLimitMode == 6`; else `packTMin` (0x332 brick thermistor) more than 3 °C under `heatTargetT`; else heating ≥ 0.5 kW (iOS and Juniper have no target).
     - Otherwise **Battery**.
  3. Otherwise → **Charger**.
  - There is no SoC, power or fixed temperature cut-off.
- **Evidence** (CANLens recordings `can-log-comma-2026-12-06-191317`, `-192735`, `-194027`):
  - Pack current tracked the target within 1 A, from 156 down to 133 A, then about 205 A.
  - Mode was 6 for the whole cold-limited period and went to 7 the second the car's warning cleared (19:32:15 MST). At that moment:
    - the heater was still at 2.1 kW;
    - the bricks were at 41–45 °C;
    - the heat target was 39.25 °C;
    - 0x312 `BMS_minPackTemperature` was 35 °C, a different signal from the 0x332 thermistor min.
  - `userChargeCurrentLimitMode` (bits 32|3): 2 while cold, 0 just after, 3 in "Battery Almost Full" at 81%.
- **Tested:**
  - Bridge ctest 7/7 with both DBC sets.
  - Android `compileDebugKotlin`.
  - Headless Sport page with the recorded values: mode 6 → Cold battery; mode 7 with heater on → Battery.
  - Not yet seen in the car.

## Known issues and decisions

- The iOS app ships only `bus_1_tesla_vehicle.dbc` and `new_gen_juniper.dbc`, not the per-bus legacy DBCs. iOS therefore never gets `chargeStationLimited`, `chargeCurrentTarget`, `heatTargetT` or `chargeLimitMode`, and falls back to heating for Cold battery.
- `BlinkerHold` (`bridge/car/cars/tesla.h`) holds "blinking" for 1000 ms after the last lamp-on frame. Dashes that test `leftBlinker > 0`, such as Ambient, show the indicator up to about 1 s after the stalk returns. Sport uses `=== 2`, the lamp phase.
- The background CAN filter (`bridge/car/can_subscriptions.h` `isBackgroundMessage`) does not include `VCLEFT/VCRIGHT_lightStatus` (0x3E2/0x3E3, 10 Hz). Blinkers freeze while a phone is on the background filter.
- CI runs only `assembleDebug`, not the unit tests. Run the bridge tests yourself (AGENTS.md step 6).
- A residual Activity leak remains: 2 Activities after recreation.

## TODO (each needs the owner's go-ahead)

1. (raised ≈2026-12-05 02:05Z) **Dashboard lag fixes in the apps** (part of the shared lag plan; the firmware items are in the dashkit-firmware HANDOFF):
   - 2a. `BlinkerHold` 1000 → about 500 ms, and/or Ambient (`dash-apps/web-ambient`) on the lamp phase (`=== 2`).
   - 2b. Add `VCLEFT_lightStatus` and `VCRIGHT_lightStatus` to `isBackgroundMessage`, and verify that the full filter is restored on foreground on both platforms.
   - Optional: a backgrounded Android while another phone is in the foreground keeps only the background filter.
2. (raised ≈2026-12-07 02:41Z) **Charging follow-up:**
   - Map the taper via `userChargeCurrentLimitMode` (3 = "Battery Almost Full"?). Needs a full-session recording from CANLens.
   - Then a PR for labels matching the car's wording, e.g. "Battery almost full".
   - Map other `chargeCurrentLimitMode` values (warm taper, station-limited session).
3. (raised ≈2026-12-07 02:22Z) **0x27D:** one constant frame on all buses in recent recordings, so the `chargeStationLimited` flag may be unreliable. Find out what sends it before trusting the flag.
4. (raised ≈2026-12-04) The residual Activity leak; optional upstream PRs (from a freshly synced `main`, no AGENTS.md, titles like `[android] …`).

## Build and test

- Bridge (C++):
  ```
  cmake -S dashpilot-android/bridge -B <scratch>/b -DCMAKE_CXX_FLAGS="-include cstdint" && cmake --build <scratch>/b -j8 && ctest --test-dir <scratch>/b
  ```
  Expect 7/7 to pass.
- Android Kotlin compile (cloud, with the Maven mirror init script):
  ```
  ./gradlew -q --init-script <mirror.gradle> :app:compileDebugKotlin
  ```
  The SDK is at /opt/android-sdk. Only CI builds the APK.
- Sport page: serve `dash-apps/web-sport/` and drive it with Playwright at 824×384 via `receiveMessage({...})`. A charging frame needs `chargeStatus: 3` and `fullPackEnergy` > 0.
- iOS: no Swift toolchain in cloud sessions. CI builds iOS on PRs.
- APK: after a daily push, download the CI artifact `dashpilot-debug-<sha>`. The owner prefers the APK file itself, named `DashPilot-daily-<shortsha>.apk`.

---

## Cross-project status (Dispatcher summary, 2026-12-07; corrected by the DashPilot/firmware session the same day)

Times are UTC. "≈" marks times relayed by the Dispatcher or taken from session logs; times for repos this session can't read are unverified.

Projects: CANLens (Android CAN tool), DashPilot (dash apps + bridge; also owns dashkit-firmware), PocketPilot (Android phone MCP), SecureRemote (SSH MCP). Hardware: DashKit (ESP32) on the C3X (comma, IQ.Pilot) by USB; dashkitd at /data/tools/dashkitd.py.

### Done
- Battery and leak review:
  - CANLens #35–#39; PocketPilot #229 (Uber automation loop), #230; SecureRemote #92 (C3X keepalive 5 s).
  - DashPilot #21–#26 (2026-12-04 17:44–18:03Z), #28 (2026-12-04 18:46Z; revert of LeakCanary #27, which crashed release builds), #29–#31 (2026-12-05 00:45–00:57Z).
- PocketPilot device.battery_usage:
  - #231 (merged ≈2026-12-05 20:48Z): compares the estimates with the real drain.
  - #232 (merged ≈2026-12-05 22:43Z): flags impossible per-uid CPU.
  - Finding: on the owner's S23 Ultra (Android 17) the per-uid CPU counters are broken: they survive full-charge resets and jump by thousands of hours. This is a platform bug, not an app bug.
- Phone configuration: Tesla app background location revoked (≈2026-12-05 02:30Z) and its Bluetooth permissions revoked (≈2026-12-06 evening; Tessie handles the phone key); always-on display off (≈2026-12-06).
- DashKit firmware install through the comma:
  - CANLens #41 (merged ≈2026-12-06 23:54Z), #42 (≈2026-12-07 00:07Z), #43 (opened ≈00:17Z): TCP 62402 with token auth, the "S" handshake, progress view and foreground service.
  - dashkitd.py is edited in place on the C3X and is NOT in git. Backups: dashkitd.py.pre-ota, dashkitd.py.ota-v3.
  - The first install failed (≈2026-12-07 00:31Z): all chunks K-acked, no O line, came back on the old build. Likely a 3 KB lanes_task stack overflow in esp_ota_end.
  - Firmware fix 36429f8 (committed 2026-12-07 01:31Z; 8 KB update task, boot/partition G line, O-line flush, BLE-OTA owner plus 30 s timeout) is MERGED to dashkit-firmware daily `comma-via-dashkit` (PR #14, merge c6e62a3, 2026-12-07 01:38Z). FLASHED by the owner ≈2026-12-07 02:04Z: the DashKit runs "V,Dec  7 2026 01:35:00" (the CI build of 36429f8 on top of 079bf65). Read by the Dispatcher over SSH from dashkitd's 62401 stream at ≈14:55Z: M lines every ~1 s, no FIFO or queue drops, uptime ≈46,258 s.
- Charging "Limited by" (DashPilot #34, opened 2026-12-07 02:33Z, MERGED to daily as a8fbf73 at 02:42Z; APK built, not yet tried in the car):
  - Station flag (0x27D) → Charger.
  - Otherwise, pack current within max(3 A, 2%) of BMS_voltageRegCurrentTarget (0x472) → the battery sets the rate:
    - "Cold battery" when cold, judged by the first source available: BMS_chargeCurrentLimitMode (0x472) == 6; else packTMin (0x332 brick thermistor) more than 3 °C under BMS_activeHeatCellTargetT (0x312 page 1); else heating ≥ 0.5 kW (iOS/Juniper only).
    - Otherwise "Battery".
  - Otherwise → Charger.
  - Removes the 20 °C cut-off and the misleading "Up to 259 kW" (BMS_chgPowerAvailable).
  - Recordings (Download/CANLens/comma on the phone):
    - can-log-comma-2026-12-06-191317: 2026-12-07 02:13–02:16Z.
    - -192735: 02:27–02:32Z; cold release at 02:32:15Z.
    - -194027: 02:40Z, taper.

### Open / to do
1. Dashboard lag (two phones on the DashKit; raised ≈2026-12-05 01:50Z) — awaiting owner approval:
   - Firmware: 1a per-device BLE drop counters; 1b STREAM_PKTS 3→8; 1c latest-value-per-ID; 1d 15–30 ms connection interval; 1e sticky primary plus round-robin.
   - Apps: 2a BlinkerHold 1000→500 ms, Ambient blinker on the lamp phase; 2b lightStatus in the background filter.
   - Then the drive test plan (baseline, iPhone alone, Android foreground, blinker off, wake test).
2. DashKit OTA (open since ≈2026-12-06 23:26Z):
   - 36429f8 is on daily (2026-12-07 01:38Z) and flashed (≈02:04Z, running V Dec 7 01:35:00, owner). Done.
   - Remaining: verify an install through the comma with the new firmware (boot G line, reset reason, running/last_invalid).
   - dashkitd must hold all other writers (sport_kd etc.) during the transfer, wait ≥15 s after the restart, reopen without toggling DTR/RTS, and report the boot reset reason.
   - Optional: short sha in PROJECT_VER and the V line; a release job publishing dashkit-firmware.bin plus .sha256.
3. Put /data/tools/dashkitd.py under version control.
4. Charging limits (raised 2026-12-07 02:15–02:41Z):
   - Map the taper. userChargeCurrentLimitMode looks like 2 = cold, 0 = normal, 3 = "Battery Almost Full" (seen once, at 81%); needs a full-session recording.
   - Follow-up PR for wording that matches the car.
   - The no-mode fallback compares the 0x332 brick thermistor min (41 °C at release, against a 39.25 °C target), not 0x312 BMS_minPackTemperature (35 °C at release), so the 3 °C margin released with the car. It is practically unreachable on the legacy Model Y anyway (the mode comes in the same 0x472 frame as the target). No widening needed unless a car without the mode turns up.
   - Investigate 0x27D CP_dcChargeLimits: one constant frame on all 4 buses, so the station-limit flag is suspect.
5. hephaestusd bug: Panda.can_recv() got an unexpected keyword 'timeout_ms'. Not yet routed.
6. DashPilot: residual Activity leak (2 Activities after recreation); optional upstream PRs a–d; LeakCanary option (b).
7. PocketPilot: coordinated Kotlin bump or close dependabot #226; optional folding of isolated uids in battery_usage.
8. Battery follow-up:
   - Screen-off drain ~92 mAh/h vs ~65 baseline.
   - Confirm the Tesla BLE reconnects stay at 0.
   - Optional Samsung bug report on the batterystats counters.

### Working rules
- Pushes, PRs, merges, deletes and firmware flashing need the owner's confirmation in the owning session; relayed approvals don't count.
- Never put personal details (email, location) in commits or external requests.
