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
    explicit TeslaVinUpdater(int bus = 1) : bus_(bus) {}
    void update(const CANParsers& cp, CarState& cs) {
        if (seen_ == kAllSegments) return;
        for (size_t i = 0; i < kSegments.size(); i++) {
            if (seen_ & (1u << i)) continue;
            const Segment& seg = kSegments[i];

            uint64_t raw;
            if (!cp.getRaw(bus_, "VIN_info", seg.signal, &raw)) continue;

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
    int bus_;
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
// The body controllers' status messages (VCLEFT/VCRIGHT_doorStatus, VCFRONT_status, VCFRONT_sensors, VIN_info)
// are on both buses with the same contents and rate on a legacy Model Y. The DashKit mapper reads them on the
// chassis bus, whose CAN chip has filters to spare, leaving the vehicle bus chip's for messages only it carries.
static inline void updateClosures(const CANParsers& cp, CarState& cs) {
    cs.doorOpenFL = latchOpen(cp.get(0, "VCLEFT_doorStatus", "VCLEFT_frontLatchStatus"));
    cs.doorOpenRL = latchOpen(cp.get(0, "VCLEFT_doorStatus", "VCLEFT_rearLatchStatus"));
    cs.doorOpenFR = latchOpen(cp.get(0, "VCRIGHT_doorStatus", "VCRIGHT_frontLatchStatus"));
    cs.doorOpenRR = latchOpen(cp.get(0, "VCRIGHT_doorStatus", "VCRIGHT_rearLatchStatus"));
    cs.trunkOpen = latchOpen(cp.get(0, "VCRIGHT_doorStatus", "VCRIGHT_trunkLatchStatus"));
    // VCLEFT_liftgateStatus is multiplexed: the angle lives on mux 1. Keep the
    // last angle across mux-0 frames. Closed reads slightly negative on some cars.
    if (static_cast<int>(cp.get(1, "VCLEFT_liftgateStatus", "VCLEFT_liftgateStatusIndex")) == 1) {
        cs.trunkPosition = std::max(0.0, cp.get(1, "VCLEFT_liftgateStatus", "VCLEFT_liftgatePosition"));
    }
    // VCFRONT_status is multiplexed: the frunk latch lives on mux 0.
    if (static_cast<int>(cp.get(0, "VCFRONT_status", "VCFRONT_statusIndex")) == 0) {
        cs.frunkOpen = latchOpen(cp.get(0, "VCFRONT_status", "VCFRONT_frunkLatchStatus"));
    }
}

// VCLEFT/VCRIGHT_mirrorFoldState: 0 UNKNOWN, 1 FOLDED, 2 UNFOLDED, 3 FOLDING, 4 UNFOLDING.
static inline double mirrorFolded(double foldState) {
    int s = static_cast<int>(foldState);
    return (s == 1 || s == 3) ? 1.0 : 0.0;
}

static inline double seatBelt(bool occupied, bool buckled) {
    return buckled ? 2.0 : (occupied ? 1.0 : 0.0);
}

// Mirrors, seat heaters and seat belts, from the vehicle bus (DashKit forwards
// 0x102, 0x103, 0x273, 0x3C2 and 0x31A). The left body controller's switches
// (VCLEFT_switchStatus mux 0) read 1 OFF / 2 ON; the right one reports the
// passenger's occupancy (1 OCCUPIED) and its buckles (1 LATCHED).
static inline void updateCabin(const CANParsers& cp, CarState& cs) {
    cs.mirrorFoldedL = mirrorFolded(cp.get(0, "VCLEFT_doorStatus", "VCLEFT_mirrorFoldState"));
    cs.mirrorFoldedR = mirrorFolded(cp.get(0, "VCRIGHT_doorStatus", "VCRIGHT_mirrorFoldState"));

    cs.seatHeatFL = cp.get(1, "UI_vehicleControl", "UI_frontLeftSeatHeatReq");
    cs.seatHeatFR = cp.get(1, "UI_vehicleControl", "UI_frontRightSeatHeatReq");
    cs.seatHeatRL = cp.get(1, "UI_vehicleControl", "UI_rearLeftSeatHeatReq");
    cs.seatHeatRC = cp.get(1, "UI_vehicleControl", "UI_rearCenterSeatHeatReq");
    cs.seatHeatRR = cp.get(1, "UI_vehicleControl", "UI_rearRightSeatHeatReq");

    auto latched = [&](const char* sig) { return cp.get(1, "VCRIGHT_restraintStatus", sig) == 1.0; };
    cs.seatBeltFR = seatBelt(latched("VCRIGHT_frontOccupancyStatus"), latched("VCRIGHT_frontBuckleStatus"));
    if (static_cast<int>(cp.get(1, "VCLEFT_switchStatus", "VCLEFT_switchStatusIndex")) == 0) {
        auto on = [&](const char* sig) { return cp.get(1, "VCLEFT_switchStatus", sig) == 2.0; };
        cs.seatBeltFL = seatBelt(on("VCLEFT_frontOccupancySwitch"), on("VCLEFT_frontBuckleSwitch"));
        cs.seatBeltRL = seatBelt(on("VCLEFT_rearLeftOccupancySwitch"), on("VCLEFT_rearLeftBuckleSwitch"));
        cs.seatBeltRC = seatBelt(on("VCLEFT_rearCenterOccupancySwitch"), on("VCLEFT_rearCenterBuckleSwitch"));
        // Rear right: occupancy from the left controller, buckle from the right one.
        cs.seatBeltRR = seatBelt(on("VCLEFT_rearRightOccupancySwitch"), latched("VCRIGHT_rearRightBuckleStatus"));
    }
}

// A CP_dcChargeLimits frame older than this is gone; the same 2.5 s as the comma's own timeout.
constexpr std::chrono::milliseconds kChargeLimitsMaxAge{2500};
// BMS_chargeInfo (0x472) is a slow frame; older than this, its charge current target is gone.
constexpr std::chrono::milliseconds kChargeInfoMaxAge{5000};

// Driving data for the Sport dashboard. Each message is read on the bus where it is cheapest (checked against
// full-bus captures of a legacy Model Y): 0x108 runs at 10/s on the vehicle bus but 100/s on the chassis bus.
// Not used, because this DBC does not match the car: DI_temperature, DI_estimatedBrakeTemp, DI_limits.
// Upstream #304: pedal travel for Rive dashboards, with validity (raw 251..255 is outside the valid range).
static inline void updateAccelPedal(const CANParsers& cp, CarState& cs, int bus) {
    uint64_t raw = 0;
    // DI_systemStatus (0x118), byte 4, 0.4% per bit.
    const bool valid = cp.getRaw(bus, "DI_systemStatus", "DI_accelPedalPos", &raw, 8) && raw <= 250;
    cs.accelPedalAvailable = valid ? 1 : 0;
    cs.accelPedalPos = valid ? raw * 0.4 : 0;
}

static inline void updateDrive(const CANParsers& cp, CarState& cs) {
    if (static_cast<int>(cp.get(1, "BMS_bmbMinMax", "BMS_bmbMinMaxMultiplexer")) == 1) {
        cs.cellVoltMin = cp.get(1, "BMS_bmbMinMax", "BMS_brickVoltageMin");
        cs.cellVoltMax = cp.get(1, "BMS_bmbMinMax", "BMS_brickVoltageMax");
    }
    cs.coolantBatIn = cp.get(0, "VCFRONT_sensors", "VCFRONT_tempCoolantBatInlet");
    cs.outsideTemp = cp.get(0, "VCFRONT_sensors", "VCFRONT_tempAmbientFiltered");
    cs.cabinHumidity = cp.get(1, "VCRIGHT_thsStatus", "VCRIGHT_thsHumidity");
    // Mux 1 carries the interior estimate; raw 240 (80 degC) is SNA.
    if (static_cast<int>(cp.get(1, "VCRIGHT_logging1Hz", "VCRIGHT_logging1HzIndex")) == 1) {
        double t = cp.get(1, "VCRIGHT_logging1Hz", "VCRIGHT_cabinTempInterior");
        if (t < 80.0) cs.cabinTemp = t;
    }
    cs.wheelTorque = cp.get(1, "DI_torque", "DI_torqueActual");
    cs.accelLong = cp.get(0, "RCM_inertial2", "RCM_longitudinalAccel");
    cs.accelLat = cp.get(0, "RCM_inertial2", "RCM_lateralAccel");
    cs.accelPedal = cp.get(0, "DI_systemStatus", "DI_accelPedalPos");
    cs.chargeStatus = cp.get(1, "BMS_status", "BMS_uiChargeStatus");
    double limit = cp.get(1, "BMS_status", "BMS_chgPowerAvailable");
    cs.chargeLimit = limit < 511.0 ? limit : 0.0;  // raw 4095 (511.875 kW) = SNA
    if (static_cast<int>(cp.get(1, "VCFRONT_vehicleStatus", "VCFRONT_vehicleStatusMuxIndex")) == 1) {  // on mux 1
        cs.batteryHeatPower = cp.get(1, "VCFRONT_vehicleStatus", "VCFRONT_hpBattHeatingPowerTrgt") / 1000.0;
    }
    cs.chargerPower = cp.get(1, "CP_dcChargeStatus", "CP_evseOutputDcVoltage") *
                      cp.get(1, "CP_dcChargeStatus", "CP_evseOutputDcCurrent") / 1000.0;
    // Limited by the station when the delivered current sits at the station's instant current limit: a session the
    // car called "limited by charging station" delivered 184.0 to 184.2 A against a 184.0 to 184.5 A limit. Only the
    // legacy Model Y vehicle DBC has CP_dcChargeLimits; raw 4095 (2047.5 A) is SNA.
    const double outAmps = cp.get(1, "CP_dcChargeStatus", "CP_evseOutputDcCurrent");
    const double limAmps = cp.get(1, "CP_dcChargeLimits", "CP_evseInstantDcCurrentLimit");
    cs.chargeStationLimited = (limAmps > 0.0 && limAmps < 2047.0 && outAmps > 20.0 &&
                               outAmps >= limAmps - std::max(2.0, 0.015 * limAmps) &&
                               cp.fresh(1, "CP_dcChargeLimits", "CP_evseInstantDcCurrentLimit", kChargeLimitsMaxAge))
                                  ? 1.0 : 0.0;
    // The battery's own DC charge current target: during a cold-limited Supercharger session (car: "Battery
    // Temperature Low") the pack current followed it within 1 A from 156 A down to 133 A, while BMS_chgPowerAvailable
    // stayed at 259 kW. 0 when the frame is not arriving (not charging, or a DBC without 0x472).
    const double currentTarget = cp.get(1, "BMS_chargeInfo", "BMS_voltageRegCurrentTarget");
    cs.chargeCurrentTarget = (currentTarget > 0.0 && currentTarget < 2047.0 &&
                              cp.fresh(1, "BMS_chargeInfo", "BMS_voltageRegCurrentTarget", kChargeInfoMaxAge))
                                 ? currentTarget : 0.0;
    // Why the battery limits the current, from the same frame (values: car_state_fields.h): 6 for the whole cold-limited
    // part of that session, 7 from the second "Battery Temperature Low" cleared; the user mode beside it says 3 for
    // "Battery Almost Full".
    cs.chargeLimitMode = (cs.chargeCurrentTarget > 0.0) ? cp.get(1, "BMS_chargeInfo", "BMS_chargeCurrentLimitMode") : -1.0;
    cs.chargeUserLimitMode =
        (cs.chargeCurrentTarget > 0.0) ? cp.get(1, "BMS_chargeInfo", "BMS_userChargeCurrentLimitMode") : -1.0;
    // The cell temperature the BMS heats the pack to for charging, on page 1 of 0x312 (page 0 has other signals at
    // the same bits). 42.5-43 degC in that session with the pack at 19-26 degC. Kept between pages.
    if (static_cast<int>(cp.get(1, "BMS_thermalStatus", "BMS_thermalStatusMultiplexer")) == 1) {
        const double t = cp.get(1, "BMS_thermalStatus", "BMS_activeHeatCellTargetT");
        cs.heatTargetT = (t > 0.0 && t < 100.0) ? t : 0.0;  // raw 511 (102.75) reads as not reported
    }
    cs.lvVoltage = cp.get(1, "PCS_dcdcRailStatus", "PCS_dcdcLvBusVolt");
    cs.lvPower = cs.lvVoltage * cp.get(1, "PCS_dcdcRailStatus", "PCS_dcdcLvOutputCurrent") / 1000.0;
    uint64_t present = 0;
    if (cp.getRaw(1, "UI_vehicleControl2", "UI_userPresent", &present)) cs.userPresent = static_cast<double>(present);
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
    // Timed by decode, not by the car: the dark phase while blinking is ≈0.35 s (the lamp frames come on change), and
    // 600 ms leaves ≈250 ms for BLE delay between the OFF and next ON frame, so the dash stops 0.6 s after the last flash.
    static constexpr std::chrono::milliseconds HOLD{600};

    std::chrono::steady_clock::time_point lastOn{};
    bool seenOn = false;

    double update(double rawStatus) { return update(rawStatus, std::chrono::steady_clock::now()); }

    double update(double rawStatus, std::chrono::steady_clock::time_point now) {
        bool lampOn = static_cast<int>(rawStatus) == 1;  // 1=ON
        if (lampOn) {
            lastOn = now;
            seenOn = true;
        }
        bool blinking = seenOn && (now - lastOn) <= HOLD;
        if (!blinking) return 0.0;
        return lampOn ? 2.0 : 1.0;
    }
};

// Drive-arc badge. iqpilot Chill/Experimental replaces stock TACC whenever a comma is present.
// 1. AUTOPILOT — DAS_autopilotState ACTIVE_* (not AVAILABLE).
// 2. CHILL / EXPERIMENTAL — comma present and cruise engaged. Cruise is DI_cruiseState
//    ENABLED, STANDSTILL, or OVERRIDE, or COMMA_active with a real vCruise (1..254).
//    Bit 1 picks the name. This beats MADS, and it is never TACC.
// 3. LATERAL — COMMA_mads with no engaged cruise.
// 4. TACC — that same cruise with no comma present.
// 5. hidden — comma present and DI_cruiseState STANDBY is this, unless COMMA_active has a real vCruise.
inline const char* teslaAssistLabel(const CarState& cs) {
    const bool realSet = cs.accSetSpeed > 0.5 && cs.accSetSpeed < 255.0;
    const bool stockCruise = cs.adasOn > 0.0 && cs.autosteerActive == 0.0;
    const bool commaCruise = cs.selfdriveActive > 0.0 && realSet;
    const bool cruise = stockCruise || commaCruise;
    if (cs.autosteerActive > 0.0) return "AUTOPILOT";
    if (cs.commaConnected > 0.0 && cruise) return cs.experimentalMode > 0.0 ? "EXPERIMENTAL" : "CHILL";
    if (cs.madsActive > 0.0) return "LATERAL";
    if (cruise) return "TACC";
    return "";
}

// DI_locStatus / DI_state frames arrive on the party bus, which is only present while a comma is connected.
// A DI_cruiseState older than this is no longer the car's state; the same 2.5 s as the comma's own timeout.
constexpr std::chrono::milliseconds kCruiseFrameMaxAge{2500};
inline bool cruiseFresh(const CANParsers& cp, int bus, const char* msg, uint64_t* di) {
    // getRaw first: it also records the message for the CAN filter, which must not depend on the frame's age.
    const bool value = cp.getRaw(bus, msg, "DI_cruiseState", di);
    return value && cp.fresh(bus, msg, "DI_cruiseState", kCruiseFrameMaxAge);
}

// Multi-finger taps on the car's screen. UI_status2 (0x3DF, chassis bus on both the legacy Model Y and Juniper)
// carries how many fingers are on the screen, at about 2.5 Hz. A tap is complete when the count drops back to 0;
// the most fingers seen during it is the tap. Taps of 3-5 fingers count (1-2 are ordinary use of the screen).
// The same frame read again changes nothing, so this is safe to run on every update.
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

class TeslaDashKitMapper : public CarStateMapper {
public:
    void update(const CANParsers &cp, CarState &cs) override {
        updateAccelPedal(cp, cs, 0);
        cs.egoSteeringAngle = cp.get(0, "SCCM_steeringAngleSensor", "SCCM_steeringAngle");
        cs.gear = cp.get(0, "DI_systemStatus", "DI_gear");
        cs.egoSpeed = cp.get(0, "DI_speed", "DI_uiSpeed");
        // Stock TACC is the cruise stalk, DI_cruiseState on DI_locStatus (0x286, party bus: only while a comma is connected).
        // A Nov 30 drive had DAS_accState ACC_ON for 90% of the time while the stalk was STANDBY
        // for 29 min: ACC_ON is "Autopilot ready", not control. ENABLED (2), STANDSTILL (3) and
        // OVERRIDE (4) are engaged. PRE_FAULT / PRE_CANCEL are not; this drive did not use them.
        // ACC_ON / ACC_HOLD are not an engagement source while a 0x286 frame is fresh (within 2.5 s).
        // Without one (never sent, or stopped when the comma was unplugged) they count with a real set speed.
        double ap = cp.get(0, "DAS_status", "DAS_autopilotState");
        double set = cp.get(0, "DAS_control", "DAS_setSpeed");
        bool realSet = set > 0.5 && set < 255.0;
        uint64_t di = 0;
        bool gotDi = false;
        for (int bus : {0, 2, 3}) {
            if (cruiseFresh(cp, bus, "DI_locStatus", &di) || cruiseFresh(cp, bus, "DI_state", &di)) {
                gotDi = true;
                break;
            }
        }
        // Without a fresh stalk frame (the comma is unplugged, or never plugged in), lane keeping on (DAS_lssState
        // LKA 2 or ELK 3) is the cruise signal: it is on with cruise and off on standby. ACC_ON is only "Autopilot
        // ready" and does not count.
        const double lss = cp.get(0, "DAS_status2", "DAS_lssState");
        const bool laneKeep = (lss == 2.0 || lss == 3.0) && cp.fresh(0, "DAS_status2", "DAS_lssState", kCruiseFrameMaxAge);
        bool tacc = gotDi ? (di == 2 || di == 3 || di == 4) : laneKeep;
        bool autosteer = ap >= 3.0 && ap <= 6.0;  // ACTIVE_*, not AVAILABLE (2)
        cs.adasOn = (tacc || autosteer) ? 1.0 : 0.0;
        cs.autosteerActive = autosteer ? 1.0 : 0.0;
        // DAS_setSpeed follows the car's speed, not the stalk's set point (on a legacy Model Y it reads about the speed
        // while cruising, and 2 km/h at a stop). Only the stalk frame, with the comma's party bus, is a set speed here.
        cs.accSetSpeed = (tacc && realSet && gotDi) ? set : 0.0;

        cs.leftBlindSpot = cp.get(0, "DAS_status", "DAS_blindSpotRearLeft");
        cs.rightBlindSpot = cp.get(0, "DAS_status", "DAS_blindSpotRearRight");
        cs.fusedSpeedLimit = cp.get(0, "DAS_status", "DAS_fusedSpeedLimit");
        // Autopilot's closest car in our lane and in each next lane (DAS_carLog 0x5D9, mux 4, about once a second;
        // 0 = none). Other muxes leave the last values.
        if (static_cast<int>(cp.get(0, "DAS_carLog", "DAS_carLogMultiplexer")) == 4) {
            cs.leadDist = cp.get(0, "DAS_carLog", "DAS_closestInLaneTargetDx");
            cs.leadRelSpeed = cs.leadDist > 0 ? cp.get(0, "DAS_carLog", "DAS_closestInLaneTargetVxRel") : 0;
            cs.leadLeftDist = cp.get(0, "DAS_carLog", "DAS_closestLeftLaneTargetDx");
            cs.leadRightDist = cp.get(0, "DAS_carLog", "DAS_closestRightLaneTargetDx");
        }
        cs.trafficLightColor = cp.get(0, "DAS_road", "DAS_trafficLightColor");
        cs.stopLineDist = cp.get(0, "DAS_road", "DAS_stopLineDist");  // metres, 254 = none
        cs.trafficControlType = cp.get(0, "DAS_road", "DAS_controlType");

        // DASHKIT_status (0x7F3, bus 1; app-only, from the DashKit once a second and on a change).
        uint64_t preheat = 0;
        if (cp.getRaw(1, "DASHKIT_status", "DASHKIT_preheat", &preheat)) cs.dashkitPreheat = static_cast<double>(preheat);
        // Standard: the DashKit's kick-down (UI_pedalMap stays Chill meanwhile) or the car itself set to Standard.
        uint64_t kickdown = 0, pedalMap = 0;
        bool kd = cp.getRaw(1, "DASHKIT_status", "DASHKIT_kickdown", &kickdown);
        bool pm = cp.getRaw(1, "UI_powertrainControl", "UI_pedalMap", &pedalMap);  // 0x334: 0 Chill, 1 Standard
        if (kd || pm) cs.dashkitKickdown = (kd && kickdown) || (pm && pedalMap == 1) ? 1 : 0;
        // The car's rated range: 0x33A bits 0-9 in miles (UI_ratedRange in the per-bus DBC, UI_expectedRange in bus_1).
        uint64_t range = 0;
        if (cp.getRaw(1, "UI_range", "UI_ratedRange", &range) || cp.getRaw(1, "UI_rangeSOC", "UI_expectedRange", &range))
            cs.ratedRange = range * 1.609344;

        // openpilot state from the comma 3X. The DashKit relays its 0x7F0 frames as app-only
        // frames (not in the firmware used-message list; the CAN filter subscribes because this
        // read runs). Whether a comma is there is DASHKIT_comma: the DashKit clears it 2 s after
        // the comma's last status, and DASHKIT_status itself comes once a second (older than 2.5 s:
        // the DashKit is gone too).
        uint64_t commaActive = 0, commaExp = 0, commaLane = 0, commaMads = 0, commaCruise = 0;
        if (cp.getRaw(1, "COMMA_status", "COMMA_active", &commaActive)) {
            cp.getRaw(1, "COMMA_status", "COMMA_experimental", &commaExp);
            cp.getRaw(1, "COMMA_status", "COMMA_laneChange", &commaLane);
            cp.getRaw(1, "COMMA_status", "COMMA_mads", &commaMads);
            cp.getRaw(1, "COMMA_status", "COMMA_vCruise", &commaCruise);
        }
        uint64_t comma = 0;
        const bool live = cp.getRaw(1, "DASHKIT_status", "DASHKIT_comma", &comma) && comma &&
                          cp.fresh(1, "DASHKIT_status", "DASHKIT_comma", std::chrono::milliseconds(2500));
        if (!live) commaActive = commaExp = commaLane = commaMads = 0;
        // COMMA_active is only "controlling" with a real set speed. The C3X sends vCruise 255
        // (V_CRUISE_UNSET) and can set the active bit while openpilot is merely available.
        // 0 and 255 are never a set speed. experimentalMode is the personality, not engagement.
        const bool commaSet = commaCruise > 0 && commaCruise < 255;
        const bool commaEngaged = commaActive > 0 && commaSet;
        cs.selfdriveActive = commaEngaged ? 1.0 : 0.0;
        cs.experimentalMode = static_cast<double>(commaExp);
        cs.changingLane = static_cast<double>(commaLane);
        cs.madsActive = static_cast<double>(commaMads);  // fork lateral, not Tesla Autosteer
        cs.commaConnected = live ? 1.0 : 0.0;
        if (commaEngaged) cs.accSetSpeed = static_cast<double>(commaCruise);

        cs.leftBlinker = leftBlinkerHold_.update(
            cp.get(1, "VCLEFT_lightStatus", "VCLEFT_turnSignalStatus"));
        cs.rightBlinker = rightBlinkerHold_.update(
            cp.get(1, "VCRIGHT_lightStatus", "VCRIGHT_turnSignalStatus"));


        // VCFRONT_status is multiplexed: VCFRONT_anyDoorOpen lives on mux 0
        if (static_cast<int>(cp.get(0, "VCFRONT_status", "VCFRONT_statusIndex")) == 0) {
            cs.anyDoorOpen = cp.get(0, "VCFRONT_status", "VCFRONT_anyDoorOpen");
        }

        // VCLEFT_switchStatus is multiplexed: VCLEFT_frontBuckleSwitch lives on mux 0
        if (static_cast<int>(cp.get(1, "VCLEFT_switchStatus", "VCLEFT_switchStatusIndex")) == 0) {
            cs.buckleStatus = cp.get(1, "VCLEFT_switchStatus", "VCLEFT_frontBuckleSwitch") == 2.0 ? 1.0 : 0.0;
        }

        updateClosures(cp, cs);
        updateCabin(cp, cs);
        updateDrive(cp, cs);

        // Climate setpoint temperature (degC) from the vehicle bus.
        cs.acTemp = cp.get(1, "UI_hvacRequest", "UI_hvacReqTempSetpointLeft");
        cs.acTempRight = cp.get(1, "UI_hvacRequest", "UI_hvacReqTempSetpointRight");
        cs.hvacFanLevel = cp.get(1, "UI_hvacRequest", "UI_hvacReqBlowerSegment");
        cs.hvacPowerState = cp.get(1, "UI_hvacRequest", "UI_hvacReqUserPowerState");
        cs.hvacAcMode = cp.get(1, "UI_hvacRequest", "UI_hvacReqACDisable");
        cs.hvacRecirc = cp.get(1, "UI_hvacRequest", "UI_hvacReqRecirc");
        cs.hvacKeepClimateOn = cp.get(1, "UI_hvacRequest", "UI_hvacReqKeepClimateOn");

        updateVehicleBus(cp, cs);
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
    TeslaVinUpdater vin_{0};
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
        // DI_cruiseState: 1 STANDBY is available but not controlling. Engaged is 2 ENABLED,
        // 3 STANDSTILL (held at a light), 4 OVERRIDE. STANDBY is available, not control.
        double cruise = cp.get(1, "DI_state", "DI_cruiseState");
        cs.adasOn = (cruise == 2.0 || cruise == 3.0 || cruise == 4.0) ? 1.0 : 0.0;
        double ap = cp.get(0, "DAS_status", "DAS_autopilotState");
        cs.autosteerActive = (ap >= 3.0 && ap <= 6.0) ? 1.0 : 0.0;
        double dig = cp.get(1, "DI_state", "DI_digitalSpeed");
        if (cs.adasOn > 0 && dig > 0.5 && dig < 255.0) cs.accSetSpeed = dig;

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
