# AGENTS.md

Onboarding for work on the **ehoeve786/dashpilot** fork. Do not treat this as guidance for upstream `softwiredtech/dashpilot`.

Lives on all fork branches except main and branches heading open upstream PRs. The fork's `main` only syncs with upstream `main`; do not commit this file there.

## Purpose

[DashPilot](https://github.com/softwiredtech/dashpilot) is the companion app for [DashKit](https://github.com/softwiredtech/dashkit-firmware), an open-source Tesla controller. DashKit streams live car data over BLE; the app turns it into a dashboard (speed, gear, cruise, battery, climate, tyres, and more) and can send some car controls.

This fork keeps **comma / openpilot** support on `comma-via-dashkit`. Upstream `main` removed that path (it survives only on the unmaintained `comma-data-source` branch). Here, DashKit relays comma 3X `0x7F0` / `COMMA_status` frames, and `DASHKIT_status` bit 2 (`DASHKIT_comma`) says whether a comma is there: the firmware clears it 2 s after the comma's last status, and the app also treats a `DASHKIT_status` older than 2.5 s as no comma. Needs firmware with `dashkit_status.c`; older firmware shows no comma.

The owner's setup: a **comma C3X** running **IQ.Pilot** and **dashkitd**, and a **Samsung S23 Ultra** running **PocketPilot**. The app in this repo is still named DashPilot (`com.softwiredtech.dashpilot`). Badge names follow iqpilot: Chill / Experimental replace stock TACC when a comma is present (see `teslaAssistLabel` in `bridge/car/cars/tesla.h`, mirrored in `dash-apps/web-sport/index.html`).

Supported cars (upstream README): Model 3 / Y (2019–2024) and Model Y Juniper (2025+).

## Branches and sync (fork only)

Work only on **ehoeve786/dashpilot**. Never push, open a PR, or rerun workflows on **softwiredtech/dashpilot**. Never force-push.

- **`main`** — the fork default. It is meant to **mirror upstream `main` only**. Do not land feature commits or this file here; they would diverge the sync. Other branches merge *from* an already-synced fork `main` when they need upstream.
- **`ccr-42a70bfe-3hkk7o`** — former Sport UI branch, **retired 2026-12-11 (owner)**: do not commit to it or merge it. It is kept on GitHub (fully merged into daily) until the owner deletes it. Sport work now goes on `fix/…` or `feat/…` branches from daily, with a PR into daily.
- **`feat/…`, `fix/…`, `perf/…`** — non-Sport work (kebab-case, with the platform when single-platform, e.g. `fix/android-gatt-write-queue`), merged into daily with owner approval. Pick the final name before the first push: sessions cannot delete GitHub branches.
- **`comma-via-dashkit`** — daily branch. Merge reviewed ccr tips into this branch on the fork only, when the owner approves, with a short merge message. This is also the branch that triggers **Build Android App** on push.

Do not merge ccr into daily unless the owner explicitly approved that merge.

## Repository Structure

Every path below exists in the tree (generated and vendored build outputs, `node_modules`, `.git`, IDE caches, and density-specific launcher assets are omitted). Synced dash-app copies under Android `assets/` and iOS preview imagesets are produced by the `scripts/` helpers at build time and are gitignored.

```
.
├── AGENTS.md                          # this file (all fork branches except main and branches heading open upstream PRs)
├── README.md                          # project overview, data sources, how to build
├── LICENSE                            # MIT, Softwired Technologies Ltd.
├── banner.jpg                         # README hero
├── .gitignore
├── .gitattributes                     # *.sh uses LF
│
├── .github/
│   └── workflows/
│       ├── android-build.yml          # Build Android App: push to main, comma-via-dashkit or test/**, and PRs; build + unit tests, then emulator-tests (API 34 x86_64, not blocking yet); Gradle cache is writable Emulator: API 34 x86_64, 4 GB RAM (`ram-size`), 576 MB heap.
│       ├── ios-build.yml              # Build iOS App: push to main and PRs from forks only (not daily or work branches); a newer push cancels a waiting build
│       └── swift-check.yml            # Swift syntax check (since 2026-12-10): same triggers as android-build; `swiftc -parse` over dashpilot-ios/**/*.swift in the swift:6.4.3-noble container, digest-pinned (syntax only, no type check)
│
├── bridge/                            # shared C++ CAN → CarState, compiled into both apps
│   ├── README.md
│   ├── bridge_ios.cpp                 # iOS JNI/ObjC++ entry
│   ├── bridge_ios.h
│   ├── car/
│   │   ├── can_parsers.h
│   │   ├── can_subscriptions.h
│   │   ├── car_state.h
│   │   ├── car_state_fields.h           # X-macro table: every numeric CarState field once, in Android array order
│   │   ├── car_state_mapper.h
│   │   └── cars/tesla.h               # Tesla mapper, iqpilot badge, comma 0x7F0 / COMMA_status
│   ├── common/vehicle_decoder.h
│   ├── common/ble_packet.h              # DashKit BLE notification parser (both wire formats), used by both apps via VehicleDecoder::decodeBlePacket
│   └── dbc/                           # DBC parsing (from Cabana)
│       ├── dbc.cc
│       ├── dbc.h
│       ├── dbcfile.cc
│       └── dbcfile.h
│
├── dash-apps/                         # built-in dashboards (web and Rive)
│   ├── README.md                      # CarState / DashState keys, how to add a dash app
│   ├── manifest.schema.json
│   ├── contest/README.md
│   ├── rive/                          # Rive demo: dash_demo.riv, preview.jpg, dash-demo/ sources
│   ├── rive-felina/                   # felina.riv, manifest, preview, src/
│   ├── rive-halo/                     # Halo.riv, preview, README, license/font notices
│   ├── rive-monte-carlo/              # monte-carlo.riv, manifest, preview, src/
│   ├── rive-parabellum/               # parabellum.riv, manifest, preview, src/
│   ├── web-ambient/                   # index.html, manifest, preview, fonts/
│   ├── web-analog/                    # index.html, manifest, preview, scripts/, styles/
│   ├── web-compose/                   # composable widgets; core/, layouts/, styles/, widgets/
│   │   ├── README.md
│   │   ├── index.html
│   │   ├── manifest.json
│   │   ├── preview.jpg
│   │   ├── core/                      # demo, editor, host, i18n, layout, registry, runtime, signals
│   │   ├── layouts/default.js
│   │   ├── styles/
│   │   └── widgets/                   # bar, battery, lamp, power, radial, readout
│   │                                  # _generated.js / _generated.css from scripts/build-compose-widgets.js
│   ├── web-retro/                     # index.html, manifest, preview, fonts/
│   ├── web-sport/                     # Sport: almost all recent fork work is here
│   │   ├── index.html                 # parked, charge, and drive UI (1080u tall; 1u = 100vh/1080)
│   │   ├── car3d.js                   # Three.js Model Y over the tyres panel; SVG fallback
│   │   ├── manifest.json
│   │   ├── preview.jpg
│   │   ├── fonts/                     # Inter 400 / 600
│   │   ├── model/                     # model-y.glb, ATTRIBUTION.md
│   │   └── vendor/                    # three-bundle.js, three-LICENSE.txt
│   ├── web-vanilla/                   # index.html, manifest, preview, car-visualization, assets/, fonts/
│   └── web-vanilla-v2/                # index.html, README, GLB models, preview, fonts/
│
├── dashpilot-android/                 # Android app (Kotlin, Jetpack Compose)
│   ├── REDME.md                       # short, outdated wrapper notes (filename typo is upstream)
│   ├── build.gradle.kts
│   ├── settings.gradle.kts            # google(), then the Google Maven Central mirror, then mavenCentral()
│   ├── gradle.properties
│   ├── gradlew / gradlew.bat
│   ├── gradle/                        # libs.versions.toml, wrapper
│   ├── test_blitzer.py
│   ├── app/
│   │   ├── build.gradle.kts
│   │   ├── google-services.json
│   │   ├── proguard-rules.pro
│   │   └── src/
│   │       ├── main/
│   │       │   ├── AndroidManifest.xml
│   │       │   ├── assets/vehicles/tesla/   # DBC files and DashKit config JSON
│   │       │   ├── java/com/softwiredtech/dashpilot/
│   │       │   │   ├── MainActivity.kt
│   │       │   │   ├── api/           # firmware update, Blitzer (speed cameras)
│   │       │   │   ├── ble/           # DashKit OTA, Tesla BLE client / scanner, vehicle control
│   │       │   │   ├── datamodel/     # CarState, DashState, DashboardConfig, display settings
│   │       │   │   ├── datasource/    # DashKit, Demo, WebSocket sources; BLE manager
│   │       │   │   ├── js/CarStateBridge.kt
│   │       │   │   ├── navigation/
│   │       │   │   ├── ui/            # screens, WebDashView, RiveDashView, onboarding, theme
│   │       │   │   ├── util/
│   │       │   │   ├── vehicle/       # CAN decoder, vehicle profiles
│   │       │   │   └── viewmodel/     # ConnectionViewModel, SpeedCameraViewModel
│   │       │   └── res/               # strings (en, de, hu), themes, drawables, xml
│   │       ├── debug/                 # debug google-services and strings
│   │       ├── test/                  # unit tests (BLE, datasource, enrollment, …)
│   │       └── androidTest/           # emulator tests (CI emulator-tests job): replay/ (recorded drive → JNI decoder → Sport page, comma badge, CAN filter switch), service/BootStartTest, MainActivityLaunchTest; assets/replay/tacc_drive.csv
│   └── bridge/                        # Android JNI wrapper around ../../bridge
│       ├── CMakeLists.txt
│       ├── build.gradle.kts
│       ├── src/main/cpp/jni_bridge.cpp
│       ├── src/main/java/com/softwiredtech/dashpilot/jni/VehicleBridge.kt
│       └── tests/                     # tesla mapper and subscription tests
│
├── dashpilot-ios/                     # iOS app (SwiftUI)
│   ├── dashpilot.xcodeproj/           # project.pbxproj, shared dashpilot scheme
│   └── dashpilot/
│       ├── dashpilotApp.swift
│       ├── ContentView.swift
│       ├── Info.plist
│       ├── dashpilot-Bridging-Header.h
│       ├── Assets.xcassets/           # app icon, accent, preview_* imagesets
│       ├── BLE/                       # firmware version, OTA, vehicle control
│       ├── DataSource/                # DashKit, Demo, WebSocket sources; BLE manager
│       ├── JS/CarStateBridge.swift
│       ├── Models/                    # CarState, DashState, DashboardConfig, settings
│       ├── Navigation/
│       ├── Resources/vehicles/tesla/  # bus_1_tesla_vehicle.dbc, new_gen_juniper.dbc
│       ├── UI/                        # home, dash, settings, onboarding, WebDashView, RiveDashView
│       ├── Util/SemVer.swift
│       └── ViewModel/ConnectionViewModel.swift
│
└── scripts/
    ├── sync-to-android.sh             # copy dash-apps into Android assets / preview drawables
    ├── sync-to-ios.sh                 # copy dash-apps into the iOS bundle (Xcode build phase)
    ├── validate-manifests.js          # CI: check dash-app manifests against the schema
    └── build-compose-widgets.js       # assemble web-compose widgets into _generated.js / .css
```

Comma presence comes from DASHKIT_status bit 2 (`DASHKIT_comma`, firmware 3da7b6c+); the Sport drive badge shows CHILL/EXPERIMENTAL with a comma and TACC without (`teslaAssistLabel` in `bridge/car/cars/tesla.h`). Verified on the car 2026-12-09 (app 02c1d3a, firmware c0a16e0): it follows plug/unplug in under 1 s.

Sport starting points: `dash-apps/web-sport/index.html`, `dash-apps/web-sport/car3d.js`, `bridge/car/cars/tesla.h`. Other `web-*` and `rive-*` dashboards are upstream built-ins.

## Layouts (Sport)

Mode is `charging` when `chargeStatus === 3`, else `parked` when gear is P (or an invalid gear while nearly stopped), else `drive`.

- **Parked** — side panels, a centre battery ring and readout, tyres / 3D car, last trip and pack health, bottom strip `#pStrip` (128u). Shared type: **cap 30, row 34, val 52, small 30, xl 120u**. Do not shrink type below this scale.
- **Charge** — one charging view (power split, ring, session curve). Same cap; some charge figures stay slightly larger so they read from a distance (row 36, val 54, and a few still larger).
- **Detailed drive (Aa off)** — three left tiles (POWER, BATTERY, pack/tyres detail in the lower tile), centre dial, signs in `#driveMarks`, tyres / 3D car on the right. POWER tile is `y=0`. kW on the detailed tile is `packCurrent * packVoltage / 1000` (not `powerLevel`; that only fills the regen/drive bar). Left SVG starts at viewBox `0 0 440 880` and is widened by `fitDetailLeft()`.
- **Large drive (Aa on)** — bigger left tiles (`#leftBig`), larger dial numerals, one right panel. Default when no `localStorage.sportSize` is set and `min(innerWidth, innerHeight) < 500` (a phone-sized window, including 824×384). Tap the left column for its detail; tap again to return. `#sizeBtn` ("Aa") toggles and persists `sportSize`.

Speed-limit sign style follows `speedLimitSignType`: 0 round (Vienna), 1 US "SPEED LIMIT", **2 Canada "MAXIMUM"**.

## Major Sport changes on this fork

On `ccr-42a70bfe-3hkk7o` (**retired 2026-12-11 (owner)**), **not yet merged into daily** (newest first). As of 2026-12-11 nothing is unmerged (`git log origin/comma-via-dashkit..origin/ccr-42a70bfe-3hkk7o` is empty): the review fixes below are on daily, the reverted items stay off it.

- **Review fixes** — `car3d.js` starts `quality` at 0, so the first `setQuality(3)` really sets the high-density pixel ratio (up to 2×; it stayed at 1× before, as three.js already reported 1). ENGAGED % counts openpilot (`selfdriveActive`) while a comma is connected, else Tesla's TACC / Autosteer / FSD (`autosteerActive || adasOn`; `DAS_autopilotState` does not tell Autosteer and FSD apart). "Limited by" trusts `chargeStationLimited` only on a car that has raised it once (`localStorage.sportStationFlag`); otherwise it guesses Battery when the pack takes within 2 kW of `chargeLimit` or is above 80%, else Charger. A stored trip that ended while the page was closed (page loads not in drive, or its last save is over 10 min old) still becomes LAST TRIP, once the odometer is in: it ends at its last save (`lastOdo` / `lastNom`, saved every 30 s) when the car has not moved since, else with no time or average. An ended trip is cleared from storage so a reload does not record it twice. The parked ring no longer repeats the %/day rate (the bottom bar's DRAIN has it). The never-shown charging views (`data-v` 0 / 1, `Mode.view`) and `RoomEnvironment` were removed, and the "typres" typo was renamed (`tyresTextWidth`, `tyresLabelWidth`, `toSvgY`).
- **Reverted, not on daily** — trip ends at P with the driver door open (`f1c638e`) and the ODOMETER / SINCE PARK bottom bar (`37c6fe9`), reverted by `d3ae096` / `039156e` at the owner's request: Sport must work without a comma or the C3X, and an always-on phone will see every park.

- **Android boot autostart** — `BootReceiver`, a sticky `DashKitLinkService` and a headless `DashKitBackgroundSession` (details in Known issues, "Boot autostart and headless session"). Files: `AndroidManifest.xml`, `service/BootReceiver.kt`, `service/DashKitLinkService.kt`, `service/DashKitBackgroundSession.kt`, `DashKitBleManager.connectInBackground`, `ConnectionViewModel` (`onCleared`, `runStartupDiscovery`), `link_service_stop` strings, README "Start on boot". Not Sport; lands on ccr and daily together.

- **HANDOFF.md On-device tests (PocketPilot)** — numbered phone checks for what emulator CI cannot cover (real BLE, boot autostart after the Samsung 03:00 restart, two phones). Only when the owner is parked.
- **HANDOFF.md DashPilot Bot work log** — docs-only section listing this bot's verified fork commits and read-only reviews. `[skip ci]`.

Landed on `ccr-42a70bfe-3hkk7o` (retired 2026-12-11; history only) and merged into `comma-via-dashkit` (newest first; check `git log origin/comma-via-dashkit..origin/ccr-42a70bfe-3hkk7o` for what is still unmerged):

- **Cleanups** — the CELLS labels are `P.cellsMin` (upper row) / `P.cellsMax` (lower row); they were named the other way round. `NATIVE_KEYS` (the per-getter fallback when `getStateJson` is missing) now includes `leadLeftDist` / `leadRightDist`. The per-frame `S.stop` `y` write in `render()` was removed with the layout cache (it was always overwritten).
- **Parked record survives only if the car has not moved** — `sportPark` now stores `odo` (km). A stored record whose odometer differs by more than 0.5 km is replaced, so reopening the dash after a drive it never saw no longer reports the whole drive as parked drain (e.g. "−36% · ≈36%/day"). Records saved before this change (no `odo`) are dropped on load; an odometer that arrives after the first frame is adopted then.
- **Imperial units** — with `isImperial` the app sends the odometer in miles and pack / coolant / cabin / outside temperatures in °F (`CarState.toImperial()`); speed, set speed and limit are in the display unit; rated range, tyre temperatures, lead and stop-line distances stay metric. Sport now keeps trip / park / last-trip records in km via `odoKm(c)` (the trip and odometer were converted to miles twice), takes the lead-car time gap from mph correctly (it read ~1.6× too long), shows the odometer as sent, and labels charge-screen pack temperatures °F with the cold-pack check done in °C (`toC`).
- **Layout only on change** — `render()` no longer calls `placeDriveMarks()` every frame. `relayout()` runs it only when its signature changes: the window size, the fonts, the `#root` / `#leftWrap` classes, the opacity of the stop sign, light or ALL-WAY plate, and the *shape* of the stop distance, kW, regen / drive / torque row and tyre labels (digits mapped to `0`; Inter digits are tabular in this page, so the same shape means the same width and ink). The badge's glyph-ink centring is cached the same way (`S.badgeKey`). `car3d.js` `fit()` skips `renderer.setSize()` when the canvas box has not moved. A detailed-drive `render()` went from about 2.8 ms to 0.1 ms in headless Chromium, and a speed-only change no longer redraws the 3D car (940 → 0 draw calls over 20 frames). This also fixed a 1-unit badge jitter between frames.
- **POWER bar** (`a1299ff`) — on the detailed tile, the regen/drive bar's vertical centre sits midway between the kW glyph ink and the torque / limit-row ink (same `glyphInk` method as the badge). The needle stays centred on the bar and must not hit either glyph. Large-view bar geometry was left as-is.
- **Stop / light distance** (`5cb95f5`, `03402c3`) — 52u number + 30u unit, 10u clear of the mark. The traffic-light distance stays off the dial ring (~6 CSS px to the ring).
- **Pack tile** (`315c6b5`, `071b3b5`) — looser pack rows; POWER needle cleared the kW value; CELLS min/max use tabular nums (`font-variant-numeric: tabular-nums`) and share a start-anchored column.
- **Type scale** (`1431d03`, `0e0e064`) — parked type enlarged; drive (and charge, up to the parked cap / val) brought up to that scale. `#pStrip` height 128u.
- **Top line and left column** (`721c04f`, `6f6fdb7`) — Power tile, stop sign, speed-limit sign, and 3D car roof share a top line. Left column widened to meet the stop / light mark, leaving the same gap the limit sign has to the tyres column. Tyre labels stay off the car; the drive car is framed (roof on the tyres wrap top) and was enlarged with the parked type work (`1431d03`).
- **Badge pills** (`582e324`, `2a7f87d`, `b25ff6c`) — one unscaled size for every label: **height 44u, font 22u, stroke 3u**, width fitted to **EXPERIMENTAL** (261 units once Inter is ready; fallback 260). Shorter labels keep that same box; the old `220/w` scale is gone. Vertically the pill is centred between the painted ink of the dial "100" and the speed digits, not their em boxes.
- **Badge precedence and SET** (`c5d8744` … `cefdc71`, `b49fae1`) — **AUTOPILOT** (`autosteerActive`) > comma **CHILL / EXPERIMENTAL** (`commaConnected` and cruise; `experimentalMode` picks the name) > **LATERAL** (`madsActive` without cruise) > stock **TACC** (cruise, no comma) > **hidden**. Cruise is the stalk (`adasOn` and not autosteer) or `selfdriveActive` with a real `vCruise` (1..254). The SET pill and dial marker show only when a badge is showing **and** it is not LATERAL; they stay off when the badge is hidden or LATERAL (a remembered set speed is not a cruise setting in those states).
- **Dial and panels** (`7e7fc6c`, `3da43a1`, `7fac8c4`, `e797639`) — centred dial, even side panels, filled drive panels, speed sign tucked, dial and parked readout aligned with the panels.

Earlier Sport work on the same daily line (parked/charge layouts, trip bar, DAS_carLog lead car, stop signs, large size for a mounted phone, etc.) is in the ccr / daily logs before the badge split.

## Conventions for agents

- **Error screen after a headless reconnect** (2026-12-10): `ConnectionViewModel` listens to `DashKitLinkService.headlessConnects` and, while it shows a DashKit Error on screen (`HeadlessResume.shouldResume`), rejoins the headless link without stopping the service (`reconnect(…, stopService = false)`), once per headless connect; also right away when the headless session already holds the link as the app gives up (`DashKitLinkService.headlessLinkUp()`). The foreground reconnect keeps a headless link too. Retry still stops the service.
- **Review on daily before upstream** (owner, 2026-12-15, replaces "review only for upstream"): anything headed upstream is first trimmed (comments to short one-liners), run through `/simplify` and `/code-review` **on the daily**, built and tested on the owner's phone/car, and only then ported unchanged to its upstream branch. Never simplify or review on the upstream branch alone (firmware #136 worked on the car, was simplified and reviewed on the way up, and the reviewed version was not driven). Daily-only work skips the review. The owner's OK is still needed for every push.

- **Keep AGENTS.md current.** Every commit that changes this repo must update `AGENTS.md` in the same commit so it stays current with the work, key files, features, issues, and conventions. Also keep `HANDOFF.md` current after every piece of work (owner's standing instruction): branch state, what is on the phone and how to check it, an ordered to-do with acceptance criteria, open questions waiting on the owner, build / test / CI steps. Write both so any agent (Claude, Codex, Grok) can pick up cold. On daily, `HANDOFF.md` also has a **DashPilot Bot work log** (this bot's verified commits and read-only reviews, newest first). This file lives on all fork branches except `main` and branches heading open upstream PRs.
- **Fork only.** No upstream pushes, PRs, or workflow reruns. No force-push. Do not push this file (or feature work) to `main`. Never touch a fork branch that is heading a clean open upstream PR (no commits, force-pushes, or AGENTS.md on those branches).
- **Branch deletes** (owner, 2026-12-11): delete a fork branch only once its work is merged into upstream `main`; merged into daily is not enough. Every delete needs the owner's OK (run it with Termux `gh` on the phone; the proxy blocks it here).
- **Branch flow.** Since 2026-12-11 (owner) Sport UI work goes on a `fix/…` or `feat/…` branch from `origin/comma-via-dashkit`, opened as a PR into daily; `ccr-42a70bfe-3hkk7o` is retired. Merge into `comma-via-dashkit` only with an explicit owner approval. If the merge conflicts, stop and report. Do not merge daily into other branches just to carry this file; add or update `AGENTS.md` as its own commit on a branch when the owner asks, except on `main` and on branches heading open upstream PRs.
- **PRs into daily** for Sport work too (since 2026-12-11); the old "no PRs, push to the Sport branch" rule ended with `ccr-42a70bfe-3hkk7o`.
- **Renders.** Review at **824×384 CSS px, devicePixelRatio 2.8125**, Demo data source, **Canadian MAXIMUM** sign (`speedLimitSignType: 2`). For a detailed-drive shot, set `localStorage.sportSize = 'detail'` *before* load (`View.large` otherwise defaults on at this viewport). Show a nonzero `wheelTorque` when the POWER torque row matters; set `packVoltage` / `packCurrent` so the rounded kW text is the value you want to judge. Review the render before merging to daily.
- **Android builds.** Push to `comma-via-dashkit` (or `main`) triggers **Build Android App**. Wait for it after an approved daily merge. Report the merge sha, run URL, artifact URL, size, and expiry (America/Edmonton). **Always send the owner the APK file itself** after every green Android build (owner's standing instruction, 2026-12-07): download the CI artifact `dashpilot-debug-<sha>` (`gh api repos/ehoeve786/dashpilot/actions/artifacts/<id>/zip`), unzip, and send `app-debug.apk` renamed `DashPilot-daily-<shortsha>.apk`, plus the run and artifact links. The artifact zip is served from an Azure host (`productionresultsNN.blob.core.windows.net`); if the proxy blocks it, name the host so the owner can allow it in the environment settings. The workflow writes the Gradle dependency cache on daily (`cache-read-only: false`; the action would otherwise only write on the default branch, which is the `main` mirror). `settings.gradle.kts` tries Google's Maven Central mirror (`https://maven-central.storage-download.googleapis.com/maven2/`) before `mavenCentral()`, and `gradle.properties` sets 60s HTTP timeouts and 5 resolve attempts with a 2s initial backoff. Rerun **once** only if a transient failure still gets through.
- **Commits.** Short messages, usually `sport: …`.
- **Standing layout rules.** Keep the 721c04f top line. Do not shrink type below the parked scale. Prefer glyph ink (`actualBoundingBoxAscent` / `Descent` via a 100px Inter canvas, same as the badge) over em boxes when centering.

## How to code here (step by step)

Follow these steps in order. Each one fixes a mistake an agent has actually made on this fork. If a step does not apply, skip it, but do not reorder them. Every command below has been run and seen to work in a cloud session.

### 1. Before you change anything

1. Read this whole file once. Then read the code you will change; do not edit from memory or from a summary.
2. Pick the branch from this table. If the task fits none of them, ask the owner.

   | Change | Branch | Merge into daily |
   |---|---|---|
   | Sport page, Android, iOS, bridge, or a mix | new `feat/…`, `fix/…` or `perf/…` from `origin/comma-via-dashkit`, PR into daily | only when the owner says so |
   | (retired 2026-12-11) `ccr-42a70bfe-3hkk7o` | do not use | — |
   | Something meant for upstream | from a freshly synced `main`, no AGENTS.md, title like `[android] …` | never; the owner opens the PR |

3. Get the latest tip before you start: `git fetch origin <branch> && git checkout <branch> && git merge --ff-only FETCH_HEAD`. For a new branch: `git checkout -b fix/<name> origin/comma-via-dashkit`. Choose the final branch name now; a pushed branch cannot be deleted from a session.
4. Find every place the change touches with `grep -rn`, not a guess. A wrong match (for example a comment that mentions a signal name) is not a use of it: open the file and read the line.

### 2. Rules for every change

- Change only what the task needs. No drive-by refactors, renames or reformatting in the same commit.
- Edit the source, never a generated copy: `dash-apps/web-sport/…`, not `dashpilot-android/app/src/main/assets/web-sport/…` (gitignored, overwritten by `scripts/sync-to-android.sh`).
- When you replace text across a file, check what is left: replacements are case-sensitive (`typres` was fixed, `Typres` was missed). Run `grep -n -i '<old text>' <files>` afterwards and expect nothing.
- Comments say why, in plain sentences. Update a comment in the same edit when the code under it changes; a comment that contradicts the code is a bug (see `tesla.h` 0x286 note).
- Never transmit CAN frames or send car controls to test something. Read-only checks only.
- Keep the owner's personal details (name, email, VIN, location) out of code, commits, logs and requests.

### 3. Sport page (`dash-apps/web-sport/index.html`, `car3d.js`)

- Read car values with `num(c.key, fallback)`; a missing value is `undefined`, not 0.
- Write text with `setText(node, s)` (it skips unchanged text). Never use `innerHTML`.
- In `render()` and the `render*` functions it calls, write attributes with `setAttr(node, name, value)`: it compares with `getAttribute` first and skips an unchanged value (53 sites; a `render()` went from about 0.1 to 0.06 ms in headless Chromium, same DOM). The per-frame glide `draw()` and the layout functions still call `setAttribute` directly.
- `localStorage` only through `store(key, value)` / `stored(key)` (they catch errors). Records keep kilometres: use `odoKm(c)`, not `c.odometer`, which is in miles when `c.isImperial`.
- Anything positioned by `placeDriveMarks()`, `fitTyres()`, `placePowerBar()` or `fitDetailLeft()` must only be written there (see "Layout is cached").
- A new native value also goes into `NATIVE_KEYS` (the per-getter fallback) and `dash-apps/README.md`.
- Type sizes never go below the parked scale; move things instead of shrinking them.

### 4. Adding a car signal end to end

A new `CarState` value touches all of these; miss one and the value silently reads 0 on that path. Follow `a904da3` (`chargeStationLimited`) as the worked example.

1. DBC: the message and signal exist in the right file under `dashpilot-android/app/src/main/assets/vehicles/tesla/` (legacy Model Y has `_chassis`, `_vehicle`, `_party` per bus; iOS has only `bus_1_tesla_vehicle.dbc` and `new_gen_juniper.dbc`).
2. `bridge/car/car_state_fields.h`: one `X(name, default, iOS type, kind)` line at the END of `CAR_STATE_FIELDS_AFTER_VIN` (kind: `NUM` Float, `FLAG` Boolean, `COUNT` app-internal Int, `RGB` colour). Its array index is its position: never insert in the middle; bump `DRIVE_COUNT` in `car_state.h`. Then run `python3 scripts/gen_car_state.py`: it writes the Kotlin and Swift lists between `BEGIN/END GENERATED car_state_fields` markers (`CarState.kt` fields and `FIELD_COUNT`, `CanFrameDecoder.arrayToCarState`, `DashValues.kt`, the `CarStateBridge.kt` JS getters; `CarState.swift` fields, bridge copy and Codable decode, `DashValues.swift`, `JS/CarStateBridge.swift` JSON). The C++ struct, `toArray()` and iOS `BridgeCarState` come from the same table through the X-macro. Android CI fails if the generated lists are stale (`--check`). `NUM`/`FLAG` fields go to the dash values and the JS API (`getX()` / `isX()`); `COUNT` and `RGB` don't (the colour's dash value is hand-written).
3. `bridge/car/cars/tesla.h`: set it in each mapper that has the signal (legacy and Juniper), with the bus number from the DBC. If the message is new, add it to `bridge/car/can_subscriptions.h` and update the counts in `dashpilot-android/bridge/tests/can_subscriptions_test.cpp`.
4. Anything special by hand, outside the markers: unit conversion in `toImperial()` (both apps), demo values.
5. (iOS needs nothing else: step 2 covers it.)
6. Tests in `dashpilot-android/bridge/tests/` (mapper and subscription tests), then the page (`NATIVE_KEYS`, README).

### 5. Android app

- User-visible text goes in `res/values/strings.xml` **and** `values-de` and `values-hu`. Escape apostrophes as `\'`; an unescaped one failed the daily build.
- New Kotlin logic that can be plain (no Android types) should be: then it can be unit-tested on the JVM (see `SportRecordsTracker`). Keep `org.json` and `android.*` out of that part.
- Secrets (webhook URLs, tokens) are never logged, never shown after saving, and stored only sealed (see `HomeAssistantWebhooks`).
- CI runs `./gradlew assembleDebug testDebugUnitTest`, then the `emulator-tests` job (`connectedEmulatorAndroidTest` on an API 34 emulator; build type `emulator` = debug unminified, because a test APK can't link against the R8-minified debug build, via `scripts/ci-emulator-tests.sh`). That job is `continue-on-error` for now, so check its result yourself. No lint. Real Bluetooth is not covered: HANDOFF.md "On-device tests (PocketPilot)".
- Instrumented tests can't run in a cloud session (no KVM). Compile them with `./gradlew assembleEmulatorAndroidTest` and check page-side assertions with Playwright (step 6); the emulator run is in CI.

### 6. Test before you commit

Run every check that applies and read the output; "it compiled" is not a test.

- **Sport page, headless.** Serve `dash-apps/web-sport/` with a small Node HTTP server, open it in Playwright (`require('playwright')`, `chromium.launch()`) at 824×384, then drive it with `page.evaluate(() => receiveMessage({...}))`. A real frame needs `fullPackEnergy` and `nominalEnergyRemaining` > 0. Collect `pageerror` events and expect none. Test data must be physical: an odometer moving faster than 300 km/h is treated as another car and resets the trip. To test the Android path, define `window.NativeCarState = { getStateJson: () => JSON.stringify(state) }` in `addInitScript` and call `window.onCarStateUpdate()`.
- **Bridge (C++).** `cmake -S dashpilot-android/bridge -B <scratch>/bridge-build -DCMAKE_CXX_FLAGS="-include cstdint"`, then `cmake --build <scratch>/bridge-build -j8` and `ctest --test-dir <scratch>/bridge-build`. The `-include cstdint` works around upstream `bridge/dbc/dbc.h` missing `#include <cstdint>` on newer GCC; do not "fix" the upstream header on a fork branch. Expect 7/7 passed.
- **Plain Kotlin logic.** There is no Android SDK in a cloud session. Copy the class (without its Android wrapper) and its test into a scratch Gradle project with `kotlin("jvm") version "2.1.21"` and `junit:junit:4.13.2`, and list `maven("https://maven-central.storage-download.googleapis.com/maven2/")` first in both repository blocks (Maven Central rate-limits with 429). Run `gradle -q test` and read `build/test-results/test/*.xml`. Then add the same test under `dashpilot-android/app/src/test/` so it lives with the code.
- **Android build.** Only CI builds the APK (step 8).

### 7. Commit

1. Update this file in the same commit (what changed, where, and any new gotcha).
2. `git status --short` and `git diff --stat`: only the files you meant to change.
3. Message: a short title (`sport: …` for the page, `[android] …`, `bridge: …`), a blank line, why in a few lines, then the session trailer the harness gives you. No model names in commits, code or PRs.
4. `git push -u origin <branch>`. Never force-push. If the push is rejected, `git fetch origin <branch> && git merge --no-edit FETCH_HEAD` and push again.

### 8. Merge to daily and build (only with the owner's go-ahead)

1. `git checkout comma-via-dashkit && git merge --ff-only origin/comma-via-dashkit`, then `git merge --no-ff -m "Merge <short description>" <branch>`. On a conflict, stop and report; do not guess.
2. Check AGENTS.md after the merge: sentences like "this branch still has …" may now be wrong on daily.
3. Push. Find the run: `gh api "repos/ehoeve786/dashpilot/actions/runs?branch=comma-via-dashkit&per_page=1"`. Wait for it with a background loop on `.status`, not repeated manual checks.
4. If it fails, read the log, fix forward on the same branch, merge again. Rerun only once, and only for a network failure.
5. For a docs-only commit to daily, put `[skip ci]` in the title so it does not start a build.

### 9. Report

- Say what you changed, what you tested and how, and what you could not test (nothing here runs on a phone or in the car).
- Give the merge sha, run URL, artifact URL, size and expiry (America/Edmonton) after a build, and send the APK file itself (see Conventions).
- If a test failed or a step was skipped, say so plainly.

HANDOFF.md TODO holds only open items; finished ones move to "Done, moved from TODO" with their merge commit (tidied 2026-12-09). Simplify groups 1-3: status table in HANDOFF.md "Simplify status"; open items are iOS (per-packet state copy, Sport records in the bridge, duplicates).

## Known issues and gotchas

- **Themed launcher icon** (2026-12-28): launchers use only the transparency of the `<monochrome>` layer, so it must not point at the opaque `ic_launcher_foreground` (blank tile in Nova). If the app icon changes, update `drawable/ic_launcher_monochrome.xml` too.
- The uniform 44u pills are **smaller than the old per-label scale** for short words: `220/w` used to enlarge AUTOPILOT and shrink EXPERIMENTAL.
- A phone-sized viewport defaults to **large drive**. Forgetting `sportSize=detail` will not show the detailed POWER / torque layout.
- Detailed kW is **amps × volts / 1000**, not `powerLevel`. A demo of `powerLevel: 11` still shows "1 kW" if pack current is ~3 A at 359 V.
- `getBoundingClientRect()` on the stop sign includes hidden ALL-WAY chrome, so the em box is loose; use ink or the octagon itself when measuring clearance.
- `window.View` in Sport is a script `const` and is not visible to `page.evaluate` as `window.View`.
- **Layout is cached.** Anything `placeDriveMarks()` (or `fitTyres`, `placePowerBar`, `fitDetailLeft`) positions must be written only there, never in `render()`, or it will stick at the per-frame value. If a new input moves that layout, add it to the signature in `relayout()`. Call `relayout(true)` after a mode, size or view change.
- **Clock uses the phone's zone.** The dash time and the parked start come from `localSeconds` (seconds since midnight on the phone's clock, from `secondsSinceLocalMidnight()` in `DashValues.kt`), not from the WebView's `new Date()`. `syncPhoneClock()` derives the offset from `localSeconds` and the epoch `currentTime`. The app sends both in `getStateJson()` and the `getLocalSeconds()` getter. Without `localSeconds` (an older app), the page falls back to the WebView's zone.
- **TACC needs a fresh stalk or lane keep.** `DI_cruiseState` (0x286, party bus, only while a comma is connected) is the stalk when fresh (within 2.5 s, `cruiseFresh()` / `CANParsers::fresh()`). Without it, TACC follows lane keeping: `DAS_status2.DAS_lssState` (0x389, chassis bus) LKA 2 or ELK 3. `DAS_accState` ACC_ON is "Autopilot ready" and never counts. Without the stalk frame there is no SET value: on the legacy Model Y `DAS_setSpeed` follows the car's speed, so it is shown only while a fresh stalk frame says cruise is engaged (Juniper uses `DI_state.DI_digitalSpeed`). The owner confirms `DAS_lssState` reliably tracks TACC without a comma. (The `tesla.h` comment that once called 0x286 a chassis-bus frame was corrected; it is the party bus.)
- **Charger power is held for 2 s.** `chargerPower` (CP_evseOutputDcVoltage x CP_evseOutputDcCurrent) flaps between a small value and 0 while the plug handshakes, before power flows. The charging screen shows the last positive reading for 2 s (`Charger` / `CHARGER_HOLD_MS` in `renderCharge`) so the DC FAST CHARGING / CHARGING pill, From charger, Limited by and the ring's "kW from the charger" line do not flip frame to frame. The energy integration and the chart keep the raw value.
- **Charge phase label** (2026-12-10): the Sport charging ring shows `rPhase` under the %, from `chargePhase(chargeLimitMode, chargeUserLimitMode)`: Starting (13), Battery Temperature Low (6), Charging (1, 7), Battery Almost Full (7 + user 3), Finishing (4); empty when not reported. Since 2026-12-11: "Limited by charger" once the Limited-by row has said Charger for 10 s (`PHASE_HOLD_MS`; same rule, ranks below Finishing and Starting), and Finishing stays at 99 % or more once mode 4 was seen in the session (`Sess.fin`; the car goes back to 7 / user 3 at 100 %). Values mapped by CANLens; the table is in `car_state_fields.h`.
- **"Limited by": station, then the battery's own current target.** Order on the Sport page (`renderCharge`): `chargeStationLimited` → Charger; else Cold battery when the battery sets the rate and it is cold, judged by the first source the car gives: `chargeLimitMode` (`BMS_chargeCurrentLimitMode`, 0x472) == 6, else `packTMin` more than 3 °C under `heatTargetT`, else the car heating the pack (`batteryHeatPower` ≥ 0.5 kW, iOS/Juniper only); else Battery when it sets the rate; else Charger. The mode went 6 → 7 the second the car's warning cleared (bricks 41–45 °C, `heatTargetT` 39.25 °C) while the heater was still ramping down at 2 kW, which is why heating is only the last resort. "Sets the rate" = pack current within max(3 A, 2%) of `chargeCurrentTarget` (`BMS_chargeInfo.BMS_voltageRegCurrentTarget`, 0x472, bus 1, fresh within 5 s). Without a target (iOS, Juniper, single DBC) it is the old rule: the stored station flag, else battery within 2 kW of `chargeLimit` or SoC ≥ 80. No SoC, power or fixed temperature cut-off decides Cold battery: a real cold-limited Supercharger session ("Battery Temperature Low") had the pack at 21–26 °C, `heatTargetT` (`BMS_thermalStatus` page 1 `BMS_activeHeatCellTargetT`, 0x312) at 42.5–43 °C, pack current on the target from 156 to 133 A, and `chargeLimit` (`BMS_chgPowerAvailable`) at 259 kW, so `chargeLimit` is not a live limit. `BMS_chargeCurrentLimitMode`: 6 while cold-limited (full map in `car_state_fields.h`). The sub-line says "Battery up to <target × pack V> kW · pack min–max → heat target". `chargeCurrentTarget`, `heatTargetT` and `chargeLimitMode` are legacy Model Y only (the single DBC's 0x312 layout is unmuxed and lacks them) and `heatTargetT` is converted to °F with the other temperatures. `chargeStationLimited` is 1 when the delivered DC current (`CP_dcChargeStatus`) is within max(2 A, 1.5%) of `CP_dcChargeLimits.CP_evseInstantDcCurrentLimit` (0x27D, fresh within 2.5 s); checked on a real station-limited session (184.0 to 184.2 A against 184.0 to 184.5 A). In that cold session 0x27D was one constant frame on every bus (instant limit 700.5 A), so the flag stayed 0.
- **Dial scale follows the unit.** The km/h dial runs 0 to 280 (labels every 20); mph runs 0 to 180 (`setDialUnits()` / `drawScale()` in `index.html`, chosen from `isImperial` each frame). The Model 3 Performance tops out at 261 km/h (162 mph); the Model Y Performance at 250 km/h (155 mph). The badge's "100" reference is `S.dial[5]`, which is 100 in both units.
- **Home Assistant on multi-finger taps.** The app, not the DashKit, detects taps: `TapGesture` in `bridge/car/cars/tesla.h` reads `UI_status2.UI_activeTouchPoints` (0x3DF, chassis bus 0 on the legacy Model Y and Juniper, about 2.5 Hz) and, when the count drops to 0 after peaking at 3-5, sets `gestureFingers` and bumps `gestureSeq` (CarState indices 101 / 102, `FIELD_COUNT` 103; the legacy subscription list is 42). Checked against real 3-finger taps in the Dec 2 logs (byte 3 = 03). Webhooks are set up in **Commands > Controls > Home Assistant** (`ui/HomeAssistantSection.kt`: add with name + URL, Send, Edit, Delete; the card shows only the name, or a red "No webhook URL saved") and each saved one appears as an action in **Commands > Multi-touch** for 3 to 5 fingers (`FINGER_COUNTS = 3..5`; a long enough 5-finger hold is also the DashKit's factory reset). Send, the hidden URL and 5 fingers are on daily (`61b5ed6`, `05d8227`, `eb1f219`); `ccr-42a70bfe-3hkk7o` still has Test, the masked URL and 3..4 (it never took daily back). A binding's id is `ha:<hook id>`; deleting a hook removes its bindings. The first build's single `home_assistant` binding (keys `url_N` / `label_N`) is migrated to a named hook in `loadAutomations`. A bound tap clears the DashKit slot, and `watchHomeAssistantTaps` (`api/HomeAssistantTaps.kt`; launched by `ConnectionViewModel` only for a DashKit data source, as on iOS, since 2026-12-10 after the upstream #302 review, and by the headless session) POSTs `{"source":"dashpilot","fingers":N}` once per new `gestureSeq` (1.5 s lockout, no retries, Toast result); Send sends `{"source":"dashpilot","test":true}`. `api/HomeAssistantWebhooks.kt` accepts only `https://<host>/api/webhook/<id>` (no user info, query or fragment, redirects not followed), stores it AES-GCM-sealed with an Android Keystore key in the `ha_webhooks` prefs file (excluded from backup and device transfer), never shows it after saving (editing asks for a new URL), and never logs it. iOS has the same feature: `bridge_ios.h` `BridgeCarState` carries `gestureFingers` / `gestureSeq` (copied in `bridge_ios.cpp`, read into `CarState.swift`), `Util/HomeAssistantWebhooks.swift` ports the rules, ids, masking and request body (the URL is a Keychain item, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, never synced or restored to another phone; names and ids in UserDefaults; redirects answered as an HTTP error), `UI/HomeAssistantSection.swift` is the Controls section, `MultiTouchSection.swift` offers the hooks on 3-5 fingers (`parseFingerActions` keeps an `ha:` binding while its hook exists), and `ConnectionViewModel.startStreaming` fires on a new `gestureSeq` for DashKit sessions only, with the result shown as a capsule over the app (`haMessage`, `dashpilotApp.swift`). Android string resources must escape apostrophes (`\'`): an unescaped one failed `mergeDebugResources` on daily once.
- **ENGAGED % without a comma** counts `adasOn` (TACC from `DAS_lssState`, plus Autosteer / FSD) and `autosteerActive`.
- **Background DashKit session (Android).** A DashKit session starts `service/DashKitLinkService` (foreground service, type `connectedDevice`, low-importance ongoing notification like a car app's: title "DashKit", text Connected / Connecting / Disconnected from the BLE link via `DashKitLinkService.setStatus`, called from the `connectionState` collector in `ConnectionViewModel.connect`), and sets `DashKitBleManager.keepAliveInBackground`, so pings and auto-reconnect carry on while the app is closed. When the reconnect scans give up (3 × 15 s) while the app is in the background, `DashKitBleManager` does not fail: it waits with `connectGatt(autoConnect = true)` on the DashKit it last connected to (`waitForDashKit()`, `waitingInBackground`), which costs no scanning and reconnects whenever the DashKit is back in range; the state reads Disconnected meanwhile, and a wait that ends without connecting is re-armed after 10 s. In the foreground the old behaviour stands (an error the user can retry), and opening the app replaces a wait with a fresh scan. This deliberately **holds the DashKit's BLE slot** while it runs (the old behaviour freed it on backgrounding). It stops when the user ends the session (`ConnectionViewModel.teardownConnection` → `DashKitLinkService.stop`), when the BLE manager fails and no headless session could hold the link (Bluetooth off, permission revoked), or from the notification's **Stop** action. It no longer stops when the activity finishes or DashPilot is swiped from Recents: see **Boot autostart and headless session** below. A reconnect started from the background cannot start the service on Android 12+ (caught and logged); it starts on the next foreground connect. `POST_NOTIFICATIONS` is asked once after the startup permissions (`asked_notification_permission` in `dash_prefs`); without it the service runs with its notification hidden.
- **Boot autostart and headless session (Android).** `service/BootReceiver` (manifest: `RECEIVE_BOOT_COMPLETED`, `exported="false"`, `BOOT_COMPLETED` + `MY_PACKAGE_REPLACED`; deliberately not `LOCKED_BOOT_COMPLETED`, the settings are in credential-encrypted storage) calls `DashKitLinkService.startAtBoot`, which does nothing unless Bluetooth permissions are granted and either Bluetooth is on with a bonded device named `DashKit`, or Bluetooth is off and a DashKit address was saved (`dashkit_address` in `dash_prefs`, written whenever the bonded DashKit is found); otherwise it starts the `connectedDevice` foreground service (no Activity is opened). Onboarding is **not** a condition: `onboarding_completed` is only set by finishing or skipping `OnboardingScreen`, which a user whose DashKit was already bonded never sees, so the old gate skipped every boot on the owner's phone. With Bluetooth off the service waits for `ACTION_STATE_CHANGED` → `STATE_ON` (receiver registered while it runs) and then holds the DashKit. Every decision is logged at WARN (tags `BootReceiver`, `DashKitLinkService`): `boot: skip reason=no_bluetooth_permission|no_bonded_dashkit|bluetooth_off_no_saved_dashkit`, `boot: start bluetooth=on|off`, `link service started`, `waiting for Bluetooth to turn on`, `headless session: waiting for the DashKit`, `hand off to headless session`, `stop reason=app_session_ended|notification|headless_link_gave_up|error_cannot_hold`, `link service stopped`. **These lines are invisible on the owner's phone**: it has Samsung's `persist.log.level=S`, and app log lines at every level (`Log.d` / `i` / `w`, also with `persist.log.tag.<tag>=I`) never reach logcat; checked on-device with the `1dfc052` build. The `W/libc` lines that do show come from native async-safe logging, which bypasses liblog's filter. A file log or showing the decision in the notification text was proposed; the owner put it on hold. Do not make the debug variant debuggable to get logs. Until then, verify the boot path by whether the DashKit notification / foreground service is there after a boot (`dumpsys activity services com.softwiredtech.dashpilot.debug`). The service is `START_STICKY`, calls `startForeground` first in `onStartCommand` (also for a null sticky-restart intent), and with no app session (`appSessionActive` false) holds a **headless session**, `service/DashKitBackgroundSession`: one `DashKitBleManager` that waits for the bonded DashKit with `connectInBackground` (`connectGatt(autoConnect = true)`, no scan), the background CAN filter, the Sport records and the Home Assistant taps; no dashboard is built. The app's session (`ConnectionViewModel.connect` → `DashKitLinkService.start`) releases it first and takes the link (the DashKit has one connection slot); `runStartupDiscovery` skips its scan and routes straight to auto-connect while `hasBackgroundSession()` (the DashKit is connected, so not advertising). When the Activity finishes (swipe from Recents, Back) `onCleared` calls `DashKitLinkService.handOff` instead of stopping, so the link survives (also after an error, if `canHoldInBackground`); a user Disconnect still stops everything. An `Error` in the app's session (DashKit not found after 3 × 15 s scans, pairing or discovery failed) hands off to the headless session too; it stops the service only when `canHoldInBackground` is false (no permission, Bluetooth off, nothing bonded). `DashKitBleManager.retryOrFail` falls back to the bonded DashKit for its background wait when it has not connected in this process (`lastDevice` null). The notification has a Stop action (`link_service_stop`). Known gaps: **OEM variance is unverified on the owner's SM-S918W** (One UI may block or kill the boot-started service; the README tells the user to set the app to Unrestricted and add it to Never sleeping apps); a force-stop in Settings disables boot start until the app is opened once; there is no in-app switch to turn boot autostart off (revoke the Bluetooth permission or use the Stop action). Not compiled locally (no JDK/SDK on the box); CI is the compile check.
- **Background battery (Android).** While the app is off screen (`MainActivity.onStop` → `ConnectionViewModel.onAppBackgrounded`) the session runs lighter, and `onStart` undoes each step: (1) `DashKitDataSource.setBackground(true)` rewrites the DashKit CAN filter to the background subset, `VehicleDecoder::backgroundCanFilterPayload()` = the mapper's full list kept to the names in `isBackgroundMessage` (`bridge/car/can_subscriptions.h`; 17 of 47 ids on the legacy Model Y, the turn-signal lamps included). **If the Sport records or a Home Assistant tap start reading a new message, add its name there** or it stops updating in the background (`can_subscriptions_test` checks the list). (2) The link stays fast: `DashKitBleManager.requestFastLink()` asks for `CONNECTION_PRIORITY_HIGH` on connect, again 5 s later (after the setup writes), and on every foreground/background change, never `LOW_POWER` (owner decision 2026-12-07: no slowdowns while connected; some OEM stacks reset the priority, hence the repeats). (App open while the headless session holds the link: make before break, the headless session is released only once the app's session is Connected, `DashKitLinkService.appSessionConnected`; the app joins the live link and skips the GATT cache refresh, `linkAlreadyUp`.) (GATT cache: not cleared per connect; MTU → discovery from the cache → read the DashKit build id CADA0401 before any other op; cleared and rediscovered only when the id changed or is missing, see `DashKitBleManager` "GATT cache check". Never write before that check.) (3) Reconnects go straight to the bonded DashKit (`DashKitBleManager.connectOrScan`: `connectGatt` to its fixed address on the first attempt of a cycle, as iOS does); later attempts and unbonded devices scan, always with `SCAN_MODE_LOW_LATENCY` (owner wants the Android back as fast as the iPhone; scans are short). (4) The DashState `combine` in `ConnectionViewModel` collects `ds.incomingMessages` only while `_inForeground`; the records, taps and connection status read the data source directly. (5) `SpeedCameraViewModel` (GPS + camera lookups) stops in `onStop`, and on screen runs only while the open dashboard shows speed cameras (`setOnScreen` / `setCameraDashboardOpen` from the `DashboardRoute` composable; `dashboardShowsSpeedCameras(url)` is true for a built-in whose manifest `requires` has `speedCameras`, today vanilla, vanilla-v2, ambient, felina, monte-carlo and parabellum, and for any dashboard with no manifest). Sport, compose, analog and retro never start it. A new dashboard that reads `speedCameraDistance` must declare it. (6) `DashKitDataSource.incomingMessages` throttles without a timer (40 ms on screen, 250 ms in the background, nothing while no frames arrive; `sample()` would tick 25 times a second per collector even while disconnected), and `ConnectionViewModel.connect` shares it once (`messages`, `shareIn`): read `messages` there, not `ds.incomingMessages`.
- **Sport records kept by the app (Android).** `datamodel/dash/SportRecords.kt` (`SportRecordsTracker`, app-wide `SportRecords`, prefs file `sport_records`) runs the page's trip / park / last-trip rules natively on every raw (metric) DashKit `CarState`, only for the DashKit source. `CarStateBridge.getSportRecords()` returns `{"v":1,"trip":…,"park":…,"last":…}` with the page's own shapes; Sport reads it as `c.sportRecords` and, when present, uses those records instead of its `localStorage` ones (the charge session `Sess` stays the page's). iOS and older apps send none, so the page's own logic still runs there. Rules are covered by `src/test/.../datamodel/dash/SportRecordsTest.kt` (8 JVM tests; CI only runs `assembleDebug`).
- **Control role (Android).** `DashKitDataSource.writeRole()` sends the 0x4F role after each CAN subscription from `getDashKitControl` ("DashKit controls the car"), on screen, off screen and headless alike: the owner wants the Android as the controlling phone (2026-12-07). A second phone that should only display (the iPhone) has that setting off and connects read-only (`0x4F 01`). The firmware's primary is the device that claimed last (`claim_seq`), so a resubscribe does not move it. `d05f165` (yield in the background) was reverted for this.
- **Autosteer re-engage** (2026-12-11): Automations → Driving, Off / Single Pull / Double Pull (default Off), matching the car's Autosteer Activation. The phone stores `ap_reengage_mode` and sends opcode `0x54` (`VC_CMD_AP_REENGAGE`) as `[0x54][mode][0x00]` when the choice changes and again on each DashKit connect (Android `ConnectionViewModel`, iOS `resyncDashKitAutomations`). Anything other than 1 or 2 is sent as Off. Firmware persists it (`ap_reengage` / `mode`); there is no `DASHKIT_status` bit, and the headless session does not resend it (same as the other automations). Needs firmware with `0x54` (dashkit-firmware PR #15). Files: `ApReengageMode.kt`, `DashboardPrefs.kt`, `VehicleControl.kt` / `VehicleControl.swift`, `AutomationsScreen.kt`, `AutomationsView.swift`, strings in `values`, `values-de`, and `values-hu`. JVM test `ApReengageCommandTest`.
- **One GATT operation at a time (Android).** Every DashKit write, subscription and read goes through the queue in `DashKitBleManager` (`enqueue` / `drainOps` / `completeOp`): Android runs one GATT operation at a time and refuses the rest, which used to drop most of the ~12 settings writes sent at connect. A refused operation is retried every 50 ms for 2 s; one with no completion is given up after 8 s; a link drop fails everything queued (`failPendingOps`, also in `waitForDashKit`). `writeCommand` returns true once queued and takes an optional `onResult(delivered)` (main thread) and `noResponse` (the ping still goes without a response when the characteristic allows it, but through the queue). During a firmware update (`suppressPings`) commands are dropped and subscriptions and reads wait; OTA chunks bypass the queue. `writeCommandWithRetry` is gone: call `writeCommand`. A given-up op's late callback is ignored, not credited to the next op on the same characteristic (`LateGattCallbacks`: ATT answers in order, so the next match after a give-up is the late one; if that was really the next op's own reply, that op fails after the 8 s; any op completing ends the wait). Ported from `fix/android-gatt-write-queue` (`f7c20b7`, based on `main`) as `fix/android-gatt-queue-daily`.
- **Android DashKit hot path.** `DashKitDataSource` keeps the latest decoded value array (`CanFrameDecoder.decodeValues`) and builds a `CarState` only when its throttle lets one out (`snapshot()`), not per BLE notification. The CAN ids the mapper reads are a sorted `LongArray` (`wantedKeys`, `binarySearch` in `PacketBuilder`), not a `Set<Long>`. `CarStateBridge.stateJson` writes the JSON straight from `dashValues()` without copying the map. Home, Battery and Climate collect only the fields they show (`homeFields()` / `batteryFields()` / `climateFields()` + `distinctUntilChanged`): **a new field read on one of those screens must be added to its projection** or it reads the default. The startup scan filters on the name `DashKit`, and a bonded DashKit it found (within 60 s) is handed to the new manager as `knownDevice`, so `connect()` goes straight to it instead of scanning again (a failed attempt falls back to the scan).
- **One parse per DBC text.** `CANParsers::addBus` reuses the parsed `DBCFile` (a `shared_ptr`) when another bus was given the same text, so the DashKit's two buses (one DBC) parse it once on both apps. The texts are kept only until `buildCache()`.
- **iOS DashKit stream.** After the CAN filter write, `DashKitDataSource.swift` asks for compact packets (`VehicleControl.cmdCompact`, `0x52 01`, as Android does): `[0x80][id | bus << 11 LE16][len][data]`, 11 bytes a frame instead of 18. `parseAndEmit` reads both formats from the first byte, without copying the payload. The preheat report hops to the main thread only when it changes (or once a second). The DBC is read from the bundle once for both buses. Not compiled in a cloud session; the iOS workflow runs only on PRs and `main`.
- **iOS link off screen and on a drop.** `DashKitBleManager.swift` turns the CAN notifications off when the app enters the background and back on when it returns (`setCanNotify`; resubscribing reruns the data source's role / filter / compact writes), so the DashKit stops streaming to a suspended app instead of until its 60 s keepalive timeout. After an unexpected drop it connects straight to the peripheral it held (`connectPeripheral`, 10 s timeout), and only then falls back to the scan (15 s × 3). **Unverified on a device**: check that the stream resumes after foregrounding.
- **iOS session pump.** `ConnectionViewModel.startStreaming` no longer reads 13 UserDefaults keys, the battery and the locale for every state: `cachedSettings`, `cachedBattery` and `cachedSignsInKm` are refreshed from `UserDefaults.didChangeNotification`, `UIDevice.batteryLevelDidChangeNotification` and `NSLocale.currentLocaleDidChangeNotification`. `latestDashState` is `@ObservationIgnored` (it changes every 40 ms); Home reads `homeSummary` (`HomeSummary`, the four widget strings), which is reassigned only when one changes. A new Home value goes into `HomeSummary`, not a `latestDashState` read in a view body.
- Do not invent typography shrinkage as a fix for crowding; adjust placement (bar, needle, labels, column width) instead.
- **Signal names are bus-specific.** The same CAN id can be a different message on each bus, e.g. 0x27D is `CP_dcChargeLimits` in `tesla_legacy_model_y_vehicle.dbc` but `APS_eacMonitor` in the chassis/party DBCs and in `bus_1_tesla_vehicle.dbc` (the one iOS ships). Check the per-bus legacy DBC the Android app loads before trusting a name from `bus_1_tesla_vehicle.dbc`.

## Upstream-ready branch (planned)
See HANDOFF.md "Upstream-ready Bluetooth speedup". On hold since 2026-12-09 (owner): no rebase, no upstream PR. Branches `upstream/bluetooth-speedup` are built from upstream `main` by hand-porting per topic; do not cherry-pick fork-only work (op queue, 0x4F/0x52, per-device stream). Fork only; upstream PRs need the owner's explicit OK.
