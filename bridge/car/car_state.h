#pragma once

#include <cstddef>
#include <cstring>

#include "car/car_state_fields.h"

struct CarState {
    // The numeric fields, their defaults and their array order: car/car_state_fields.h.
#define CAR_STATE_DECLARE(name, def, bridgeType) double name = def;
    CAR_STATE_FIELDS(CAR_STATE_DECLARE)
#undef CAR_STATE_DECLARE

    // Vehicle VIN, empty until fully assembled by the mapper.
    static constexpr size_t VIN_LENGTH = 17;
    char vin[VIN_LENGTH + 1] = {};

    static constexpr size_t VIN_DOUBLE_COUNT = 3;
#define CAR_STATE_COUNT(name, def, bridgeType) +1
    static constexpr size_t VIN_OFFSET = 0 CAR_STATE_FIELDS_BEFORE_VIN(CAR_STATE_COUNT);
    static constexpr size_t TPMS_OFFSET = VIN_OFFSET + VIN_DOUBLE_COUNT;
    static constexpr size_t TPMS_COUNT = 12;
    static constexpr size_t DOOR_OFFSET = TPMS_OFFSET + TPMS_COUNT;
    static constexpr size_t DOOR_COUNT = 7;
    static constexpr size_t AMBIENT_OFFSET = DOOR_OFFSET + DOOR_COUNT;
    static constexpr size_t CABIN_OFFSET = AMBIENT_OFFSET + 3;
    static constexpr size_t CABIN_COUNT = 12;
    static constexpr size_t DRIVE_OFFSET = CABIN_OFFSET + CABIN_COUNT;
    static constexpr size_t DRIVE_COUNT = 33;
    static constexpr size_t FIELD_COUNT = VIN_OFFSET + VIN_DOUBLE_COUNT + (0 CAR_STATE_FIELDS_AFTER_VIN(CAR_STATE_COUNT));
#undef CAR_STATE_COUNT
    static_assert(FIELD_COUNT == DRIVE_OFFSET + DRIVE_COUNT, "the group offsets above no longer match the field table");
    static_assert(FIELD_COUNT == 106, "update CarState.kt FIELD_COUNT and CanFrameDecoder.arrayToCarState with this");

    // The Android double array: the fields in table order, the VIN's characters as raw bit patterns (8 bytes per
    // double) at VIN_OFFSET; decoded by CanFrameDecoder.arrayToCarState.
    void toArray(double* out) const {
        size_t i = 0;
#define CAR_STATE_OUT(name, def, bridgeType) out[i++] = name;
        CAR_STATE_FIELDS_BEFORE_VIN(CAR_STATE_OUT)
        char padded[VIN_DOUBLE_COUNT * sizeof(double)] = {};
        std::memcpy(padded, vin, VIN_LENGTH);
        std::memcpy(out + i, padded, sizeof(padded));
        i += VIN_DOUBLE_COUNT;
        CAR_STATE_FIELDS_AFTER_VIN(CAR_STATE_OUT)
#undef CAR_STATE_OUT
    }
};
