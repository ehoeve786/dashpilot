// Host-run test for the Sport dashboard's driving data in the Tesla DashKit mapper (updateDrive in
// bridge/car/cars/tesla.h). Frames are real ones from a legacy Model Y's full-bus capture, decoded with the DBCs the
// app ships. Run by ctest with the chassis-bus and vehicle-bus DBC paths.

#include "common/vehicle_decoder.h"

#include <cmath>
#include <cstdio>
#include <fstream>
#include <iterator>
#include <chrono>
#include <string>
#include <thread>
#include <vector>

static int failures = 0;
#define CHECK(cond)                                                          \
    do {                                                                     \
        if (!(cond)) {                                                       \
            std::printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, #cond);      \
            failures++;                                                      \
        }                                                                    \
    } while (0)

static bool near(double a, double b) { return std::fabs(a - b) < 1e-6; }

static std::vector<uint8_t> hex(const char* s) {
    std::vector<uint8_t> out;
    for (; s[0] && s[1]; s += 2) out.push_back(static_cast<uint8_t>(std::stoi(std::string(s, 2), nullptr, 16)));
    return out;
}

int main(int argc, char** argv) {
    if (argc != 3) return 1;
    std::ifstream chassisFile(argv[1]), vehicleFile(argv[2]);
    const std::string chassis{std::istreambuf_iterator<char>(chassisFile), {}};
    const std::string vehicle{std::istreambuf_iterator<char>(vehicleFile), {}};
    CHECK(!chassis.empty() && !vehicle.empty());
    VehicleDecoder decoder({chassis, vehicle}, {0, 1}, "dashkit");
    const auto& cs = decoder.state();
    auto feed = [&](int bus, uint32_t id, const char* data) {
        auto d = hex(data);
        decoder.updateFrame(bus, id, d.data(), d.size());
        decoder.updateMapper();
    };

    feed(1, 0x332, "f8197d061724");                 // BMS_bmbMinMax mux 0 (thermistors): cells untouched
    CHECK(cs.cellVoltMin == 0 && cs.cellVoltMax == 0);
    feed(1, 0x332, "f9197d061724");                 // mux 1
    CHECK(near(cs.cellVoltMin, 3.322) && near(cs.cellVoltMax, 3.324));
    feed(0, 0x321, "2a7aa8660266d00e");             // VCFRONT_sensors (chassis bus)
    CHECK(near(cs.coolantBatIn, 29.25) && near(cs.outsideTemp, 11.0));
    feed(1, 0x383, "971829004be0600c");             // VCRIGHT_thsStatus
    CHECK(cs.cabinHumidity == 20);
    feed(1, 0x2B3, "016d6c6f606b6e74");             // VCRIGHT_logging1Hz mux 1
    CHECK(near(cs.cabinTemp, 15.5));
    feed(1, 0x2B3, "016d6cf0606b6e74");             // raw 240 = SNA: keeps the last reading
    CHECK(near(cs.cabinTemp, 15.5));
    feed(1, 0x2B3, "026d6c10606b6e74");             // another mux: ignored
    CHECK(near(cs.cabinTemp, 15.5));
    feed(0, 0x111, "e6ffacff99e91034");             // RCM_inertial2
    CHECK(near(cs.accelLong, -0.0325) && near(cs.accelLat, -0.105));
    feed(0, 0x118, "ca6a950066c88004");             // DI_systemStatus
    CHECK(near(cs.accelPedal, 40.8));
    feed(1, 0x108, "00c20e1a0ade0025");             // DI_torque
    CHECK(cs.wheelTorque == 646);
    feed(1, 0x212, "1804004082ff07c4");             // BMS_status driving: charge power SNA
    CHECK(cs.chargeStatus == 2 && cs.chargeLimit == 0);
    feed(1, 0x212, "19dc4341130c01a6");             // Supercharging at 65 kW
    CHECK(cs.chargeStatus == 3 && near(cs.chargeLimit, 67.0));

    // DAS_road: stop line in metres, and what it belongs to.
    feed(0, 0x25D, "18160e384610");                 // stop sign, 14 m
    CHECK(cs.trafficControlType == 2 && cs.stopLineDist == 14 && cs.trafficLightColor == 0);
    feed(0, 0x25D, "181c1c2b4004");                 // traffic light, yellow, 28 m
    CHECK(cs.trafficControlType == 3 && cs.stopLineDist == 28 && cs.trafficLightColor == 3);
    feed(0, 0x25D, "0000fe000000");                 // nothing ahead
    CHECK(cs.trafficControlType == 0 && cs.stopLineDist == 254);

    // VCFRONT_vehicleStatus mux 1: battery heating power target (frames from a drive to a Supercharger).
    feed(1, 0x3A1, "29d240e53c005050");             // not heating
    CHECK(cs.batteryHeatPower == 0);
    // DASHKIT_status: the DashKit's preheat injection, unknown until it reports.
    CHECK(cs.dashkitPreheat == -1);
    feed(1, 0x7F3, "01");
    CHECK(cs.dashkitPreheat == 1);
    feed(1, 0x7F3, "00");
    CHECK(cs.dashkitPreheat == 0);
    // Bit 1: kick-down injecting Standard.
    CHECK(cs.dashkitKickdown == 0);
    feed(1, 0x7F3, "02");
    CHECK(cs.dashkitKickdown == 1 && cs.dashkitPreheat == 0);
    feed(1, 0x7F3, "03");
    CHECK(cs.dashkitKickdown == 1 && cs.dashkitPreheat == 1);
    feed(1, 0x3A1, "29fa408f3c88d02a");             // preconditioning, 6.8 kW
    CHECK(near(cs.batteryHeatPower, 6.8));
    feed(1, 0x3A1, "e84d00ca0078425d");             // mux 0 (other signals on the same bits): value kept
    CHECK(near(cs.batteryHeatPower, 6.8));
    CHECK(cs.ratedRange == 0);
    feed(1, 0x33A, "e2c049c2bf8f0000");             // 226 mi (bits 0-9)
    CHECK(near(cs.ratedRange, 226 * 1.609344));
    CHECK(cs.userPresent == -1 && cs.chargerPower == 0);
    feed(1, 0x2B4, "3906ff0db601");                 // 15.93 V, 43.8 A out of the DC-DC
    CHECK(near(cs.lvVoltage, 15.93) && near(cs.lvPower, 15.93 * 43.8 / 1000));
    feed(1, 0x3B3, "808004308000a889");             // someone in the car
    CHECK(cs.userPresent == 1);
    feed(1, 0x3B3, "808040328000a889");             // nobody
    CHECK(cs.userPresent == 0);
    feed(1, 0x29D, "e803e51300");                   // made up: 125 A (0.125 A/bit) at 373.0 V
    CHECK(std::fabs(cs.chargerPower - 125 * 5093 * 0.0732422 / 1000) < 1e-3);
    // Limited by the charging station. Real frames from a session the car called "limited by charging station": 184.1 A
    // delivered against a 184.5 A instant limit (CP_dcChargeLimits, 0x27D). Only the legacy vehicle DBC has that message.
    const bool hasLimits = vehicle.find("CP_dcChargeLimits") != std::string::npos;
    feed(1, 0x27D, "e142017e31118b8b");
    feed(1, 0x29D, "c105e51300");
    CHECK(cs.chargeStationLimited == (hasLimits ? 1 : 0));
    feed(1, 0x29D, "b004e51300");                   // made up: 150 A delivered, the station would give 184.5 A
    CHECK(cs.chargeStationLimited == 0);
    feed(1, 0x29D, "c105e51300");
    CHECK(cs.chargeStationLimited == (hasLimits ? 1 : 0));
    feed(1, 0x27D, "e142017e3111fbff");             // limit raw 4095 = SNA
    CHECK(cs.chargeStationLimited == 0);
    feed(1, 0x27D, "e142017e31118b8b");
    CHECK(cs.chargeStationLimited == (hasLimits ? 1 : 0));
    std::this_thread::sleep_for(std::chrono::milliseconds(2600));  // the limits frame stops arriving
    feed(1, 0x29D, "c105e51300");
    CHECK(cs.chargeStationLimited == 0);
    // The battery's charge current target and charge heating target. 0x312 pages are real frames from a cold-limited
    // Supercharger session (car: "Battery Temperature Low"); the 0x472 frame is built for 133 A, that session's last
    // target. Only the legacy vehicle DBC has these layouts; the single DBC reads 0.
    const bool hasChargeInfo = vehicle.find("BMS_voltageRegCurrentTarget") != std::string::npos;
    CHECK(cs.chargeCurrentTarget == 0 && cs.heatTargetT == 0);
    CHECK(cs.chargeLimitMode == -1);
    feed(1, 0x472, "000ab13832000000");
    CHECK(near(cs.chargeCurrentTarget, hasChargeInfo ? 133.0 : 0.0));
    CHECK(cs.chargeLimitMode == (hasChargeInfo ? 6 : -1));
    feed(1, 0x472, "FF9981383A00FF07");             // real: the frame where the cold limit ended, mode 6 -> 7, 204.5 A
    CHECK(cs.chargeLimitMode == (hasChargeInfo ? 7 : -1));
    CHECK(near(cs.chargeCurrentTarget, hasChargeInfo ? 204.5 : 0.0));
    feed(1, 0x472, "FF9981383200FF07");             // real: the frame before it, mode 6
    CHECK(cs.chargeLimitMode == (hasChargeInfo ? 6 : -1));
    CHECK(cs.chargeUserLimitMode == (hasChargeInfo ? 2 : -1));  // user mode 2 beside mode 6
    feed(1, 0x472, "FF9981383B00FF07");             // made up from it: mode 7 with user mode 3 ("Battery Almost Full")
    CHECK(cs.chargeLimitMode == (hasChargeInfo ? 7 : -1) && cs.chargeUserLimitMode == (hasChargeInfo ? 3 : -1));
    feed(1, 0x472, "FF9981382200FF07");             // made up: mode 4 (the 20 A hold at 99.4-100 %), user mode 2
    CHECK(cs.chargeLimitMode == (hasChargeInfo ? 4 : -1));
    feed(1, 0x472, "0000003868000000");             // target 0 (not charging): both not reported
    CHECK(cs.chargeLimitMode == -1 && cs.chargeUserLimitMode == -1);
    feed(1, 0x472, "FF9981383200FF07");
    feed(1, 0x312, "C184C81430213A01");             // page 1: heat target 43.0 degC
    CHECK(near(cs.heatTargetT, hasChargeInfo ? 43.0 : 0.0));
    feed(1, 0x312, "2CDDE94F27811314");             // page 0: the target is kept
    CHECK(near(cs.heatTargetT, hasChargeInfo ? 43.0 : 0.0));
    feed(1, 0x472, "00ffbf3832000000");             // target raw 4095 = SNA
    CHECK(cs.chargeCurrentTarget == 0 && cs.chargeLimitMode == -1);
    feed(1, 0x472, "000ab13832000000");
    std::this_thread::sleep_for(std::chrono::milliseconds(5100));  // the charge info frame stops arriving
    feed(1, 0x29D, "c105e51300");
    CHECK(cs.chargeCurrentTarget == 0 && cs.chargeLimitMode == -1);
    feed(0, 0x5D9, "f42e80b6264f7220");             // DAS_carLog mux 4: 46.9 m ahead in our lane, 38.7 left, 36.9 right
    CHECK(near(cs.leadDist, 46.9375) && near(cs.leadRelSpeed, 519 * 0.1 - 51.1));
    CHECK(near(cs.leadLeftDist, 38.6875) && near(cs.leadRightDist, 36.9375));
    feed(0, 0x5D9, "4415d80200e89220");             // mux 4 again: nobody to the left
    CHECK(near(cs.leadDist, 21.25) && cs.leadLeftDist == 0);
    feed(0, 0x5D9, "c4070000000000f0");             // mux 4: a car 7.75 m ahead, relative speed bits 0
    feed(0, 0x5D9, "0200000000000000");             // another mux: values kept
    CHECK(near(cs.leadDist, 7.75));

    // Multi-finger tap: UI_status2 (0x3DF, chassis bus), real frames from a 3-finger tap on this car.
    CHECK(cs.gestureFingers == 0 && cs.gestureSeq == 0);
    feed(0, 0x3DF, "0000C20002C80113");             // no fingers
    feed(0, 0x3DF, "0000C20302C80113");             // 3 fingers down
    CHECK(cs.gestureSeq == 0);                       // not complete until they lift
    feed(0, 0x3DF, "0000C20302C80113");             // the same frame again
    feed(0, 0x3DF, "0000C20002C80113");             // lifted: one 3-finger tap
    CHECK(cs.gestureFingers == 3 && cs.gestureSeq == 1);
    feed(0, 0x3DF, "0000C20002C80113");             // still lifted: no new tap
    CHECK(cs.gestureSeq == 1);
    feed(0, 0x3DF, "0000C20102C80113");             // a 1-finger touch is ordinary screen use
    feed(0, 0x3DF, "0000C20002C80113");
    CHECK(cs.gestureFingers == 3 && cs.gestureSeq == 1);
    feed(0, 0x3DF, "0000C20302C80113");             // 3, then 4 before lifting: a 4-finger tap
    feed(0, 0x3DF, "0000C20402C80113");
    feed(0, 0x3DF, "0000C20002C80113");
    CHECK(cs.gestureFingers == 4 && cs.gestureSeq == 2);

    // Turn signal: the lamp frames come on change (≈0.35 s phases while blinking). The hold bridges a dark phase, also
    // one stretched by BLE delay, and ends 0.6 s after the last flash.
    {
        using ms = std::chrono::milliseconds;
        const auto t0 = std::chrono::steady_clock::now();
        BlinkerHold b;
        CHECK(b.update(0, t0) == 0.0);                               // never on: off
        CHECK(b.update(1, t0) == 2.0);                               // lamp on
        CHECK(b.update(0, t0 + ms(350)) == 1.0);                     // dark phase: still blinking
        CHECK(b.update(1, t0 + ms(700)) == 2.0);
        CHECK(b.update(0, t0 + ms(1250)) == 1.0);                    // 550 ms dark (BLE delay): still blinking
        CHECK(b.update(0, t0 + ms(1350)) == 0.0);                    // 650 ms after the last flash: stopped
    }

    if (failures) {
        std::printf("%d check(s) failed\n", failures);
        return 1;
    }
    std::printf("tesla_drive_mapper_test: all checks passed\n");
    return 0;
}
