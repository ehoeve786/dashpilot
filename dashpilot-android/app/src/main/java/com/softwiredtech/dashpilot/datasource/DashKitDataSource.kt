package com.softwiredtech.dashpilot.datasource

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.util.Log
import com.softwiredtech.dashpilot.ble.VehicleControl
import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.datamodel.dash.getDashKitControl
import com.softwiredtech.dashpilot.vehicle.CanFrameDecoder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow
import java.util.UUID

@SuppressLint("MissingPermission")
class DashKitDataSource(
    private val manager: DashKitBleManager,
    private val decoder: CanFrameDecoder,
) : IDataSource, GattListener {

    companion object {
        private const val TAG = "DashKitDataSource"
        private val SERVICE_UUID = UUID.fromString("CADA0000-CA00-B1E0-B0D6-C000AA0100A1")
        private val CHAR_UUID = UUID.fromString("CADA0001-CA00-B1E0-B0D6-C000AA0100A1")
        // CAN filter (write): the (bus, id) list the DashKit forwards.
        private val FILTER_UUID = UUID.fromString("CADA0002-CA00-B1E0-B0D6-C000AA0100A1")
        private const val FOREGROUND_PERIOD_MS = 40L
        private const val BACKGROUND_PERIOD_MS = 250L
    }

    // A new packet arrived. The CarState is built from the latest values when the
    // throttle below lets one out, not per notification: the DashKit sends far more packets than are shown.
    private val _incoming = MutableSharedFlow<Unit>(replay = 1)  // a SharedFlow passes equal values on

    // At most one state per 40 ms on screen, 250 ms in the background (records and taps need no more). Unlike
    // sample(), which ticks every period even with no data, this waits only after a state went out: with no frames
    // (disconnected, waiting for the DashKit) the collector just suspends. Share it (ConnectionViewModel shareIn)
    // rather than collecting it several times.
    override val incomingMessages: Flow<CarState> = flow {
        _incoming.conflate().collect {
            emit(snapshot())
            delay(if (background) BACKGROUND_PERIOD_MS else FOREGROUND_PERIOD_MS)
        }
    }

    @Volatile private var decoded = false  // a packet changed the decoder's state since the last snapshot
    private val stateValues = DoubleArray(CarState.FIELD_COUNT)
    private var currentState = CarState()

    // The state is read out of the decoder only here, at most once per emitted state, not per packet.
    @Synchronized private fun snapshot(): CarState {
        if (decoded) {
            decoded = false
            if (decoder.readState(stateValues)) currentState = CanFrameDecoder.arrayToCarState(stateValues)
        }
        return currentState
    }

    @Volatile private var wanted = LongArray(0)  // bus shl 32 or id, sorted, for every id the mapper reads

    // Two CAN filters: everything the mapper reads, and the background subset (isBackgroundMessage in
    // can_subscriptions.h: what the Sport records and Home Assistant taps need). The app switches to the small one
    // while it is not on screen, so the DashKit sends about a third of the ids: less radio time, less decoding.
    @Volatile private var filterFull = ByteArray(0)
    @Volatile private var filterBackground = ByteArray(0)
    @Volatile private var background = false

    /** The app went to the background (true) or came back (false): send the matching CAN filter. */
    fun setBackground(bg: Boolean) {
        if (background == bg) return
        background = bg
        if (filterFull.isNotEmpty()) writeFilter()
    }

    // Which phone sends the commands when two are connected (0x4F: 0 claims, 1 read-only), from "DashKit controls
    // the car". The Android keeps its claim off screen and in the headless session: it is the controlling phone,
    // and a second phone set to display only connects read-only. Firmware without it rejects the write.
    private fun writeRole() {
        val controls = getDashKitControl(manager.context)
        Log.d(TAG, if (controls) "Claiming control" else "Read-only (yielding control)")
        manager.writeCommand(
            VehicleControl.SERVICE_UUID, VehicleControl.CONTROL_CHAR_UUID,
            VehicleControl.payload(VehicleControl.CMD_BLE_ROLE, if (controls) 0 else 1),
            // Without a response where the firmware offers it: one fewer round trip before the stream starts (the
            // link layer still delivers it in order; firmware that rejects the role never answered usefully anyway).
            TAG, noResponse = true, urgent = true
        )
    }

    private fun writeFilter() {
        val small = background && filterBackground.isNotEmpty()
        val payload = if (small) filterBackground else filterFull
        if (payload.isEmpty()) return
        Log.d(TAG, if (small) "Background CAN filter" else "Full CAN filter")
        manager.writeCommand(SERVICE_UUID, FILTER_UUID, payload, TAG, urgent = true)
    }

    override fun connect(address: String) {
        manager.addGattListener(this)
        manager.connect()
    }

    override fun disconnect() {
        manager.removeGattListener(this)
        decoder.destroy()
    }

    override fun onServicesReady(gatt: BluetoothGatt) {
        val service = gatt.getService(SERVICE_UUID)
        if (service == null) {
            Log.e(TAG, "CAN BLE service not found")
            return
        }
        val characteristic = service.getCharacteristic(CHAR_UUID)
        if (characteristic == null) {
            Log.e(TAG, "CAN BLE characteristic not found")
            return
        }
        gatt.setCharacteristicNotification(characteristic, true)
        manager.subscribeWithRetry(gatt, characteristic, TAG, "CAN", urgent = true)
    }

    // Once notifications are on, tell the DashKit which CAN ids this vehicle's
    // decoder reads. Stream-all firmware forwards exactly those (any id, no
    // manifest change needed); older firmware forwards the ones its hardware
    // filters accept, as before. The DashKit clears the list on disconnect.
    override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
        if (descriptor.characteristic?.uuid != CHAR_UUID || status != BluetoothGatt.GATT_SUCCESS) return
        writeRole()
        val payload = decoder.canFilterPayload()
        if (payload.isEmpty()) {
            // No mapper for this vehicle, or more ids than one write carries.
            Log.w(TAG, "No CAN filter for this vehicle; the DashKit sends its default set")
            return
        }
        wanted = wantedKeys(filterIds(payload))
        filterFull = payload
        filterBackground = decoder.backgroundCanFilterPayload()
        Log.d(TAG, "Subscribing to ${wanted.size} CAN ids (${filterIds(filterBackground).size} in the background)")
        writeFilter()
        manager.writeCommand(
            VehicleControl.SERVICE_UUID, VehicleControl.CONTROL_CHAR_UUID,
            VehicleControl.payload(VehicleControl.CMD_COMPACT, 1), TAG, noResponse = true, urgent = true
        )
    }

    // The ids in a CAN filter payload: per bus [bus][count][id LE32 x count].
    private fun filterIds(p: ByteArray): Set<Long> {
        val ids = HashSet<Long>()
        var o = 0
        while (o + 2 <= p.size) {
            val bus = p[o].toLong() and 0xFF
            val n = p[o + 1].toInt() and 0xFF
            o += 2
            repeat(n) {
                if (o + 4 > p.size) return ids
                val id = java.nio.ByteBuffer.wrap(p, o, 4).order(java.nio.ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                ids.add(bus shl 32 or id)
                o += 4
            }
        }
        return ids
    }

    override fun onCharacteristicChanged(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        if (characteristic.uuid != CHAR_UUID) return
        parseAndEmit(value)
    }

    private fun parseAndEmit(payload: ByteArray) {
        if (payload.isEmpty()) return
        // Decode only what the mapper reads: another device on the DashKit (CANLens over USB or Wi-Fi) may
        // have it send more, and running the mapper on every frame of a whole bus stalls this thread.
        val packet = parseCanPacket(payload, wanted)
        if (packet.count > 0) {
            if (!decoder.decode(packet)) return
            decoded = true
        }
        _incoming.tryEmit(Unit)
    }
}
