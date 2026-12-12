#pragma once

#include <algorithm>
#include <array>
#include <chrono>
#include <cstdint>
#include <cstring>
#include <string>

#include "car/car_state_mapper.h"

// Assembles CarState::vin from VIN_info (0x405) on the vehicle bus. The VIN
// arrives as three muxed segments in any order; each is read as unscaled bits
// because the 56-bit VIN signals are wider than double's 53-bit mantissa, so
// the normal cp.get() path would silently corrupt the top byte(s).
class TeslaVinUpdater {
public:
    void update(const CANParsers& cp, CarState& cs) {
        if (seen_ == kAllSegments) return;
        for (size_t i = 0; i < kSegments.size(); i++) {
            if (seen_ & (1u << i)) continue;
            const Segment& seg = kSegments[i];

            uint64_t raw;
            if (!cp.getRaw(1, "VIN_info", seg.signal, &raw)) continue;

            char chars[7];
            for (int b = 0; b < 7; b++) chars[b] = static_cast<char>(raw >> (8 * b));

            bool valid = true;
            for (int b = 0; b < seg.textStart; b++) valid &= chars[b] == '\0';
            for (int b = seg.textStart; b < 7; b++) valid &= isVinChar(chars[b]);
            if (!valid) continue;

            std::memcpy(pending_ + seg.vinOffset, chars + seg.textStart, 7 - seg.textStart);
            seen_ |= 1u << i;
        }
        if (seen_ == kAllSegments) {
            std::memcpy(cs.vin, pending_, CarState::VIN_LENGTH);
        }
    }

private:
    struct Segment {
        const char* signal;
        int textStart;   // first payload byte; earlier bytes must be zero
        int vinOffset;
    };

    static constexpr std::array<Segment, 3> kSegments{{
        {"VIN_A405", 4, 0},
        {"VIN_B405", 0, 3},
        {"VIN_C405", 0, 10},
    }};
    static constexpr uint8_t kAllSegments = 0b111;

    // ISO 3779: digits and letters except I, O, Q.
    static bool isVinChar(char c) {
        if (c >= '0' && c <= '9') return true;
        if (c >= 'A' && c <= 'Z') return c != 'I' && c != 'O' && c != 'Q';
        return false;
    }

    uint8_t seen_ = 0;
    char pending_[CarState::VIN_LENGTH] = {};
};

static inline void updateAccelPedal(const CANParsers& cp, CarState& cs, int bus) {
    uint64_t raw = 0;
    // DI_systemStatus (0x118), byte 4, 0.4% per bit. 251..255 are outside the valid range.
    const bool valid = cp.getRaw(bus, "DI_systemStatus", "DI_accelPedalPos", &raw, 8) && raw <= 250;
    cs.accelPedalAvailable = valid ? 1 : 0;
    cs.accelPedalPos = valid ? raw * 0.4 : 0;
}

static inline double powerLevel(const CarState& cs) {
    if (cs.packVoltage <= 0 || cs.maxDischargePower <= 0 || cs.maxRegenPower <= 0) return 0;
    double kw = cs.packVoltage * cs.packCurrent / 1000.0;
    double limit = kw >= 0 ? cs.maxDischargePower : cs.maxRegenPower;
    return std::clamp(kw / limit, -1.0, 1.0) * 100.0;
}

// VCLEFT/VCRIGHT_*LatchStatus: 0 SNA, 1 OPENED, 2 CLOSED, 3 CLOSING, 4 OPENING,
// 5 AJAR, 6 TIMEOUT, 7 DEFAULT, 8 FAULT. Open until the latch reports closed;
// unknown/fault states read as closed so a stale bus doesn't light a warning.
static inline double latchOpen(double latchStatus) {
    int s = static_cast<int>(latchStatus);
    return (s == 1 || s == 3 || s == 4 || s == 5) ? 1.0 : 0.0;
}

// Per-door, trunk and frunk latch state plus the powered-liftgate angle, from
// the vehicle bus (DashKit forwards 0x102, 0x103, 0x142 and 0x2E1).
static inline void updateClosures(const CANParsers& cp, CarState& cs) {
    cs.doorOpenFL = latchOpen(cp.get(1, "VCLEFT_doorStatus", "VCLEFT_frontLatchStatus"));
    cs.doorOpenRL = latchOpen(cp.get(1, "VCLEFT_doorStatus", "VCLEFT_rearLatchStatus"));
    cs.doorOpenFR = latchOpen(cp.get(1, "VCRIGHT_doorStatus", "VCRIGHT_frontLatchStatus"));
    cs.doorOpenRR = latchOpen(cp.get(1, "VCRIGHT_doorStatus", "VCRIGHT_rearLatchStatus"));
    cs.trunkOpen = latchOpen(cp.get(1, "VCRIGHT_doorStatus", "VCRIGHT_trunkLatchStatus"));
    // VCLEFT_liftgateStatus is multiplexed: the angle lives on mux 1. Keep the
    // last angle across mux-0 frames. Closed reads slightly negative on some cars.
    if (static_cast<int>(cp.get(1, "VCLEFT_liftgateStatus", "VCLEFT_liftgateStatusIndex")) == 1) {
        cs.trunkPosition = std::max(0.0, cp.get(1, "VCLEFT_liftgateStatus", "VCLEFT_liftgatePosition"));
    }
    // VCFRONT_status is multiplexed: the frunk latch lives on mux 0.
    if (static_cast<int>(cp.get(1, "VCFRONT_status", "VCFRONT_statusIndex")) == 0) {
        cs.frunkOpen = latchOpen(cp.get(1, "VCFRONT_status", "VCFRONT_frunkLatchStatus"));
    }
}

static inline void updateVehicleBus(const CANParsers& cp, CarState& cs) {
    // Vehicle bus specific signals
    // BMS_energyStatus is multiplexed: mux 0 has pack/remaining energy, mux 1 has energyBuffer
    int muxIdx = static_cast<int>(cp.get(1, "BMS_energyStatus", "BMS_energyStatusIndex"));
    if (muxIdx == 0) {
        cs.fullPackEnergy = cp.get(1, "BMS_energyStatus", "BMS_nominalFullPackEnergy");
        cs.nominalEnergyRemaining = cp.get(1, "BMS_energyStatus", "BMS_nominalEnergyRemaining");
    } else if (muxIdx == 1) {
        cs.energyBuffer = cp.get(1, "BMS_energyStatus", "BMS_energyBuffer");
    }
    cs.maxRegenPower = cp.get(1, "BMS_powerAvailable", "BMS_maxRegenPower");
    cs.maxDischargePower = cp.get(1, "BMS_powerAvailable", "BMS_maxDischargePower");
    cs.packVoltage = cp.get(1, "BMS_hvBusStatus", "BMS_packVoltage");
    cs.packCurrent = cp.get(1, "BMS_hvBusStatus", "BMS_packCurrent");
    cs.powerLevel = powerLevel(cs);
    // BMS_bmbMinMax is multiplexed: mux 0 (THERM) carries the thermistor min/max
    // temps. Only update on that mux so other muxes don't zero out the last reading.
    if (static_cast<int>(cp.get(1, "BMS_bmbMinMax", "BMS_bmbMinMaxMultiplexer")) == 0) {
        cs.packTMin = cp.get(1, "BMS_bmbMinMax", "BMS_thermistorTMin");
        cs.packTMax = cp.get(1, "BMS_bmbMinMax", "BMS_thermistorTMax");
    }
    cs.odometer = cp.get(1, "DI_odometerStatus", "DI_odometer");

    constexpr auto ambient = "UI_ambientLightingCtrls";
    uint64_t brightness = 0;
    if (cp.getRaw(1, ambient, "UI_ambientLightingBrightness", &brightness, 7)) {
        const auto red = static_cast<uint32_t>(cp.get(1, ambient, "UI_ambientLightingRed"));
        const auto green = static_cast<uint32_t>(cp.get(1, ambient, "UI_ambientLightingGreen"));
        const auto blue = static_cast<uint32_t>(cp.get(1, ambient, "UI_ambientLightingBlue"));
        cs.ambientLightingColor = (red << 16) | (green << 8) | blue;
        cs.ambientLightingBrightness = brightness;
        cs.ambientLightingAvailable = 1;
    }
}


// Turns the lamp-only turn-signal status (0=OFF, 1=ON, 2=FAULT, 3=SNA) into
// the party-bus tri-state (0=off, 1=blinking/lamp off, 2=blinking/lamp on).
struct BlinkerHold {
    static constexpr std::chrono::milliseconds HOLD{1000};

    std::chrono::steady_clock::time_point lastOn{};
    bool seenOn = false;

    double update(double rawStatus) {
        bool lampOn = static_cast<int>(rawStatus) == 1;  // 1=ON
        auto now = std::chrono::steady_clock::now();
        if (lampOn) {
            lastOn = now;
            seenOn = true;
        }
        bool blinking = seenOn && (now - lastOn) <= HOLD;
        if (!blinking) return 0.0;
        return lampOn ? 2.0 : 1.0;
    }
};

// 3-5 finger taps on the car's screen (UI_status2): a tap ends when the finger count drops to 0.
class TapGesture {
public:
    void update(const CANParsers& cp, int bus, CarState& cs) {
        double points = cp.get(bus, "UI_status2", "UI_activeTouchPoints");
        if (points >= 1.0 && points <= 10.0) {
            if (points > peak_) peak_ = points;
            return;
        }
        if (points == 0.0 && peak_ > 0.0) {
            if (peak_ >= 3.0 && peak_ <= 5.0) {
                cs.gestureFingers = peak_;
                cs.gestureSeq += 1.0;
            }
            peak_ = 0.0;
        }
    }

private:
    double peak_ = 0.0;
};

static inline void updateCharging(const CANParsers& cp, CarState& cs) {
    cs.chargeStatus = cp.get(1, "BMS_status", "BMS_uiChargeStatus");
    const double limit = cp.get(1, "BMS_status", "BMS_chgPowerAvailable");
    cs.chargeLimit = limit < 511.0 ? limit : 0.0;  // raw 4095 (511.875 kW) = not available

    if (static_cast<int>(cp.get(1, "VCFRONT_vehicleStatus", "VCFRONT_vehicleStatusMuxIndex")) == 1) {
        cs.batteryHeatPower = cp.get(1, "VCFRONT_vehicleStatus", "VCFRONT_hpBattHeatingPowerTrgt") / 1000.0;
    }

    const double outAmps = cp.get(1, "CP_dcChargeStatus", "CP_evseOutputDcCurrent");
    cs.chargerPower = cp.fresh(1, "CP_dcChargeStatus", "CP_evseOutputDcCurrent", std::chrono::milliseconds{2500})
                          ? cp.get(1, "CP_dcChargeStatus", "CP_evseOutputDcVoltage") * outAmps / 1000.0 : 0.0;
    // At the station's limit: within 1.5 % (at least 2 A) of it; 2047 A = not available.
    const double limAmps = cp.get(1, "CP_dcChargeLimits", "CP_evseInstantDcCurrentLimit");
    cs.chargeStationLimited = limAmps > 0.0 && limAmps < 2047.0 && outAmps > 20.0 &&
                              outAmps >= limAmps - std::max(2.0, 0.015 * limAmps) &&
                              cp.fresh(1, "CP_dcChargeLimits", "CP_evseInstantDcCurrentLimit", std::chrono::milliseconds{2500})
                                  ? 1.0 : 0.0;

    const double target = cp.get(1, "BMS_chargeInfo", "BMS_voltageRegCurrentTarget");
    cs.chargeCurrentTarget = target > 0.0 && target < 2047.0 &&
                             cp.fresh(1, "BMS_chargeInfo", "BMS_voltageRegCurrentTarget", std::chrono::milliseconds{5000})
                                 ? target : 0.0;
    cs.chargeLimitMode = cs.chargeCurrentTarget > 0.0 ? cp.get(1, "BMS_chargeInfo", "BMS_chargeCurrentLimitMode") : -1.0;

    if (static_cast<int>(cp.get(1, "BMS_thermalStatus", "BMS_thermalStatusMultiplexer")) == 1) {
        const double t = cp.get(1, "BMS_thermalStatus", "BMS_activeHeatCellTargetT");
        cs.heatTargetT = t > 0.0 && t < 100.0 ? t : 0.0;
    }

    cs.ratedRange = cp.get(1, "UI_range", "UI_ratedRange") * 1.609344;  // miles
}

static inline void updateBatteryPower(const CANParsers& cp, CarState& cs) {
    if (static_cast<int>(cp.get(1, "BMS_bmbMinMax", "BMS_bmbMinMaxMultiplexer")) == 1) {
        cs.cellVoltMin = cp.get(1, "BMS_bmbMinMax", "BMS_brickVoltageMin");
        cs.cellVoltMax = cp.get(1, "BMS_bmbMinMax", "BMS_brickVoltageMax");
    }
    // VCFRONT_sensors (0x321) is on the chassis bus only.
    cs.coolantBatIn = cp.get(0, "VCFRONT_sensors", "VCFRONT_tempCoolantBatInlet");
    cs.lvVoltage = cp.get(1, "PCS_dcdcRailStatus", "PCS_dcdcLvBusVolt");
    cs.lvPower = cs.lvVoltage * cp.get(1, "PCS_dcdcRailStatus", "PCS_dcdcLvOutputCurrent") / 1000.0;
    cs.wheelTorque = cp.get(1, "DI_torque", "DI_torqueActual");
}

static inline void updateCabin(const CANParsers& cp, CarState& cs) {
    const double outside = cp.get(0, "VCFRONT_sensors", "VCFRONT_tempAmbientFiltered");
    if (outside < 80.0) cs.outsideTemp = outside;  // raw 0xFF (87.5 degC) = not available
    cs.cabinHumidity = cp.get(1, "VCRIGHT_thsStatus", "VCRIGHT_thsHumidity");
    if (static_cast<int>(cp.get(1, "VCRIGHT_logging1Hz", "VCRIGHT_logging1HzIndex")) == 1) {
        const double t = cp.get(1, "VCRIGHT_logging1Hz", "VCRIGHT_cabinTempInterior");
        if (t < 80.0) cs.cabinTemp = t;  // raw 0xFF (87.5 degC) = not available
    }
    uint64_t present = 0;
    if (cp.getRaw(1, "UI_vehicleControl2", "UI_userPresent", &present)) cs.userPresent = static_cast<double>(present);

    // mirrorFoldState: 0 unknown, 1 folded, 2 unfolded, 3 folding, 4 unfolding.
    const auto folded = [](double state) { return state == 1.0 || state == 3.0 ? 1.0 : 0.0; };
    cs.mirrorFoldedL = folded(cp.get(1, "VCLEFT_doorStatus", "VCLEFT_mirrorFoldState"));
    cs.mirrorFoldedR = folded(cp.get(1, "VCRIGHT_doorStatus", "VCRIGHT_mirrorFoldState"));

    cs.seatHeatFL = cp.get(1, "UI_vehicleControl", "UI_frontLeftSeatHeatReq");
    cs.seatHeatFR = cp.get(1, "UI_vehicleControl", "UI_frontRightSeatHeatReq");
    cs.seatHeatRL = cp.get(1, "UI_vehicleControl", "UI_rearLeftSeatHeatReq");
    cs.seatHeatRC = cp.get(1, "UI_vehicleControl", "UI_rearCenterSeatHeatReq");
    cs.seatHeatRR = cp.get(1, "UI_vehicleControl", "UI_rearRightSeatHeatReq");

    // The left body controller's switches read 1 off / 2 on (VCLEFT_switchStatus mux 0); the right one
    // reports the passenger's occupancy (1 occupied) and its buckles (1 latched).
    const auto belt = [](bool occupied, bool buckled) { return buckled ? 2.0 : occupied ? 1.0 : 0.0; };
    const auto right = [&](const char* sig) { return cp.get(1, "VCRIGHT_restraintStatus", sig) == 1.0; };
    cs.seatBeltFR = belt(right("VCRIGHT_frontOccupancyStatus"), right("VCRIGHT_frontBuckleStatus"));
    if (static_cast<int>(cp.get(1, "VCLEFT_switchStatus", "VCLEFT_switchStatusIndex")) == 0) {
        const auto left = [&](const char* sig) { return cp.get(1, "VCLEFT_switchStatus", sig) == 2.0; };
        cs.seatBeltFL = belt(left("VCLEFT_frontOccupancySwitch"), left("VCLEFT_frontBuckleSwitch"));
        cs.seatBeltRL = belt(left("VCLEFT_rearLeftOccupancySwitch"), left("VCLEFT_rearLeftBuckleSwitch"));
        cs.seatBeltRC = belt(left("VCLEFT_rearCenterOccupancySwitch"), left("VCLEFT_rearCenterBuckleSwitch"));
        // Rear right: occupancy from the left controller, buckle from the right one.
        cs.seatBeltRR = belt(left("VCLEFT_rearRightOccupancySwitch"), right("VCRIGHT_rearRightBuckleStatus"));
    }
}

static inline void updateDriving(const CANParsers& cp, CarState& cs) {
    // DAS_carLog mux 4 comes about once a second; other muxes leave the last values.
    if (static_cast<int>(cp.get(0, "DAS_carLog", "DAS_carLogMultiplexer")) == 4) {
        cs.leadDist = cp.get(0, "DAS_carLog", "DAS_closestInLaneTargetDx");
        cs.leadRelSpeed = cs.leadDist > 0 ? cp.get(0, "DAS_carLog", "DAS_closestInLaneTargetVxRel") : 0;
        cs.leadLeftDist = cp.get(0, "DAS_carLog", "DAS_closestLeftLaneTargetDx");
        cs.leadRightDist = cp.get(0, "DAS_carLog", "DAS_closestRightLaneTargetDx");
    }
    cs.trafficControlType = cp.get(0, "DAS_road", "DAS_controlType");
    cs.accelLong = cp.get(0, "RCM_inertial2", "RCM_longitudinalAccel");
    cs.accelLat = cp.get(0, "RCM_inertial2", "RCM_lateralAccel");
    const double ap = cp.get(0, "DAS_status", "DAS_autopilotState");
    cs.autosteerActive = ap >= 3.0 && ap <= 5.0 ? 1.0 : 0.0;  // ACTIVE_NOMINAL, ACTIVE_RESTRICTED, ACTIVE_NAV
}

class TeslaDashKitMapper : public CarStateMapper {
public:
    void update(const CANParsers &cp, CarState &cs) override {
        updateAccelPedal(cp, cs, 0);
        cs.egoSteeringAngle = cp.get(0, "SCCM_steeringAngleSensor", "SCCM_steeringAngle");
        cs.gear = cp.get(0, "DI_systemStatus", "DI_gear");
        cs.egoSpeed = cp.get(0, "DI_speed", "DI_uiSpeed");
        cs.adasOn = cp.get(0, "DAS_status2", "DAS_lssState") >= 2.0 ? 1.0 : 0.0;

        // TODO: Invalid in case of DashKit. Look for an equivalent.
        cs.accSetSpeed = cp.get(0, "DI_state", "DI_digitalSpeed");

        cs.leftBlindSpot = cp.get(0, "DAS_status", "DAS_blindSpotRearLeft");
        cs.rightBlindSpot = cp.get(0, "DAS_status", "DAS_blindSpotRearRight");
        cs.fusedSpeedLimit = cp.get(0, "DAS_status", "DAS_fusedSpeedLimit");
        cs.trafficLightColor = cp.get(0, "DAS_road", "DAS_trafficLightColor");
        cs.stopLineDist = cp.get(0, "DAS_road", "DAS_stopLineDist");

        cs.leftBlinker = leftBlinkerHold_.update(
            cp.get(1, "VCLEFT_lightStatus", "VCLEFT_turnSignalStatus"));
        cs.rightBlinker = rightBlinkerHold_.update(
            cp.get(1, "VCRIGHT_lightStatus", "VCRIGHT_turnSignalStatus"));


        // VCFRONT_status is multiplexed: VCFRONT_anyDoorOpen lives on mux 0
        if (static_cast<int>(cp.get(1, "VCFRONT_status", "VCFRONT_statusIndex")) == 0) {
            cs.anyDoorOpen = cp.get(1, "VCFRONT_status", "VCFRONT_anyDoorOpen");
        }

        // VCLEFT_switchStatus is multiplexed: VCLEFT_frontBuckleSwitch lives on mux 0
        if (static_cast<int>(cp.get(1, "VCLEFT_switchStatus", "VCLEFT_switchStatusIndex")) == 0) {
            cs.buckleStatus = cp.get(1, "VCLEFT_switchStatus", "VCLEFT_frontBuckleSwitch") == 2.0 ? 1.0 : 0.0;
        }

        updateClosures(cp, cs);

        // Climate setpoint temperature (degC) from the vehicle bus.
        cs.acTemp = cp.get(1, "UI_hvacRequest", "UI_hvacReqTempSetpointLeft");
        cs.acTempRight = cp.get(1, "UI_hvacRequest", "UI_hvacReqTempSetpointRight");
        cs.hvacFanLevel = cp.get(1, "UI_hvacRequest", "UI_hvacReqBlowerSegment");
        cs.hvacPowerState = cp.get(1, "UI_hvacRequest", "UI_hvacReqUserPowerState");
        cs.hvacAcMode = cp.get(1, "UI_hvacRequest", "UI_hvacReqACDisable");
        cs.hvacRecirc = cp.get(1, "UI_hvacRequest", "UI_hvacReqRecirc");
        cs.hvacKeepClimateOn = cp.get(1, "UI_hvacRequest", "UI_hvacReqKeepClimateOn");

        updateVehicleBus(cp, cs);
        updateCharging(cp, cs);
        updateBatteryPower(cp, cs);
        updateCabin(cp, cs);
        updateDriving(cp, cs);
        vin_.update(cp, cs);
        // TPMS: pressures come from mux 5 (all four wheels, 0.025 bar resolution);
        // temperatures and sensor battery voltages from muxes 0-3 (one sensor each). Their per-sensor pressure is
        // coarser (0.05 bar) and would alternate with mux 5, so it is not used.
        // Fields keep their last value until a frame carries that wheel again.
        // getRaw fails until a frame has been seen; get() would read 0 and look like mux 0.
        uint64_t tpmsIndex = 0;
        if (cp.getRaw(1, "VCSEC_TPMSData", "VCSEC_TPMSDataIndex", &tpmsIndex)) {
            if (tpmsIndex == 5) {
                double* pressures[4] = {&cs.tpmsPressureFL, &cs.tpmsPressureFR, &cs.tpmsPressureRL, &cs.tpmsPressureRR};
                static const char* const kP[4] = {"FL", "FR", "RL", "RR"};
                for (int w = 0; w < 4; w++) {
                    double v = cp.get(1, "VCSEC_TPMSData", std::string("VCSEC_TPMSPressure") + kP[w]);
                    if (v >= 0.5 && v < 6.36) *pressures[w] = v;
                }
            } else if (tpmsIndex <= 3) {
                // Mux 0 RR, 1 RL, 2 FR, 3 FL (verified against mux 5 in CAN logs).
                double* tempOfMux[4] = {&cs.tpmsTempRR, &cs.tpmsTempRL, &cs.tpmsTempFR, &cs.tpmsTempFL};
                double t = cp.get(1, "VCSEC_TPMSData", "VCSEC_TPMSTemperature" + std::to_string(tpmsIndex));
                if (t < 214.5) *tempOfMux[tpmsIndex] = t;
                double* battOfMux[4] = {&cs.tpmsBattRR, &cs.tpmsBattRL, &cs.tpmsBattFR, &cs.tpmsBattFL};
                double v = cp.get(1, "VCSEC_TPMSData", "VCSEC_TPMSBatVoltage" + std::to_string(tpmsIndex));
                if (v < 4.045) *battOfMux[tpmsIndex] = v;  // raw 0xFF (4.05 V) = not available
            }
        }
        tap_.update(cp, 0, cs);
    }

private:
    TapGesture tap_;
    BlinkerHold leftBlinkerHold_;
    BlinkerHold rightBlinkerHold_;
    TeslaVinUpdater vin_;
};

// New-gen Model Y (Juniper) with new_gen_juniper.dbc on both buses:
// 0 = chassis, 1 = vehicle.
class TeslaJuniperMapper : public CarStateMapper {
public:
    void update(const CANParsers &cp, CarState &cs) override {
        updateAccelPedal(cp, cs, 0);
        cs.egoSteeringAngle = cp.get(1, "SCCM_steeringAngleSensor", "SCCM_steeringAngle");
        cs.gear = cp.get(0, "DI_systemStatus", "DI_gear");
        cs.egoSpeed = cp.get(0, "DI_speed", "DI_uiSpeed");
        cs.adasOn = cp.get(1, "DI_state", "DI_cruiseState") == 2.0 ? 1.0 : 0.0;
        cs.accSetSpeed = cp.get(1, "DI_state", "DI_digitalSpeed");

        cs.leftBlindSpot = cp.get(0, "DAS_status", "DAS_blindSpotRearLeft");
        cs.rightBlindSpot = cp.get(0, "DAS_status", "DAS_blindSpotRearRight");
        cs.fusedSpeedLimit = cp.get(0, "DAS_status", "DAS_fusedSpeedLimit");
        // DAS_road is static on Juniper: no traffic light or stop line data.

        cs.leftBlinker = leftBlinkerHold_.update(
            cp.get(1, "VCLEFT_lightStatus", "VCLEFT_turnSignalStatus"));
        cs.rightBlinker = rightBlinkerHold_.update(
            cp.get(1, "VCRIGHT_lightStatus", "VCRIGHT_turnSignalStatus"));

        if (static_cast<int>(cp.get(1, "VCFRONT_status", "VCFRONT_statusIndex")) == 0) {
            cs.anyDoorOpen = cp.get(1, "VCFRONT_status", "VCFRONT_anyDoorOpen");
        }
        if (static_cast<int>(cp.get(1, "VCLEFT_switchStatus", "VCLEFT_switchStatusIndex")) == 0) {
            cs.buckleStatus = cp.get(1, "VCLEFT_switchStatus", "VCLEFT_frontBuckleSwitch") == 2.0 ? 1.0 : 0.0;
        }

        cs.acTemp = cp.get(0, "UI_hvacRequest", "UI_hvacReqTempSetpointLeft");
        cs.acTempRight = cp.get(0, "UI_hvacRequest", "UI_hvacReqTempSetpointRight");
        cs.hvacFanLevel = cp.get(0, "UI_hvacRequest", "UI_hvacReqBlowerSegment");
        cs.hvacPowerState = cp.get(0, "UI_hvacRequest", "UI_hvacReqUserPowerState");
        cs.hvacAcMode = cp.get(0, "UI_hvacRequest", "UI_hvacReqACDisable");
        cs.hvacRecirc = cp.get(0, "UI_hvacRequest", "UI_hvacReqRecirc");
        cs.hvacKeepClimateOn = cp.get(0, "UI_hvacRequest", "UI_hvacReqKeepClimateOn");

        updateVehicleBus(cp, cs);
        vin_.update(cp, cs);
        tap_.update(cp, 0, cs);
    }

private:
    TapGesture tap_;
    BlinkerHold leftBlinkerHold_;
    BlinkerHold rightBlinkerHold_;
    TeslaVinUpdater vin_;
};
