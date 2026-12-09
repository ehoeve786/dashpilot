#pragma once

#include <stddef.h>
#include <stdint.h>

#include "car/car_state_fields.h"

#ifdef __cplusplus
extern "C" {
#endif

// Typed struct passed to Swift: the numeric CarState fields by name, from the same table as the C++ CarState
// (car/car_state_fields.h; meanings and units are documented there).
#define BRIDGE_CAR_STATE_FIELD(name, def, bridgeType, kind) bridgeType name;
typedef struct {
    CAR_STATE_FIELDS(BRIDGE_CAR_STATE_FIELD)
} BridgeCarState;
#undef BRIDGE_CAR_STATE_FIELD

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
