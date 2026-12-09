#pragma once
// One DashKit BLE CAN notification (firmware ble_stream.c), in either of its two formats:
//   original: [count < 0x80] then per frame [timestamp_us LE32][bus][id LE32][len][data]
//   compact (after the app's CMD_COMPACT): [0x80] then per frame [id | bus << 11 : LE16][len <= 8][data]
// The first byte tells them apart. forEachBleFrame calls f(bus, id, data, len) for each whole frame and stops at the
// first one cut short.
#include <cstddef>
#include <cstdint>

constexpr uint8_t kBleCompactMark = 0x80;

template <class F>
void forEachBleFrame(const uint8_t* p, size_t n, F&& f) {
    if (n == 0) return;
    size_t o = 1;
    if (p[0] == kBleCompactMark) {
        while (o + 3 <= n) {
            unsigned h = p[o] | (p[o + 1] << 8);
            size_t len = p[o + 2];
            o += 3;
            if (len > 8 || o + len > n) return;
            f(static_cast<int>(h >> 11), static_cast<uint32_t>(h & 0x7FF), p + o, len);
            o += len;
        }
        return;
    }
    for (unsigned i = 0, count = p[0]; i < count; i++) {
        if (o + 10 > n) return;  // timestamp, bus, id, len
        o += 4;                  // the timestamp: the decoder does not use it
        int bus = p[o];
        uint32_t id = p[o + 1] | (p[o + 2] << 8) | (p[o + 3] << 16) | (static_cast<uint32_t>(p[o + 4]) << 24);
        size_t len = p[o + 5];
        o += 6;
        if (o + len > n) return;
        f(bus, id, p + o, len);
        o += len;
    }
}
