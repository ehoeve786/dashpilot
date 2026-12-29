# HANDOFF — DashPilot (daily branch `comma-via-dashkit`)

For the next agent or model picking this up with no history.

Last updated: 2026-12-11 04:15Z. Times are UTC (YYYY-MM-DD HH:MMZ), taken from GitHub; "≈" marks times taken from session logs or relayed by the Dispatcher.

Read `AGENTS.md` first: it holds the step-by-step coding guide, the branch table and the "adding a car signal" checklist. This file covers what happened and what is left.

## Current state (2026-12-11 04:15Z)
- **Upstream main merged into daily (2026-12-11, owner):** #302 (Home Assistant taps: daily's newer version kept), #303 (BMS scale: already on daily), #304 (Rive pedal and kick-down: ported). #304's `accelPedalPos` / `accelPedalAvailable` are the last two fields of `car_state_fields.h` (107/108 of 109; the fork's own `accelPedal` stays for the Sport page), `updateAccelPedal` in both Tesla mappers, `kickdownEnabled` / `kickdownThreshold` in both apps' dash values from `DashState.kickdownSettings`. Upstream's new tests are adapted to the fork's field layout (bridge `tesla_accel_pedal`, `tesla_tap_gesture`; JVM `AccelPedalBindingTest`, `TapGestureBindingTest`, `KickdownSettingsBindingTest`).
- Daily tip at this review: `8ed2a76`. App on the phone at the last on-device run (2026-12-10): `9e5c41b`/`ce27b0c`.
- DashKit firmware on the car: `f097a3b` (daily, `V,Dec 10 2026 19:39:38 f097a3b`, read live 2026-12-11 by the Dispatcher). The 15 ms test image `fab31af` ran 2026-12-10 ≈16:01 MST until then. See the dashkit-firmware HANDOFF "Branches and what runs where".
- Merged 2026-12-10: blinker 2a/2b (`d8a0d82`), late GATT callback (`39301da`), clear error on headless reconnect (`dcb8ec8`), charge phase label (`a1e9491`), Home Assistant taps from a DashKit only (`8083342`). Those TODOs are now under "Done, moved from TODO".
- Still open: 0b (on hold), 0f (not started), 1 (on-car blinker check, stale-ON follow-up), 2 (station-limited session, label seen in the car), 3 (0x27D: one live check left), 4–7.

## Themed launcher icon (2026-12-28, branch `fix/android-themed-icon`)
- The `<monochrome>` layer now has its own gauge vector. Check on the phone after installing a build: with a Nova theme that recolours icons, DashPilot shows a gauge, not a blank tile.

## Battery preconditioning on CAN (2026-12-29, read-only log check; nothing built)
Question: is the car screen's "Battery preconditioning in progress" bar on the bus? **No direct progress value found.** Checked on can1 + can3 of the 2026-12-28 recordings (preheat 14:18 to 15:01 log time, UTC-7), looking for any 6/7/8/10/12-bit field that climbs steadily, sampled every 30 s. Matches looked like temperatures and running counters, not all identified (`0x5F3` byte 0 is only the odometer). The bar is probably computed by the screen.
- **Usable signals (bus 1, `tesla_legacy_model_y_vehicle.dbc`):**
  - `VCFRONT_isActiveHeatingBattery` (0x2E1 m0): heating yes/no.
  - `UI_batteryPreconditioningRequest` (0x3B3) and `UI_preconditionForCharging` (0x347 byte 5 bit 2): app / DashPilot request. Both dropped at 14:55 when heating went on for navigation; off in nav-only heating, so don't use them as "is heating".
  - `BMS_minPackTemperature` / `BMS_maxPackTemperature` (0x312 m0): 18.6 / 19.7 to 38 / 44 degC over 42 min.
  - `BMS_activeHeatCellTargetT` (0x312 m1): target, 43 falling to about 38 degC, 43 again while charging. **-7.5 = no heating target.**
  - `VCFRONT_tempCoolantBatInlet` (0x321): 32 to 59 degC.
- **Don't use:** `BMS_activeHeatingWorthwhile` stayed 0 while heating. `BMS_status` min temperature (0x212) read 9 or 58 on 2026-12-29 with the pack at 12-18 degC, so its layout is wrong here.
- 0x347 byte 1 is 0x7F when idle and 0x2D to 0x50 while heating; byte 2 is 0xA9 to 0xAC. Meaning unknown. Not progress: byte 1 was already 0x50 with the pack at 18.6 degC.
- **Idea, not approved:** own bar, (min temp - start) / (target - start), plus time left. The target moves, so the bar can jump.
- **Open:** which temperature the car's bar follows and what it counts as empty and full. The owner is recording a preheat on 2026-12-29 (photo at 49 %: bar a bit under two thirds) and will upload it; match it by time with photos of the bar.

## V2X2MAP (2026-12-22, looked at only)
https://v2x2map.com: about $20 ESP32-C5 receiver plus app. The site lists Canada as supported (C-V2X, 5915 MHz, receiver firmware 2.2.2+, Android app 1.6.0+). No roadside units confirmed in Greater Vancouver, so build nothing until a real signal is recorded (the app saves `.pcap`). Alternative that needs no hardware: DriveBC's Open511 road events. Neither is approved.

## Upstream main merged into daily (2026-12-22, owner)
- `e71cc5c`: #317 (tab bar and DashKit connection header) and #318 (Scan My Tesla WiFi mode, Settings > DashKit). The data source menu moved from the home screen to Settings > Developer.
- `DashKitBleManager.kt`: the WiFi-mode drop is handled before daily's background reconnect, and fails queued GATT writes like the pairing drop. After WiFi mode the app does not reconnect by itself; opening it or tapping the connection header does.
- DashKit daily firmware now has Tesla BLE off (the owner does not use it), so Tesla key enrollment in the app does nothing there.

## Simplify status (authoritative, 2026-12-09 23:30Z)

| Group / item | Repo | Status |
|---|---|---|
| Review pass | app | done `18686f6` (Home Assistant tap watcher, DashKit lookup, derivable state) |
| Review pass | firmware | done `8d36b6d` (one BLE record writer, one frame-line parser, dead code) |
| 1: comma presence from DASHKIT_comma, read state only when shown, CAN filter probe once | app | done `08ea47a` |
| 1: DASHKIT_status module (comma bit), per-user diag switch, no packet for a full device | firmware | done `3da7b6c` |
| 1 deferred: iOS copies the whole state on every packet (`bridge_decode_ble_packet` fills `BridgeCarState` each call) | app (iOS) | **open** (needs Xcode / iOS CI) |
| 2(a) BLE packet parsing + id pre-filter in the C++ bridge (iOS gets the pre-filter) | app | done, PR #35 merged `c881785` |
| 2(b) module that owns DASHKIT_status | firmware | done `3da7b6c` (same as group 1) |
| 2(c) USB serial protocol out of can_manager (`usb_link.c`) | firmware | done `d071d3c`, merged `c0a16e0` |
| 2(d) one CarState field table + Kotlin/Swift generator | app | done `cdaaf36`, merged `02c1d3a` |
| 3: gate the C3X tap on a USB listener | firmware | done `ddb0403`, merged `c0a16e0` |
| 3: NimBLE Service Changed instead of the build-id GATT check | firmware | **open** (risky; build-id check works) |
| 3: one idle mechanism for automations and injector tasks | firmware | **open** |
| 3: timer-callback SPI reads into the RX task | firmware | **open** (health lines show no impact) |
| 3: Sport records in the bridge (so iOS gets them) | app (iOS) | **open** |
| 3: iOS duplicates (`VehicleControl.payload`, finger-action helpers) | app (iOS) | **open** (needs Xcode) |
| 3: upstream names (`subscribeWithRetry`, the "DashKit" constant) | app | left as is by design (review: leave) |

None of the open ones was skipped by an owner decision; they were deferred as "leave unless something forces it" (group 3) or for lack of Xcode (iOS).

## Emulator tests in CI (`test/emulator-ci`, merged into daily 2026-12-09)

Owner approved the plan 2026-12-09. Job `emulator-tests` in `android-build.yml`: ubuntu-24.04 with KVM, `reactivecircus/android-emulator-runner@v2`, API 34 `google_apis` x86_64, AVD snapshot cached (`avd-34-google_apis-x86_64-v1`), test APKs built before the emulator boots, `scripts/ci-emulator-tests.sh` runs the instrumented tests and keeps logcat; reports + logcat uploaded on failure. `needs: build`, `continue-on-error: true` (non-blocking for its first week, then make it required if it is stable). The build job now also runs `testDebugUnitTest`, and `test/**` branches trigger the workflow.

Tests (`app/src/androidTest`):
- `replay/DecoderReplayTest`: `assets/replay/tacc_drive.csv` (33 s of canlens-logs `can-log-dashkit-2026-11-22-102056.csv`, trimmed: the last 2 s plus the last frame per bus/id/first byte before) packed into original-format BLE packets → real JNI decoder (legacy profile). Expects 60 km/h, D, TACC set 59.4, energy 54.12/55.38 kWh, cabin 16 °C, climate on, fan auto, tyres 2.80/2.85 bar. Then comma frames (0x7F3 `04`, 0x7F0 `01 5a`/`03 5a`): CHILL, EXPERIMENTAL, gone after 2.7 s (back to TACC), and DAS_autopilotState 3: AUTOPILOT.
- `replay/SportPageReplayTest`: the same states into the app's `WebDashView` with `web-sport`; a JS probe reads the page's own `S`/`B`/`C` objects: speed "60", gear "D", SoC "98", tyres "41" psi, fan "AUTO", caption "CABIN 16°…", badge TACC → CHILL → EXPERIMENTAL → TACC → AUTOPILOT. Expected values were checked in headless Chromium with the host-decoded state (the C++ replay tool and probe were scratch, not committed).
- `replay/CanFilterSwitchTest`: the decoder's real full/background filter payloads through `CanFilterSelector` (new, `datasource/`; the small app change: DashKitDataSource's filter choice moved there, same writes as before). JVM test `CanFilterSelectorTest` too.
- `service/BootStartTest`: `BootReceiver` called directly (BOOT_COMPLETED is protected). Nothing set up → no service; other action → ignored; saved DashKit address with Bluetooth off (`svc bluetooth disable`) → `DashKitLinkService` starts and waits for Bluetooth, then stops. Skipped if Bluetooth can't be turned off.
- `MainActivityLaunchTest`: cold start stays up 5 s.
- Removed `ExampleInstrumentedTest` (it asserted the wrong package and would always fail).

First CI run (48402185677): build green; `connectedDebugAndroidTest` hung 37 min and the job was cancelled with no logs. Likely the Compose test rule waiting for an idle main thread behind the live WebView, so `SportPageReplayTest` now uses a plain ActivityScenario. Each test now times out after 3 min (`timeout_msec`), the step after 30 min, and reports/logcat upload on cancel too.

Second run (48412135993): the app crashed at start under the test runner (`NoSuchMethodError` in R8-renamed `kotlin.jvm.internal`): the debug build is the minified daily driver. New build type `emulator` (initWith debug, unminified, debuggable, same package/key, `src/emulator/google-services.json` = copy of debug's, res from `src/debug/res`) is `testBuildType`; CI runs `connectedEmulatorAndroidTest`. The phone's debug APK is unchanged. The first run's hang was most likely this crash too.

Third run (48420415581, 44b53d6): green. 10/10 instrumented tests passed, 0 skipped (so `BootStartTest` did turn Bluetooth off), test step 75 s, whole job ≈5 min with the AVD cached. Still `continue-on-error`; make it required after a week of green runs.

Local checks (cloud, no KVM): `assembleDebugAndroidTest` and `testDebugUnitTest` pass (CanFilterSelectorTest 4/4). The emulator run itself is CI only; first run pending. Not covered: real BLE, Samsung boot, two phones (see "On-device tests (PocketPilot)").

**Required check, owner decision 2026-12-10 (via the Dispatcher):** make `emulator-tests` a required check once it has been green for 7 days in a row with no flakes. Clock: the last flake was 2026-12-10 (`283c30a`, run 48548943989: the emulator's system_server restarted and killed every app), so day 1 is 2026-12-11 and the earliest date is **2026-12-18**. The workflow side is ready on `hold/ci/emulator-required-swift-check` (`be70606`: no `continue-on-error`, one retry on a fresh emulator, plus a Linux Swift `swiftc -parse` job); it stays unmerged until then. The branch-protection setting itself needs the owner's OK (this environment can't change repo settings; the owner or `gh` on the phone can). Track: each daily run's `emulator-tests` conclusion; any failure that isn't a real test failure restarts the 7 days. The Swift syntax check from that branch was split off as `ci/swift-check` and merged into daily 2026-12-10 (`.github/workflows/swift-check.yml`, `swiftc -parse` over dashpilot-ios in `swift:6.4.3-noble`, digest-pinned; passed locally on all 49 files); the emulator part stays on the hold branch until 2026-12-18. **Second flake 2026-12-10** (`9e5c41b`, run 48630793008): the same `SportPageReplayTest.drivePageShowsTheRecordedDrive`, again killed with signal 9 after the emulator killed cached processes and lmkd restarted, i.e. memory pressure while the Sport WebView loads. Fix (owner OK): the emulator gets `ram-size: 4096M`, `heap-size: 576M`, AVD cache key `…-ram4g-v2` so the AVD and snapshot are rebuilt once. Still day 1 = 2026-12-11, earliest required date 2026-12-18.

## In-car check: comma badge (first installed 08ea47a + firmware 3da7b6c ≈2026-12-09 13:50Z)
**PASSED 2026-12-09 on app 02c1d3a + firmware c0a16e0 (owner):** cruise engaged → EXPERIMENTAL; comma unplugged → TACC; plugged back → EXPERIMENTAL; each under 1 s.
The full checklist is in dashkit-firmware HANDOFF.md, "In-car checklist". App side: the comma badge and mode come only from DASHKIT_status bit 2 (`DASHKIT_comma`). On older firmware the dash never shows comma mode. With the comma plugged in, comma mode appears within ≈1 s; after unplugging, Autosteer/TACC mode returns within ≈2–3 s. If the dash flips between modes while the comma is plugged in, pull the CANLens log and look for gaps in the 0x7F3 frames.

## Simplify group 2(a): BLE packet parsing in the C++ bridge (PR #35, merged into daily 2026-12-09 as c881785)
Group numbering is in dashkit-firmware HANDOFF "Simplify groups 2 and 3". `bridge/common/ble_packet.h` parses a whole DashKit BLE notification (original and compact formats). `VehicleDecoder::decodeBlePacket` skips ids the mapper doesn't read (the pre-filter Android had in Kotlin; **iOS gets it now too**), then maps once. Android: `nativeDecodeBlePacket(handle, payload)` replaces `parseCanPacket` + `nativeDecodeCanFrames`; `CanPacket.kt` and its two Kotlin tests are gone, ported to `bridge/tests/tesla_vin_mapper_test.cpp` (`assembles_vin_from_original_ble_packet`, `parses_compact_ble_packet`). iOS: `bridge_decode_ble_packet` replaces the Swift parse loop and `bridge_add_can_frame`/`bridge_finish_can_packet`. Checked here: bridge host tests 7/7, `assembleDebug`, app unit tests 45/45, `bridge_ios.cpp` compiles with g++. iOS CI build of the branch: green (run 48346588724).
## Simplify group 2(d): one CarState field table (branch `refactor/car-state-fields`, merged into daily 2026-12-09 after #35; owner chose this over keeping it fork-separate, knowing it roughly doubles the CarState files' divergence from upstream)
`bridge/car/car_state_fields.h` lists every numeric field once: `X(name, default, iOS type, kind)`, in the Android array order. The C++ side uses it as an X-macro: `CarState` fields, `toArray()` (no hand-numbered indices), iOS `BridgeCarState` and `carStateToBridge`. `scripts/gen_car_state.py` reads the same file and writes the Kotlin and Swift lists between `BEGIN/END GENERATED car_state_fields` markers (10 regions in 7 files); Android CI runs it with `--check`. The owner first got the C++-only version (091be79), then asked for the generator.
- **Unchanged** (checked against the hand-written versions): the Android array indices and conversions; Kotlin and Swift field types and defaults; the Swift bridge copy; every existing Swift Codable key; every existing JS getter and every dash / JSON key.
- **Additions:**
  - one exposure rule for both apps: every `NUM`/`FLAG` field goes to the dash values and the JS API;
  - iOS dash values gain `dashkitPreheat`, `acTemp`, `acTempRight` and the five `hvac*` values (Android had them);
  - iOS JSON and the Android JS getters gain `ambientLightingAvailable`/`Brightness`;
  - Swift Codable also decodes `gestureFingers`/`gestureSeq`;
  - `CarStateBridge.kt` keeps one `@Volatile` `CarState` instead of ~50 copied fields.
- **Checked:**
  - old vs new `toArray()` byte-identical with distinct values and with defaults;
  - `bridge_ios.h` compiles as C and `bridge_ios.cpp` compiles;
  - bridge tests 7/7;
  - `assembleDebug` builds and the app unit tests pass 48/48;
  - `--check` fails on a stale region.
- iOS CI build of the branch: green (run 48346598676).

The upstream-maintainer caveat applies before this goes upstream.

## Simplify review (2026-12-09)
18686f6 (and feefd32 on feat/web-sport for the dash): shared `watchHomeAssistantTaps`, `DashKitBleManager.bondedDashKit(context)`, `skipReason`, `buildIdUnavailable`, `CarModel.profileConfigFile`; unused `reconnect()` removed; Keystore key cached; dash helpers reused. No Android SDK in the cloud container: verify with the CI build. Group 1 (next commit): comma presence from `DASHKIT_comma` (DASHKIT_status bit 2; needs the matching firmware, older shows no comma), `frameStream`/`commaArrivals_` removed; JNI decodes without returning the state, `snapshot()` reads it (`nativeReadState`); CAN filter probe once per decoder; CarStateBridge's newer getters read the last CarState; old webhook migration removed (that format lived 19 min on Dec 3). Bridge tests pass on the host (`cmake -DCMAKE_CXX_FLAGS="-include cstdint"`: upstream dbc.h misses <cstdint> for gcc 13+). Deferred: one CarState field table (X-macro) instead of ~10 hand-kept lists; packet parsing and the id pre-filter in the C++ bridge (iOS has neither filter); Sport records in the bridge for iOS; iOS reads the state per packet (`bridge_finish_can_packet`) still; iOS dupes (`VehicleControl.payload`, finger-action helpers) untouched, no Xcode here.

## Sport "Limited by" flipping fixed (2026-12-08)
The pack current trails the BMS target (0x472 BMS_voltageRegCurrentTarget) by ~0.5 s during the ramp (8 A per 0.5 s, reason code 13) and at steps, so the dash flipped Charger/Battery ~2x a second. Now Charger needs the current under the target for 5 s (`BEHIND_MS`) or the station at its own limit. Replayed on the 2026-12-07 Supercharger log: Battery 20:04:33, Cold battery 20:04:56 (mode 6, pack 21.5 degC, heat target 43), Battery 20:24:02 (mode 7, pack 40.5); station limit 613 A vs at most 197 A delivered. In daily (51cde5a) and `feat/web-sport` (dcc0fe4).

## Upstream PR #303: BMS_maxDischargePower 0.013 kW/bit (opened 2026-12-08, merged upstream as 3ac7b4e)
Branch `dbc/bms-max-discharge-scale` (5748233, one commit on upstream main 7a3bf23, 4 DBC lines). Evidence from the owner's comma CAN logs (2026-11-29, 91 min: car drew 225 kW while 0.01 read 194 kW, 43 readings over; 2026-12-02, 73 min: 0x2D2 Imax x V / raw median 0.0129). Merged into daily (e2b7312), plus the fork-only `tesla_legacy_model_y_vehicle.dbc` (c50f62d); carry that line into the `legacy-model-y-dbc` PR. Merged upstream as #303 (3ac7b4e); both `dbc/bms-max-discharge-scale` and the superseded `fix/bms-max-discharge-scale` were deleted 2026-12-10. Analysis script: decode 0x252/0x2D2/0x132 on can1.

## Branches

- `comma-via-dashkit`: the daily branch. Each push builds the Android APK ("Build Android App"). Since 2026-12-10 (owner: skip iOS builds for the daily work) the iOS app builds only on pushes to `main` and on PRs from forks, not on the daily branch or `refactor/**`, `fix/**`, `feat/**`, `perf/**`; Swift changes there are not compiled in CI. Reason: macOS arm64 runners are scarce; on 2026-12-09 and 2026-12-10, 7 iOS jobs got no runner ("not acquired by Runner of type hosted"), were cancelled after 15 min and mailed the owner a failure. `workflow_dispatch` would have to be on `main` (the default branch, an upstream mirror), so it isn't used.
- Work goes on `feat/…`, `fix/…` or `perf/…` from daily, opened as a PR against daily, and merged only with the owner's go-ahead in the session doing the work.
- `ccr-42a70bfe-3hkk7o` (the old Sport page branch) is **retired as of 2026-12-11 (owner)**: Sport work goes on `fix/…` / `feat/…` with a PR into daily like everything else. The branch stays on GitHub, fully merged, until the owner deletes it.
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
- Since `a1e9491` (2026-12-10) the same 0x472 mode also drives the Sport charge-phase label.
- **Bug.** At a Supercharger the car said "Battery Temperature Low", but the page said "Limited by: Charger · Up to 259 kW".
  - The pack, at 21–26 °C, was above the page's 20 °C cold cut-off.
  - 259 kW is `BMS_chgPowerAvailable`, which is not a live limit.
- **New CarState fields** (legacy Model Y vehicle DBC only; 0 or −1 elsewhere), carried through Android, iOS and the web bridges:
  - `chargeCurrentTarget`: `BMS_chargeInfo.BMS_voltageRegCurrentTarget`, 0x472, bus 1, fresh within 5 s.
  - `heatTargetT`: `BMS_thermalStatus` page 1 `BMS_activeHeatCellTargetT`, 0x312. Mux is bits 0|2, signal 41|9 ×0.25 −25. Converted to °F with the other temperatures.
  - `chargeLimitMode`: `BMS_chargeCurrentLimitMode`, 0x472, bits 35|5.
  - FIELD_COUNT was 106 then. Historical: #34 edited the Kotlin/Swift field lists by hand. Since `02c1d3a` (2026-12-09) a field is one `X()` line in `bridge/car/car_state_fields.h` and the Kotlin/Swift lists are generated (CI checks them); follow AGENTS.md step 4.
- **Rule order:**
  1. `chargeStationLimited` (0x27D) → **Charger**.
  2. Pack current within max(3 A, 2%) of the target → the battery sets the rate (since 2026-12-08 the current must stay under the target for 5 s, `BEHIND_MS`, before it counts as Charger; see "Sport Limited by flipping fixed"):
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
  - Replayed on the 2026-12-07 Supercharger log (2026-12-08); not yet seen live in the car (owner, 2026-12-09).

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

## On-device tests (PocketPilot) (drafted 2026-12-09; first run 2026-12-10, see below)

Covers what the emulator CI cannot: real BLE to the DashKit, boot autostart after the Samsung 03:00 restart, two-phone streaming. Run over PocketPilot on the owner's SM-S918W, **only when the owner says they are free and parked, never while driving**. Read-only: no settings changes, no app data clears, no flashing. Package below is `com.softwiredtech.dashpilot.debug` (PKG). CANLens logs: `/sdcard/Download/CANLens` (read with `shell.exec`, copy to `/sdcard/Download/claude-tmp`, `zstd -dc` in Termux, delete the copy after). Record each run (date, app sha, firmware sha, pass/fail per step) in the work log.

1. **Baseline.** `adb.query`: `dumpsys package PKG | grep version`, `dumpsys bluetooth_manager` (bonded `DashKit`), `dumpsys activity services PKG`. Expect: the installed sha matches "On the device"; DashKit bonded; `DashKitLinkService` running, `isForeground=true`, type `0x10`.
2. **BLE connect, app on screen.** `app.launch` PKG; `screen.snapshot` after 10 s. Expect: dash shows live speed/gear/SoC (not demo values), connection status connected. Check: `adb.logs` tags `DashKitDataSource`/`DashKitBleManager` show `Full CAN filter`; latest CANLens DashKit log shows the phone's `Stream handle=N` line with `sent` > 0 and `failed` 0.
3. **Background filter.** `ui.global_action` home; wait 30 s; `app.launch` again. Expect logs `Background CAN filter` then `Full CAN filter`, each once per switch; service stays foreground (`dumpsys activity services`).
4. **Comma badge.** With the comma running, `screen.snapshot` the Sport page. Expect the comma badge matches the comma's state (CHILL/EXPERIMENTAL/TACC/AUTOPILOT). Owner unplugs/replugs the comma only if they offer to: badge follows in under 2 s.
5. **Boot autostart after the 03:00 restart** (check the next morning, no action needed). `dumpsys activity exit-info PKG` and `adb.logs` WARN for `BootReceiver`: expect `BOOT_COMPLETED: link service started` after 03:00 local, then `DashKitLinkService` foreground. CANLens/DashKit log: phone's stream handle reappears without the app being opened. Fail: `nothing to start` or `skip reason=...` (record the reason).
6. **Two phones.** Owner connects the second phone (display only) while PKG stays connected. CANLens DashKit log, per-minute `Stream handle=N` for both handles: both `sent` > 0, `lost` ≈ 0, interval ≤ 30 ms; the Android stays the controlling phone (no `Control write ... rejected` for its handle). Disconnect the second phone: the Android's stream continues without a gap > 2 s.
7. **Clean up.** Delete `/sdcard/Download/claude-tmp` copies; leave the app in the state found.


**Run 2026-12-10 ≈20:44–20:56Z (owner parked, car on; app 9e5c41b/ce27b0c, firmware f097a3b):** 1 baseline: `dumpsys package` and `dumpsys activity` are refused through adb.query (need shell.exec with the owner's confirmation); versionCode 21 and Settings "0.11.0 (21)" don't show the commit, so the build was taken from the owner. 2 BLE connect: "DashKit connected", live SoC/temps/odometer ✅. 3 background filter: 17-entry filter (incl. 0x3E2/0x3E3) on background, 47 on foreground, each switch once ✅ (seen in the DashKit log; app log lines are hidden on this phone). Dash blinker follows the car (owner) ✅. One Android link drop (0x208 supervision timeout) while another app was in front; reconnected in 30 s. 4 comma badge, 5 boot autostart, 6 third device: not run.
## Known issues and decisions

- The iOS app ships only `bus_1_tesla_vehicle.dbc` and `new_gen_juniper.dbc`, not the per-bus legacy DBCs. iOS therefore never gets `chargeStationLimited`, `chargeCurrentTarget`, `heatTargetT` or `chargeLimitMode`, and falls back to heating for Cold battery.
- `BlinkerHold` (`bridge/car/cars/tesla.h`) holds "blinking" for 600 ms after the last decode that saw the lamp on (1000 ms before `fix/dash-lag-blinker`). Dashes that test `leftBlinker > 0`, such as Ambient, show the indicator up to about 0.6 s after the stalk returns. Sport uses `=== 2`, the lamp phase.
- `VCLEFT/VCRIGHT_lightStatus` (0x3E2/0x3E3) come on change (≈0.35 s while blinking, ≈1 s otherwise, per the dashkit-firmware HANDOFF), not at a fixed 10 Hz. Since `fix/dash-lag-blinker` they are in the background CAN filter (`isBackgroundMessage`).
- CI runs `assembleDebug testDebugUnitTest` and the `emulator-tests` job, but **not the C++ bridge ctest**. Run the bridge tests yourself (AGENTS.md step 6).
- A residual Activity leak remains: 2 Activities after recreation.

## Upstream-ready Bluetooth speedup (planned 2026-12-07; opened 2026-12-10 as dashpilot #306 and dashkit-firmware #132, branch `upstream/bluetooth-speedup`; current status and on-car A/B in the dashkit-firmware HANDOFF)

**On hold (owner, 2026-12-09, via the Dispatcher):** leave this waiting as it is: no rebase, no upstream PR for now. No `upstream/bluetooth-speedup` branch exists in either fork (checked 2026-12-09).

Upstream: softwiredtech/dashpilot `main` (df4639a, `#304` accelerator pedal and kick-down settings for Rive; fork `main` synced 2026-12-10) and softwiredtech/dashkit-firmware `main` (09ab59a, `#130`, SPI 16 MHz already on daily). Both fork `main` branches were fast-forwarded to these on 2026-12-10. The speedup files differ heavily from upstream (`DashKitBleManager.kt` +521/−102, `ble_server.c` +435/−56; `ble_stream.c`, `DashKitLinkService`, the background session and the GATT op queue don't exist upstream). So the branches are **re-implemented by hand on upstream main**, not cherry-picked, one squashed commit per topic.

**Firmware branch `upstream/bluetooth-speedup` (from upstream main):**
1. Encrypt on connect: `ble_gap_security_initiate` at CONNECT for a peer we hold a bond for (upstream has `peer_was_bonded`). ≈10 lines.
2. Build id service CADA0400 / char CADA0401 (read, first 8 bytes of the ELF SHA-256), registered last so no existing handle moves. **Protocol addition upstream must accept** (UUID allocation).
3. Connection interval: ask a streaming central for 15–30 ms only if it is above 30 ms, 2 s after subscribe; log `CONN_UPDATE` (interval, latency, timeout); rate-limited re-ask (`ble_conn_should_reask`, judges the interval in force, not the status). Host test in a new small `ble_conn_params.c` plus a test file wired into `run_can_host_test.sh`.
4. Logs: peer tag (last 2 bytes of the identity address) on Connected and Encryption change; the Tesla client's no-key line logged once on entry.

**App branch `upstream/bluetooth-speedup` (from upstream main):**
1. GATT cache kept via the build id: MTU first, discovery from the cache, read CADA0401 before any other op; refresh and rediscover only if it's missing or changed. Old firmware gets a refresh every time, as now. Needs firmware item 2.
2. Direct reconnect to the bonded DashKit on the first attempt of a cycle (`connectOrScan`), scanning after that (upstream already scans in LOW_LATENCY).

**Left out (they depend on fork-only work or protocol):**
- The fork's per-device stream: coalescing, the per-device msys guard, the stream counters, `STREAM_PKTS` and the msys sizing. Upstream has no per-device stream pools or per-slot CAN filters, so this would be a separate two-phone-streaming proposal.
- 0x4F role and sticky claim, and 0x52 compact; so also the no-rsp role/compact writes and WRITE_NO_RSP on the control char.
- App: the op queue and data-path-first ordering, the warm handoff both ways and the autoConnect race fix (fork's link service and headless session), HIGH always (upstream never asks for LOW_POWER), boot autostart, the onboarding-gate removal.
- Fork docs: HANDOFF, the fork parts of AGENTS, session notes.

**Build and test:**
- Firmware: host tests, plus fork CI via `workflow_dispatch` on the branch (upstream's `build.yml` has it).
- App: upstream's `android-build.yml` runs only on main and pull requests. CI for the branch therefore needs a draft PR inside the fork, which needs the owner's OK; nothing is opened upstream.
- On car: flash and install the branch builds once, and compare a cold open against today's numbers.

**Next:** with the owner's OK, create the two branches on the fork only and run their CI. Upstream PRs need a separate explicit OK.

## Upstream PRs: rebased, reviewed and squashed (2026-12-10; dashpilot ones rebased again 2026-12-11)

All six open upstream PRs were rebased onto upstream `main`, reviewed (/simplify, /code-review, comments trimmed), force-pushed with `--force-with-lease` after the owner's day of use on firmware `79567d3` / app `39301da` (logs clean), and squashed to **one commit each** (same tree as before the squash). CI green on every one (2026-12-10 ≈20:30Z); waiting for the maintainer's review. The `hold/` backups of these branches are deleted. On 2026-12-11 (owner's OK) the three open dashpilot PR branches were rebased onto fork `main` `0519aba` (upstream #302 merged) and force-pushed with `--force-with-lease`; range-diff shows identical patches. The firmware PR branches were already on upstream `main` `09ab59a` and are unchanged.

| PR | Branch | Commit | What |
|---|---|---|---|
| dashkit-firmware #121 | `ble-multi-device` | `e9f043b` | two devices at once: per-device stream, filter, MTU and pool; 0x4F claim, latest claim wins (`claim_seq`); msys reserve on MSYS_1 (12, 4 idle; 1 block per notify; MSYS_1 24 × 256 B); OTA tied to its link, 30 s idle abort (0x15); receivers copied under a spinlock |
| dashkit-firmware #111 | `fix/ota-owner-conn` | `7033b5b` | OTA tied to the link that sent BEGIN; errors to the writer; failed BEGIN cleans up |
| dashkit-firmware #103 | `fix/ble-state-host-task` | `a7af2ee` | conn checks and pairing-mode changes on the NimBLE host task; stale pairing timeout ignored |
| dashpilot #302 (**merged upstream 2026-12-11 as `0519aba`**; fork `main` synced; branch deleted) | `feat/home-assistant-webhooks` | `219cc61` | Home Assistant webhooks on 3–5 finger taps, DashKit source only on both platforms; rebased on #304 (gesture slots 63/64) |
| dashpilot #297 | `dashkit-control-device` | `6dada48` (was `3c2d5a8`) | which device sends commands (0x4F role); Android role write retried |
| dashpilot #289 | `fix/android-gatt-write-queue` | `bd80d2e` (was `f7737bb`) | one GATT op at a time; late callbacks after a give-up ignored |
| dashpilot #306 | `upstream/bluetooth-speedup` | `84a701e` (was `8e12f7b`) | faster connect/reconnect: first attempt goes straight to the bonded DashKit; MTU, cached discovery, then the build id (CADA0401); GATT cache cleared only when the id changed or is missing |
| dashpilot #310 (open 2026-12-12) | `perf/dash-updates-android` | | dashboards get only what changed, or all of it in one call |
| dashpilot #315 (open 2026-12-12) | `fix/android-link-notification-status` | | keep the DashKit session running in the background |
| dashpilot #316 (open 2026-12-12) | `feat/autosteer-reengage` | | Autosteer re-engage in Automations (Android + iOS) |

**Merged upstream 2026-12-12** (their fork branches are already deleted): #307 mapper once per packet, #308 signal lookups without allocations, #309 packets straight into the decoder arrays, #311 speed-camera bind once, #312 WebView pause off screen, #313 Activity out of the connection session, #314 one shared CAN state stream. Upstream `main` = fork `main` = `96ec244` (checked 2026-12-13). No remaining fork branch is in upstream `main`. **Merged into daily 2026-12-15** (merge of `96ec244`): the daily's newer C++ BLE decoding (`decodeBlePacket`, both wire formats, `CanPacket.kt` gone) kept over #307/#309's Kotlin path; upstream's `WebDashView` lifecycle (#312), `conflate()` on the shared stream (#314), the app-context conversion before the startup scan (#313) and the `signalKey` lookup (#308) taken. Checked: bridge host tests 9/9 (needs `-include cstdint` on GCC 13+: `bridge/dbc/dbc.h` lacks `<cstdint>`, existing), Android Kotlin compile, app unit tests 64/64, `bridge_ios.cpp` compiles with g++. iOS not built here.

Reviewer feedback still to answer: #121/#297 two-phone report (Android dropped after ≈5 min, unclear who controls; the msys reserve and claim ranking address it), #289 retest (done: CI green, daily runs the same queue). Open points on #302: `UI_status2` bus (app reads bus 0; firmware `used_messages.txt` lists bus 1; daily matched real taps on bus 0) and one webhook per connected phone. No PR comments posted.

## TODO (each needs the owner's go-ahead)

0b. (on hold, owner) **Visible decision log**: a small rolling file log or the decision in the notification text, since logcat hides app lines on this phone. Acceptance: the last boot decision (`boot: start …` / `boot: skip reason=…`) can be read without root.
0f. (TODO, not started, 2026-12-07) **2M PHY for the Android only if the minute line shows its link near its limit.** On-device after 0bc8b19 + firmware 6c18085: the Android reconnected at 30 ms on 1M PHY (`onPhyUpdate` 1/1), while the iPhone runs 2M. **Caution:** DashPilot pins 1M on purpose (`DashKitBleManager` `setPreferredPhy` comment): on 2M this Samsung dropped the encrypted stream about every 10 min with a MIC failure (status 61). Try 2M (`PHY_LE_2M_MASK` here, or `ble_gap_set_prefered_le_phy` in the firmware) only behind a switch, and soak-test ≥1 h for status 61 before keeping it.
1. (raised ≈2026-12-05 02:05Z) **Dashboard lag fixes in the apps** (part of the shared lag plan; the firmware items are in the dashkit-firmware HANDOFF):
   - 2a, 2b **merged 2026-12-10 (`fix/dash-lag-blinker`, `d8a0d82`); on-car blinker check pending.** Open parts: that check, the stale-ON follow-up and Ambient (below). 2a: `BlinkerHold::HOLD` (`bridge/car/cars/tesla.h`) 1000 → **600 ms**. The hold is timed by the phone's decode, the dark phase while blinking is ≈0.35 s (lamp frames come on change), so 600 ms leaves ≈250 ms for BLE delay and the dash stops 0.6 s after the last flash instead of 1 s (500 ms left only ≈150 ms, found by /code-review). `BlinkerHold::update` takes an optional time point; `tesla_drive_mapper_test` checks the hold. 2b: `VCLEFT_lightStatus` / `VCRIGHT_lightStatus` in `isBackgroundMessage` (`bridge/car/can_subscriptions.h`; legacy Model Y background filter 17 of 47 ids; `can_subscriptions_test` checks both on bus 1). Foreground restore checked in code, nothing to fix: Android `MainActivity.onStart` → `ConnectionViewModel.onAppForegrounded` → `DashKitDataSource.setBackground(false)` → `CanFilterSelector` writes the full filter (a new connection picks the filter from `_inForeground`); iOS has no background filter, it turns the CAN notifications off in the background and back on in `willEnterForeground`, and the resubscribe writes the full filter (`DashKitDataSource.onNotificationStateUpdated`). **Acceptance (on the car):** the dash blinker follows the stalk with no off-flicker between flashes, with the app open and after returning from the background; then merge and move this to Done.
   - Still open (pre-existing, /code-review): `BlinkerHold` refreshes `lastOn` from the cached lamp value on every decode, so a stale ON (iOS after the background, a link drop) shows the lamp lit until the next lamp frame (≈1 s when not blinking). A freshness check on the lamp message would close it.
   - Only if the dash blinker still trails the car: Ambient (`dash-apps/web-ambient`) on the lamp phase (`=== 2`).
   - Optional: a backgrounded Android while another phone is in the foreground keeps only the background filter.
2. (raised ≈2026-12-07 02:41Z) **Charging follow-up:** **(2026-12-10, branch `feat/charge-status-label`, merged `a1e9491`; phases from the CANLens taper map, `e3eba34`)** Sport charging ring shows the battery's phase under the %: Starting (13), Battery Temperature Low (6), Charging (1, 7), Battery Almost Full (7 + user mode 3), Finishing (4); nothing when not reported (other cars, iOS). Owner chose the car-like wording and the ring placement. New CarState field `chargeUserLimitMode` (generated lists, `DRIVE_COUNT` 34, `FIELD_COUNT` 107); VAL_ names for both 0x472 modes in the legacy vehicle DBC. Bridge tests 7/7; label checked in headless Chromium for every mode. (2026-12-10, CANLens mapped the taper from two full Supercharger sessions, 2026-12-07 cold 39→98.6 % and 2026-12-09 warm 32→100 %; details in the CANLens HANDOFF "Charge taper map". `BMS_chargeCurrentLimitMode` (0x472, 35|5): 0 not charging, 13 ramp 10–30 s after plug-in, 6 cold pack (ends at minPack ≈35 °C, "Battery Temperature Low"), 1 warm pack ≈170–194 A flat (likely charger-limited), 7 taper from ≈74 % (≈190 A → 25 A at 99 %), 4 = 99.4–100 % 20 A hold ≈4.5 min. User mode (32|3): 2 with 6, 1 with 1, 0 after the switch to 7, **3 from ≈80 % to the end = "Battery Almost Full"**. Still unknown: the car's wording for 13, 1 and 4. Next for the app: labels from this map, owner OK first.)
   - Done: taper mapped (CANLens), labels in the car's wording (the phase label above).
   - **Station-limited session recorded 2026-12-10** (CANLens `can-log-comma-2026-12-10-191206`, `-193044`, `-200407`, `-201916`; times MST): plugged 19:24:44, unplugged 20:12:12, 47.2 → 100 %, peak 61.7 kW (165.8 A at 371 V). Plug-in went straight to mode 1 (no 13). Mode 6 19:25:38–19:43:13 (user 2, user 1 19:29:04–19:42:52), minPack 21.4 → 35.0 °C, heater 5.7 → 2.1 kW; **19:31:30–19:40:00 station-limited while the mode still said 6**: target 170–176.5 A, pack 162.6–166 A (8–11 A short), 60.2–61.7 kW. Mode 6 → 7 at minPack ≈35 °C (the same release temperature as 12-06 and 12-07), user 2 → 0; user 3 from 80.3 %; mode 7 tapers 145 → 26 A; mode 4 20:05:44–20:09:55 (99.4–100 %, 20 A), then 7 / user 3 at 100 % until unplug. 0x212 `BMS_chgPowerAvailable` read 67.3–68.7 kW the whole time (259 at the 12-06 Supercharger; pack power ≈0.91 × it), so it looks like the station's offer, not the battery's.
   - **Phase line follow-up (owner 2026-12-11, branch `fix/charge-phase-station-finishing`):** "Limited by charger" once the Limited-by row has said Charger (behind the target by max(3 A, 2 %) for 5 s, or the station flag) for 10 s (`PHASE_HOLD_MS`, either way); Finishing kept at ≥ 99 % once mode 4 was seen; Starting (13) wins over the station; plug-in without 13 stays "Charging".
   - **Replayed through the real bridge decoder** (candump → `VehicleDecoder` every 0.5 s → Sport page with a fake clock; driver and harness in the session scratchpad, not committed). 12-10 phase line: Charging 19:24:45, Limited by charger 19:25:15 (mode 1, station flag on, 169 A target vs 159 A), Battery Temperature Low 19:25:53, **Limited by charger 19:31:39–19:40:38**, Charging 19:43:14, Battery Almost Full 19:44:42, Finishing 20:05:45 to the end (daily flipped back to Battery Almost Full at 20:09:56). 12-07: identical to daily (Starting, Battery Temperature Low 20:04:56, Charging 20:24:02, Battery Almost Full 20:28:13, then two re-plugs). **Note:** decoded, the 19:31–19:40 stretch shows the pack current on the battery target (within 1 A) with the bridge's station flag on (`CP_dcChargeLimits` instant limit met), not 8–11 A under the target as first reported; either way the Limited-by row says Charger. That row flickers for ≈12 s at 19:31:16 as the flag toggles (pre-existing); the 10 s hold keeps the phase line steady.
   - Still open: seeing the labels in the car.
3. (raised ≈2026-12-07 02:22Z; mostly answered 2026-12-09) **0x27D is a different message per bus.**
   - Vehicle bus: `CP_dcChargeLimits` (8 bytes, `tesla_legacy_model_y_vehicle.dbc`). This feeds `chargeStationLimited` (`tesla.h` `updateDrive`: station limit amps vs delivered amps). The 2026-12-07 Supercharger log has real values: limit 613 A vs at most 197 A delivered.
   - Chassis/party buses and `bus_1_tesla_vehicle.dbc`: `APS_eacMonitor` (3 bytes), sent by the car, not the DashKit (dashkit-firmware HANDOFF work log, 2026-12-07). That was the "constant frame on all buses".
   - CANLens (2026-12-10, dashkit-firmware HANDOFF "Done", was TODO 5): the DashKit does not send 0x27D; on the vehicle bus it is 8 bytes at 10 Hz, all zeros when not DC charging. **Correction (CANLens 2026-12-10 session):** the payload is not constant within a session; can1 showed 189, 779 and 211 distinct payloads across the recordings, so the station limit really is live.
   - Left: one station-limited session (e.g. a slower charger) to see the flag turn on. iOS uses `bus_1_tesla_vehicle.dbc`, where 0x27D is `APS_eacMonitor`, so iOS can never get the flag (TODO 7).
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

## Done, moved from TODO (2026-12-09 tidy; text as it was)

- **DONE (merged `39301da`, 2026-12-10)** was TODO 0m (listed as a second "0g" by mistake): (2026-12-10; branch `fix/gatt-late-callback`, not pushed or merged) **A late GATT callback can't complete the next op.** A queued op given up after 8 s could get its callback later and complete the next op on the same characteristic with the wrong status; now ignored (`LateGattCallbacks`, JVM test `LateGattCallbacksTest`). Same fix for upstream PR #289 on `rb/fix/android-gatt-write-queue`. Acceptance: settings writes, pings and commands still complete at connect; no `Late … callback … ignored` line in normal use.
- **DONE (merged `dcb8ec8`, 2026-12-10; on-phone check still welcome)** was TODO 0c: (owner 2026-12-10: auto-clear; branch `fix/clear-error-on-headless-reconnect`, not merged) If the app is on screen showing an Error and the headless session then reconnects, the app now rejoins that link by itself (`DashKitLinkService.headlessConnects` → `ConnectionViewModel.resumeAfterHeadless`, decision in `HeadlessResume`, JVM test `HeadlessResumeTest`); the screen clears once the app's own data flows, and the Error comes back if that connect fails. Unlike Retry it does not stop the service, so the headless link stays until the app is connected (make before break). Also when the headless session already held the link as the app gave up (`DashKitLinkService.headlessLinkUp()`, found by /code-review). One try per headless connect (`headlessResumeTried`), so a failing join cannot loop. In the background nothing happens; the next foreground reconnects, and now also without stopping a headless session that holds the link (pre-existing break-before-make there, fixed in the same branch). On the phone: make the app give up (DashKit off or out of range with the app open), then bring the DashKit back: the Error should clear within seconds of the notification showing Connected.
- **DONE (verified 2026-12-09 by the Dispatcher)** was TODO 0: (raised 2026-12-07 16:12Z; **DONE 2026-12-09**, verified by the Dispatcher over PocketPilot: after the Samsung auto restart at 03:16 local, `DashKitLinkService` was running in the foreground from 03:57 without the app being opened) ~~Verify boot autostart after the next 03:00 auto restart~~ (≈2026-12-08 10:00Z). Acceptance: after the first unlock, the "DashKit" notification is showing and `dumpsys activity services com.softwiredtech.dashpilot.debug` lists `DashKitLinkService` as foreground (`connectedDevice`), without the app having been opened. If not: check `exit-info`, Bluetooth state and the bond, then decide on the on-hold decision log (next item).
- **DONE (merged `2728fbd`)** was TODO 0k: (2026-12-07, cold open on 6974d76 + firmware 9e38e62) Connected → filter is now **0.81 s** (it was 2.88 s). From `Connected`: MTU +181 ms (the GATT cache is kept), role +691, filter +811, compact +1,081.
   - **The 30 ms floor:** per `dumpsys bluetooth_manager`, Android sends its HIGH request (timeout 5 s) 3–5 times per connect, but every update lands at 30.00 ms. This Samsung/Qualcomm stack (BTFW HAMILTON_C) clamps HIGH at 30 ms on its own, with or without classic Bluetooth (confirmed by the A/B below). Treat 30 ms as the floor on this phone; no interval lever remains, so further gains must come from fewer ATT round trips.
   - **This step** (branch `perf/setup-no-rsp`, needs dashkit-firmware `perf/control-write-no-rsp`): the role and compact writes go **without a response** (`writeCommand(noResponse = true)` falls back to a normal write if the characteristic doesn't offer it, so older firmware is unaffected), saving about one round trip each. The firmware change only adds a property flag, so no handle moves; it changes the build id, so the app rediscovers once and picks up the new property.
   - **Next options if needed:** one combined setup write (role + compact + filter), or the DashKit applying a stored per-bond filter and role at subscribe.
   - **Acceptance:** Connected → filter ≤≈0.65 s, with role and compact lines still present (`claimed=1 compact=1`).
   - **A/B with the car's classic Bluetooth disconnected** (owner, same builds 6974d76 + 9e38e62): Connected → filter **0.45 s**, against 0.81 s with it connected. From `Connected`: MTU +210 ms, role +389, filter +451, compact +672, first ping +719. No `Interval` line appeared, so the link most likely still ran at 30 ms. Confirmed via `dumpsys bluetooth_manager`: the car's HFP was gone (15:03:48), and the DashKit connect at 15:04:07.714 still ran at 30.00 ms, with each of its update events at 30.00 ms. So the 30 ms is the stack's own clamp. The car is only ever connected for calls (owner), and an idle HFP link uses almost no airtime, so the 0.81 vs 0.45 s on the same build is best read as run-to-run variance, not a classic-Bluetooth effect (one sample each). Fewer round trips is the only lever left.
- **DONE (result of `2728fbd` + firmware `ddf5943`)** was TODO 0l: (2026-12-07, **result**) Cold open after a force-stop on APK 2728fbd + firmware ddf5943, with the car's Bluetooth connected as always (calls only, HFP; the owner never uses it for media audio). From `Connected`: encryption +149 ms, MTU +181, role +359, **filter +393** (the stream starts), compact +632, first ping +660. That's 0.39 s from Connected to filter, against 2.88 s this morning. The time from the force-stop disconnect to Connected was 0.95 s, including the owner's tap. Held back confirmed ≈0 later (DashKit uptime 420 s): iPhone 2,666 sent and the Android 1,743 sent (mostly on the background filter), with 0 held back, failed or lost, at 30 ms and msys 72/72. The high held-back counts in the first minute after boot were start-up churn. Still open, minor: why compact lands ≈0.24–0.9 s after the filter (a no-rsp write; harmless).
- **DONE (merged `6974d76`)** was TODO 0j: (2026-12-07 ≈14:46 MST, from the Android Bluetooth stack's own timeline via `dumpsys bluetooth_manager`, read with the owner) Branch `perf/gatt-cache-keep`, paired with dashkit-firmware `perf/gatt-build-id`.
   - **What the timeline showed:**
     - A waiting headless autoConnect client and the app's direct connect raced. The first link failed with reason 62, which cost ≈1 s.
     - After the link came up, the per-connect GATT cache refresh made the stack run a **full service discovery at ATT MTU 23 (≈2.3 s)** before the app's MTU request.
     - There was no bond state change (no BONDING blip).
   - **Changes:**
     - The app no longer clears the cache on every connect (`DashKitBleManager` "GATT cache check"). The order is now: MTU first, discovery from the cache, then a read of the DashKit's build id (firmware CADA0400/0401: the first 8 bytes of the image's ELF SHA-256, a new service placed last so no existing handle moves) before any other GATT op.
     - If the build id matches the one stored in prefs `dashkit_ble/gatt_build_id`, the cache is kept. If it differs, is missing or can't be read (2 s timeout), the app clears the cache, rediscovers, then reads and stores the new id.
     - Firmware without a build id gets cleared every time, as before.
     - `DashKitLinkService.start` releases a headless session at once if it has no link, so it doesn't race the app; a connected one still stays until the app is connected.
   - **Acceptance:**
     - In `dumpsys bluetooth_manager` on a cold open, there's one clientConnect, no "Start LE Service Discovery" with a refresh, and "Configuring ATT mtu" right after the connection.
     - In the DashKit serial log, `Connected` → filter write ≤≈0.6 s.
     - After flashing a new firmware build, the first connect rediscovers once and the next ones don't.
   - **Also seen:** com.life360.android.safetymapd (Life360/Tile) briefly connected to DashKit fc:0b (≈20 ms) and probed another device. It's a third-party app poking at bonded BLE devices and uses a connection slot for a moment. A firmware option is to drop centrals that never encrypt within a short window (the existing conn check already drops links that never encrypt).
- **DONE (merged `e94cb8f`)** was TODO 0i: (2026-12-07, from the owner's cold-open serial log) Branch `perf/data-path-first`. After the app's discovery, the CAN CCCD, role, filter and compact writes queued behind the other listeners' setup: firmware version read, OTA, Tesla status subscribe. The role came ≈450 ms after the first ping. These four are now `urgent` in `DashKitBleManager`'s op queue: they go ahead of queued non-urgent ops, in their own order. Pairs with dashkit-firmware `perf/no-slowdown-on-subscribe` (no 30 ms interval during discovery). Acceptance: in the serial log, `read_only=… claimed=1` and the filter write come within ≈150 ms of the first keepalive. The 14-entry filter written ≈3.6 s later in that log is the background filter, sent when the app left the screen (the owner switched to the serial log).
- **DONE (merged `9397ae5`)** was TODO 0h: (2026-12-07, owner screen recording 14:20, "Can't it go faster?") Branch `perf/android-warm-handoff`. Opening the app while the headless session held the DashKit showed "Connecting to DashKit…" for ≈3 s and the first values ≈4–5 s after the tap (odometer last). Cause: `DashKitLinkService.start` released the headless session first, so the link dropped and the app waited for the DashKit to advertise again, reconnect, clear the GATT cache (+600 ms), redo MTU and discovery. Change (make before break): the headless session now stays until the app's session reports Connected (`DashKitLinkService.appSessionConnected`, called from `ConnectionViewModel`); both are GATT clients of the app on one BLE link, so the app's `connectGatt` to the bonded DashKit completes at once, and `DashKitBleManager` skips the cache refresh and pause when the link was already up (`linkAlreadyUp`). Expected: connected well under 1 s after the app opens; the first values then depend on how often the car sends each id (odometer is a slow message). Acceptance: with the DashKit connected in the background, open the app: "DashKit connected" within ≈1 s, and no `Disconnected`/`Connected` pair for the Android's handle in the serial log. **Cold start (owner: the recording was after a force-stop, so no headless session existed; the warm handoff does not apply there):** the fixed pause after the GATT cache refresh is cut from 600 to 150 ms (`DISCOVERY_PAUSE_MS`; the refresh itself stays, since a firmware update can move handles under the same UUIDs), and the firmware now asks a bonded phone to encrypt at connect (dashkit-firmware `perf/encrypt-on-connect`). For an exact breakdown, read the DashKit serial log timestamps of one cold open: `Connected` → `Encryption change` → `MTU updated` → `Notifications enabled` → `read_only=` → first `Stream` traffic. Not done: showing the last known values while connecting. **Reverse direction too (dispatcher review):** when the app closes, `ConnectionViewModel.onCleared` hands its data source and BLE manager to `DashKitLinkService.handOff(ctx) { close }`; they are closed only once the headless session is Connected (`headlessConnected`), after 15 s at most, or at once if the service cannot start; `waitForDashKit` also notes a live link (`noteLinkState`) and skips the cache refresh. **Rule, both ways: make before break, release = close only** (`DashKitBleManager.disconnect` = `gatt.close()`, no CCCD disable / 0x4F / filter / compact write; comment there and in `DashKitLinkService`). One BLE link = one DashKit connection: the DashKit sends each notify once and Android delivers it to every subscribed client of the app; the side taking over writes its own CCCD, role, compact and filter after it connects (app: full filter; headless: background filter), and the released side writes nothing, so the last writer is always the new owner.
- **DONE (merged `318e613`)** was TODO 0g: (2026-12-07, owner: "decrease the Android connect time, iPhone connects almost immediately") Branch `perf/android-fast-connect`. Seen on the car: after a DashKit reboot the iPhone was back at once, while the Android took ≈35 s (11:47:35 drop → 11:48:10 connected). Cause: every Android reconnect started with a name-filtered scan (BALANCED in the background, up to 15 s per attempt, 2 s between attempts) before connecting, and the 3rd failure fell back to `autoConnect = true`, which Android runs at a low duty cycle. iOS reconnects straight to the bonded peripheral. Change: `connectOrScan()` connects straight to the bonded DashKit's address on the first attempt of each cycle (app start without a startup scan hit, retry, unexpected drop); later attempts and unbonded devices scan as before, and scans are always `LOW_LATENCY`. Left as is: the 600 ms pause after the GATT cache refresh, and the firmware's 160–250 ms advertising (faster advertising would cost the streaming phone radio time). Acceptance: after a DashKit reboot or walking back into range with the app in the background, the Android's `Connected (… peer ..:XX:YY …)` line comes within ≈5 s of the iPhone's.
- **DONE (`91a9d62`, on daily)** was TODO 0e: (2026-12-07 ≈18:35Z, owner decision relayed by the dispatcher: "While connected keep both on fast mode so there's no slow downs") `DashKitBleManager` no longer asks for `LOW_POWER` in the background: `requestFastLink()` asks for `HIGH` on connect, 5 s later, and on every foreground/background change (local commit on `comma-via-dashkit`, not pushed). Pairs with dashkit-firmware `feat/two-phone-stream` (per-device coalescing + re-requesting 15–30 ms when a central settles outside it). Acceptance: the DashKit minute line shows both handles at ≤30 ms interval with ≈0 lost / held back over ≥15 min, with the Android in the background. Costs some battery while off screen.
- **DONE (superseded: the Android keeps its claim, `7c307c2`)** was TODO 0d: (raised ≈2026-12-07 16:40Z, **superseded** ≈17:20Z) The background yield (`d05f165`) is reverted by `fix/android-keep-claim`: the owner wants the Android in control at all times, and the iPhone as display only. **Owner action:** in the iPhone app turn "DashKit controls the car" off, so it connects read-only. Firmware side (msys reserve, fair order, sizing): dashkit-firmware HANDOFF TODO 0. Acceptance: DashKit serial log shows the Android handle `read_only=0 claimed=1` also with the app in the background, the iPhone `read_only=1 claimed=0`.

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

## DashPilot Bot work log

Work on fork `ehoeve786/dashpilot` by **DashPilot Bot** (this agent; pushes from the workspace box). Included only when git shows the trailer `Co-authored-by: ehoeve786 <ehoeve786@users.noreply.github.com>` (author is `ehoeve786` or `Cursor Agent`). Times are **Vancouver time** (UTC−7 as on this box). SHAs are the ones on `comma-via-dashkit`, unless noted.

**Not this bot:** commits by Claude (`noreply@anthropic.com`), including later boot-autostart fixes, HANDOFF.md itself (until this section), and the Dec 4–7 background/HA/charging work; GitHub "Merge pull request" commits that only landed someone else's branch.

### Commits (newest first)

#### 2026-12-06
- **7:42** `c9b0633` on `ccr-42a70bfe-3hkk7o`, merged to daily as `96b7d49` — Android boot autostart: `BootReceiver`, sticky `DashKitLinkService`, headless `DashKitBackgroundSession`, README / AGENTS notes.

#### 2026-12-01
- **10:17** `89a7eb4` on daily (`ccbbee0` merge) — AGENTS.md: do not add the file to branches heading open upstream PRs.
- **10:12** `8d53d99` on daily (`086ca47` merge) — CI: harden Android builds against Maven 429s. (An equivalent pair `ff5864f` / `218fa70` exists on another line of history; it is not an ancestor of current daily.)
- **10:04–10:08** `a6068d4`, then `91f075d` (wording: all fork branches except `main`), then `aa6d0d8` — add `AGENTS.md` on daily / ccr.
- **~10:08** Same "Add AGENTS.md" cherry-picks on other fork branches (not `main`): e.g. `9c89301` (`ccr-1f62ccb4-lrrg33`), `c20d6bd`, `1fe63d3`, `bf434ce`, `a4a4648`, `7c717f4`, `9d46e95`, `efd675c`. Also briefly on `dashkit-control-device` (`0a0915f`) and `fix/android-gatt-write-queue` (`a3b9009`); those two commits are **not** in the current tips of those branches (they were force-pushed off so open upstream PRs #297 / #289 would stay clean). Exact force-push time is **unverified** from git (no remote reflog here); session record says the same day, after the wording change.
- **8:44** `70f07a1` on daily (`6e989a8` merge, owner-approved) — sport: center the detailed POWER bar between the kW and torque ink.
- **8:08** `d24ce45` — sport: keep the traffic-light distance off the dial ring.
- **8:02** `2a0b59f` — sport: enlarge the stop-line distance under the signs.
- **7:54** `978536e` — sport: align the pack CELLS min and max digits.
- **7:48** `de9d1d7` — sport: space the pack rows and clear the power needle.
- **7:38** `3eabc23` — sport: bring drive and charge type up to the parked scale.
- **7:28** `0a7d41a` — sport: align the drive signs and widen the left column.
- **7:16** `212738a` — sport: clear typres labels from the car and frame it.
- **7:06** `3f742d3` — sport: enlarge parked type and the drive car.
- **5:43** `4505a60` — sport: keep badge pills the same height.

#### 2026-11-30 (Sport layout and badge / cruise; all landed on daily)
- **22:05** `9eb32fc` — center the badge on the painted digits.
- **21:52** `849f6a3` — center the drive badge between 100 and the speed.
- **21:46** `c1fa555` — hide the set speed when lateral is on.
- **21:42** `24bba46` — align the dial and parked readout with the panels.
- **20:53** `a9c9856` — fill the drive panels and tuck the speed sign.
- **20:46** `5055d97` — tighten the drive panel gap around the dial.
- **20:39** `2f7a87d` — center the drive dial and even the side panels.
- **20:23** `e3723da` / `71e8837` — center the charge arc and even the side columns (plus comment fix).
- **20:22** `e9e672b` — comma personality replaces stock TACC.
- **19:08** `f1a6e04` — engage stock TACC from `DI_cruiseState`, not `ACC_ON`.
- **17:42** `ebee0bc` — show the comma personality when cruise is on with MADS.
- **17:34** `5e7bfcf` — keep the drive badge hidden unless cruise is controlling.
- **17:05** `e7692c9` — treat a live `0x7F0` stream as a connected comma.
- **16:52** `dd57791` — split the drive badge into TACC, personality, lateral, and Autopilot.
- **16:43** `44f8b61` — badge shows CHILL, EXPERIMENTAL, or ASSIST.
- **16:35** `dc111a3` — show ASSIST only while TACC or Autosteer is engaged.
- **16:34** `a2fa55e` — enlarge the parked ring and its readout.
- **16:02** `35b25f1` — add a bottom strip to the parked screen.
- **15:33** `67d144f` — fill the drive and parked centre gaps.
- **15:28** `0255f76` — show 0% engaged when the trip was never on openpilot.
- **15:00** `a38c02d` — size each centre arc to its own screen.
- **14:11** `32c6144` / **13:58** `6eb8268` — grow / enlarge the shared centre arc.
- **13:13** `c3a9cd7` — line up the drive, parked and charging arcs.

### Other work (no commits in this repo)

- **2026-12-07** — Read-only review of fork/upstream PRs, CI, and this `HANDOFF.md` (no pushes).
- **2026-12-06** — Read-only investigation of Android start/boot entry points (before the boot-autostart implementation above).
- **2026-12-03** — Read-only Home Assistant security assessment (gestures, token placement). Written to `/workspace/dashpilot-ha-security-assessment.md` on the box; **not committed** to the repo.
