#pragma once

#include <stddef.h>
#include <stdbool.h>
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

// One DashKit BLE notification, either wire format (common/ble_packet.h): decodes the frames the mapper reads, runs
// it once and writes the state into `out`. Returns false (and leaves `out` alone) when no frame was decoded.
bool bridge_decode_ble_packet(void* decoder, const uint8_t* bytes, int len, BridgeCarState* out);

// DashKit CAN subscription: writes the CAN filter payload for this decoder's
// vehicle (the ids its mapper reads) into `out` and returns its length. Returns
// 0 if there is nothing to subscribe to or it does not fit in `capacity`.
int bridge_can_filter_payload(void* decoder, uint8_t* out, int capacity);

#ifdef __cplusplus
}
#endif
