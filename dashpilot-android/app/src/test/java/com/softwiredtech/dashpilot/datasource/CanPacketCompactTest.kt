package com.softwiredtech.dashpilot.datasource

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class CanPacketCompactTest {
    @Test
    fun parses_compact_packet() {
        // 0x7F0 on bus 1 with 2 bytes, 0x118 on bus 3 with 0 bytes, then a frame cut short (dropped).
        val packet = byteArrayOf(
            0x80.toByte(),
            0xF0.toByte(), 0x0F, 2, 0x0A, 0x3C,
            0x18, 0x19, 0,
            0x29, 0x01, 8, 1, 2,
        )
        val parsed = parseCanPacket(packet)
        assertEquals(2, parsed.count)
        assertEquals(1, parsed.buses[0])
        assertEquals(0x7F0, parsed.addresses[0])
        assertEquals(2, parsed.lengths[0])
        assertArrayEquals(byteArrayOf(0x0A, 0x3C), parsed.data.copyOf(2))
        assertEquals(3, parsed.buses[1])
        assertEquals(0x118, parsed.addresses[1])
        assertEquals(0, parsed.lengths[1])
    }

    @Test
    fun skips_frames_not_wanted() {
        val packet = byteArrayOf(0x80.toByte(), 0xF0.toByte(), 0x0F, 2, 0x0A, 0x3C, 0x18, 0x19, 1, 0x55)
        val parsed = parseCanPacket(packet, wantedKeys(setOf(3L shl 32 or 0x118L)))
        assertEquals(1, parsed.count)
        assertEquals(0x118, parsed.addresses[0])
        assertEquals(0x55.toByte(), parsed.data[0])
    }
}
