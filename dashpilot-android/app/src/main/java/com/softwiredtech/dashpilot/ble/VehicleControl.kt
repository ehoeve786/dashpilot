package com.softwiredtech.dashpilot.ble

import android.util.Log
import com.softwiredtech.dashpilot.datasource.DashKitBleManager
import java.util.UUID

/**
 * Sends high-level Tesla vehicle-control commands to the DashKit over BLE.
 *
 * The firmware exposes a control characteristic (CADA0004) that accepts a small
 * [opcode][value_lo][value_hi] packet and bit-packs the matching Tesla DBC
 * signal into a CAN frame. Opcodes mirror `vehicle_control.h` in the firmware.
 */
object VehicleControl {

    private const val TAG = "VehicleControl"

    val SERVICE_UUID: UUID = UUID.fromString("CADA0000-CA00-B1E0-B0D6-C000AA0100A1")
    val CONTROL_CHAR_UUID: UUID = UUID.fromString("CADA0004-CA00-B1E0-B0D6-C000AA0100A1")

    // --- Infotainment multi-finger tap binding ---
    // Tells the firmware which action to run when it sees an N-finger tap on
    // UI_status2.UI_activeTouchPoints. The value packs the finger count (3..5) in
    // the high byte and the action code in the low byte. Action codes are the
    // gestureValue each control carries in VehicleControls.kt (the source of
    // truth); 0 means "unbound".
    const val CMD_MULTI_FINGER_ACTION: Int = 0x40
    const val GESTURE_ACTION_NONE: Int = 0

    // --- Enter BLE pairing mode ---
    // Opens a window on the firmware during which one new (not-yet-bonded) device
    // may pair. Only this already-paired phone can send it (the control char
    // requires an encrypted link). Value is ignored by the firmware.
    const val CMD_ENTER_PAIRING: Int = 0x42

    // --- Reboot the DashKit ---
    // Restarts the ESP32 (esp_restart). Value is ignored by the firmware.
    const val CMD_REBOOT: Int = 0x44

    // --- Keepalive ping ---
    // Sent every ~15 s while connected and foregrounded; after the first ping
    // the firmware drops the link after 60 s of silence. Value is ignored.
    const val CMD_PING: Int = 0x45

    /** Bind (or clear, with actionValue 0) an N-finger tap to a control action. */
    fun sendFingerAction(manager: DashKitBleManager, fingers: Int, actionValue: Int): Boolean =
        send(manager, CMD_MULTI_FINGER_ACTION, (fingers shl 8) or (actionValue and 0xFF))

    /** Ask the DashKit to open a pairing window for one new device. */
    fun sendEnterPairing(manager: DashKitBleManager): Boolean {
        val ok = send(manager, CMD_ENTER_PAIRING, 1)
        // DashKit drops this phone to free its single connection slot for the
        // new device; tell the manager so it doesn't auto-reconnect and steal
        // the slot back during the window.
        if (ok) manager.expectPairingWindowDrop()
        return ok
    }

    /** Ask the DashKit to reboot (firmware calls esp_restart; value ignored). */
    fun sendReboot(manager: DashKitBleManager): Boolean =
        send(manager, CMD_REBOOT, 1)

    /** Keepalive ping so the firmware knows this app is still alive. */
    fun sendPing(manager: DashKitBleManager): Boolean =
        send(manager, CMD_PING, 1)

    /**
     * Write a control command to the DashKit. Returns true if the write was
     * dispatched (not necessarily acknowledged). No-op returning false if the
     * link is down or the control characteristic is unavailable.
     */
    fun send(manager: DashKitBleManager, opcode: Int, value: Int): Boolean {
        Log.d(TAG, "Sending control 0x%02X value=%d".format(opcode, value and 0xFFFF))
        return manager.writeCommand(SERVICE_UUID, CONTROL_CHAR_UUID, payload(opcode, value), TAG)
    }

    fun payload(opcode: Int, value: Int): ByteArray {
        val v = value and 0xFFFF
        return byteArrayOf(
            (opcode and 0xFF).toByte(),
            (v and 0xFF).toByte(),
            ((v shr 8) and 0xFF).toByte()
        )
    }
}
