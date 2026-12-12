package com.softwiredtech.dashpilot.datamodel.dash

/** Opcode 0x54 mode byte. Firmware NVS `ap_reengage` / `mode`. */
object ApReengageMode {
    const val OFF = 0
    const val SINGLE = 1
    const val DOUBLE = 2

    fun clamp(mode: Int): Int = when (mode) {
        SINGLE, DOUBLE -> mode
        else -> OFF
    }
}
