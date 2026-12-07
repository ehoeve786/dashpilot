#pragma once

#include <cstddef>
#include <cstring>

struct CarState {
    // Party bus
    double egoSteeringAngle = 0;
    double egoSpeed = 0;
    double leftBlinker = 0;
    double rightBlinker = 0;
    double gear = 0;
    double adasOn = 0;
    double leftBlindSpot = 0;
    double rightBlindSpot = 0;
    double fusedSpeedLimit = 0;
    double stopLineDist = 0;
    double trafficLightColor = 0;
    double anyDoorOpen = 0;
    double buckleStatus = 0;
    double accSetSpeed = 0;

    // Vehicle bus
    double fullPackEnergy = 0;
    double nominalEnergyRemaining = 0;
    double energyBuffer = 0;
    double maxRegenPower = 0;
    double maxDischargePower = 0;
    double packVoltage = 0;
    double packCurrent = 0;
    double packTMin = 0;
    double packTMax = 0;
    double odometer = 0;
    double acTemp = 0;
    double acTempRight = 0;
    double hvacFanLevel = 0;
    double hvacPowerState = 0;
    double hvacAcMode = 0;
    double hvacRecirc = 0;
    double hvacKeepClimateOn = 0;
    double powerLevel = 0;

    // Assist state. No current data source sets these.
    double madsActive = 0;
    double selfdriveActive = 0;
    double experimentalMode = 0;
    // A comma 3X is on the DashKit link: 0x7F0 frames are still arriving (see TeslaDashKitMapper).
    double commaConnected = 0;
    double changingLane = 0;
    // Tesla Autosteer actually controlling (DAS_autopilotState ACTIVE_*), separate from
    // adasOn, which is also true for TACC / cruise alone.
    double autosteerActive = 0;

    // Tyre pressure (bar), temperature (degC) and sensor battery (V) per wheel from
    // VCSEC_TPMSData; pressure -1, temperature -100 and battery -1 = no reading.
    double tpmsPressureFL = -1;
    double tpmsPressureFR = -1;
    double tpmsPressureRL = -1;
    double tpmsPressureRR = -1;
    double tpmsTempFL = -100;
    double tpmsTempFR = -100;
    double tpmsTempRL = -100;
    double tpmsTempRR = -100;
    double tpmsBattFL = -1;
    double tpmsBattFR = -1;
    double tpmsBattRL = -1;
    double tpmsBattRR = -1;

    // Closures from VCLEFT_doorStatus / VCRIGHT_doorStatus latch state: 1 while
    // the latch is anything but closed (opened, opening, ajar, closing), else 0.
    double doorOpenFL = 0;
    double doorOpenFR = 0;
    double doorOpenRL = 0;
    double doorOpenRR = 0;
    double trunkOpen = 0;
    // Powered liftgate angle in degrees from VCLEFT_liftgateStatus (mux 1);
    // 0 when closed or when the car has no powered liftgate.
    double trunkPosition = 0;
    // Frunk latch from VCFRONT_status (mux 0), same rule as the doors; it has no position.
    double frunkOpen = 0;

    // Cabin, from the vehicle bus. Mirrors 1 while folded or folding, else 0
    // (VCLEFT/VCRIGHT_mirrorFoldState). Seat heaters 0-3, the level the screen
    // asks for (UI_vehicleControl). Seat belts 0 empty or unknown, 1 occupied
    // but unbuckled, 2 buckled (VCLEFT_switchStatus mux 0, VCRIGHT_restraintStatus).
    double mirrorFoldedL = 0;
    double mirrorFoldedR = 0;
    double seatHeatFL = 0;
    double seatHeatFR = 0;
    double seatHeatRL = 0;
    double seatHeatRC = 0;
    double seatHeatRR = 0;
    double seatBeltFL = 0;
    double seatBeltFR = 0;
    double seatBeltRL = 0;
    double seatBeltRC = 0;
    double seatBeltRR = 0;

    // Driving data for the Sport dashboard. Cell voltage min/max (V, BMS_bmbMinMax mux 1); battery coolant inlet,
    // outside and cabin temperatures (degC); cabin humidity (%); wheel torque (Nm, at the axle: DI_torque);
    // longitudinal and lateral acceleration (m/s^2, RCM_inertial2); accelerator pedal (%); charge status
    // (BMS_uiChargeStatus: 0 disconnected, 1 no power, 2 about to charge, 3 charging, 4 complete, 5 stopped);
    // charge power the battery can take (kW, 0 when not available); traffic control type.
    double cellVoltMin = 0;
    double cellVoltMax = 0;
    double coolantBatIn = 0;
    double outsideTemp = 0;
    double cabinTemp = 0;
    double cabinHumidity = 0;
    double wheelTorque = 0;
    double accelLong = 0;
    double accelLat = 0;
    double accelPedal = 0;
    double chargeStatus = 0;
    double chargeLimit = 0;
    // What the stop line belongs to (DAS_road, Autopilot's traffic control): 0 none, 2 stop sign, 3 traffic light,
    // 14 all-way stop; others are yields, crosswalks, junctions. 0 also from sources that do not report it.
    double trafficControlType = 0;
    // Battery heating power the thermal controller is aiming for (kW, VCFRONT_vehicleStatus): above 0 while the
    // battery is preconditioned, by the car (Supercharger navigation) or by the DashKit's preheat command.
    double batteryHeatPower = 0;
    // Whether the DashKit is injecting its battery preheat request (DASHKIT_status): 1 on, 0 off, -1 not reported
    // (firmware without it, or another source).
    double dashkitPreheat = -1;
    // Whether the car is in Standard: the DashKit's sport kick-down injecting it over Chill (DASHKIT_status; the
    // car's UI_pedalMap keeps saying Chill meanwhile) or the car set to Standard (UI_pedalMap). 1 Standard,
    // 0 Chill, -1 neither reported.
    double dashkitKickdown = -1;
    // The car's own rated range (UI_range, 0x33A), km; 0 = not reported.
    double ratedRange = 0;
    // DC charger output (CP_dcChargeStatus, 0x29D), kW; 0 when not DC charging.
    double chargerPower = 0;
    // The DC charge is limited by the charging station: the delivered current is at the station's own current limit
    // (CP_dcChargeLimits, 0x27D, vehicle bus). 0 otherwise, and when that message is not in the DBC or not arriving.
    double chargeStationLimited = 0;
    // Multi-finger tap on the car's screen (UI_status2.UI_activeTouchPoints, 0x3DF, chassis bus): the most fingers
    // down during the last completed touch (3-5, else 0), and a counter that goes up once per completed tap, so the
    // app can tell a new tap from the same one read again.
    double gestureFingers = 0;
    double gestureSeq = 0;
    // The battery's own DC charge current target (BMS_chargeInfo.BMS_voltageRegCurrentTarget, 0x472), A: the pack
    // current follows it while the battery sets the rate. And the cell temperature the BMS heats the pack towards
    // for charging (BMS_thermalStatus.BMS_activeHeatCellTargetT, 0x312 page 1), degC. Both legacy Model Y vehicle bus
    // only; 0 = not reported.
    double chargeCurrentTarget = 0;
    double heatTargetT = 0;
    // Why the battery limits the DC charge current (BMS_chargeInfo.BMS_chargeCurrentLimitMode, 0x472): 6 while the car
    // said "Battery Temperature Low", 7 from the moment that warning cleared. Other values are not mapped yet.
    // -1 = not reported.
    double chargeLimitMode = -1;
    // Low-voltage system (PCS_dcdcRailStatus, 0x2B4): battery volts and DC-DC output, kW.
    double lvVoltage = 0;
    double lvPower = 0;
    // Someone in the car (UI_userPresent, 0x3B3): 1 yes, 0 no, -1 not reported.
    double userPresent = -1;
    // Autopilot's closest car ahead (DAS_carLog): in our lane, m (0 = none), its speed relative to ours, m/s, and the
    // closest in the lane to the left and to the right, m (0 = none).
    double leadDist = 0;
    double leadRelSpeed = 0;
    double leadLeftDist = 0;
    double leadRightDist = 0;

    // Vehicle VIN, empty until fully assembled by the mapper.
    static constexpr size_t VIN_LENGTH = 17;
    char vin[VIN_LENGTH + 1] = {};

    static constexpr size_t VIN_DOUBLE_COUNT = 3;
    static constexpr size_t VIN_OFFSET = 36;
    static constexpr size_t TPMS_OFFSET = VIN_OFFSET + VIN_DOUBLE_COUNT;
    static constexpr size_t TPMS_COUNT = 12;
    static constexpr size_t DOOR_OFFSET = TPMS_OFFSET + TPMS_COUNT;
    static constexpr size_t DOOR_COUNT = 7;
    // Append fields after closures to preserve all existing array indices.
    double ambientLightingAvailable = 0;
    double ambientLightingColor = 0;  // Packed RGB (0xRRGGBB).
    double ambientLightingBrightness = 0;
    static constexpr size_t AMBIENT_OFFSET = DOOR_OFFSET + DOOR_COUNT;
    static constexpr size_t CABIN_OFFSET = AMBIENT_OFFSET + 3;
    static constexpr size_t CABIN_COUNT = 12;
    static constexpr size_t DRIVE_OFFSET = CABIN_OFFSET + CABIN_COUNT;
    static constexpr size_t DRIVE_COUNT = 33;
    static constexpr size_t FIELD_COUNT = DRIVE_OFFSET + DRIVE_COUNT;

    void toArray(double* out) const {
        // Party bus
        out[0] = egoSteeringAngle;
        out[1] = egoSpeed;
        out[2] = leftBlinker;
        out[3] = rightBlinker;
        out[4] = gear;
        out[5] = adasOn;
        out[6] = leftBlindSpot;
        out[7] = rightBlindSpot;
        out[8] = fusedSpeedLimit;
        out[9] = stopLineDist;
        out[10] = trafficLightColor;
        out[11] = anyDoorOpen;
        out[12] = buckleStatus;
        out[13] = accSetSpeed;

        // Vehicle bus
        out[14] = fullPackEnergy;
        out[15] = nominalEnergyRemaining;
        out[16] = energyBuffer;
        out[17] = maxRegenPower;
        out[18] = maxDischargePower;
        out[19] = packVoltage;
        out[20] = packCurrent;
        out[21] = packTMin;
        out[22] = packTMax;
        out[23] = odometer;

        // Assist state
        out[24] = selfdriveActive;
        out[25] = experimentalMode;
        out[26] = madsActive;
        out[27] = changingLane;

        out[28] = acTemp;
        out[29] = acTempRight;
        out[30] = hvacFanLevel;
        out[31] = hvacPowerState;
        out[32] = hvacAcMode;
        out[33] = hvacRecirc;
        out[34] = hvacKeepClimateOn;
        out[35] = powerLevel;

        // VIN chars ride the double array as raw bit patterns, 8 bytes per
        // double; decoded by CanFrameDecoder.arrayToCarState.
        char padded[VIN_DOUBLE_COUNT * sizeof(double)] = {};
        std::memcpy(padded, vin, VIN_LENGTH);
        std::memcpy(out + VIN_OFFSET, padded, sizeof(padded));

        // TPMS (after VIN): pressures FL FR RL RR, temperatures FL FR RL RR, sensor batteries FL FR RL RR.
        out[TPMS_OFFSET + 0] = tpmsPressureFL;
        out[TPMS_OFFSET + 1] = tpmsPressureFR;
        out[TPMS_OFFSET + 2] = tpmsPressureRL;
        out[TPMS_OFFSET + 3] = tpmsPressureRR;
        out[TPMS_OFFSET + 4] = tpmsTempFL;
        out[TPMS_OFFSET + 5] = tpmsTempFR;
        out[TPMS_OFFSET + 6] = tpmsTempRL;
        out[TPMS_OFFSET + 7] = tpmsTempRR;
        out[TPMS_OFFSET + 8] = tpmsBattFL;
        out[TPMS_OFFSET + 9] = tpmsBattFR;
        out[TPMS_OFFSET + 10] = tpmsBattRL;
        out[TPMS_OFFSET + 11] = tpmsBattRR;

        // Closures (after TPMS): doors FL FR RL RR, trunk open, trunk position, frunk open.
        out[DOOR_OFFSET + 0] = doorOpenFL;
        out[DOOR_OFFSET + 1] = doorOpenFR;
        out[DOOR_OFFSET + 2] = doorOpenRL;
        out[DOOR_OFFSET + 3] = doorOpenRR;
        out[DOOR_OFFSET + 4] = trunkOpen;
        out[DOOR_OFFSET + 5] = trunkPosition;
        out[DOOR_OFFSET + 6] = frunkOpen;

        out[AMBIENT_OFFSET + 0] = ambientLightingAvailable;
        out[AMBIENT_OFFSET + 1] = ambientLightingColor;
        out[AMBIENT_OFFSET + 2] = ambientLightingBrightness;

        // Cabin (after ambient lighting): mirrors L R, seat heaters FL FR RL RC RR, seat belts FL FR RL RC RR.
        out[CABIN_OFFSET + 0] = mirrorFoldedL;
        out[CABIN_OFFSET + 1] = mirrorFoldedR;
        out[CABIN_OFFSET + 2] = seatHeatFL;
        out[CABIN_OFFSET + 3] = seatHeatFR;
        out[CABIN_OFFSET + 4] = seatHeatRL;
        out[CABIN_OFFSET + 5] = seatHeatRC;
        out[CABIN_OFFSET + 6] = seatHeatRR;
        out[CABIN_OFFSET + 7] = seatBeltFL;
        out[CABIN_OFFSET + 8] = seatBeltFR;
        out[CABIN_OFFSET + 9] = seatBeltRL;
        out[CABIN_OFFSET + 10] = seatBeltRC;
        out[CABIN_OFFSET + 11] = seatBeltRR;

        // Driving data (after the cabin), in the order declared above.
        const double drive[DRIVE_COUNT] = {cellVoltMin, cellVoltMax, coolantBatIn, outsideTemp, cabinTemp, cabinHumidity,
                                           wheelTorque, accelLong, accelLat, accelPedal, chargeStatus, chargeLimit,
                                           trafficControlType, batteryHeatPower, dashkitPreheat, dashkitKickdown,
                                           ratedRange, chargerPower, lvVoltage, lvPower, userPresent,
                                           leadDist, leadRelSpeed, leadLeftDist, leadRightDist, autosteerActive, commaConnected,
                                           chargeStationLimited, gestureFingers, gestureSeq,
                                           chargeCurrentTarget, heatTargetT, chargeLimitMode};
        for (size_t i = 0; i < DRIVE_COUNT; i++) out[DRIVE_OFFSET + i] = drive[i];
    }
};
