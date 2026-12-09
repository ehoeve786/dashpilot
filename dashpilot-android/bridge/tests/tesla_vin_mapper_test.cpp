// Host-run unit tests for the VIN path of the Tesla CarState mappers
// (repo/bridge/car/cars/tesla.h). Built by CMakeLists.txt when not configuring
// for Android:
//   cmake -B build-host -S . && cmake --build build-host && ctest --test-dir build-host

#include "car/cars/tesla.h"
#include "common/vehicle_decoder.h"

#include <cstdio>
#include <cstring>
#include <string>
#include <utility>
#include <vector>

static int failures = 0;

#define CHECK(cond)                                                          \
    do {                                                                     \
        if (!(cond)) {                                                       \
            std::printf("FAIL %s:%d: %s\n", __FILE__, __LINE__, #cond);      \
            failures++;                                                      \
        }                                                                    \
    } while (0)

namespace {

const char* kVin = "5YJ3E7EB1MF123456";

// VIN_info as defined in bus_1_tesla_vehicle.dbc.
const char* kVehicleDbc =
    "BO_ 1029 VIN_info: 8 VEH\n"
    " SG_ VIN_infoIndex M : 0|8@1+ (1,0) [0|255] \"\" X\n"
    " SG_ VIN_B405 m17 : 8|56@1+ (1,0) [0|7.2057594038E+016] \"\" X\n"
    " SG_ VIN_C405 m18 : 8|56@1+ (1,0) [0|7.2057594038E+016] \"\" X\n"
    " SG_ VIN_A405 m16 : 8|56@1+ (1,0) [0|7.2057594038E+016] \"\" X\n";

// Builds an 8-byte VIN_info frame: byte 0 = mux, text written at offset, rest zero.
std::string vinFrame(uint8_t mux, const std::string& text, size_t offset) {
    std::string frame(8, '\0');
    frame[0] = static_cast<char>(mux);
    std::memcpy(&frame[offset], text.data(), text.size());
    return frame;
}

std::string frameA() { return vinFrame(0x10, std::string(kVin, 0, 3), 5); }
std::string frameB() { return vinFrame(0x11, std::string(kVin, 3, 7), 1); }
std::string frameC() { return vinFrame(0x12, std::string(kVin, 10, 7), 1); }

struct Harness {
    CANParsers cp;
    TeslaDashKitMapper mapper;
    CarState cs;

    Harness() {
        cp.addBus(0, kVehicleDbc);   // the DashKit mapper reads VIN_info on the chassis bus
        cp.addBus(1, kVehicleDbc);
        cp.buildCache();
    }

    void feed(const std::string& data, int bus = 0, uint32_t address = 0x405) {
        cp.updateFrame(bus, address, reinterpret_cast<const uint8_t*>(data.data()),
                       data.size());
        mapper.update(cp, cs);
    }

    std::string vin() const { return cs.vin; }
};

void assembles_out_of_order_frames_with_duplicates() {
    Harness h;
    h.feed(frameC());
    CHECK(h.vin().empty());
    h.feed(frameA());
    h.feed(frameA()); // duplicate is tolerated
    CHECK(h.vin().empty());
    h.feed(frameB());
    CHECK(h.vin() == kVin);
}

// All three pages in one BLE packet: the decoder maps between them, so the
// mapper still sees each page.
void assembles_three_pages_in_one_packet() {
    VehicleDecoder dec({kVehicleDbc}, {0}, "dashkit");
    for (const std::string& f : {frameA(), frameB(), frameC()}) {
        dec.addPacketFrame(0, 0x405, reinterpret_cast<const uint8_t*>(f.data()), f.size());
    }
    dec.finishPacket();
    CHECK(std::string(dec.state().vin) == kVin);
}

// The original BLE wire format, whole notification through the shared parser (was CanPacketVinTest in Kotlin).
void assembles_vin_from_original_ble_packet() {
    std::vector<uint8_t> p = {3};
    for (const std::string& f : {frameC(), frameA(), frameB()}) {
        const uint8_t head[] = {0, 0, 0, 0, 0, 0x05, 0x04, 0, 0, 8};   // timestamp, bus 0, id 0x405 LE32, len 8
        p.insert(p.end(), head, head + sizeof(head));
        p.insert(p.end(), f.begin(), f.end());
    }
    VehicleDecoder dec({kVehicleDbc}, {0}, "dashkit");
    CHECK(dec.decodeBlePacket(p.data(), p.size()));
    CHECK(std::string(dec.state().vin) == kVin);
}

// The compact wire format: [0x80][id | bus << 11 LE16][len][data]; a frame cut short ends the packet, and ids the
// mapper doesn't read are skipped (was CanPacketCompactTest).
void parses_compact_ble_packet() {
    const uint8_t p[] = {0x80, 0xF0, 0x0F, 2, 0x0A, 0x3C,   // 0x7F0 on bus 1, 2 bytes
                         0x18, 0x19, 0,                     // 0x118 on bus 3, no data
                         0x29, 0x01, 8, 1, 2};              // cut short: dropped
    std::vector<std::pair<int, uint32_t>> seen;
    std::vector<size_t> lens;
    forEachBleFrame(p, sizeof(p), [&](int bus, uint32_t id, const uint8_t* d, size_t len) {
        seen.push_back({bus, id});
        lens.push_back(len);
        if (id == 0x7F0) CHECK(d[0] == 0x0A && d[1] == 0x3C);
    });
    CHECK(seen.size() == 2);
    CHECK(seen[0] == std::make_pair(1, 0x7F0u) && lens[0] == 2);
    CHECK(seen[1] == std::make_pair(3, 0x118u) && lens[1] == 0);

    std::vector<uint8_t> vin = {0x80};
    for (const std::string& f : {frameA(), frameB(), frameC()}) {
        const uint8_t head[] = {0x05, 0x04, 8};               // 0x405 on bus 0
        vin.insert(vin.end(), head, head + sizeof(head));
        vin.insert(vin.end(), f.begin(), f.end());
    }
    VehicleDecoder dec({kVehicleDbc}, {0}, "dashkit");
    CHECK(!dec.decodeBlePacket(p, sizeof(p)));               // none of those ids is read by the mapper
    CHECK(dec.decodeBlePacket(vin.data(), vin.size()));
    CHECK(std::string(dec.state().vin) == kVin);
    const uint8_t empty[] = {0};
    CHECK(!dec.decodeBlePacket(empty, sizeof(empty)));
}

void completion_persists_across_further_frames() {
    Harness h;
    h.feed(frameB());
    h.feed(frameC());
    h.feed(frameA());
    CHECK(h.vin() == kVin);
    h.feed(vinFrame(0x11, "JUNKJUN", 1));
    CHECK(h.vin() == kVin);
}

void rejects_illegal_vin_characters_until_retransmission() {
    const char* illegal[] = {"I", "O", "Q", "a", "\x00", "\xC4"};
    for (const char* c : illegal) {
        Harness h;
        std::string bad = frameC();
        bad[1] = c[0];
        h.feed(frameA());
        h.feed(frameB());
        h.feed(bad);
        CHECK(h.vin().empty());

        // A valid retransmission of the segment completes the VIN.
        h.feed(frameC());
        CHECK(h.vin() == kVin);
    }
}

void rejects_zero_padding_violation_on_mux_a() {
    Harness h;
    std::string frame = frameA();
    frame[2] = 'X'; // bytes 1-4 must be zero for mux A
    h.feed(frame);
    h.feed(frameB());
    h.feed(frameC());
    CHECK(h.vin().empty());
    h.feed(frameA());
    CHECK(h.vin() == kVin);
}

void ignores_frames_outside_the_vin_contract() {
    Harness h;
    h.feed(frameA(), 1, 0x405);   // wrong bus
    h.feed(frameB(), 1, 0x404);   // wrong CAN id
    h.feed(vinFrame(0x20, "JUNKJUN", 1)); // unknown mux
    std::string short_frame = frameC();
    short_frame.resize(6); // truncated DLC
    h.feed(short_frame);
    CHECK(h.vin().empty());
}

void vin_round_trips_through_the_double_array() {
    Harness h;
    h.feed(frameA());
    h.feed(frameB());
    h.feed(frameC());

    double out[CarState::FIELD_COUNT];
    h.cs.toArray(out);
    char decoded[CarState::VIN_DOUBLE_COUNT * sizeof(double) + 1] = {};
    std::memcpy(decoded, out + CarState::VIN_OFFSET, CarState::VIN_DOUBLE_COUNT * sizeof(double));
    CHECK(std::string(decoded) == kVin);
}

void empty_vin_encodes_as_zero_doubles() {
    CarState cs;
    double out[CarState::FIELD_COUNT];
    cs.toArray(out);
    for (size_t i = CarState::VIN_OFFSET; i < CarState::TPMS_OFFSET; i++) {
        CHECK(out[i] == 0.0);
    }
}

} // namespace

int main() {
    assembles_out_of_order_frames_with_duplicates();
    assembles_three_pages_in_one_packet();
    assembles_vin_from_original_ble_packet();
    parses_compact_ble_packet();
    completion_persists_across_further_frames();
    rejects_illegal_vin_characters_until_retransmission();
    rejects_zero_padding_violation_on_mux_a();
    ignores_frames_outside_the_vin_contract();
    vin_round_trips_through_the_double_array();
    empty_vin_encodes_as_zero_doubles();

    if (failures > 0) {
        std::printf("%d check(s) failed\n", failures);
        return 1;
    }
    std::printf("all tesla_vin_mapper tests passed\n");
    return 0;
}
