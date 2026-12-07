# HANDOFF — DashPilot (daily branch `comma-via-dashkit`)

For the next agent or model picking this up with no history.

Last updated: 2026-12-07 17:40Z. Times are UTC (YYYY-MM-DD HH:MMZ), taken from GitHub; "≈" marks times taken from session logs or relayed by the Dispatcher.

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
| — | 2026-12-07 13:56Z (`60c7d12`, fix `d265dca`) | `[android]` Boot autostart fix (branch `fix/android-boot-link-service`, merged straight to daily with the owner's go-ahead). Details below. |
| — | 2026-12-07 14:26Z (`1dfc052`, change `3768ba5`) | `[android]` Boot / link-service decisions logged at WARN. Did not make them visible (see below). |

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

### Boot autostart fix (`60c7d12`, `1dfc052`)

- **Bug.** DashPilot did not start its DashKit link after a boot (Samsung's 03:00 auto restart, ≈2026-12-07 10:16Z). The process was spawned after unlock and stayed empty; lmkd killed it.
- **Root cause.** `DashKitLinkService.startAtBoot` required `onboarding_completed`, which only `OnboardingScreen` sets. The app shows onboarding only for an unbonded DashKit, so a user whose DashKit was already bonded never sets it, and every boot was skipped. Second cause: any `ConnectionStatus.Error` in the app session (DashKit out of range after 3 × 15 s scans, pairing failure) stopped the service for good.
- **Fix.**
  - Onboarding gate removed: Bluetooth permission + bonded `DashKit` is enough.
  - An Error hands off to the headless session (autoConnect, no scan) unless `canHoldInBackground` is false; `onCleared` hands off after an error too; `retryOrFail` falls back to the bonded DashKit when it never connected in this process.
  - Bluetooth off at boot: the service waits for `STATE_ON` using the saved `dashkit_address` (`dash_prefs`).
  - Decisions are logged at WARN under `BootReceiver` / `DashKitLinkService`. Full list in AGENTS.md "Boot autostart and headless session".
- **Logging finding.** The phone has Samsung's `persist.log.level=S`: app log lines at every level are dropped, even with `persist.log.tag.<tag>` overrides (those props were set for a test and removed again). `W/libc` lines get through only because native async-safe logging bypasses liblog. File log or notification text proposed; **on hold by the owner**.
- **Tested.** CI `assembleDebug` green for both merges. Not compiled locally in that session (no SDK). No unit tests. On device (via PocketPilot): after installing `60c7d12` and `1dfc052`, `DashKitLinkService` ran as a `connectedDevice` foreground service (MY_PACKAGE_REPLACED path). The boot path itself is **not yet seen working**.

## On the device (owner's SM-S918W, One UI)

- Installed: `com.softwiredtech.dashpilot.debug` from `1dfc052` (installed ≈2026-12-07 14:33Z, versionName 0.11.0, versionCode 21). The release package `com.softwiredtech.dashpilot` is an older build without the boot receiver.
- Battery: Unrestricted, deviceidle whitelist, standby bucket exempt. All permissions granted (Bluetooth, notifications, location).
- Samsung auto restart daily at 03:00 local (MST): a userspace restart, so `uptime` does not reset; look for init/vold lines in logcat or `dumpsys activity exit-info`.
- How to check (read-only, e.g. PocketPilot `adb.query`): `dumpsys activity services com.softwiredtech.dashpilot.debug` (expect `DashKitLinkService`, `isForeground=true`, types `0x10`); `dumpsys activity exit-info com.softwiredtech.dashpilot.debug`; `dumpsys bluetooth_manager` (bonded `DashKit`). App logcat lines will not show (see above).

## Known issues and decisions

- The iOS app ships only `bus_1_tesla_vehicle.dbc` and `new_gen_juniper.dbc`, not the per-bus legacy DBCs. iOS therefore never gets `chargeStationLimited`, `chargeCurrentTarget`, `heatTargetT` or `chargeLimitMode`, and falls back to heating for Cold battery.
- `BlinkerHold` (`bridge/car/cars/tesla.h`) holds "blinking" for 1000 ms after the last lamp-on frame. Dashes that test `leftBlinker > 0`, such as Ambient, show the indicator up to about 1 s after the stalk returns. Sport uses `=== 2`, the lamp phase.
- The background CAN filter (`bridge/car/can_subscriptions.h` `isBackgroundMessage`) does not include `VCLEFT/VCRIGHT_lightStatus` (0x3E2/0x3E3, 10 Hz). Blinkers freeze while a phone is on the background filter.
- CI runs only `assembleDebug`, not the unit tests. Run the bridge tests yourself (AGENTS.md step 6).
- A residual Activity leak remains: 2 Activities after recreation.

## TODO (each needs the owner's go-ahead)

0. (raised 2026-12-07 16:12Z) **Verify boot autostart after the next 03:00 auto restart** (≈2026-12-08 10:00Z). Acceptance: after the first unlock, the "DashKit" notification is showing and `dumpsys activity services com.softwiredtech.dashpilot.debug` lists `DashKitLinkService` as foreground (`connectedDevice`), without the app having been opened. If not: check `exit-info`, Bluetooth state and the bond, then decide on the on-hold decision log (next item).
0b. (on hold, owner) **Visible decision log**: a small rolling file log or the decision in the notification text, since logcat hides app lines on this phone. Acceptance: the last boot decision (`boot: start …` / `boot: skip reason=…`) can be read without root.
0c. (open) If the app is on screen showing an Error and the headless session then reconnects, the screen still shows the Error until Retry or reopening. Decide whether the app should pick the link back up on its own.
0e. (2026-12-07 ≈18:35Z, owner decision relayed by the dispatcher: "While connected keep both on fast mode so there's no slow downs") `DashKitBleManager` no longer asks for `LOW_POWER` in the background: `requestFastLink()` asks for `HIGH` on connect, 5 s later, and on every foreground/background change (local commit on `comma-via-dashkit`, not pushed). Pairs with dashkit-firmware `feat/two-phone-stream` (per-device coalescing + re-requesting 15–30 ms when a central settles outside it). Acceptance: the DashKit minute line shows both handles at ≤30 ms interval with ≈0 lost / held back over ≥15 min, with the Android in the background. Costs some battery while off screen.
0d. (raised ≈2026-12-07 16:40Z, **superseded** ≈17:20Z) The background yield (`d05f165`) is reverted by `fix/android-keep-claim`: the owner wants the Android in control at all times, and the iPhone as display only. **Owner action:** in the iPhone app turn "DashKit controls the car" off, so it connects read-only. Firmware side (msys reserve, fair order, sizing): dashkit-firmware HANDOFF TODO 0. Acceptance: DashKit serial log shows the Android handle `read_only=0 claimed=1` also with the app in the background, the iPhone `read_only=1 claimed=0`.
1. (raised ≈2026-12-05 02:05Z) **Dashboard lag fixes in the apps** (part of the shared lag plan; the firmware items are in the dashkit-firmware HANDOFF):
   - 2a. `BlinkerHold` 1000 → about 500 ms, and/or Ambient (`dash-apps/web-ambient`) on the lamp phase (`=== 2`).
   - 2b. Add `VCLEFT_lightStatus` and `VCRIGHT_lightStatus` to `isBackgroundMessage`, and verify that the full filter is restored on foreground on both platforms.
   - Optional: a backgrounded Android while another phone is in the foreground keeps only the background filter.
2. (raised ≈2026-12-07 02:41Z) **Charging follow-up:**
   - Map the taper via `userChargeCurrentLimitMode` (3 = "Battery Almost Full"?). Needs a full-session recording from CANLens.
   - Then a PR for labels matching the car's wording, e.g. "Battery almost full".
   - Map other `chargeCurrentLimitMode` values (warm taper, station-limited session).
3. (raised ≈2026-12-07 02:22Z) **0x27D:** one constant frame on all buses in recent recordings, so the `chargeStationLimited` flag may be unreliable. Find out what sends it before trusting the flag.
4. (raised ≈2026-12-04) **Residual Activity leak:** 2 Activities stay alive after a recreation, even with #22 and #26.
5. (raised ≈2026-12-04) **LeakCanary, option (b):** parked until the owner asks for it.
   - #27 crashed every launch because the "debug" variant is non-debuggable and minified.
   - Option (b) keeps LeakCanary in that variant with the documented opt-in `<bool name="leak_canary_allow_in_non_debuggable_build">true</bool>`.
   - It needs a launch check on the phone before any merge.
6. (raised ≈2026-12-04) **Optional upstream PRs.** Each comes from a freshly synced `main`, with no AGENTS.md and titles like `[android] …`. The owner opens them.
   - (a) Stop the speed-camera location updates in `onStop`.
   - (b) The Activity leak (#22 and #26 combined).
   - (c) #23.
   - (d) #21, adapted to upstream.
   - Optional (e): #24.
7. **iOS:**
   - It has only the single and Juniper DBCs, so none of #34's battery signals or the station flag reach it.
   - Adding the legacy per-bus DBCs to the iOS bundle would close that gap.
   - Do the same check for any new signal.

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
- APK: **Always send the owner the APK file itself** after every green Android build (owner's standing instruction, 2026-12-07): download the CI artifact `dashpilot-debug-<sha>` (`gh api repos/ehoeve786/dashpilot/actions/artifacts/<id>/zip`), unzip, and send `app-debug.apk` renamed `DashPilot-daily-<shortsha>.apk`, plus the run and artifact links. The artifact zip is served from an Azure host (`productionresultsNN.blob.core.windows.net`); if the proxy blocks it, name the host so the owner can allow it in the environment settings.

## Related repos

- **dashkit-firmware** (`comma-via-dashkit`): the DashKit's BLE stream feeds this app. The lag fixes 1a–1e live there, alongside 2a/2b here, and its `can_filter` applies the CAN filter this app sends.
- **CANLens:** its recordings (`Download/CANLens/comma/can-log-comma-*` on the phone) are the evidence for #34. Ask its session for new captures (taper, station-limited sessions).
- **dashkitd.py on the C3X** (not in git): it forwards C3X frames as "C," lines to the DashKit, and is the USB peer for the comma install path.
