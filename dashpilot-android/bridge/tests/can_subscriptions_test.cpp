// Host-run unit tests for DashKit CAN subscription discovery
// (repo/bridge/car/can_subscriptions.h): the (bus, id) list the app writes to
// the DashKit's CAN filter is whatever the vehicle's mapper reads. Runs against
// the DBC files the apps ship. Built by CMakeLists.txt when not configuring for
// Android:
//   cmake -B build-host -S . && cmake --build build-host && ctest --test-dir build-host

#include "car/can_subscriptions.h"
#include "car/cars/tesla.h"

#include <algorithm>
#include <cstdio>
#include <fstream>
#include <map>
#include <regex>
#include <sstream>
#include <string>

static int failures = 0;

#define CHECK(cond)                                                          \
    do {                                                                     \
        if (!(cond)) {                                                       \
            std::printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, #cond);      \
            failures++;                                                      \
        }                                                                    \
    } while (0)

namespace {

using Subs = std::vector<std::pair<int, uint32_t>>;

std::string readFile(const std::string& path) {
    std::ifstream f(path);
    std::stringstream ss;
    ss << f.rdbuf();
    return ss.str();
}

// Message name -> id, straight from the DBC text.
std::map<std::string, uint32_t> messageIds(const std::string& dbc) {
    std::map<std::string, uint32_t> ids;
    std::regex bo(R"(BO_ (\d+) (\w+):)");
    for (auto it = std::sregex_iterator(dbc.begin(), dbc.end(), bo); it != std::sregex_iterator(); ++it) {
        ids[(*it)[2]] = static_cast<uint32_t>(std::stoul((*it)[1]));
    }
    return ids;
}

struct Rig {
    std::string dbc;
    std::map<std::string, uint32_t> ids;
    CANParsers cp;

    explicit Rig(const std::string& file) : dbc(readFile(std::string(DBC_DIR) + "/" + file)), ids(messageIds(dbc)) {
        CHECK(!dbc.empty());
        // Both DashKit buses share one DBC, as in config_dashkit.json / config_juniper.json.
        cp.addBus(0, dbc);
        cp.addBus(1, dbc);
        cp.buildCache();
    }

    bool has(const Subs& subs, int bus, const std::string& message) const {
        auto it = ids.find(message);
        if (it == ids.end()) return false;
        return std::find(subs.begin(), subs.end(), std::make_pair(bus, it->second)) != subs.end();
    }
};

void dashkit_mapper_subscribes_to_what_it_reads() {
    Rig rig("bus_1_tesla_vehicle.dbc");
    TeslaDashKitMapper mapper;
    Subs subs = probeCanSubscriptions(rig.cp, mapper);

    // Chassis bus.
    for (const char* m : {"SCCM_steeringAngleSensor", "DI_systemStatus", "DI_speed", "DAS_status",
                          "DAS_road", "DAS_control", "RCM_inertial2", "VCFRONT_status", "VCFRONT_sensors",
                          "VCLEFT_doorStatus", "VCRIGHT_doorStatus", "VIN_info", "DAS_carLog"}) {
        CHECK(rig.has(subs, 0, m));
    }
    // Vehicle bus.
    for (const char* m : {"VCLEFT_lightStatus", "VCRIGHT_lightStatus",
                          "VCLEFT_switchStatus", "UI_hvacRequest", "BMS_energyStatus",
                          "BMS_powerAvailable", "BMS_hvBusStatus", "BMS_bmbMinMax", "DI_odometerStatus",
                          "VCSEC_TPMSData",
                          "VCLEFT_liftgateStatus", "UI_ambientLightingCtrls", "VCRIGHT_restraintStatus",
                          "UI_vehicleControl", "COMMA_status", "DI_torque",
                          "BMS_status", "VCRIGHT_logging1Hz", "VCRIGHT_thsStatus", "VCFRONT_vehicleStatus", "DASHKIT_status", "UI_powertrainControl", "UI_rangeSOC",
                          "CP_dcChargeStatus", "PCS_dcdcRailStatus", "UI_vehicleControl2"}) {
        CHECK(rig.has(subs, 1, m));
    }
    // 0x7F0 is not in the firmware used-message list. It is forwarded only
    // because the mapper reads COMMA_status and this list is what the app writes.
    CHECK(rig.ids.at("COMMA_status") == 0x7F0);
    CHECK(rig.has(subs, 1, "COMMA_status"));
    // DAS_status2 (lane keeping, DAS_lssState) is read for the TACC fallback without a stalk frame.
    CHECK(rig.has(subs, 0, "DAS_status2"));
    // Nothing else: a message the mapper stops reading leaves the list too.
    CHECK(rig.has(subs, 0, "UI_status2"));               // multi-finger taps
    CHECK(subs.size() == 42);
    // Messages only read once a frame has arrived are still found on an empty
    // parser (muxed TPMS and liftgate, the VIN, ambient lighting).
    CHECK(rig.has(subs, 1, "VCSEC_TPMSData") && rig.has(subs, 0, "VIN_info"));
    // Per bus: the other bus's copy is not subscribed.
    CHECK(!rig.has(subs, 1, "VCFRONT_status") && !rig.has(subs, 1, "DI_systemStatus"));
    CHECK(std::is_sorted(subs.begin(), subs.end()));
}

// The legacy Model Y loads one DBC per bus (config_dashkit.json). Its mapper must find every message there under
// the same id as in the single DBC, or that message silently drops out of the subscription.
void legacy_per_bus_dbcs_give_the_same_list() {
    Rig one("bus_1_tesla_vehicle.dbc");
    TeslaDashKitMapper a;
    Subs want = probeCanSubscriptions(one.cp, a);
    // Only the legacy vehicle DBC has CP_dcChargeLimits (0x27D), the station's current limit behind "limited by the
    // charging station"; the single DBC does not, so the legacy list has extra messages.
    want.emplace_back(1, 0x27D);
    // Also only there: BMS_chargeInfo (0x472, the battery's charge current target) and the multiplexed
    // BMS_thermalStatus (0x312, its charge heating target); the single DBC's 0x312 layout has neither signal.
    want.emplace_back(1, 0x312);
    want.emplace_back(1, 0x472);
    std::sort(want.begin(), want.end());

    CANParsers cp;
    cp.addBus(0, readFile(std::string(DBC_DIR) + "/tesla_legacy_model_y_chassis.dbc"));
    cp.addBus(1, readFile(std::string(DBC_DIR) + "/tesla_legacy_model_y_vehicle.dbc"));
    cp.buildCache();
    TeslaDashKitMapper b;
    Subs got = probeCanSubscriptions(cp, b);
    CHECK(got == want);
    for (const auto& s : want) {
        if (std::find(got.begin(), got.end(), s) == got.end()) std::printf("  missing: bus %d id 0x%03X\n", s.first, s.second);
    }
}

void juniper_mapper_has_its_own_list() {
    Rig rig("new_gen_juniper.dbc");
    TeslaJuniperMapper mapper;
    Subs subs = probeCanSubscriptions(rig.cp, mapper);
    CHECK(rig.has(subs, 0, "DI_systemStatus") && rig.has(subs, 0, "UI_hvacRequest"));
    CHECK(rig.has(subs, 1, "SCCM_steeringAngleSensor") && rig.has(subs, 1, "VIN_info"));
    CHECK(!rig.has(subs, 1, "UI_hvacRequest"));          // chassis bus only on Juniper
    CHECK(subs.size() >= 15);
    CHECK(!encodeCanFilter(subs).empty());
}

void probing_does_not_disturb_decoding() {
    Rig rig("bus_1_tesla_vehicle.dbc");
    TeslaDashKitMapper live;
    CarState cs;
    const uint8_t odo[8] = {0x10, 0x27, 0, 0, 0, 0, 0, 0};          // raw 10000 * 0.001 km
    rig.cp.updateFrame(1, rig.ids.at("DI_odometerStatus"), odo, sizeof(odo));
    live.update(rig.cp, cs);
    CHECK(cs.odometer == 10.0);

    TeslaDashKitMapper probe;
    Subs first = probeCanSubscriptions(rig.cp, probe);
    live.update(rig.cp, cs);
    CHECK(cs.odometer == 10.0);                                     // live state untouched

    // Recording stops with the probe: later reads are not remembered, and a
    // second probe reports the same list.
    live.update(rig.cp, cs);
    CHECK(rig.cp.endRecording().empty());
    TeslaDashKitMapper probe2;
    CHECK(probeCanSubscriptions(rig.cp, probe2) == first);
}

// While the app runs in the background it narrows the filter to what the Sport records and Home Assistant taps read
// (isBackgroundMessage). Checked on the legacy Model Y's own per-bus DBCs, as config_dashkit.json loads them.
void background_filter_keeps_only_what_the_records_need() {
    CANParsers cp;
    cp.addBus(0, readFile(std::string(DBC_DIR) + "/tesla_legacy_model_y_chassis.dbc"));
    cp.addBus(1, readFile(std::string(DBC_DIR) + "/tesla_legacy_model_y_vehicle.dbc"));
    cp.addBus(2, readFile(std::string(DBC_DIR) + "/tesla_legacy_model_y_party.dbc"));
    cp.addBus(3, readFile(std::string(DBC_DIR) + "/tesla_legacy_model_y_party.dbc"));
    cp.buildCache();
    TeslaDashKitMapper probe;
    Subs all = probeCanSubscriptions(cp, probe);
    Subs bg;
    std::map<std::string, int> names;
    for (const auto& s : all) {
        const std::string n = cp.messageName(s.first, s.second);
        if (isBackgroundMessage(n)) { bg.push_back(s); names[n] = s.first; }
    }
    for (const char* m : {"DI_systemStatus", "DI_speed", "DAS_status", "DAS_status2", "UI_status2"}) {
        CHECK(names.count(m) && names[m] == 0);
    }
    for (const char* m : {"DI_odometerStatus", "BMS_energyStatus", "BMS_status", "VCSEC_TPMSData", "COMMA_status"}) {
        CHECK(names.count(m) && names[m] == 1);
    }
    CHECK(names.count("UI_range") || names.count("UI_rangeSOC"));
    CHECK(names.count("DI_locStatus"));                             // the cruise stalk, with a comma connected
    for (const char* m : {"VCLEFT_lightStatus", "VCRIGHT_lightStatus"}) CHECK(names.count(m) && names[m] == 1);  // blinkers
    CHECK(!names.count("VCLEFT_doorStatus") && !names.count("UI_hvacRequest") && !names.count("DAS_carLog"));
    CHECK(bg.size() * 2 < all.size());                              // well under half the ids
    CHECK(!encodeCanFilter(bg).empty());
    std::printf("background filter: %zu of %zu ids\n", bg.size(), all.size());

    // Juniper: the same names resolve in its single DBC.
    Rig j("new_gen_juniper.dbc");
    TeslaJuniperMapper jm;
    size_t kept = 0;
    for (const auto& s : probeCanSubscriptions(j.cp, jm)) kept += isBackgroundMessage(j.cp.messageName(s.first, s.second));
    CHECK(kept >= 6);
    CHECK(cp.messageName(0, 0x7FFF) == "");
}

void filter_wire_format() {
    // Per bus: [bus][count][id LE32]...
    Subs subs = {{0, 0x118}, {0, 0x129}, {1, 0x405}};
    std::vector<uint8_t> want = {0, 2, 0x18, 0x01, 0, 0, 0x29, 0x01, 0, 0, 1, 1, 0x05, 0x04, 0, 0};
    CHECK(encodeCanFilter(subs) == want);
    CHECK(encodeCanFilter({}).empty());

    // The largest list one write can carry: 127 ids on one bus (2 + 127 * 4 = 510 bytes).
    Subs many;
    for (uint32_t i = 0; i < 127; i++) many.emplace_back(1, 0x100 + i);
    CHECK(encodeCanFilter(many).size() == 510);
    // One more does not fit: no partial list, the DashKit keeps its default.
    many.emplace_back(1, 0x200);
    CHECK(encodeCanFilter(many).empty());
    CHECK(encodeCanFilter({{300, 0x100}}).empty());                 // bus does not fit in a byte
}

}  // namespace

int main() {
    dashkit_mapper_subscribes_to_what_it_reads();
    legacy_per_bus_dbcs_give_the_same_list();
    juniper_mapper_has_its_own_list();
    probing_does_not_disturb_decoding();
    filter_wire_format();
    background_filter_keeps_only_what_the_records_need();

    if (failures) {
        std::printf("%d check(s) failed\n", failures);
        return 1;
    }
    std::printf("can_subscriptions_test: all checks passed\n");
    return 0;
}
