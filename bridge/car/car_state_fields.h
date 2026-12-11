#pragma once
// Every numeric CarState field, once: X(name, default, iOS bridge type, kind). Plain C macros, so both the C++
// CarState (car_state.h) and the C struct Swift reads (BridgeCarState, bridge_ios.h) are built from it.
// scripts/gen_car_state.py reads this file too and writes the Kotlin and Swift lists (CarState, array/bridge
// decoding, dash values, the JS API) between their "BEGIN GENERATED car_state_fields" markers; CI checks they are
// current. Kind (the C side ignores it): NUM Float, FLAG Boolean (value > 0), COUNT Int (app-internal: not in the
// dash values or the JS API), RGB packed 0xRRGGBB colour (Int / UInt32; its dash value is written by hand).
//
// The order is the order of the double array the Android app reads (CarState::toArray, JNI nativeReadState):
// index = position, with the VIN's 3 doubles between the two lists. Add new fields only at the END of
// CAR_STATE_FIELDS_AFTER_VIN (the Kotlin array decoding follows these indices), then run
// `python3 scripts/gen_car_state.py`. Defaults: pressure/battery -1, temperature -100 and the "-1 = not reported"
// fields are not 0.

#define CAR_STATE_FIELDS_BEFORE_VIN(X) \
    /* Party bus */ \
    X(egoSteeringAngle, 0, double, NUM) \
    X(egoSpeed, 0, double, NUM) \
    X(leftBlinker, 0, double, NUM) \
    X(rightBlinker, 0, double, NUM) \
    X(gear, 0, double, NUM) \
    X(adasOn, 0, double, FLAG) \
    X(leftBlindSpot, 0, double, NUM) \
    X(rightBlindSpot, 0, double, NUM) \
    X(fusedSpeedLimit, 0, double, NUM) \
    X(stopLineDist, 0, double, NUM) \
    X(trafficLightColor, 0, double, NUM) \
    X(anyDoorOpen, 0, double, NUM) \
    X(buckleStatus, 0, double, NUM) \
    X(accSetSpeed, 0, double, NUM) \
    /* Vehicle bus */ \
    X(fullPackEnergy, 0, double, NUM) \
    X(nominalEnergyRemaining, 0, double, NUM) \
    X(energyBuffer, 0, double, NUM) \
    X(maxRegenPower, 0, double, NUM) \
    X(maxDischargePower, 0, double, NUM) \
    X(packVoltage, 0, double, NUM) \
    X(packCurrent, 0, double, NUM) \
    X(packTMin, 0, double, NUM) \
    X(packTMax, 0, double, NUM) \
    X(odometer, 0, double, NUM) \
    /* Assist state (openpilot via the comma 3X). */ \
    X(selfdriveActive, 0, double, FLAG) \
    X(experimentalMode, 0, double, FLAG) \
    X(madsActive, 0, double, FLAG) \
    X(changingLane, 0, double, FLAG) \
    /* Climate (vehicle bus). */ \
    X(acTemp, 0, double, NUM) \
    X(acTempRight, 0, double, NUM) \
    X(hvacFanLevel, 0, double, NUM) \
    X(hvacPowerState, 0, double, NUM) \
    X(hvacAcMode, 0, double, NUM) \
    X(hvacRecirc, 0, double, NUM) \
    X(hvacKeepClimateOn, 0, double, NUM) \
    X(powerLevel, 0, double, NUM)

#define CAR_STATE_FIELDS_AFTER_VIN(X) \
    /* Tyre pressure (bar), temperature (degC) and sensor battery (V) per wheel from VCSEC_TPMSData; pressure -1, \
     * temperature -100 and battery -1 = no reading. */ \
    X(tpmsPressureFL, -1, double, NUM) \
    X(tpmsPressureFR, -1, double, NUM) \
    X(tpmsPressureRL, -1, double, NUM) \
    X(tpmsPressureRR, -1, double, NUM) \
    X(tpmsTempFL, -100, double, NUM) \
    X(tpmsTempFR, -100, double, NUM) \
    X(tpmsTempRL, -100, double, NUM) \
    X(tpmsTempRR, -100, double, NUM) \
    X(tpmsBattFL, -1, double, NUM) \
    X(tpmsBattFR, -1, double, NUM) \
    X(tpmsBattRL, -1, double, NUM) \
    X(tpmsBattRR, -1, double, NUM) \
    /* Closures from VCLEFT_doorStatus / VCRIGHT_doorStatus latch state: 1 while the latch is anything but closed \
     * (opened, opening, ajar, closing), else 0. */ \
    X(doorOpenFL, 0, double, NUM) \
    X(doorOpenFR, 0, double, NUM) \
    X(doorOpenRL, 0, double, NUM) \
    X(doorOpenRR, 0, double, NUM) \
    X(trunkOpen, 0, double, NUM) \
    /* Powered liftgate angle in degrees from VCLEFT_liftgateStatus (mux 1); 0 when closed or when the car has no \
     * powered liftgate. */ \
    X(trunkPosition, 0, double, NUM) \
    /* Frunk latch from VCFRONT_status (mux 0), same rule as the doors; it has no position. */ \
    X(frunkOpen, 0, double, NUM) \
    X(ambientLightingAvailable, 0, double, FLAG) \
    /* Packed RGB (0xRRGGBB). */ \
    X(ambientLightingColor, 0, uint32_t, RGB) \
    X(ambientLightingBrightness, 0, double, NUM) \
    /* Cabin, from the vehicle bus. Mirrors 1 while folded or folding, else 0 (VCLEFT/VCRIGHT_mirrorFoldState). \
     * Seat heaters 0-3, the level the screen asks for (UI_vehicleControl). Seat belts 0 empty or unknown, 1 \
     * occupied but unbuckled, 2 buckled (VCLEFT_switchStatus mux 0, VCRIGHT_restraintStatus). */ \
    X(mirrorFoldedL, 0, double, NUM) \
    X(mirrorFoldedR, 0, double, NUM) \
    X(seatHeatFL, 0, double, NUM) \
    X(seatHeatFR, 0, double, NUM) \
    X(seatHeatRL, 0, double, NUM) \
    X(seatHeatRC, 0, double, NUM) \
    X(seatHeatRR, 0, double, NUM) \
    X(seatBeltFL, 0, double, NUM) \
    X(seatBeltFR, 0, double, NUM) \
    X(seatBeltRL, 0, double, NUM) \
    X(seatBeltRC, 0, double, NUM) \
    X(seatBeltRR, 0, double, NUM) \
    /* Driving data for the Sport dashboard. Cell voltage min/max (V, BMS_bmbMinMax mux 1); battery coolant inlet, \
     * outside and cabin temperatures (degC); cabin humidity (%); wheel torque (Nm, at the axle: DI_torque); \
     * longitudinal and lateral acceleration (m/s^2, RCM_inertial2); accelerator pedal (%); charge status \
     * (BMS_uiChargeStatus: 0 disconnected, 1 no power, 2 about to charge, 3 charging, 4 complete, 5 stopped); \
     * charge power the battery can take (kW, 0 when not available); traffic control type. */ \
    X(cellVoltMin, 0, double, NUM) \
    X(cellVoltMax, 0, double, NUM) \
    X(coolantBatIn, 0, double, NUM) \
    X(outsideTemp, 0, double, NUM) \
    X(cabinTemp, 0, double, NUM) \
    X(cabinHumidity, 0, double, NUM) \
    X(wheelTorque, 0, double, NUM) \
    X(accelLong, 0, double, NUM) \
    X(accelLat, 0, double, NUM) \
    X(accelPedal, 0, double, NUM) \
    X(chargeStatus, 0, double, NUM) \
    X(chargeLimit, 0, double, NUM) \
    /* What the stop line belongs to (DAS_road, Autopilot's traffic control): 0 none, 2 stop sign, 3 traffic light, \
     * 14 all-way stop; others are yields, crosswalks, junctions. 0 also from sources that do not report it. */ \
    X(trafficControlType, 0, double, NUM) \
    /* Battery heating power the thermal controller is aiming for (kW, VCFRONT_vehicleStatus): above 0 while the \
     * battery is preconditioned, by the car (Supercharger navigation) or by the DashKit's preheat command. */ \
    X(batteryHeatPower, 0, double, NUM) \
    /* Whether the DashKit is injecting its battery preheat request (DASHKIT_status): 1 on, 0 off, -1 not reported \
     * (firmware without it, or another source). */ \
    X(dashkitPreheat, -1, double, NUM) \
    /* Whether the car is in Standard: the DashKit's sport kick-down injecting it over Chill (DASHKIT_status; the \
     * car's UI_pedalMap keeps saying Chill meanwhile) or the car set to Standard (UI_pedalMap). 1 Standard, 0 \
     * Chill, -1 neither reported. */ \
    X(dashkitKickdown, -1, double, NUM) \
    /* The car's own rated range (UI_range, 0x33A), km; 0 = not reported. */ \
    X(ratedRange, 0, double, NUM) \
    /* DC charger output (CP_dcChargeStatus, 0x29D), kW; 0 when not DC charging. */ \
    X(chargerPower, 0, double, NUM) \
    /* Low-voltage system (PCS_dcdcRailStatus, 0x2B4): battery volts and DC-DC output, kW. */ \
    X(lvVoltage, 0, double, NUM) \
    X(lvPower, 0, double, NUM) \
    /* Someone in the car (UI_userPresent, 0x3B3): 1 yes, 0 no, -1 not reported. */ \
    X(userPresent, -1, double, NUM) \
    /* Autopilot's closest car ahead (DAS_carLog): in our lane, m (0 = none), its speed relative to ours, m/s, and \
     * the closest in the lane to the left and to the right, m (0 = none). */ \
    X(leadDist, 0, double, NUM) \
    X(leadRelSpeed, 0, double, NUM) \
    X(leadLeftDist, 0, double, NUM) \
    X(leadRightDist, 0, double, NUM) \
    /* Tesla Autosteer actually controlling (DAS_autopilotState ACTIVE_*), separate from adasOn, which is also true \
     * for TACC / cruise alone. */ \
    X(autosteerActive, 0, double, FLAG) \
    /* A comma 3X is on the DashKit link: DASHKIT_status (0x7F3) bit 2, DASHKIT_comma (see TeslaDashKitMapper). */ \
    X(commaConnected, 0, double, FLAG) \
    /* The DC charge is limited by the charging station: the delivered current is at the station's own current \
     * limit (CP_dcChargeLimits, 0x27D, vehicle bus). 0 otherwise, and when that message is not in the DBC or not \
     * arriving. */ \
    X(chargeStationLimited, 0, double, FLAG) \
    /* Multi-finger tap on the car's screen (UI_status2.UI_activeTouchPoints, 0x3DF, chassis bus): the most fingers \
     * down during the last completed touch (3-5, else 0), and a counter that goes up once per completed tap, so \
     * the app can tell a new tap from the same one read again. */ \
    X(gestureFingers, 0, double, COUNT) \
    X(gestureSeq, 0, double, COUNT) \
    /* The battery's own DC charge current target (BMS_chargeInfo.BMS_voltageRegCurrentTarget, 0x472), A: the pack \
     * current follows it while the battery sets the rate. And the cell temperature the BMS heats the pack towards \
     * for charging (BMS_thermalStatus.BMS_activeHeatCellTargetT, 0x312 page 1), degC. Both legacy Model Y vehicle \
     * bus only; 0 = not reported. */ \
    X(chargeCurrentTarget, 0, double, NUM) \
    X(heatTargetT, 0, double, NUM) \
    /* Why the battery limits the DC charge current (BMS_chargeInfo.BMS_chargeCurrentLimitMode, 0x472), mapped by \
     * CANLens from two full Supercharger sessions: 13 ramp after plug-in, 6 cold pack ("Battery Temperature Low"), \
     * 1 warm pack at full rate, 7 taper from ~74 %, 4 the 20 A hold at 99.4-100 %, 0 not charging. -1 = not reported. */ \
    X(chargeLimitMode, -1, double, NUM) \
    /* BMS_userChargeCurrentLimitMode, same frame: 2 with mode 6, 1 with mode 1, 0 after the switch to 7, \
     * 3 from ~80 % to the end ("Battery Almost Full"). -1 = not reported. */ \
    X(chargeUserLimitMode, -1, double, NUM) \
    /* Upstream #304 (Rive dashboards): accelerator pedal travel 0-100 % from DI_systemStatus (0x118) byte 4, raw \
     * 251-255 invalid (then 0 and accelPedalAvailable 0). The fork's own accelPedal above reads the same signal \
     * without the validity check; the Sport page keeps using it. */ \
    X(accelPedalPos, 0, double, NUM) \
    X(accelPedalAvailable, 0, double, FLAG)

#define CAR_STATE_FIELDS(X) CAR_STATE_FIELDS_BEFORE_VIN(X) CAR_STATE_FIELDS_AFTER_VIN(X)
