// Host test: TeslaDashKitMapper adasOn (bridge/car/cars/tesla.h).

#include "common/vehicle_decoder.h"

#include <chrono>
#include <cstdio>
#include <cstring>
#include <fstream>
#include <iterator>
#include <string>
#include <thread>
#include <tuple>

static int failures = 0;

#define CHECK(cond)                                                          \
    do {                                                                     \
        if (!(cond)) {                                                       \
            std::printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, #cond);      \
            failures++;                                                      \
        }                                                                    \
    } while (0)

namespace {

// Little-endian bits [start, start+len) of frame = value.
void setBits(uint8_t* frame, int start, int len, uint64_t value) {
    for (int i = 0; i < len; i++) {
        int bit = start + i;
        if ((value >> i) & 1) frame[bit / 8] |= static_cast<uint8_t>(1u << (bit % 8));
        else frame[bit / 8] &= static_cast<uint8_t>(~(1u << (bit % 8)));
    }
}

// DASHKIT_status (0x7F3, bus 1) with DASHKIT_comma (bit 2): the DashKit hears a comma.
void commaUp(VehicleDecoder& dec, bool on = true) {
    uint8_t f[1] = {static_cast<uint8_t>(on ? 0x04 : 0)};
    dec.updateFrame(1, 0x7F3, f, 1);
}

struct Harness {
    VehicleDecoder decoder;
    explicit Harness(const std::string& dbc) : decoder({dbc, dbc}, {0, 1}, "dashkit") {}

    double feed(uint32_t id, int start, int len, uint64_t value) {
        uint8_t f[8] = {};
        setBits(f, start, len, value);
        decoder.updateFrame(0, id, f, 8);
        decoder.updateMapper();
        return decoder.state().adasOn;
    }
    double accState(uint64_t v) { return feed(0x2B9, 12, 4, v); }        // DAS_control
    // ACC state plus DAS_setSpeed (bits 0–11, 0.1 kph). 500 raw = 50 kph.
    double accWithSpeed(uint64_t acc, uint64_t setRaw) {
        uint8_t f[8] = {};
        setBits(f, 0, 12, setRaw);
        setBits(f, 12, 4, acc);
        decoder.updateFrame(0, 0x2B9, f, 8);
        decoder.updateMapper();
        return decoder.state().adasOn;
    }
    double autopilotState(uint64_t v) { return feed(0x399, 0, 4, v); }   // DAS_status
    double lssState(uint64_t v) { return feed(0x389, 31, 3, v); }        // DAS_status2
};

enum Acc { ACC_CANCEL_GENERIC = 0, ACC_HOLD = 3, ACC_ON = 4, ACC_CANCEL_GENERIC_SILENT = 13 };
enum Ap { UNAVAILABLE = 1, AVAILABLE = 2, ACTIVE_NOMINAL = 3, ACTIVE_RESTRICTED = 4, ACTIVE_NAV = 5, ACTIVE_FSD = 6, ABORTING = 8 };
enum Lss { LKA = 2, ELK = 3, OFF = 7 };

void acc_on_is_not_tacc(const std::string& dbc) {
    // ACC_ON / ACC_HOLD is "Autopilot ready": on a Nov 30 drive it was ACC_ON 90% of the time with the stalk on
    // STANDBY. It does not count, with or without a set speed.
    Harness h(dbc);
    h.autopilotState(AVAILABLE);
    CHECK(h.accState(ACC_ON) == 0);
    CHECK(h.accWithSpeed(ACC_ON, 500) == 0);
    CHECK(h.accWithSpeed(ACC_HOLD, 500) == 0);
}

void autosteer_counts_as_assist(const std::string& dbc) {
    Harness h(dbc);
    h.accState(ACC_CANCEL_GENERIC);
    CHECK(h.autopilotState(ACTIVE_NOMINAL) == 1);
    CHECK(h.autopilotState(ACTIVE_RESTRICTED) == 1);
    CHECK(h.autopilotState(ACTIVE_NAV) == 1);
    CHECK(h.autopilotState(ACTIVE_FSD) == 1);
    CHECK(h.autopilotState(ABORTING) == 0);
    CHECK(h.autopilotState(AVAILABLE) == 0);
}

void comma_presence_follows_dashkit_status(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    uint8_t f[8] = {0x02, 0, 0, 0, 0, 0, 0, 0};  // bit 1: experimental
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 0);
    dec.updateFrame(1, 0x7F0, f, 8);  // comma frames alone: no DASHKIT_comma, not connected
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 0);
    CHECK(dec.state().experimentalMode == 0);
    commaUp(dec);
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 1);
    CHECK(dec.state().experimentalMode == 1);
    // The DashKit clears the bit 2 s after the comma's last status: the comma's fields go too.
    commaUp(dec, false);
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 0);
    CHECK(dec.state().experimentalMode == 0);
    // No DASHKIT_status for 2.5 s (the DashKit is gone): not connected either.
    commaUp(dec);
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 1);
    std::this_thread::sleep_for(std::chrono::milliseconds(2600));
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 0);
}

// Grey "Autopilot ready" wheel: AVAILABLE, not ACTIVE. experimental personality and
// vCruise 255 (openpilot's unset) must not light cruise. A real set speed must.
void ap_ready_not_engaged_stays_off(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    auto put = [&](int bus, uint32_t id, std::initializer_list<std::tuple<int, int, uint64_t>> fields) {
        uint8_t f[8] = {};
        for (const auto& field : fields) setBits(f, std::get<0>(field), std::get<1>(field), std::get<2>(field));
        dec.updateFrame(bus, id, f, 8);
    };
    put(0, 0x399, {{0, 4, 2}});                 // DAS_autopilotState AVAILABLE
    put(0, 0x2B9, {{0, 12, 2550}, {12, 4, 4}});  // set speed 255 and ACC_ON: not a real set
    uint8_t comma[8] = {0x03, 255, 0, 0, 0, 0, 0, 0};  // active + experimental, vCruise unset
    commaUp(dec);
    dec.updateFrame(1, 0x7F0, comma, 8);
    dec.updateMapper();
    CHECK(dec.state().autosteerActive == 0);
    CHECK(dec.state().adasOn == 0);
    CHECK(dec.state().selfdriveActive == 0);
    CHECK(dec.state().accSetSpeed == 0);
    CHECK(dec.state().experimentalMode == 1);
    CHECK(dec.state().commaConnected == 1);
    // The next status, still only available, still unset.
    comma[0] = 0x02;  // experimental, not active
    commaUp(dec);
    dec.updateFrame(1, 0x7F0, comma, 8);
    dec.updateMapper();
    CHECK(dec.state().adasOn == 0);
    CHECK(dec.state().selfdriveActive == 0);
}

// MADS (bit 3) stays set when iqpilot longitudinal engages. Long is bit 0 plus a real
// vCruise, not the MADS bit. The UI shows the personality for this frame, and LATERAL
// only when MADS is on without that cruise.
void mads_plus_comma_cruise_shows_personality(const std::string& dbc) {
    VehicleDecoder chill({dbc, dbc}, {0, 1}, "dashkit");
    uint8_t frame[8] = {0x09, 80, 0, 0, 0, 0, 0, 0};  // active + mads, 80 km/h, bit 1 off
    commaUp(chill);
    chill.updateFrame(1, 0x7F0, frame, 8);
    chill.updateMapper();
    CHECK(chill.state().madsActive == 1);
    CHECK(chill.state().selfdriveActive == 1);
    CHECK(chill.state().accSetSpeed == 80);
    CHECK(chill.state().experimentalMode == 0);
    CHECK(chill.state().commaConnected == 1);

    VehicleDecoder experimental({dbc, dbc}, {0, 1}, "dashkit");
    frame[0] = 0x0B;  // active + experimental + mads
    commaUp(experimental);
    experimental.updateFrame(1, 0x7F0, frame, 8);
    experimental.updateMapper();
    CHECK(experimental.state().madsActive == 1);
    CHECK(experimental.state().selfdriveActive == 1);
    CHECK(experimental.state().experimentalMode == 1);

    VehicleDecoder lateral({dbc, dbc}, {0, 1}, "dashkit");
    uint8_t only[8] = {0x08, 255, 0, 0, 0, 0, 0, 0};  // mads, vCruise unset, not active
    commaUp(lateral);
    lateral.updateFrame(1, 0x7F0, only, 8);
    lateral.updateMapper();
    CHECK(lateral.state().madsActive == 1);
    CHECK(lateral.state().selfdriveActive == 0);
    CHECK(lateral.state().accSetSpeed == 0);
}

// Slice of the Nov 30 drive: DAS_accState stays ACC_ON and Autopilot is only AVAILABLE
// while DI_cruiseState is STANDBY. The badge must stay hidden. ENABLED turns TACC on;
// dropping back to STANDBY hides it again even though ACC_ON never left.
void acc_on_with_standby_hides_badge(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    auto put = [&](uint32_t id, std::initializer_list<std::tuple<int, int, uint64_t>> fields) {
        uint8_t f[8] = {};
        for (const auto& field : fields) setBits(f, std::get<0>(field), std::get<1>(field), std::get<2>(field));
        dec.updateFrame(0, id, f, 8);
    };
    put(0x399, {{0, 4, 2}});               // DAS_autopilotState AVAILABLE
    put(0x2B9, {{0, 12, 500}, {12, 4, 4}}); // DAS_setSpeed 50 km/h, DAS_accState ACC_ON
    put(0x286, {{12, 3, 1}});               // DI_cruiseState STANDBY
    dec.updateMapper();
    CHECK(dec.state().adasOn == 0);
    CHECK(dec.state().autosteerActive == 0);
    put(0x286, {{12, 3, 2}});               // ENABLED
    dec.updateMapper();
    CHECK(dec.state().adasOn == 1);
    put(0x286, {{12, 3, 1}});               // STANDBY again, ACC_ON unchanged
    dec.updateMapper();
    CHECK(dec.state().adasOn == 0);
    CHECK(dec.state().autosteerActive == 0);
}

void comma_engaged_needs_a_real_set_speed(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    uint8_t comma[8] = {0x03, 80, 0, 0, 0, 0, 0, 0};  // active + experimental, 80 km/h
    commaUp(dec);
    dec.updateFrame(1, 0x7F0, comma, 8);
    dec.updateMapper();
    CHECK(dec.state().selfdriveActive == 1);
    CHECK(dec.state().accSetSpeed == 80);
    CHECK(dec.state().experimentalMode == 1);
    comma[1] = 0;
    commaUp(dec);
    dec.updateFrame(1, 0x7F0, comma, 8);
    dec.updateMapper();
    CHECK(dec.state().selfdriveActive == 0);
}

void di_standby_is_not_engaged(const std::string& vehicle, const std::string& partyPath) {
    std::ifstream in(partyPath);
    if (!in) {
        std::printf("di_standby_is_not_engaged: no party DBC at %s\n", partyPath.c_str());
        failures++;
        return;
    }
    const std::string party{std::istreambuf_iterator<char>(in), {}};
    VehicleDecoder dec({vehicle, vehicle, party, party}, {0, 1, 2, 3}, "dashkit");
    auto put = [&](int bus, uint32_t id, std::initializer_list<std::tuple<int, int, uint64_t>> fields) {
        uint8_t f[8] = {};
        for (const auto& field : fields) setBits(f, std::get<0>(field), std::get<1>(field), std::get<2>(field));
        dec.updateFrame(bus, id, f, 8);
    };
    put(0, 0x399, {{0, 4, 2}});                // AVAILABLE
    put(0, 0x2B9, {{0, 12, 500}, {12, 4, 4}});  // ACC_ON and 50 km/h, which used to count
    put(2, 0x286, {{12, 3, 1}});                // DI_cruiseState STANDBY
    dec.updateMapper();
    CHECK(dec.state().adasOn == 0);
    CHECK(dec.state().autosteerActive == 0);
    put(2, 0x286, {{12, 3, 2}});                // ENABLED
    dec.updateMapper();
    CHECK(dec.state().adasOn == 1);
}

void putBus(VehicleDecoder& dec, int bus, uint32_t id, std::initializer_list<std::tuple<int, int, uint64_t>> fields) {
    uint8_t f[8] = {};
    for (const auto& field : fields) setBits(f, std::get<0>(field), std::get<1>(field), std::get<2>(field));
    dec.updateFrame(bus, id, f, 8);
}

// The comma was connected (party bus said STANDBY), then unplugged: the party bus goes silent and the car
// engages cruise, which only DAS_control shows. The stale STANDBY must not block that.
void stale_stalk_uses_lane_keep(const std::string& vehicle, const std::string& partyPath) {
    std::ifstream in(partyPath);
    if (!in) {
        std::printf("stale_cruise_falls_back_to_das: no party DBC at %s\n", partyPath.c_str());
        failures++;
        return;
    }
    const std::string party{std::istreambuf_iterator<char>(in), {}};
    VehicleDecoder dec({vehicle, vehicle, party, party}, {0, 1, 2, 3}, "dashkit");
    putBus(dec, 0, 0x399, {{0, 4, 2}});                 // AVAILABLE
    putBus(dec, 2, 0x286, {{12, 3, 1}});                // DI_cruiseState STANDBY while the comma is connected
    dec.updateMapper();
    CHECK(dec.state().adasOn == 0);
    std::this_thread::sleep_for(std::chrono::milliseconds(2600));  // the party bus goes quiet
    putBus(dec, 0, 0x2B9, {{0, 12, 500}, {12, 4, 4}});  // ACC_ON and 50 km/h: "ready", not engaged
    dec.updateMapper();
    CHECK(dec.state().adasOn == 0);
    putBus(dec, 0, 0x389, {{31, 3, 2}});                // DAS_lssState LKA: lane keeping on with cruise
    dec.updateMapper();
    CHECK(dec.state().adasOn == 1);
}

// iqpilot long: DI_cruiseState ENABLED on bus 0, and 0x7F0 with bit0 and a real vCruise.
// Bit 1 is the personality. A comma must not leave this as TACC.
void comma_present_di_enabled_shows_personality(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    putBus(dec, 0, 0x399, {{0, 4, 2}});                 // AVAILABLE, not Autosteer
    putBus(dec, 0, 0x2B9, {{0, 12, 900}, {12, 4, 4}});  // ACC_ON, which is only "ready"
    putBus(dec, 0, 0x286, {{12, 3, 2}});                // ENABLED
    commaUp(dec);
    putBus(dec, 1, 0x7F0, {{0, 1, 1}, {8, 8, 90}});     // bit0, bit1 off, vCruise 90
    dec.updateMapper();
    CHECK(std::strcmp(teslaAssistLabel(dec.state()), "CHILL") == 0);

    commaUp(dec);
    putBus(dec, 1, 0x7F0, {{0, 1, 1}, {1, 1, 1}, {8, 8, 90}});  // bit1 on
    dec.updateMapper();
    CHECK(std::strcmp(teslaAssistLabel(dec.state()), "EXPERIMENTAL") == 0);
}

// MADS stays set during iqpilot long. The personality still wins over LATERAL.
void comma_present_di_enabled_with_mads_shows_personality(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    putBus(dec, 0, 0x399, {{0, 4, 2}});
    putBus(dec, 0, 0x286, {{12, 3, 2}});
    commaUp(dec);
    putBus(dec, 1, 0x7F0, {{0, 1, 1}, {3, 1, 1}, {8, 8, 90}});  // active + MADS, Chill
    dec.updateMapper();
    CHECK(dec.state().madsActive == 1);
    CHECK(std::strcmp(teslaAssistLabel(dec.state()), "CHILL") == 0);

    commaUp(dec);
    putBus(dec, 1, 0x7F0, {{0, 1, 1}, {1, 1, 1}, {3, 1, 1}, {8, 8, 90}});
    dec.updateMapper();
    CHECK(std::strcmp(teslaAssistLabel(dec.state()), "EXPERIMENTAL") == 0);
}

void no_comma_di_enabled_shows_tacc(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    putBus(dec, 0, 0x399, {{0, 4, 2}});
    putBus(dec, 0, 0x286, {{12, 3, 2}});
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 0);
    CHECK(dec.state().adasOn == 1);
    CHECK(std::strcmp(teslaAssistLabel(dec.state()), "TACC") == 0);
}

// Comma frames arriving, stalk in STANDBY, COMMA_active off. ACC_ON must not light the badge.
void comma_present_di_standby_hidden(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    putBus(dec, 0, 0x399, {{0, 4, 2}});
    putBus(dec, 0, 0x2B9, {{0, 12, 900}, {12, 4, 4}});  // ACC_ON plus a set speed
    putBus(dec, 0, 0x286, {{12, 3, 1}});                // STANDBY
    commaUp(dec);
    putBus(dec, 1, 0x7F0, {{1, 1, 1}});                 // bit1 only: present, not controlling
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 1);
    CHECK(dec.state().adasOn == 0);
    CHECK(dec.state().selfdriveActive == 0);
    CHECK(std::strcmp(teslaAssistLabel(dec.state()), "") == 0);
}

// Without the stalk frame, TACC comes from lane keeping but DAS_setSpeed is not the driver's set speed, so no SET.
void lane_keep_tacc_has_no_set_speed(const std::string& dbc) {
    Harness h(dbc);
    h.accWithSpeed(ACC_ON, 500);
    h.lssState(LKA);
    CHECK(h.decoder.state().adasOn == 1);
    CHECK(h.decoder.state().accSetSpeed == 0);
}

// With no stalk frame (comma unplugged), lane keeping on (LKA or ELK, DAS_lssState) is the cruise signal.
void lane_keep_is_tacc_without_the_stalk(const std::string& dbc) {
    Harness h(dbc);
    h.accState(ACC_CANCEL_GENERIC);
    h.autopilotState(UNAVAILABLE);
    CHECK(h.lssState(OFF) == 0);
    CHECK(h.lssState(ELK) == 1);
    CHECK(h.lssState(LKA) == 1);
}

}  // namespace

int main(int argc, char** argv) {
    if (argc != 2) return 2;
    std::ifstream in(argv[1]);
    if (!in) {
        std::printf("cannot open %s\n", argv[1]);
        return 2;
    }
    const std::string dbc{std::istreambuf_iterator<char>(in), {}};

    acc_on_is_not_tacc(dbc);
    autosteer_counts_as_assist(dbc);
    lane_keep_is_tacc_without_the_stalk(dbc);
    lane_keep_tacc_has_no_set_speed(dbc);
    comma_presence_follows_dashkit_status(dbc);
    ap_ready_not_engaged_stays_off(dbc);
    acc_on_with_standby_hides_badge(dbc);
    comma_engaged_needs_a_real_set_speed(dbc);
    mads_plus_comma_cruise_shows_personality(dbc);
    comma_present_di_enabled_shows_personality(dbc);
    comma_present_di_enabled_with_mads_shows_personality(dbc);
    no_comma_di_enabled_shows_tacc(dbc);
    comma_present_di_standby_hidden(dbc);
    std::string party = argv[1];
    const auto slash = party.find_last_of('/');
    if (slash != std::string::npos) party = party.substr(0, slash) + "/tesla_legacy_model_y_party.dbc";
    di_standby_is_not_engaged(dbc, party);
    stale_stalk_uses_lane_keep(dbc, party);

    if (failures) {
        std::printf("%d check(s) failed\n", failures);
        return 1;
    }
    std::printf("tesla_adas_mapper_test: all checks passed\n");
    return 0;
}
