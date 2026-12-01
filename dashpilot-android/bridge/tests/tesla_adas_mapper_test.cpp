// Host test: TeslaDashKitMapper adasOn (bridge/car/cars/tesla.h).

#include "common/vehicle_decoder.h"

#include <chrono>
#include <cstdio>
#include <fstream>
#include <iterator>
#include <thread>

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

void tacc_alone_counts_as_assist(const std::string& dbc) {
    // ACC_ON / ACC_HOLD with no set speed is the controller idling (stopped at a light,
    // cruise not stalked on). A set speed is what makes it TACC the driver engaged.
    Harness h(dbc);
    h.autopilotState(AVAILABLE);
    CHECK(h.accState(ACC_ON) == 0);
    CHECK(h.accState(ACC_HOLD) == 0);
    CHECK(h.accWithSpeed(ACC_ON, 500) == 1);
    CHECK(h.accWithSpeed(ACC_HOLD, 500) == 1);
    CHECK(h.accWithSpeed(ACC_CANCEL_GENERIC_SILENT, 500) == 0);
    CHECK(h.accWithSpeed(ACC_CANCEL_GENERIC, 500) == 0);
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

void comma_presence_follows_the_frame_stream(const std::string& dbc) {
    VehicleDecoder dec({dbc, dbc}, {0, 1}, "dashkit");
    auto feed = [&](uint8_t b0) {
        uint8_t f[8] = {b0, 0, 0, 0, 0, 0, 0, 0};
        dec.updateFrame(1, 0x7F0, f, 8);
        dec.updateMapper();
    };
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 0);
    feed(0);  // one all-zero frame: the timeout marker, not a live comma
    CHECK(dec.state().commaConnected == 0);
    feed(0x02);  // bit 1: experimental, a nonzero payload
    CHECK(dec.state().commaConnected == 1);
    CHECK(dec.state().experimentalMode == 1);
    VehicleDecoder zeros({dbc, dbc}, {0, 1}, "dashkit");
    uint8_t z[8] = {};
    zeros.updateFrame(1, 0x7F0, z, 8);
    zeros.updateMapper();
    zeros.updateFrame(1, 0x7F0, z, 8);  // a second frame inside the window
    zeros.updateMapper();
    CHECK(zeros.state().commaConnected == 1);
    CHECK(zeros.state().experimentalMode == 0);
    // The firmware's one zero after more than 2 s of silence drops the link at once.
    feed(0x02);
    std::this_thread::sleep_for(std::chrono::milliseconds(2100));
    feed(0);
    CHECK(dec.state().commaConnected == 0);
    CHECK(dec.state().experimentalMode == 0);
    // No frame for 2.5 s expires a live comma even without the zero marker.
    feed(0x02);
    CHECK(dec.state().commaConnected == 1);
    std::this_thread::sleep_for(std::chrono::milliseconds(2600));
    dec.updateMapper();
    CHECK(dec.state().commaConnected == 0);
}

void lane_safety_does_not_count(const std::string& dbc) {
    Harness h(dbc);
    h.accState(ACC_CANCEL_GENERIC);
    h.autopilotState(UNAVAILABLE);
    CHECK(h.lssState(OFF) == 0);
    CHECK(h.lssState(ELK) == 0);
    CHECK(h.lssState(LKA) == 0);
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

    tacc_alone_counts_as_assist(dbc);
    autosteer_counts_as_assist(dbc);
    lane_safety_does_not_count(dbc);
    comma_presence_follows_the_frame_stream(dbc);

    if (failures) {
        std::printf("%d check(s) failed\n", failures);
        return 1;
    }
    std::printf("tesla_adas_mapper_test: all checks passed\n");
    return 0;
}
