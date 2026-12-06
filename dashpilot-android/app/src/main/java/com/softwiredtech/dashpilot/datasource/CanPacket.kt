package com.softwiredtech.dashpilot.datasource

// One BLE packet's frames, in the arrays the native decoder takes: frame i is
// buses[i] / addresses[i], its lengths[i] bytes follow the earlier frames' in data.
class CanPacket(
    val buses: IntArray,
    val addresses: IntArray,
    val lengths: IntArray,
    val data: ByteArray,
) {
    val count: Int get() = buses.size
}

// The (bus, id) keys a decoder reads, as `bus shl 32 or id`, sorted for binarySearch: no boxed Long per frame.
fun wantedKeys(keys: Collection<Long>): LongArray = keys.toLongArray().also { it.sort() }

// Fills a CanPacket, skipping frames not in `wanted` (sorted, see wantedKeys) unless it is empty.
private class PacketBuilder(capacity: Int, dataSize: Int, private val wanted: LongArray) {
    private val buses = IntArray(capacity)
    private val addresses = IntArray(capacity)
    private val lengths = IntArray(capacity)
    private val data = ByteArray(dataSize)
    private var n = 0
    private var dataLen = 0

    fun add(bus: Int, addr: Int, src: ByteArray, offset: Int, len: Int) {
        if (wanted.isNotEmpty() && wanted.binarySearch(bus.toLong() shl 32 or addr.toLong()) < 0) return
        buses[n] = bus
        addresses[n] = addr
        lengths[n] = len
        src.copyInto(data, dataLen, offset, offset + len)
        dataLen += len
        n++
    }

    fun build(): CanPacket =
        if (n == buses.size) CanPacket(buses, addresses, lengths, data)
        else CanPacket(buses.copyOf(n), addresses.copyOf(n), lengths.copyOf(n), data)
}

// Wire format from firmware (build_ble_packet):
//   [count : 1]
//   per frame:
//     [timestamp_us : LE32]
//     [bus          : 1]
//     [addr         : LE32]
//     [len          : 1]
//     [data         : len bytes]
private val NO_KEYS = LongArray(0)

internal fun parseCanPacket(payload: ByteArray, wanted: LongArray = NO_KEYS): CanPacket {
    if (payload.isNotEmpty() && payload[0] == COMPACT_MARK) return parseCompact(payload, wanted)
    val count = if (payload.isEmpty()) 0 else payload[0].toInt() and 0xFF
    val packet = PacketBuilder(count, payload.size, wanted)
    var offset = 1
    for (i in 0 until count) {
        if (offset + 4 > payload.size) break
        offset += 4
        if (offset >= payload.size) break
        val bus = payload[offset].toInt() and 0xFF
        offset += 1
        if (offset + 4 > payload.size) break
        val addr = (payload[offset].toInt() and 0xFF) or
            ((payload[offset + 1].toInt() and 0xFF) shl 8) or
            ((payload[offset + 2].toInt() and 0xFF) shl 16) or
            (payload[offset + 3].toInt() shl 24)
        offset += 4
        if (offset >= payload.size) break
        val len = payload[offset].toInt() and 0xFF
        offset += 1
        if (offset + len > payload.size) break
        packet.add(bus, addr, payload, offset, len)
        offset += len
    }
    return packet.build()
}

// Compact packet, sent once the app has asked for it (VehicleControl.CMD_COMPACT):
// [0x80][id | bus << 11 (LE16), len, data]...  The original format starts with a frame count below 0x80.
private const val COMPACT_MARK = 0x80.toByte()

private fun parseCompact(p: ByteArray, wanted: LongArray): CanPacket {
    val packet = PacketBuilder((p.size - 1) / 3, p.size, wanted)
    var o = 1
    while (o + 3 <= p.size) {
        val h = (p[o].toInt() and 0xFF) or ((p[o + 1].toInt() and 0xFF) shl 8)
        val len = p[o + 2].toInt() and 0xFF
        o += 3
        if (len > 8 || o + len > p.size) break
        packet.add(h ushr 11, h and 0x7FF, p, o, len)
        o += len
    }
    return packet.build()
}
