#pragma once

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// Typed struct passed to Swift — no index guessing like the Android double[] approach.
typedef struct {
    // Party bus (ADAS)
    double egoSteeringAngle;
    double egoSpeed;
    double leftBlinker;
    double rightBlinker;
    double gear;
    double adasOn;
    double leftBlindSpot;
    double rightBlindSpot;
    double fusedSpeedLimit;
    double stopLineDist;
    double trafficLightColor;
    double anyDoorOpen;
    double buckleStatus;
    double accSetSpeed;

    // Vehicle bus (BMS/Power)
    double fullPackEnergy;
    double nominalEnergyRemaining;
    double energyBuffer;
    double maxRegenPower;
    double maxDischargePower;
    double packVoltage;
    double packCurrent;
    double packTMin;
    double packTMax;
    double odometer;
    double acTemp;
    double acTempRight;
    double hvacFanLevel;
    double hvacPowerState;
    double hvacAcMode;
    double hvacRecirc;
    double hvacKeepClimateOn;
    double powerLevel;

    // Assist state. No current data source sets these.
    double madsActive;
    double selfdriveActive;
    double experimentalMode;
    double commaConnected;
    double changingLane;
    double autosteerActive;

    // TPMS: pressure (bar, -1 = none), temperature (degC, -100 = none) and sensor battery (V, -1 = none) per wheel.
    double tpmsPressureFL;
    double tpmsPressureFR;
    double tpmsPressureRL;
    double tpmsPressureRR;
    double tpmsTempFL;
    double tpmsTempFR;
    double tpmsTempRL;
    double tpmsTempRR;
    double tpmsBattFL;
    double tpmsBattFR;
    double tpmsBattRL;
    double tpmsBattRR;

    // Closures: doors/trunk 0/1 (1 = latch not closed), trunk angle in degrees.
    double doorOpenFL;
    double doorOpenFR;
    double doorOpenRL;
    double doorOpenRR;
    double trunkOpen;
    double trunkPosition;
    double frunkOpen;

    double ambientLightingAvailable;
    uint32_t ambientLightingColor;
    double ambientLightingBrightness;

    // Cabin: mirrors folded 0/1, seat heaters 0-3, seat belts 0 empty, 1 unbuckled, 2 buckled.
    double mirrorFoldedL;
    double mirrorFoldedR;
    double seatHeatFL;
    double seatHeatFR;
    double seatHeatRL;
    double seatHeatRC;
    double seatHeatRR;
    double seatBeltFL;
    double seatBeltFR;
    double seatBeltRL;
    double seatBeltRC;
    double seatBeltRR;

    // Driving data: see CarState in car/car_state.h.
    double cellVoltMin;
    double cellVoltMax;
    double coolantBatIn;
    double outsideTemp;
    double cabinTemp;
    double cabinHumidity;
    double wheelTorque;
    double accelLong;
    double accelLat;
    double accelPedal;
    double chargeStatus;
    double chargeLimit;
    double trafficControlType;
    double batteryHeatPower;
    double dashkitPreheat;
    double dashkitKickdown;
    double ratedRange;
    double chargerPower;
    double chargeStationLimited;
    double lvVoltage;
    double lvPower;
    double userPresent;
    double leadDist;
    double leadRelSpeed;
    double leadLeftDist;
    double leadRightDist;
    // Multi-finger taps on the car's screen (TapGesture in car/cars/tesla.h): gestureSeq counts each completed 3-5
    // finger tap, gestureFingers is the finger count of the latest one.
    double gestureFingers;
    double gestureSeq;
    // BMS charge current target (A) and charge heating target (degC); legacy Model Y only, 0 = not reported.
    double chargeCurrentTarget;
    double heatTargetT;
    // BMS charge current limit reason (6 = cold battery); -1 = not reported.
    double chargeLimitMode;
} BridgeCarState;

// Vehicle decoder
void* bridge_create_vehicle_decoder(const char** dbcContents, const int* busIndices, int count, const char* vehicleType);
void  bridge_destroy_vehicle_decoder(void* decoder);

// Per-frame decode (DashKit BLE path): feed one raw CAN frame into the decoder
// and read back the updated car state.
// One BLE packet: each of its frames, then the state once (VehicleDecoder::addPacketFrame).
void bridge_add_can_frame(void* decoder, int bus, uint32_t address, const uint8_t* data, int len);
void bridge_finish_can_packet(void* decoder, BridgeCarState* out);

// DashKit CAN subscription: writes the CAN filter payload for this decoder's
// vehicle (the ids its mapper reads) into `out` and returns its length. Returns
// 0 if there is nothing to subscribe to or it does not fit in `capacity`.
int bridge_can_filter_payload(void* decoder, uint8_t* out, int capacity);

#ifdef __cplusplus
}
#endif
