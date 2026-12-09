package com.softwiredtech.dashpilot.service

import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import com.softwiredtech.dashpilot.api.watchHomeAssistantTaps
import com.softwiredtech.dashpilot.datamodel.dash.SportRecords
import com.softwiredtech.dashpilot.datamodel.dash.getCarModel
import com.softwiredtech.dashpilot.datamodel.dash.profileConfigFile
import com.softwiredtech.dashpilot.datamodel.dash.getFingerActions
import com.softwiredtech.dashpilot.datasource.ConnectionStatus
import com.softwiredtech.dashpilot.datasource.DashKitBleManager
import com.softwiredtech.dashpilot.datasource.DashKitDataSource
import com.softwiredtech.dashpilot.jni.VehicleBridge
import com.softwiredtech.dashpilot.vehicle.CanFrameDecoder
import com.softwiredtech.dashpilot.vehicle.VehicleProfileLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch

/**
 * A DashKit session with no screen: what DashKitLinkService runs after a phone boot, or once the app is swiped away
 * (the Activity's ViewModel, which owns the normal session, is gone by then). It is the same link as the app's: one
 * BLE manager that waits for the bonded DashKit with autoConnect, pings it, and reconnects; the background CAN
 * filter; the Sport trip / park records; and the Home Assistant taps. No dashboard is built.
 *
 * Handoffs are make before break and release = close only (see DashKitLinkService): when the app opens, this session
 * is released once the app's own session is Connected (appSessionConnected); when the app closes, the app's session
 * is closed once this one is Connected (headlessConnected).
 */
internal class DashKitBackgroundSession(context: Context) {

    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var manager: DashKitBleManager? = null
    private var source: DashKitDataSource? = null
    private var closed = false

    /** [onFailed] runs when the link gives up (Bluetooth off, no permission): nothing left for the service to hold. */
    fun start(device: BluetoothDevice, onFailed: () -> Unit) {
        scope.launch {
            val carModel = getCarModel(context)
            val profile = VehicleProfileLoader.loadProfile(context, "tesla", carModel.profileConfigFile)
            val decoder = CanFrameDecoder(VehicleBridge(), profile)
            val ble = DashKitBleManager(context)
            val ds = DashKitDataSource(ble, decoder)
            synchronized(lock) {
                if (closed) {
                    decoder.destroy()
                    return@launch
                }
                manager = ble
                source = ds
            }
            ble.keepAliveInBackground = true
            ds.setBackground(true)
            ble.addGattListener(ds)

            launch {
                ble.connectionState.collect { st ->
                    DashKitLinkService.setStatus(context, st)
                    if (st is ConnectionStatus.Connected) DashKitLinkService.headlessConnected()
                    if (st is ConnectionStatus.Error) {
                        Log.w(TAG, "link gave up; stopping")
                        onFailed()
                    }
                }
            }

            // One upstream for both readers below, as ConnectionViewModel does.
            val messages = ds.incomingMessages.shareIn(this, SharingStarted.WhileSubscribed(), replay = 1)

            launch {
                val records = SportRecords.get(context)
                messages.collect { records.update(it, System.currentTimeMillis()) }
            }

            // Bound multi-finger taps: the bridge counts each completed 3-5 finger tap (gestureSeq).
            launch { watchHomeAssistantTaps(context, messages, { getFingerActions(context)[it] }) }

            ble.connectInBackground(device)
        }
    }

    /** Whether this session's link is up (an app session can then join it instead of connecting on its own). */
    val isConnected: Boolean
        get() = synchronized(lock) { manager }?.connectionState?.value == ConnectionStatus.Connected

    fun stop() {
        val (ble, ds) = synchronized(lock) {
            closed = true
            manager to source
        }
        scope.cancel()
        ds?.disconnect()
        ble?.disconnect()
    }

    private companion object {
        private const val TAG = "DashKitBackgroundSession"
    }
}
