package com.softwiredtech.dashpilot.replay

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.jni.VehicleBridge
import com.softwiredtech.dashpilot.vehicle.CanFrameDecoder
import com.softwiredtech.dashpilot.vehicle.VehicleProfileLoader
import java.io.ByteArrayOutputStream

/** One CAN frame from a CANLens csv (ms,bus,0xid,hex). */
data class Frame(val bus: Int, val id: Long, val data: ByteArray)

/**
 * The replay fixture (androidTest assets/replay/tacc_drive.csv): 33 s of a real legacy Model Y drive from the
 * canlens-logs recording can-log-dashkit-2026-11-22-102056.csv, trimmed to every frame of its last 2 s plus the last
 * frame per (bus, id, first byte) before that, so slow and multiplexed messages still carry their values. At its end
 * the car is in D at 60 km/h with TACC set (59.4), climate on, tyres 2.80-2.85 bar. The host decoder
 * (bridge/car, legacy profile) gives the values the tests expect; see HANDOFF.md "Emulator tests".
 */
object Replay {
    fun fixture(name: String = "replay/tacc_drive.csv"): List<Frame> {
        val ctx = InstrumentationRegistry.getInstrumentation().context  // the test APK's assets
        return ctx.assets.open(name).bufferedReader().useLines { lines ->
            lines.drop(1).mapNotNull(::parse).toList()
        }
    }

    fun frame(bus: Int, id: Long, hex: String) = Frame(bus, id, hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray())

    private fun parse(line: String): Frame? {
        val p = line.split(',')
        if (p.size < 4) return null
        return frame(p[1].toInt(), p[2].removePrefix("0x").toLong(16), p[3])
    }

    /**
     * Frames as DashKit BLE notifications in the original format (firmware ble_stream.c):
     * [count < 0x80] then per frame [timestamp_us LE32][bus][id LE32][len][data].
     */
    fun blePackets(frames: List<Frame>, perPacket: Int = 12): List<ByteArray> {
        require(perPacket in 1..0x7F)
        return frames.chunked(perPacket).map { chunk ->
            val out = ByteArrayOutputStream()
            out.write(chunk.size)
            for (f in chunk) {
                repeat(4) { out.write(0) }
                out.write(f.bus)
                for (i in 0 until 4) out.write(((f.id shr (8 * i)) and 0xFF).toInt())
                out.write(f.data.size)
                out.write(f.data)
            }
            out.toByteArray()
        }
    }

    /** A decoder for the legacy (DashKit) profile, as the app builds it. */
    fun decoder(context: Context): CanFrameDecoder =
        CanFrameDecoder(VehicleBridge(), VehicleProfileLoader.loadProfile(context, "tesla", "config_dashkit.json"))

    /** Feeds [frames] through the C++ BLE path and returns the CarState the app would show. */
    fun decode(decoder: CanFrameDecoder, frames: List<Frame>): CarState {
        for (p in blePackets(frames)) decoder.decode(p)
        val values = DoubleArray(CarState.FIELD_COUNT)
        check(decoder.readState(values))
        return CanFrameDecoder.arrayToCarState(values)
    }

    // Comma 3X frames the DashKit relays (bus 1, app-only): DASHKIT_status bit 2 = a comma is on the link;
    // COMMA_status bit 0 active, bit 1 experimental, byte 1 vCruise.
    val dashkitComma = frame(1, 0x7F3, "04")
    val commaChill = frame(1, 0x7F0, "015a000000000000")
    val commaExperimental = frame(1, 0x7F0, "035a000000000000")
    // DAS_status (bus 0) with DAS_autopilotState 3 (ACTIVE_NOMINAL); the other bytes are the fixture's last frame.
    val autosteerActive = frame(0, 0x399, "030aff80b044304b")
}
