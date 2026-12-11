package com.softwiredtech.dashpilot.datamodel.dash

/**
 * Stock Autosteer re-engage. The values are the mode byte of opcode 0x54.
 * Firmware stores them in NVS (`ap_reengage` / `mode`) and defaults to off.
 */
object ApReengageMode {
    const val OFF = 0
    const val SINGLE = 1
    const val DOUBLE = 2
    const val OPCODE = 0x54
    const val PREFERENCE_KEY = "ap_reengage_mode"

    /** Single and double down-pull are the only armed modes. */
    fun clamp(mode: Int): Int = when (mode) {
        SINGLE, DOUBLE -> mode
        else -> OFF
    }
}
