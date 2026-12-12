# dash-apps

Dashboards that run inside the Dashpilot app, fed live car data.

| folder | |
|---|---|
| `web-*/` | web dashboards: `index.html`, `manifest.json`, `preview.jpg` |
| `rive/` | the Rive demo dashboard: built `.riv` file and its source |
| `rive-*/` | Rive dashboards: the `.riv`, `preview.jpg`, an optional `manifest.json`, and sources |
| `contest/` | [dash app contest](contest/README.md) rules |

## Getting data

The app sends a new state about 25 times a second.

| | delivery |
|---|---|
| Web, Android | calls `window.onCarStateUpdate()`; read values with `window.NativeCarState.getX()` / `isX()` |
| Web, iOS | calls `window.receiveMessage(state)` with a plain object |
| Rive | writes the same keys into the `DashViewModel` view model, see [Rive](#rive) |

A web app should handle both:

```js
const KEYS = ["egoSpeed", "gear", "leftBlinker", "rightBlinker", "isImperial"]; // the keys you use

function fromAndroid() {
  const n = window.NativeCarState, s = {};
  for (const k of KEYS) {
    const cap = k[0].toUpperCase() + k.slice(1);
    const m = k === "isImperial" ? k : n["get" + cap] ? "get" + cap : "is" + cap;
    s[k] = n[m]?.();
  }
  return s;
}

window.onCarStateUpdate = () => render(fromAndroid());
window.receiveMessage = (state) => render(state);
```

## DashState

What a dash app receives: the [CarState](#carstate) fields plus these phone and settings fields, all in one flat object.

| key | type | meaning |
|---|---|---|
| `currentTime` | ms since epoch | |
| `phoneBattery` | 0–100 | -1 = unknown |
| `isImperial` | bool | user prefers miles / °F |
| `darkMode` | bool | |
| `darkModeBackgroundGray` | 0–255 | background gray picked for dark mode |
| `showPhoneBattery`, `showCarBattery`, `showOdometer` | bool | user wants these visible |
| `alwaysOnBlindSpotMonitor` | bool | show blind spots even without a blinker |
| `renderQuality` | 1–3 | hint for expensive effects |
| `dataSourceType` | string | `"dashkit"`, `"websocket"`, `"demo"` |
| `speedCameraDistance` | meters | -1 = none nearby. **Android only** |
| `speedLimitSignType` | 0–2 | speed limit sign style for the phone's country: 1 US, 2 Canada, 0 elsewhere (round sign). Web apps only |
| `localSeconds` | seconds | since midnight on the phone's clock and time zone, -1 until known. Web apps only |

## CarState

Values not received yet are `0` / `false`. For speed limit, stop line and energy fields, 0 means unknown.

**Driving**

| key | type | meaning |
|---|---|---|
| `egoSpeed` | number | speed as the car displays it. Show as-is |
| `accelPedalPos` | number | accelerator pedal travel in percent, 0–100; unchanged by imperial units. Use only when `accelPedalAvailable` is true |
| `accelPedalAvailable` | boolean | a valid accelerator-pedal reading has been received; false for missing, truncated, or invalid CAN data |
| `gear` | 0–4 | 0 unknown, 1 P, 2 R, 3 N, 4 D |
| `egoSteeringAngle` | degrees | steering wheel angle, negative = left |
| `leftBlinker`, `rightBlinker` | 0–2 | 0 off, 1 blinking (lamp dark), 2 blinking (lamp lit) |
| `anyDoorOpen` | 0/1 | |
| `doorOpenFL`, `doorOpenFR`, `doorOpenRL`, `doorOpenRR` | 0/1 | per door, 1 until the latch reports closed. **DashKit only** |
| `trunkOpen` | 0/1 | rear trunk latch. **DashKit only** |
| `trunkPosition` | degrees | powered liftgate angle, 0 when closed or not powered. **DashKit only** |
| `frunkOpen` | 0/1 | frunk latch, same rule as the doors (no position). **DashKit only** |
| `buckleStatus` | 0/1 | 1 = driver buckled |
| `odometer` | number | km, or miles when `isImperial` |

**ADAS**

| key | type | meaning |
|---|---|---|
| `adasOn` | bool | cruise / lane keeping engaged. Use this for "assist on": it works with every data source |
| `accSetSpeed` | number | cruise set speed, same unit as `egoSpeed` |
| `fusedSpeedLimit` | number | posted limit, in the user's unit |
| `leftBlindSpot`, `rightBlindSpot` | 0–2 | 0 clear, 1 vehicle, 2 vehicle + urgent |
| `trafficLightColor` | 0–3 | 0 none, 1 red, 2 green, 3 yellow |
| `stopLineDist` | meters | distance to the stop line |
| `changingLane` | bool | lane change in progress |
| `madsActive`, `experimentalMode` | bool | openpilot states. DashKit doesn't set them; they are `false` unless a WebSocket server or the demo sends them |
| `selfdriveActive` | bool | openpilot engaged, same as above |
| `autosteerActive` | bool | Tesla Autosteer is steering; `adasOn` is also true for cruise alone. **DashKit only** |
| `trafficControlType` | number | what the stop line belongs to: 0 none, 2 stop sign, 3 traffic light, 14 all-way stop. **DashKit only** |
| `leadDist` | meters | closest car ahead in our lane, 0 = none. **DashKit only** |
| `leadRelSpeed` | m/s | its speed relative to ours, negative = closing in. **DashKit only** |
| `leadLeftDist`, `leadRightDist` | meters | closest car ahead in the lane to the left / right, 0 = none. **DashKit only** |
| `accelLong`, `accelLat` | m/s² | longitudinal and lateral acceleration. **DashKit only** |

**Battery**

| key | type | meaning |
|---|---|---|
| `nominalEnergyRemaining`, `fullPackEnergy`, `energyBuffer` | kWh | charge = `(remaining - buffer) / (full - buffer)` |
| `powerLevel` | -100…100 | % of max regen (negative) or max discharge (positive) |
| `packVoltage` | V | |
| `packCurrent` | A | positive = discharging |
| `maxRegenPower`, `maxDischargePower` | kW | current limits |
| `packTMin`, `packTMax` | °C, or °F when `isImperial` | |
| `cellVoltMin`, `cellVoltMax` | V | lowest and highest cell voltage. **DashKit only** |
| `coolantBatIn` | °C, or °F when `isImperial` | battery coolant inlet temperature. **DashKit only** |
| `lvVoltage` | V | 12 V / 16 V battery. **DashKit only** |
| `lvPower` | kW | DC-DC converter output to the low-voltage system. **DashKit only** |
| `wheelTorque` | Nm | drive torque at the wheels, negative when regenerating. **DashKit only** |

**Charging** (Tesla via DashKit)

| key | type | meaning |
|---|---|---|
| `chargeStatus` | 0–5 | 0 disconnected, 1 no power, 2 about to charge, 3 charging, 4 complete, 5 stopped |
| `chargeLimit` | kW | charge power the battery can take, 0 = not available |
| `chargerPower` | kW | DC charger output, 0 when not DC charging |
| `chargeStationLimited` | bool | the DC current is at the charging station's own limit |
| `chargeCurrentTarget` | A | the battery's DC charge current target, 0 = not reported |
| `chargeLimitMode` | number | why the battery limits the DC current: 13 ramp after plug-in, 6 cold pack, 1 warm pack at full rate, 7 taper, 4 hold near 100%; -1 when not charging or not reported |
| `batteryHeatPower` | kW | battery heating target, above 0 while preconditioning |
| `heatTargetT` | °C, or °F when `isImperial` | cell temperature the battery is heated towards for charging, 0 = not reported |
| `ratedRange` | km | the car's rated range, 0 = not reported |

**Cabin and climate**

| key | type | meaning |
|---|---|---|
| `acTemp`, `acTempRight` | °C, or °F when `isImperial` | climate setpoint, driver and passenger side |
| `hvacFanLevel` | 0–11 | 0 off, 1–10, 11 auto |
| `hvacPowerState` | 0–4 | 0 off, 1 on, 2 preconditioning, 3–4 cabin overheat protection |
| `hvacAcMode` | 0–2 | 0 auto, 1 off, 2 on |
| `hvacRecirc` | 0–2 | 0 auto, 1 recirculate, 2 fresh air |
| `hvacKeepClimateOn` | 0–3 | 0 off, 1 Keep Climate On, 2 Dog Mode, 3 Camp Mode |
| `cabinTemp`, `outsideTemp` | °C, or °F when `isImperial` | cabin and outside temperature. **DashKit only** |
| `cabinHumidity` | % | **DashKit only** |
| `seatHeatFL`, `seatHeatFR`, `seatHeatRL`, `seatHeatRC`, `seatHeatRR` | 0–3 | seat heater level. **DashKit only** |
| `seatBeltFL`, `seatBeltFR`, `seatBeltRL`, `seatBeltRC`, `seatBeltRR` | 0–2 | 0 empty or unknown, 1 occupied but unbuckled, 2 buckled. **DashKit only** |
| `mirrorFoldedL`, `mirrorFoldedR` | 0/1 | 1 while folded or folding. **DashKit only** |
| `userPresent` | -1–1 | 1 someone in the car, 0 nobody, -1 not reported. **DashKit only** |

**Tyres** (Tesla via DashKit)

| key | type | meaning |
|---|---|---|
| `tpmsPressureFL`, `tpmsPressureFR`, `tpmsPressureRL`, `tpmsPressureRR` | bar | -1 = no reading |
| `tpmsTempFL`, `tpmsTempFR`, `tpmsTempRL`, `tpmsTempRR` | °C | -100 = no reading |
| `tpmsBattFL`, `tpmsBattFR`, `tpmsBattRL`, `tpmsBattRR` | V | sensor battery, -1 = no reading |

The app's CarState also has the VIN; dash apps don't receive it yet.

## Rive

A Rive dashboard gets the same [DashState](#dashstate) and [CarState](#carstate) keys as a web app, through a view model named `DashViewModel` (default instance) on the main artboard. Numbers are number properties, bools are boolean properties, `dataSourceType` is a string. Declare only the ones you use; the rest are skipped.

One difference: Rive numbers are 32-bit, so `currentTime` is **seconds since local midnight** (0–86399) instead of epoch milliseconds.

The app plays the file's default state machine and resizes the artboard to the screen (Fit = Layout): it is always **1080 units tall**, and its width follows the screen, from 1440 (4:3 tablet) to about 2340 (19.5:9 phone). Build the main artboard from layouts so it stretches.

[`rive/dash-demo/`](rive/dash-demo/) is a demo dashboard written in Rive markup. It declares every property, so it's a good starting point. `rive dash-apps/rive/dash-demo --once` with the [Rive CLI](https://rive.app) rebuilds `rive/dash_demo.riv`.

To try your own `.riv` on a phone, go to Settings → Developer → **Load Rive File**.

### Accelerator pedal and kickdown

Optional `DashViewModel` properties on Android and iOS:

| key | type | meaning |
|---|---|---|
| `accelPedalPos` | Number | pedal travel, 0–100% |
| `accelPedalAvailable` | Boolean | valid pedal reading; false when unavailable |
| `kickdownEnabled` | Boolean | saved kickdown setting, not current activation |
| `kickdownThreshold` | Number | saved threshold, clamped to 10–95%; default 80% |

Tesla pedal readings come from `DI_systemStatus.DI_accelPedalPos` (0x118).

### Tesla interior ambient lighting

DashKit dashboards can bind these optional Rive properties:

| Property | Type | Value |
|---|---|---|
| `ambientLightingColor` | Color | Opaque interior accent color |
| `ambientLightingBrightness` | Number | Brightness percent, independently of color |
| `ambientLightingAvailable` | Boolean | Whether the app has received a valid lighting frame |

Use availability to select a fallback accent. Color and brightness come from the latest valid frame.

## Saving settings

Web apps get one string of storage, usually JSON.

| | Android | iOS |
|---|---|---|
| load | `NativeCarState.getAppData()`, `""` if none | `window.__DASHPILOT_APP_DATA__` |
| save | `NativeCarState.setAppData(string)` | `webkit.messageHandlers.appData.postMessage(string)` |
| pause the swipe-to-next-dashboard gesture while you drag | `NativeCarState.setEditing(bool)` | `webkit.messageHandlers.editing.postMessage(bool)` |

## Adding a web app to the apps

1. `dash-apps/web-<id>/` with `index.html`, `preview.jpg` (landscape, ~2:1) and a `manifest.json`:
   ```json
   { "$schema": "../manifest.schema.json", "manifestVersion": 1, "id": "<id>", "settings": ["useImperial", "darkMode"] }
   ```
   `id` is lowercase letters, digits and hyphens, matching the folder name. `settings` lists the display settings your app uses, so the app only offers those: `showPhoneBattery`, `showCarBattery`, `showOdometer`, `alwaysOnBlindSpotMonitor`, `useImperial`, `darkMode`, `renderQuality`, `darkModeBackgroundGray`.
2. Add `web-<id>` to `DEFAULT_FOLDERS` in `scripts/sync-to-android.sh` and `scripts/sync-to-ios.sh`.
3. Android: an entry in `availableDashboards` (`datamodel/dash/DashboardConfig.kt`) and a `dashboard_name_<id>` string.
4. iOS: an entry in `availableDashboards` (`Models/DashboardConfig.swift`), `<id>` in `localApps` in `UI/WebDashView.swift`, and a `preview_<id>.imageset` in `Assets.xcassets` (copy an existing one).

`node scripts/validate-manifests.js` checks the manifests; CI runs it too.

## Adding a Rive dashboard to the apps

1. `dash-apps/rive-<id>/` with the `.riv` and a `preview.jpg`. If the dashboard uses GPU Canvas (scripted WGSL passes), also add a `manifest.json` that says so; the apps only turn GPU Canvas on for dashboards that declare it:
   ```json
   { "$schema": "../manifest.schema.json", "manifestVersion": 1, "id": "<id>", "settings": [], "requires": ["gpuCanvas"] }
   ```
2. Add `rive-<id>` to `RIVE_FOLDERS` in both sync scripts. They copy the `.riv` with its name lowercased and hyphens turned into underscores; that name, without `.riv`, is the entry's `url`.
3. Android: an entry in `availableDashboards` with `DashboardType.RIVE` and a `dashboard_name_<id>` string.
4. iOS: an entry in `availableDashboards` with `.rive`, and a `preview_<id>.imageset`.
