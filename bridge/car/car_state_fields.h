#pragma once
// Every numeric CarState field, once: X(name, default, iOS bridge type). Plain C macros, so both the C++ CarState
// (car_state.h) and the C struct Swift reads (BridgeCarState, bridge_ios.h) are built from it.
//
// The order is the order of the double array the Android app reads (CarState::toArray, JNI nativeReadState):
// index = position, with the VIN's 3 doubles between the two lists. CanFrameDecoder.arrayToCarState and
// CarState.kt FIELD_COUNT on the Kotlin side follow these indices by hand, so add new fields only at the END of
// CAR_STATE_FIELDS_AFTER_VIN and update those two. Defaults: pressure/battery -1, temperature -100 and the
// "-1 = not reported" fields are not 0.

#define CAR_STATE_FIELDS_BEFORE_VIN(X) \
    /* Party bus */ \
    X(egoSteeringAngle, 0, double) \
    X(egoSpeed, 0, double) \
    X(leftBlinker, 0, double) \
    X(rightBlinker, 0, double) \
    X(gear, 0, double) \
    X(adasOn, 0, double) \
    X(leftBlindSpot, 0, double) \
    X(rightBlindSpot, 0, double) \
    X(fusedSpeedLimit, 0, double) \
    X(stopLineDist, 0, double) \
    X(trafficLightColor, 0, double) \
    X(anyDoorOpen, 0, double) \
    X(buckleStatus, 0, double) \
    X(accSetSpeed, 0, double) \
    /* Vehicle bus */ \
    X(fullPackEnergy, 0, double) \
    X(nominalEnergyRemaining, 0, double) \
    X(energyBuffer, 0, double) \
    X(maxRegenPower, 0, double) \
    X(maxDischargePower, 0, double) \
    X(packVoltage, 0, double) \
    X(packCurrent, 0, double) \
    X(packTMin, 0, double) \
    X(packTMax, 0, double) \
    X(odometer, 0, double) \
    /* Assist state (openpilot via the comma 3X). */ \
    X(selfdriveActive, 0, double) \
    X(experimentalMode, 0, double) \
    X(madsActive, 0, double) \
    X(changingLane, 0, double) \
    /* Climate (vehicle bus). */ \
    X(acTemp, 0, double) \
    X(acTempRight, 0, double) \
    X(hvacFanLevel, 0, double) \
    X(hvacPowerState, 0, double) \
    X(hvacAcMode, 0, double) \
    X(hvacRecirc, 0, double) \
    X(hvacKeepClimateOn, 0, double) \
    X(powerLevel, 0, double)

#define CAR_STATE_FIELDS_AFTER_VIN(X) \
    /* Tyre pressure (bar), temperature (degC) and sensor battery (V) per wheel from VCSEC_TPMSData; pressure -1, \
     * temperature -100 and battery -1 = no reading. */ \
    X(tpmsPressureFL, -1, double) \
    X(tpmsPressureFR, -1, double) \
    X(tpmsPressureRL, -1, double) \
    X(tpmsPressureRR, -1, double) \
    X(tpmsTempFL, -100, double) \
    X(tpmsTempFR, -100, double) \
    X(tpmsTempRL, -100, double) \
    X(tpmsTempRR, -100, double) \
    X(tpmsBattFL, -1, double) \
    X(tpmsBattFR, -1, double) \
    X(tpmsBattRL, -1, double) \
    X(tpmsBattRR, -1, double) \
    /* Closures from VCLEFT_doorStatus / VCRIGHT_doorStatus latch state: 1 while the latch is anything but closed \
     * (opened, opening, ajar, closing), else 0. */ \
    X(doorOpenFL, 0, double) \
    X(doorOpenFR, 0, double) \
    X(doorOpenRL, 0, double) \
    X(doorOpenRR, 0, double) \
    X(trunkOpen, 0, double) \
    /* Powered liftgate angle in degrees from VCLEFT_liftgateStatus (mux 1); 0 when closed or when the car has no \
     * powered liftgate. */ \
    X(trunkPosition, 0, double) \
    /* Frunk latch from VCFRONT_status (mux 0), same rule as the doors; it has no position. */ \
    X(frunkOpen, 0, double) \
    X(ambientLightingAvailable, 0, double) \
    /* Packed RGB (0xRRGGBB). */ \
    X(ambientLightingColor, 0, uint32_t) \
    X(ambientLightingBrightness, 0, double) \
    /* Cabin, from the vehicle bus. Mirrors 1 while folded or folding, else 0 (VCLEFT/VCRIGHT_mirrorFoldState). \
     * Seat heaters 0-3, the level the screen asks for (UI_vehicleControl). Seat belts 0 empty or unknown, 1 \
     * occupied but unbuckled, 2 buckled (VCLEFT_switchStatus mux 0, VCRIGHT_restraintStatus). */ \
    X(mirrorFoldedL, 0, double) \
    X(mirrorFoldedR, 0, double) \
    X(seatHeatFL, 0, double) \
    X(seatHeatFR, 0, double) \
    X(seatHeatRL, 0, double) \
    X(seatHeatRC, 0, double) \
    X(seatHeatRR, 0, double) \
    X(seatBeltFL, 0, double) \
    X(seatBeltFR, 0, double) \
    X(seatBeltRL, 0, double) \
    X(seatBeltRC, 0, double) \
    X(seatBeltRR, 0, double) \
    /* Driving data for the Sport dashboard. Cell voltage min/max (V, BMS_bmbMinMax mux 1); battery coolant inlet, \
     * outside and cabin temperatures (degC); cabin humidity (%); wheel torque (Nm, at the axle: DI_torque); \
     * longitudinal and lateral acceleration (m/s^2, RCM_inertial2); accelerator pedal (%); charge status \
     * (BMS_uiChargeStatus: 0 disconnected, 1 no power, 2 about to charge, 3 charging, 4 complete, 5 stopped); \
     * charge power the battery can take (kW, 0 when not available); traffic control type. */ \
    X(cellVoltMin, 0, double) \
    X(cellVoltMax, 0, double) \
    X(coolantBatIn, 0, double) \
    X(outsideTemp, 0, double) \
    X(cabinTemp, 0, double) \
    X(cabinHumidity, 0, double) \
    X(wheelTorque, 0, double) \
    X(accelLong, 0, double) \
    X(accelLat, 0, double) \
    X(accelPedal, 0, double) \
    X(chargeStatus, 0, double) \
    X(chargeLimit, 0, double) \
    /* What the stop line belongs to (DAS_road, Autopilot's traffic control): 0 none, 2 stop sign, 3 traffic light, \
     * 14 all-way stop; others are yields, crosswalks, junctions. 0 also from sources that do not report it. */ \
    X(trafficControlType, 0, double) \
    /* Battery heating power the thermal controller is aiming for (kW, VCFRONT_vehicleStatus): above 0 while the \
     * battery is preconditioned, by the car (Supercharger navigation) or by the DashKit's preheat command. */ \
    X(batteryHeatPower, 0, double) \
    /* Whether the DashKit is injecting its battery preheat request (DASHKIT_status): 1 on, 0 off, -1 not reported \
     * (firmware without it, or another source). */ \
    X(dashkitPreheat, -1, double) \
    /* Whether the car is in Standard: the DashKit's sport kick-down injecting it over Chill (DASHKIT_status; the \
     * car's UI_pedalMap keeps saying Chill meanwhile) or the car set to Standard (UI_pedalMap). 1 Standard, 0 \
     * Chill, -1 neither reported. */ \
    X(dashkitKickdown, -1, double) \
    /* The car's own rated range (UI_range, 0x33A), km; 0 = not reported. */ \
    X(ratedRange, 0, double) \
    /* DC charger output (CP_dcChargeStatus, 0x29D), kW; 0 when not DC charging. */ \
    X(chargerPower, 0, double) \
    /* Low-voltage system (PCS_dcdcRailStatus, 0x2B4): battery volts and DC-DC output, kW. */ \
    X(lvVoltage, 0, double) \
    X(lvPower, 0, double) \
    /* Someone in the car (UI_userPresent, 0x3B3): 1 yes, 0 no, -1 not reported. */ \
    X(userPresent, -1, double) \
    /* Autopilot's closest car ahead (DAS_carLog): in our lane, m (0 = none), its speed relative to ours, m/s, and \
     * the closest in the lane to the left and to the right, m (0 = none). */ \
    X(leadDist, 0, double) \
    X(leadRelSpeed, 0, double) \
    X(leadLeftDist, 0, double) \
    X(leadRightDist, 0, double) \
    /* Tesla Autosteer actually controlling (DAS_autopilotState ACTIVE_*), separate from adasOn, which is also true \
     * for TACC / cruise alone. */ \
    X(autosteerActive, 0, double) \
    /* A comma 3X is on the DashKit link: DASHKIT_status (0x7F3) bit 2, DASHKIT_comma (see TeslaDashKitMapper). */ \
    X(commaConnected, 0, double) \
    /* The DC charge is limited by the charging station: the delivered current is at the station's own current \
     * limit (CP_dcChargeLimits, 0x27D, vehicle bus). 0 otherwise, and when that message is not in the DBC or not \
     * arriving. */ \
    X(chargeStationLimited, 0, double) \
    /* Multi-finger tap on the car's screen (UI_status2.UI_activeTouchPoints, 0x3DF, chassis bus): the most fingers \
     * down during the last completed touch (3-5, else 0), and a counter that goes up once per completed tap, so \
     * the app can tell a new tap from the same one read again. */ \
    X(gestureFingers, 0, double) \
    X(gestureSeq, 0, double) \
    /* The battery's own DC charge current target (BMS_chargeInfo.BMS_voltageRegCurrentTarget, 0x472), A: the pack \
     * current follows it while the battery sets the rate. And the cell temperature the BMS heats the pack towards \
     * for charging (BMS_thermalStatus.BMS_activeHeatCellTargetT, 0x312 page 1), degC. Both legacy Model Y vehicle \
     * bus only; 0 = not reported. */ \
    X(chargeCurrentTarget, 0, double) \
    X(heatTargetT, 0, double) \
    /* Why the battery limits the DC charge current (BMS_chargeInfo.BMS_chargeCurrentLimitMode, 0x472): 6 while the \
     * car said "Battery Temperature Low", 7 from the moment that warning cleared. Other values are not mapped yet. \
     * -1 = not reported. */ \
    X(chargeLimitMode, -1, double)

#define CAR_STATE_FIELDS(X) CAR_STATE_FIELDS_BEFORE_VIN(X) CAR_STATE_FIELDS_AFTER_VIN(X)
