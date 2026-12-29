package com.softwiredtech.dashpilot.ble

import com.softwiredtech.dashpilot.datamodel.dash.ApReengageMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ApReengageCommandTest {
    @Test
    fun clamp_keeps_only_single_and_double() {
        assertEquals(ApReengageMode.OFF, ApReengageMode.clamp(0))
        assertEquals(ApReengageMode.SINGLE, ApReengageMode.clamp(1))
        assertEquals(ApReengageMode.DOUBLE, ApReengageMode.clamp(2))
        assertEquals(ApReengageMode.OFF, ApReengageMode.clamp(-1))
        assertEquals(ApReengageMode.OFF, ApReengageMode.clamp(3))
    }

    @Test
    fun payload_is_opcode_mode_and_a_zero_byte() {
        assertEquals(0x54, VehicleControl.CMD_AP_REENGAGE)
        for (mode in listOf(ApReengageMode.OFF, ApReengageMode.SINGLE, ApReengageMode.DOUBLE)) {
            assertArrayEquals(
                byteArrayOf(0x54, mode.toByte(), 0),
                VehicleControl.payload(VehicleControl.CMD_AP_REENGAGE, mode),
            )
        }
    }
}
