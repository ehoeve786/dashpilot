#include "bridge_ios.h"
#include "common/vehicle_decoder.h"
#include <vector>
#include <string>
#include <cstring>

static void carStateToBridge(const CarState& cs, BridgeCarState* out) {
#define BRIDGE_COPY(name, def, bridgeType, kind) out->name = static_cast<bridgeType>(cs.name);
    CAR_STATE_FIELDS(BRIDGE_COPY)
#undef BRIDGE_COPY
}

extern "C" {

void* bridge_create_vehicle_decoder(const char** dbcContents, const int* busIndices, int count, const char* vehicleType) {
    std::vector<std::string> dbc;
    std::vector<int> buses;
    for (int i = 0; i < count; i++) {
        dbc.emplace_back(dbcContents[i]);
        buses.push_back(busIndices[i]);
    }
    return new VehicleDecoder(dbc, buses, vehicleType);
}

void bridge_destroy_vehicle_decoder(void* decoder) {
    delete static_cast<VehicleDecoder*>(decoder);
}

bool bridge_decode_ble_packet(void* decoderPtr, const uint8_t* bytes, int len, BridgeCarState* out) {
    auto* decoder = static_cast<VehicleDecoder*>(decoderPtr);
    if (!decoder || !bytes || len <= 0 || !decoder->decodeBlePacket(bytes, static_cast<size_t>(len))) return false;
    carStateToBridge(decoder->state(), out);
    return true;
}

int bridge_can_filter_payload(void* decoderPtr, uint8_t* out, int capacity) {
    if (!decoderPtr || !out || capacity <= 0) return 0;
    std::vector<uint8_t> payload = static_cast<VehicleDecoder*>(decoderPtr)->canFilterPayload();
    if (payload.empty() || payload.size() > static_cast<size_t>(capacity)) return 0;
    std::memcpy(out, payload.data(), payload.size());
    return static_cast<int>(payload.size());
}

}
