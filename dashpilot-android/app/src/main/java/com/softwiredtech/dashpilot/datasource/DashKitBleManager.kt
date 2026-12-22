package com.softwiredtech.dashpilot.datasource

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.util.UUID
import com.softwiredtech.dashpilot.ble.VehicleControl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.softwiredtech.dashpilot.R

interface GattListener {
    fun onServicesReady(gatt: BluetoothGatt) {}
    fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) {}
    fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, status: Int) {}
    fun onCharacteristicWrite(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {}
    fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {}
    fun onDisconnected() {}
}

// Dedicated type so BLE connection failures group under their own
// Crashlytics issues instead of a generic java.lang.Exception.
class BleConnectionException(message: String) : Exception(message)

@SuppressLint("MissingPermission")
class DashKitBleManager(context: Context) {
    // The app context, whatever is passed: the manager lives as long as the connection, longer than any Activity,
    // and registers its bond receiver on this context.
    internal val context: Context = context.applicationContext

    companion object {
        private const val TAG = "DashKitBleManager"
        private const val DEVICE_NAME = "DashKit"

        /** The bonded DashKit, or null (Bluetooth off, no permission, not bonded). */
        fun bondedDashKit(context: Context): BluetoothDevice? =
            try {
                context.getSystemService(android.bluetooth.BluetoothManager::class.java)
                    ?.adapter?.takeIf { it.isEnabled }
                    ?.bondedDevices?.firstOrNull { it.name == DEVICE_NAME }
            } catch (e: SecurityException) {
                null
            }

        // A connection attempt is one scan + connect cycle. Retry a few times
        // with a pause in between (DashKit may be mid-reboot, or the previous
        // link may still be tearing down) before surfacing an error. The pause
        // also keeps us under Android's 5-scans-per-30s throttle, which
        // silently suppresses scan results when exceeded.
        private const val MAX_ATTEMPTS = 3
        private const val SCAN_TIMEOUT_MS = 15_000L
        private const val CONNECT_TIMEOUT_MS = 10_000L
        private const val RETRY_DELAY_MS = 2_000L
        private const val REWAIT_DELAY_MS = 10_000L
        private const val FAST_LINK_RECHECK_MS = 5_000L
        private const val DISCOVERY_PAUSE_MS = 150L
        private const val BUILD_READ_TIMEOUT_MS = 2_000L
        // DashKit build id (firmware 2026-12-07+): read before any other GATT op to decide whether the cache is valid.
        private val BUILD_SVC_UUID = UUID.fromString("CADA0400-CA00-B1E0-B0D6-C000AA0100A1")
        private val BUILD_CHR_UUID = UUID.fromString("CADA0401-CA00-B1E0-B0D6-C000AA0100A1")
        private const val PREFS = "dashkit_ble"
        private const val PREF_GATT_BUILD = "gatt_build_id"

        // A drop this soon after reaching Connected is treated as a setup
        // failure rather than a mid-session loss. Encryption is only initiated
        // when the data source subscribes (service discovery runs unencrypted),
        // so a stale bond shows up as repeated drops just after Connected.
        private const val QUICK_DROP_WINDOW_MS = 15_000L
        private const val MAX_QUICK_DROPS = 3

        // Matches PAIRING_WINDOW_S in the firmware.
        private const val PAIRING_WINDOW_MS = 120_000L
        private const val WIFI_MODE_DROP_WINDOW_MS = 10_000L

        // Keepalive interval; the firmware drops the link after 60 s without a
        // ping (KEEPALIVE_TIMEOUT_S), so this allows a few missed writes.
        private const val PING_INTERVAL_MS = 15_000L

        private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        // Operation queue: retry a refused operation every OP_RETRY_DELAY_MS for
        // OP_BUSY_WINDOW_MS; give up on one with no completion after OP_TIMEOUT_MS.
        private const val OP_RETRY_DELAY_MS = 50L
        private const val OP_BUSY_WINDOW_MS = 2_000L
        private const val OP_TIMEOUT_MS = 8_000L
    }

    private val crashlytics = FirebaseCrashlytics.getInstance()

    private val _connectionState = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    val connectionState: StateFlow<ConnectionStatus> = _connectionState

    var gatt: BluetoothGatt? = null
        private set

    var mtu: Int = 23
        private set

    private var scanning = false
    private val listeners = mutableListOf<GattListener>()

    // Guards against running the post-bond discovery sequence more than once
    // per connection (e.g. bonded-at-connect plus a stray bond broadcast).
    private var discoveryStarted = false
    private var bondReceiverRegistered = false

    // Set only when the app itself tears down the link (disconnect()). Any other
    // drop after a healthy connection — most commonly a DashKit reboot — is
    // treated as transient and triggers an automatic reconnect.
    @Volatile
    private var userInitiatedDisconnect = false

    // Connect attempt issued from a scan result but not yet CONNECTED. Tracked
    // so disconnect() and the connect timeout can cancel it — an abandoned
    // connectGatt() would otherwise keep running (and eventually hold an
    // unmanaged link to DashKit).
    @Volatile
    private var pendingGatt: BluetoothGatt? = null

    // Background wait: when the scans give up while the app runs in the background (keepAliveInBackground), the
    // manager does not fail. It hands the reconnect to Android instead: connectGatt(autoConnect = true) on the
    // DashKit last connected, which waits without scanning, at low power, for as long as it takes (the car out of
    // range, the DashKit off). State is Disconnected while waiting; it reconnects when the DashKit is back.
    @Volatile
    private var lastDevice: BluetoothDevice? = null
    @Volatile
    private var waitingInBackground = false

    // Scan+connect cycles used so far for the current connection intent.
    // Reset on connect(), on a successful connection, and when starting an
    // auto-reconnect after an unexpected drop.
    @Volatile
    private var attemptCount = 0

    // Stale-bond recovery. If DashKit no longer holds the key matching our OS
    // bond (its bond store was erased, or this phone's entry was evicted), every
    // reconnect completes service discovery and then dies when the subscription
    // triggers encryption. After MAX_QUICK_DROPS such cycles we delete the OS
    // bond and pair freshly — DashKit accepts that whenever its pairing window
    // is open. One reset per connection intent, so a refused re-pair can't loop.
    @Volatile
    private var quickDropCount = 0
    @Volatile
    private var bondResetDone = false
    @Volatile
    private var connectedAtMs = 0L

    // Set when this phone asks DashKit to open its pairing window. The firmware
    // drops us to free the single connection slot for the new device; until the
    // window ends we must not auto-reconnect and steal the slot back.
    @Volatile
    private var pairingWindowUntilMs = 0L

    /**
     * Called after sending the enter-pairing command: the upcoming disconnect
     * is expected, and auto-reconnect stays paused for the window duration.
     */
    fun expectPairingWindowDrop() {
        pairingWindowUntilMs = android.os.SystemClock.elapsedRealtime() + PAIRING_WINDOW_MS
    }

    /** The enter-pairing command did not reach the DashKit: no drop is coming. */
    fun cancelPairingWindowDrop() {
        pairingWindowUntilMs = 0L
    }

    // DashKit is rebooting into WiFi mode with BLE off; a reconnect scan would only time out.
    @Volatile
    private var wifiModeDropUntilMs = 0L

    fun expectWifiModeDrop() {
        wifiModeDropUntilMs = android.os.SystemClock.elapsedRealtime() + WIFI_MODE_DROP_WINDOW_MS
    }

    // All timeout/retry scheduling (plus the post-bond discovery delay) runs on
    // this handler; disconnect() clears it wholesale.
    private val handler = Handler(Looper.getMainLooper())

    // During a firmware update: no pings or commands; subscriptions and reads wait.
    @Volatile
    var suppressPings = false
        set(value) {
            field = value
            drainOps()
        }

    // Keepalive: reschedules itself while Connected and in the foreground.
    private val pingRunnable = object : Runnable {
        override fun run() {
            if (!(appInForeground || keepAliveInBackground) || _connectionState.value != ConnectionStatus.Connected) return
            if (!suppressPings) {
                VehicleControl.sendPing(this@DashKitBleManager)
            }
            handler.postDelayed(this, PING_INTERVAL_MS)
        }
    }

    // Backgrounded apps deliberately stop pinging so the firmware frees the
    // slot; the process keeps running, so the gate must be explicit.
    @Volatile
    private var appInForeground = true

    // Set while DashKitLinkService keeps the app running: the session (pings, auto-reconnect) carries on in the
    // background, holding the DashKit slot, so the Sport records keep up while the app is closed.
    @Volatile
    var keepAliveInBackground = false

    fun onAppForegrounded() {
        appInForeground = true
        requestFastLink()
        if (_connectionState.value == ConnectionStatus.Connected) {
            handler.removeCallbacks(pingRunnable)
            handler.post(pingRunnable)
        }
    }

    fun onAppBackgrounded() {
        appInForeground = false
        if (!keepAliveInBackground) handler.removeCallbacks(pingRunnable)
        else requestFastLink()
    }

    // Owner decision: while connected the link stays at HIGH (≈11–15 ms) on screen, off screen and headless, never
    // LOW_POWER, so the stream never slows. Re-requested on every connect and foreground/background change, since
    // some OEM stacks reset it.
    private fun requestFastLink() {
        val ok = gatt?.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) ?: return
        if (!ok) Log.w(TAG, "BLE: HIGH connection priority request refused")
    }
    private val fastLinkRunnable = Runnable { requestFastLink() }

    private val retryRunnable = Runnable {
        if (!userInitiatedDisconnect && _connectionState.value == ConnectionStatus.Connecting) {
            connectOrScan()
        }
    }

    // Reconnect to the bonded DashKit directly (connectGatt to its address; the DashKit's address is fixed) on the
    // first attempt of a cycle, as iOS does: no scan, no name filter, connected as soon as it advertises. Later
    // attempts, and a DashKit we hold no bond for (first pairing, or right after a stale-bond reset), scan.
    private fun connectOrScan() {
        val device = (lastDevice ?: bondedDashKit())?.takeIf {
            try { it.bondState == BluetoothDevice.BOND_BONDED } catch (_: SecurityException) { false }
        }
        if (device != null && attemptCount == 0 && pendingGatt == null && gatt == null) {
            Log.d(TAG, "Reconnecting straight to the bonded DashKit")
            crashlytics.log("BLE: direct reconnect to the bonded DashKit")
            attemptCount++
            connectTo(device)
        } else {
            startScan()
        }
    }

    private val scanTimeoutRunnable = Runnable {
        if (!scanning) return@Runnable
        Log.w(TAG, "Scan timed out without finding DashKit (attempt $attemptCount/$MAX_ATTEMPTS)")
        crashlytics.log("BLE: scan timed out (attempt $attemptCount/$MAX_ATTEMPTS)")
        stopScan()
        retryOrFail(context.getString(R.string.ble_dashkit_not_found))
    }

    private val connectTimeoutRunnable = Runnable {
        val pending = pendingGatt ?: return@Runnable
        pendingGatt = null
        Log.w(TAG, "Connect attempt timed out (attempt $attemptCount/$MAX_ATTEMPTS)")
        crashlytics.log("BLE: connect attempt timed out (attempt $attemptCount/$MAX_ATTEMPTS)")
        try { pending.close() } catch (_: Exception) {}
        retryOrFail(context.getString(R.string.ble_could_not_connect))
    }

    // Retry after a short pause while attempts remain, otherwise publish an
    // error so the UI leaves "Connecting…" instead of hanging forever.
    private fun retryOrFail(errorMessage: String) {
        if (userInitiatedDisconnect) return
        if (attemptCount < MAX_ATTEMPTS) {
            handler.postDelayed(retryRunnable, RETRY_DELAY_MS)
            return
        }
        // Never connected in this process (the app was opened away from the car): wait for the bonded DashKit.
        if (lastDevice == null && keepAliveInBackground && !appInForeground) lastDevice = bondedDashKit()
        if (keepAliveInBackground && !appInForeground && lastDevice != null) {
            Log.d(TAG, "$errorMessage; waiting in the background for DashKit to come back")
            crashlytics.log("BLE: scans gave up in the background; waiting with autoConnect")
            waitForDashKit()
            return
        }
        crashlytics.recordException(
            BleConnectionException("$errorMessage (after $attemptCount attempts)")
        )
        _connectionState.value = ConnectionStatus.Error(errorMessage)
        failPendingOps()
        forEachListener { it.onDisconnected() }
    }

    private fun waitForDashKit() {
        val device = lastDevice ?: return
        if (userInitiatedDisconnect || gatt != null) return
        stopScan()
        handler.removeCallbacks(retryRunnable)
        handler.removeCallbacks(connectTimeoutRunnable)
        pendingGatt?.let { try { it.close() } catch (_: Exception) {} }
        waitingInBackground = true
        _connectionState.value = ConnectionStatus.Disconnected
        failPendingOps()
        forEachListener { it.onDisconnected() }
        // No connect timeout: an autoConnect attempt is meant to wait indefinitely. On a link the app's session still
        // holds (hand off from the app) it connects at once.
        noteLinkState(device)
        pendingGatt = device.connectGatt(context, true, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    // An autoConnect wait that ended without connecting (Bluetooth restarted, status 133): wait again shortly.
    private val rewaitRunnable = Runnable {
        if (waitingInBackground && pendingGatt == null && gatt == null) waitForDashKit()
    }

    // DashKit uses "Just Works" pairing. Android must bond before it can touch
    // the encryption-protected characteristics, so we wait for the bond to
    // complete before requesting the MTU / discovering services.
    private val bondReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
            val device = intent.bluetoothDevice() ?: return
            val g = gatt ?: return
            if (device.address != g.device.address) return

            val state = intent.getIntExtra(
                BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR
            )
            if (state == BluetoothDevice.BOND_BONDED) {
                Log.d(TAG, "Bonded with DashKit")
                startDiscovery(g)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun Intent.bluetoothDevice(): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    fun addGattListener(listener: GattListener) {
        synchronized(listeners) { listeners.add(listener) }
        // If already connected with services discovered, notify immediately
        val g = gatt
        if (g != null && _connectionState.value == ConnectionStatus.Connected) {
            listener.onServicesReady(g)
        }
    }

    fun removeGattListener(listener: GattListener) {
        synchronized(listeners) { listeners.remove(listener) }
    }

    private fun forEachListener(action: (GattListener) -> Unit) {
        val snapshot = synchronized(listeners) { listeners.toList() }
        snapshot.forEach(action)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = result.device.name ?: result.scanRecord?.deviceName
            if (name != DEVICE_NAME) return
            // Duplicate advertisements are often delivered after stopScan();
            // never issue a second connectGatt() while one attempt or a live
            // connection exists.
            if (pendingGatt != null || gatt != null) return
            Log.d(TAG, "Found DashKit: ${result.device.address}")
            crashlytics.log("BLE: found DashKit, connecting")
            stopScan()
            connectTo(result.device)
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE scan failed: $errorCode")
            crashlytics.recordException(BleConnectionException("BLE scan failed (error $errorCode)"))
            _connectionState.value = ConnectionStatus.Error(context.getString(R.string.ble_scan_failed_code, errorCode))
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                if (pendingGatt !== g) {
                    // This attempt was already abandoned (timed out or torn
                    // down by disconnect()); don't let it hold a link.
                    Log.w(TAG, "Ignoring stale GATT connection")
                    try { g.close() } catch (_: Exception) {}
                    return
                }
                handler.removeCallbacks(connectTimeoutRunnable)
                pendingGatt = null
                if (waitingInBackground) {
                    // The DashKit is back: the normal bond / discovery sequence follows, with a fresh retry budget.
                    waitingInBackground = false
                    attemptCount = 0
                    _connectionState.value = ConnectionStatus.Connecting
                    crashlytics.log("BLE: DashKit back in range; reconnecting")
                }
                lastDevice = g.device
                Log.d(TAG, "Connected to GATT server")
                crashlytics.log("BLE: GATT connected (bondState=${g.device.bondState})")
                gatt = g
                discoveryStarted = false
                g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                // Pin the link to 1M PHY (firmware 0.1.4+ requests 1M too; older
                // firmware asks for 2M, and the central's preference wins). On 2M
                // the phone dropped the encrypted stream every ~10 min with a MIC
                // failure (status 61); the CAN stream needs a fraction of 1M's rate.
                g.setPreferredPhy(
                    BluetoothDevice.PHY_LE_1M_MASK, BluetoothDevice.PHY_LE_1M_MASK,
                    BluetoothDevice.PHY_OPTION_NO_PREFERRED
                )
                // DashKit's characteristics require an encrypted (paired) link.
                // Ensure we are bonded before discovering services.
                when (g.device.bondState) {
                    BluetoothDevice.BOND_BONDED -> {
                        Log.d(TAG, "Already bonded; proceeding to discovery")
                        startDiscovery(g)
                    }
                    BluetoothDevice.BOND_BONDING -> {
                        Log.d(TAG, "Bonding already in progress; waiting")
                    }
                    else -> {
                        Log.d(TAG, "Not bonded; starting pairing")
                        if (!g.device.createBond()) {
                            Log.e(TAG, "createBond() failed to start")
                            crashlytics.recordException(BleConnectionException("Could not start pairing (createBond failed)"))
                            _connectionState.value =
                                ConnectionStatus.Error(context.getString(R.string.ble_could_not_start_pairing))
                        }
                    }
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val wasPending = pendingGatt === g
                if (wasPending) {
                    handler.removeCallbacks(connectTimeoutRunnable)
                    pendingGatt = null
                }
                if (wasPending && waitingInBackground) {
                    try { g.close() } catch (_: Exception) {}
                    handler.postDelayed(rewaitRunnable, REWAIT_DELAY_MS)
                    return
                }
                if (!wasPending && g !== gatt) {
                    // A client we already abandoned or closed; nothing to do
                    // beyond making sure it releases its resources.
                    try { g.close() } catch (_: Exception) {}
                    return
                }
                Log.d(TAG, "Disconnected from GATT server")
                val reachedConnected = _connectionState.value == ConnectionStatus.Connected
                try { g.close() } catch (_: Exception) {}
                gatt = null
                discoveryStarted = false
                if (!reachedConnected) {
                    // Link dropped before the connection was fully up: DashKit
                    // refused/tore down a pairing, the previous link was still
                    // clearing, or the connect attempt itself failed (e.g.
                    // status 133). Retry a few times before surfacing an error.
                    Log.w(TAG, "Link dropped before setup completed (status=$status)")
                    crashlytics.log("BLE: link dropped before setup completed (status=$status, attempt $attemptCount/$MAX_ATTEMPTS)")
                    // An unbonded device at this point means the pairing itself
                    // did not stick — DashKit only accepts new phones while its
                    // pairing window is open.
                    val message =
                        if (g.device.bondState == BluetoothDevice.BOND_BONDED) {
                            context.getString(R.string.ble_could_not_connect)
                        } else {
                            context.getString(R.string.ble_pairing_rejected)
                        }
                    retryOrFail(message)
                    return
                }
                if (!userInitiatedDisconnect) {
                    if (android.os.SystemClock.elapsedRealtime() < pairingWindowUntilMs) {
                        // We asked DashKit to open its pairing window and it
                        // dropped us to free the only connection slot for the
                        // new device. Don't fight for it — stay disconnected;
                        // foregrounding the app (or a manual retry) reconnects
                        // once the window is over.
                        Log.d(TAG, "Dropped for pairing window; auto-reconnect paused")
                        crashlytics.log("BLE: dropped for pairing window; auto-reconnect paused")
                        _connectionState.value = ConnectionStatus.Disconnected
                        failPendingOps()
                        forEachListener { it.onDisconnected() }
                        return
                    }
                    if (android.os.SystemClock.elapsedRealtime() < wifiModeDropUntilMs) {
                        Log.d(TAG, "Dropped for WiFi mode; auto-reconnect paused")
                        crashlytics.log("BLE: dropped for WiFi mode; auto-reconnect paused")
                        wifiModeDropUntilMs = 0L
                        _connectionState.value = ConnectionStatus.Disconnected
                        failPendingOps()
                        forEachListener { it.onDisconnected() }
                        return
                    }
                    if (!appInForeground && !keepAliveInBackground) {
                        // Likely our own keepalive eviction; reconnecting from
                        // the background would squat on the slot without
                        // pinging. Foregrounding restores the session.
                        Log.d(TAG, "Dropped while backgrounded; reconnect deferred to foreground")
                        crashlytics.log("BLE: dropped while backgrounded; reconnect deferred to foreground")
                        _connectionState.value = ConnectionStatus.Disconnected
                        failPendingOps()
                        forEachListener { it.onDisconnected() }
                        return
                    }
                    val quickDrop =
                        android.os.SystemClock.elapsedRealtime() - connectedAtMs < QUICK_DROP_WINDOW_MS
                    quickDropCount = if (quickDrop) quickDropCount + 1 else 0
                    if (quickDrop && quickDropCount >= MAX_QUICK_DROPS && !bondResetDone &&
                        g.device.bondState == BluetoothDevice.BOND_BONDED
                    ) {
                        // Stale bond: discovery keeps succeeding but the link
                        // dies as soon as the subscription forces encryption.
                        // Delete our side of the bond so the next cycle pairs
                        // freshly instead of looping forever.
                        Log.w(TAG, "Repeated drops right after connect on a bonded link; removing stale bond to re-pair")
                        crashlytics.log("BLE: removing stale bond after $quickDropCount quick drops; re-pairing")
                        bondResetDone = true
                        quickDropCount = 0
                        removeBond(g.device)
                        // removeBond is asynchronous — reconnect after a pause
                        // so the next attempt starts from a clean, unbonded
                        // state and pairs freshly.
                        _connectionState.value = ConnectionStatus.Connecting
                        failPendingOps()
                        forEachListener { it.onDisconnected() }
                        attemptCount = 0
                        handler.postDelayed(retryRunnable, RETRY_DELAY_MS)
                        return
                    }
                    // Unexpected drop after a healthy connection (typically a
                    // DashKit reboot). The bond survives the reboot, so restart
                    // the scan: it reconnects, re-discovers services and the
                    // data source re-subscribes via onServicesReady.
                    Log.d(TAG, "Link dropped after connect; auto-reconnecting")
                    crashlytics.recordException(BleConnectionException("Link dropped unexpectedly after connect (status=$status); auto-reconnecting"))
                    _connectionState.value = ConnectionStatus.Connecting
                    failPendingOps()
                    forEachListener { it.onDisconnected() }
                    attemptCount = 0  // fresh retry budget for the reconnect
                    connectOrScan()
                    return
                }
                _connectionState.value = ConnectionStatus.Disconnected
                failPendingOps()
                forEachListener { it.onDisconnected() }
            }
        }

        override fun onPhyUpdate(g: BluetoothGatt, txPhy: Int, rxPhy: Int, status: Int) {
            Log.d(TAG, "PHY updated tx=$txPhy rx=$rxPhy status=$status")
            crashlytics.log("BLE: PHY updated tx=$txPhy rx=$rxPhy status=$status")
        }

        override fun onMtuChanged(g: BluetoothGatt, newMtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                mtu = newMtu
                Log.d(TAG, "MTU changed to $newMtu")
            }
            g.discoverServices()
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e(TAG, "Service discovery failed: $status")
                crashlytics.recordException(BleConnectionException("Service discovery failed (status=$status)"))
                _connectionState.value = ConnectionStatus.Error(context.getString(R.string.ble_service_discovery_failed))
                return
            }
            if (g !== gatt) return
            // Cache check before anything else touches a handle (see cacheCheck).
            if (cacheCheck != CacheCheck.DONE) {
                val build = g.getService(BUILD_SVC_UUID)?.getCharacteristic(BUILD_CHR_UUID)
                when {
                    build != null -> { readBuildId(g, build); return }
                    cacheCheck == CacheCheck.CACHED -> { refreshAndRediscover(g, "no build id in the cache"); return }
                    else -> cacheCheck = CacheCheck.DONE  // refreshed, firmware without a build id: as before
                }
            }
            servicesReady(g)
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            Log.d(TAG, "onDescriptorWrite status=${if (status == BluetoothGatt.GATT_SUCCESS) "SUCCESS" else status.toString()}")
            completeOp(OpKind.SUBSCRIBE, descriptor.characteristic?.uuid, status)
            forEachListener { it.onDescriptorWrite(g, descriptor, status) }
            drainOps()
        }

        // API 33+
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            forEachListener { it.onCharacteristicChanged(g, characteristic, value) }
        }

        // API < 33
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            forEachListener { it.onCharacteristicChanged(g, characteristic, value) }
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            completeOp(OpKind.WRITE, characteristic.uuid, status)
            // Listeners first, so a firmware update's next chunk gets the slot.
            forEachListener { it.onCharacteristicWrite(g, characteristic, status) }
            drainOps()
        }

        // API 33+
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (characteristic.uuid == BUILD_CHR_UUID && onBuildIdRead(g, value, status)) return
            completeOp(OpKind.READ, characteristic.uuid, status)
            forEachListener { it.onCharacteristicRead(g, characteristic, value, status) }
            drainOps()
        }

        // API < 33
        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: ByteArray(0)
            if (characteristic.uuid == BUILD_CHR_UUID && onBuildIdRead(g, value, status)) return
            completeOp(OpKind.READ, characteristic.uuid, status)
            forEachListener { it.onCharacteristicRead(g, characteristic, value, status) }
            drainOps()
        }
    }

    // Discovery done and the cache checked: the session is up.
    private fun servicesReady(g: BluetoothGatt) {
        Log.d(TAG, "Discovered ${g.services.size} services:")
        for (s in g.services) {
            Log.d(TAG, "  service: ${s.uuid}")
            for (c in s.characteristics) {
                Log.d(TAG, "    char: ${c.uuid} props=${c.properties}")
            }
        }
        crashlytics.log("BLE: connected (${g.services.size} services, mtu=$mtu)")
        attemptCount = 0
        connectedAtMs = android.os.SystemClock.elapsedRealtime()
        _connectionState.value = ConnectionStatus.Connected
        forEachListener { it.onServicesReady(g) }
        // Immediate first ping: the firmware only arms its timeout once
        // one arrives.
        handler.removeCallbacks(pingRunnable)
        handler.post(pingRunnable)
        // Ask again once the subscriptions and CAN filter writes are through, in case the stack reset it.
        handler.removeCallbacks(fastLinkRunnable)
        handler.postDelayed(fastLinkRunnable, FAST_LINK_RECHECK_MS)
    }

    // GATT cache check. Clearing Android's cache on every connect forced a full service discovery at ATT MTU 23
    // (~2.3 s on the car). A stale cache is only a risk after a firmware update (handles can move under the same
    // UUIDs, and a write would hit the wrong attribute). So: MTU first, discovery from the cache, then read the
    // DashKit's build id before any other GATT op. Same as the last one seen: the cache is good. Different, missing
    // or unreadable: clear the cache, rediscover, read and store the new id. Firmware without a build id is cleared
    // every time, as before.
    private enum class CacheCheck { CACHED, REFRESHED, DONE }
    private var cacheCheck = CacheCheck.DONE
    private var buildReadPending = false
    private val buildReadTimeout = Runnable {
        val g = gatt ?: return@Runnable
        if (buildReadPending) {
            buildReadPending = false
            buildIdUnavailable(g, "build id read timed out")
        }
    }

    private fun readBuildId(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
        buildReadPending = true
        handler.removeCallbacks(buildReadTimeout)
        handler.postDelayed(buildReadTimeout, BUILD_READ_TIMEOUT_MS)
        @Suppress("DEPRECATION")
        if (!g.readCharacteristic(ch)) {
            handler.removeCallbacks(buildReadTimeout)
            buildReadPending = false
            buildIdUnavailable(g, "build id read refused")
        }
    }

    // No build id to compare: a cached table can't be trusted, a fresh one is used as it is.
    private fun buildIdUnavailable(g: BluetoothGatt, why: String) {
        if (cacheCheck == CacheCheck.CACHED) refreshAndRediscover(g, why)
        else { cacheCheck = CacheCheck.DONE; servicesReady(g) }
    }

    // True if this read was the cache check's (consumed here).
    private fun onBuildIdRead(g: BluetoothGatt, value: ByteArray, status: Int): Boolean {
        if (!buildReadPending || g !== gatt) return false
        buildReadPending = false
        handler.removeCallbacks(buildReadTimeout)
        val id = if (status == BluetoothGatt.GATT_SUCCESS && value.size == 8) value.joinToString("") { "%02x".format(it) } else null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (cacheCheck == CacheCheck.CACHED) {
            if (id != null && id == prefs.getString(PREF_GATT_BUILD, null)) {
                Log.d(TAG, "GATT cache kept (DashKit build $id)")
                cacheCheck = CacheCheck.DONE
                handler.post { servicesReady(g) }
            } else {
                refreshAndRediscover(g, "DashKit build changed ($id)")
            }
        } else {
            if (id != null) prefs.edit().putString(PREF_GATT_BUILD, id).apply()
            cacheCheck = CacheCheck.DONE
            handler.post { servicesReady(g) }
        }
        return true
    }

    private fun refreshAndRediscover(g: BluetoothGatt, why: String) {
        Log.d(TAG, "Clearing the GATT cache: $why")
        crashlytics.log("BLE: GATT cache cleared ($why)")
        cacheCheck = CacheCheck.REFRESHED
        try {
            val refresh = g.javaClass.getMethod("refresh")
            refresh.invoke(g)
        } catch (e: Exception) {
            Log.w(TAG, "Could not clear GATT cache: ${e.message}")
        }
        handler.postDelayed({ if (gatt === g) g.discoverServices() }, DISCOVERY_PAUSE_MS)
    }

    // Runs once the link is bonded: MTU first (discovery then runs with large ATT PDUs), then discovery and the cache
    // check above. Joining a link another session of this app holds: its cache was just built, no check.
    private fun startDiscovery(g: BluetoothGatt) {
        if (discoveryStarted) return
        discoveryStarted = true
        buildReadPending = false
        cacheCheck = if (linkAlreadyUp) CacheCheck.DONE else CacheCheck.CACHED
        linkAlreadyUp = false
        g.requestMtu(512)
    }

    /** A DashKit the app's startup scan just found: [connect] goes straight to it instead of scanning again.
     * Used once; a failed attempt falls back to the scan. */
    @Volatile
    var knownDevice: BluetoothDevice? = null

    fun connect() {
        if (_connectionState.value == ConnectionStatus.Connected ||
            _connectionState.value == ConnectionStatus.Connecting) return
        _connectionState.value = ConnectionStatus.Connecting
        waitingInBackground = false
        attemptCount = 0
        quickDropCount = 0
        bondResetDone = false
        userInitiatedDisconnect = false
        registerBondReceiver()
        val device = knownDevice
        knownDevice = null
        if (device != null) {
            Log.d(TAG, "Connecting to the DashKit found at startup: ${device.address}")
            crashlytics.log("BLE: connecting to the DashKit found at startup")
            attemptCount++
            connectTo(device)
        } else {
            connectOrScan()
        }
    }

    // The link to the DashKit was already up when this client connected (the headless session holds it): its GATT
    // cache is current, so discovery skips the cache refresh and its pause.
    private var linkAlreadyUp = false

    private fun noteLinkState(device: BluetoothDevice) {
        linkAlreadyUp = try {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)
                ?.getConnectionState(device, BluetoothProfile.GATT) == BluetoothProfile.STATE_CONNECTED
        } catch (_: SecurityException) { false }
        if (linkAlreadyUp) Log.d(TAG, "DashKit link already up (another session of this app); joining it")
    }

    private fun connectTo(device: BluetoothDevice) {
        handler.removeCallbacks(scanTimeoutRunnable)
        noteLinkState(device)
        pendingGatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        handler.postDelayed(connectTimeoutRunnable, CONNECT_TIMEOUT_MS)
    }

    /**
     * Headless start (phone boot, or the app swiped away): no scan, no screen. Hands the connection straight to
     * Android with connectGatt(autoConnect = true) on an already-bonded DashKit, which waits at low power until the
     * car is in range, then runs the normal bond / discovery / keepalive sequence. Only meaningful with
     * [keepAliveInBackground] set (so the pings and reconnects carry on with the app off screen).
     */
    fun connectInBackground(device: BluetoothDevice) {
        if (_connectionState.value == ConnectionStatus.Connected ||
            _connectionState.value == ConnectionStatus.Connecting) return
        keepAliveInBackground = true
        appInForeground = false
        userInitiatedDisconnect = false
        attemptCount = 0
        quickDropCount = 0
        bondResetDone = false
        lastDevice = device
        registerBondReceiver()
        waitForDashKit()
    }

    private fun bondedDashKit(): BluetoothDevice? = bondedDashKit(context)

    // BluetoothDevice.removeBond is a hidden API but stable since API 19 and
    // widely relied on (e.g. Nordic's BLE library) — there is no public way to
    // drop a bond programmatically.
    private fun removeBond(device: BluetoothDevice): Boolean =
        try {
            device.javaClass.getMethod("removeBond").invoke(device) as? Boolean ?: false
        } catch (e: Exception) {
            Log.w(TAG, "removeBond failed: ${e.message}")
            crashlytics.log("BLE: removeBond failed: ${e.message}")
            false
        }

    // Release = close only: this closes our GATT client and never writes a CCCD disable, role, filter or compact,
    // because another session of this app may share the link and its per-connection DashKit state (handoffs in
    // DashKitLinkService). Android drops the BLE link only when its last client closes. Keep it that way.
    fun disconnect() {
        userInitiatedDisconnect = true
        waitingInBackground = false
        // Drops pending timeouts, scheduled retries and the discovery delay.
        handler.removeCallbacksAndMessages(null)
        stopScan()
        unregisterBondReceiver()
        pendingGatt?.let { try { it.close() } catch (_: Exception) {} }
        pendingGatt = null
        gatt?.close()
        gatt = null
        discoveryStarted = false
        _connectionState.value = ConnectionStatus.Disconnected
        failPendingOps()
        forEachListener { it.onDisconnected() }
    }

    private fun registerBondReceiver() {
        if (bondReceiverRegistered) return
        context.registerReceiver(
            bondReceiver,
            IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        )
        bondReceiverRegistered = true
    }

    private fun unregisterBondReceiver() {
        if (!bondReceiverRegistered) return
        try { context.unregisterReceiver(bondReceiver) } catch (_: Exception) {}
        bondReceiverRegistered = false
    }

    private fun startScan() {
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as android.bluetooth.BluetoothManager)
            .adapter ?: run {
            Log.e(TAG, "Bluetooth not available")
            crashlytics.recordException(BleConnectionException("Bluetooth not available"))
            _connectionState.value = ConnectionStatus.Error(context.getString(R.string.ble_bluetooth_unavailable))
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            Log.e(TAG, "BLE scanner not available")
            crashlytics.recordException(BleConnectionException("BLE scanner not available (Bluetooth off?)"))
            _connectionState.value = ConnectionStatus.Error(context.getString(R.string.ble_scanner_unavailable))
            return
        }
        // Low latency also in the background: a reconnect scan is short (at most MAX_ATTEMPTS x SCAN_TIMEOUT_MS) and
        // the owner wants the Android back as fast as the iPhone.
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        // Filter on the device name: filtered scans are exempt from most of
        // Android's unfiltered-scan restrictions (screen-off suspension and
        // harsher duty-cycle throttling).
        val filters = listOf(
            ScanFilter.Builder().setDeviceName(DEVICE_NAME).build()
        )
        try {
            scanner.startScan(filters, settings, scanCallback)
            scanning = true
            attemptCount++
            handler.removeCallbacks(scanTimeoutRunnable)
            handler.postDelayed(scanTimeoutRunnable, SCAN_TIMEOUT_MS)
            Log.d(TAG, "BLE scan started (attempt $attemptCount/$MAX_ATTEMPTS)")
            crashlytics.log("BLE: scan started (attempt $attemptCount/$MAX_ATTEMPTS)")
        } catch (e: SecurityException) {
            Log.e(TAG, "BLE scan failed — missing permission: ${e.message}")
            crashlytics.recordException(BleConnectionException("BLE scan failed — missing permission: ${e.message}"))
            _connectionState.value = ConnectionStatus.Error(context.getString(R.string.ble_missing_permission))
        } catch (e: Exception) {
            Log.e(TAG, "BLE scan failed: ${e.message}")
            crashlytics.recordException(BleConnectionException("BLE scan failed: ${e.message}"))
            _connectionState.value = ConnectionStatus.Error(context.getString(R.string.ble_scan_failed, e.message))
        }
    }

    private fun stopScan() {
        handler.removeCallbacks(scanTimeoutRunnable)
        if (!scanning) return
        try {
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as android.bluetooth.BluetoothManager).adapter
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: Exception) {}
        scanning = false
    }

    /** Subscribes to notifications through the operation queue. */
    fun subscribeWithRetry(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        logTag: String,
        label: String,
        urgent: Boolean = false,
    ) {
        val descriptor = characteristic.getDescriptor(CCCD_UUID)
        if (descriptor == null) {
            Log.e(logTag, "$label CCCD (0x2902) not discovered")
            return
        }
        enqueue(PendingOp(OpKind.SUBSCRIBE, gatt, characteristic, descriptor, null, logTag, "$label CCCD write", null,
            urgent = urgent))
    }

    /** Reads through the operation queue; the value arrives in
     * [GattListener.onCharacteristicRead]. */
    fun readCharacteristic(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        logTag: String
    ): Boolean {
        if (gatt !== this.gatt) return false
        enqueue(PendingOp(OpKind.READ, gatt, characteristic, null, null, logTag, "read", null))
        return true
    }

    fun hasCharacteristic(serviceUuid: UUID, charUuid: UUID): Boolean =
        gatt?.getService(serviceUuid)?.getCharacteristic(charUuid) != null

    /** Write-with-response to a characteristic on the current connection.
     * True if queued; false (no [onResult]) if there is no link or a firmware
     * update is running. [onResult] runs once on the main thread: true if
     * delivered, false if lost. */
    fun writeCommand(
        serviceUuid: UUID,
        charUuid: UUID,
        payload: ByteArray,
        logTag: String,
        onResult: ((delivered: Boolean) -> Unit)? = null,
        noResponse: Boolean = false,
        urgent: Boolean = false,
    ): Boolean {
        val gatt = gatt ?: run {
            Log.w(logTag, "No GATT connection; cannot write command")
            return false
        }
        val characteristic = gatt.getService(serviceUuid)?.getCharacteristic(charUuid) ?: run {
            Log.w(logTag, "Characteristic $charUuid not found; firmware may be older")
            return false
        }
        // Without a response only if the characteristic offers it (older firmware does not).
        val type = if (noResponse &&
            characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0
        ) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        if (suppressPings) {
            Log.w(logTag, "Firmware update in progress; command not sent")
            return false
        }
        enqueue(PendingOp(OpKind.WRITE, gatt, characteristic, null, payload, logTag, "command write", onResult, type, urgent))
        return true
    }

    // ---- GATT operation queue ----
    // Android allows one GATT operation at a time: writes, subscriptions and
    // reads go out one by one, each after the previous one completes.

    private enum class OpKind { WRITE, SUBSCRIBE, READ }

    private class PendingOp(
        val kind: OpKind,
        val gatt: BluetoothGatt,
        val characteristic: BluetoothGattCharacteristic,
        val descriptor: BluetoothGattDescriptor?,   // SUBSCRIBE
        val payload: ByteArray?,                    // WRITE
        val logTag: String,
        val label: String,
        val onResult: ((Boolean) -> Unit)?,
        val writeType: Int = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,  // WRITE
        val urgent: Boolean = false,  // the stream's own setup: ahead of other listeners' reads and subscriptions
    ) {
        var firstRefusedAtMs = 0L
        var sentAtMs = 0L
    }

    private val opQueue = ArrayDeque<PendingOp>()
    private var opInFlight: PendingOp? = null  // guarded by opQueue
    private val drainRunnable = Runnable { drainOps() }
    private val lateCallbacks = LateGattCallbacks<Pair<OpKind, UUID?>>()  // guarded by opQueue

    // Own handler: disconnect() clears the other one.
    private val resultHandler = Handler(Looper.getMainLooper())

    // Report the outcome on the main thread.
    private fun finishOp(op: PendingOp, delivered: Boolean) {
        op.onResult?.let { resultHandler.post { it(delivered) } }
    }

    // Urgent ops (the CAN stream's CCCD, role, filter, compact) go ahead of queued non-urgent ones, in their own
    // order, so the dash's data starts before the firmware-version read, OTA and Tesla status setup.
    private fun enqueue(op: PendingOp) {
        synchronized(opQueue) {
            if (op.urgent) {
                val at = opQueue.indexOfFirst { !it.urgent }
                if (at < 0) opQueue.addLast(op) else opQueue.add(at, op)
            } else {
                opQueue.addLast(op)
            }
        }
        drainOps()
    }

    // A completion callback arrived: if it is the operation in flight, it is done.
    private fun completeOp(kind: OpKind, charUuid: UUID?, status: Int) {
        synchronized(opQueue) {
            val op = opInFlight
            if (lateCallbacks.isLate(kind to charUuid, op?.let { it.kind to it.characteristic.uuid })) {
                Log.w(TAG, "Late $kind callback for $charUuid after a timeout; ignored")
                return
            }
            if (op == null) return
            if (op.kind != kind || op.characteristic.uuid != charUuid) return
            opInFlight = null
            lateCallbacks.completed()
            finishOp(op, status == BluetoothGatt.GATT_SUCCESS)
        }
    }

    // The link is gone: nothing queued or in flight will complete.
    private fun failPendingOps() {
        synchronized(opQueue) {
            handler.removeCallbacks(drainRunnable)
            opInFlight?.let { finishOp(it, false) }
            opInFlight = null
            opQueue.forEach { finishOp(it, false) }
            opQueue.clear()
            lateCallbacks.clear()
        }
    }

    private fun drainOps() {
        synchronized(opQueue) {
            handler.removeCallbacks(drainRunnable)   // one pending wake-up at most
            val now = android.os.SystemClock.elapsedRealtime()
            opInFlight?.let {
                if (it.gatt !== gatt) {
                    opInFlight = null
                    finishOp(it, false)
                } else if (now - it.sentAtMs > OP_TIMEOUT_MS) {
                    Log.w(it.logTag, "${it.label}: no completion after ${OP_TIMEOUT_MS} ms; giving up")
                    lateCallbacks.gaveUp(it.kind to it.characteristic.uuid)
                    opInFlight = null
                    finishOp(it, false)
                }
            }
            if (suppressPings) {
                // Firmware update: drop commands; subscriptions and reads wait.
                val held = opQueue.filter { it.kind != OpKind.WRITE }
                opQueue.filter { it.kind == OpKind.WRITE }.forEach { finishOp(it, false) }
                opQueue.clear()
                opQueue.addAll(held)
                held.forEach { it.firstRefusedAtMs = 0L }
                opInFlight?.let {
                    handler.postDelayed(drainRunnable, it.sentAtMs + OP_TIMEOUT_MS + 1 - now)
                }
                return
            }
            while (opInFlight == null) {
                val next = opQueue.firstOrNull() ?: return
                if (next.gatt !== gatt) {
                    opQueue.removeFirst()  // queued for a link that is gone
                    finishOp(next, false)
                    continue
                }
                val accepted = try {
                    dispatchOp(next)
                } catch (e: Exception) {
                    // E.g. permission revoked: drop it rather than retry.
                    Log.w(next.logTag, "${next.label}: ${e.message}; dropping")
                    opQueue.removeFirst()
                    finishOp(next, false)
                    continue
                }
                if (accepted) {
                    opQueue.removeFirst()
                    next.sentAtMs = now
                    opInFlight = next
                    lateCallbacks.sent()
                    break
                }
                if (next.firstRefusedAtMs == 0L) next.firstRefusedAtMs = now
                if (now - next.firstRefusedAtMs >= OP_BUSY_WINDOW_MS) {
                    Log.w(next.logTag, "${next.label}: not accepted for ${OP_BUSY_WINDOW_MS} ms; dropping")
                    opQueue.removeFirst()
                    finishOp(next, false)
                    continue
                }
                handler.postDelayed(drainRunnable, OP_RETRY_DELAY_MS)
                return
            }
            // Catches a lost completion when nothing else is queued.
            opInFlight?.let {
                handler.postDelayed(drainRunnable, it.sentAtMs + OP_TIMEOUT_MS + 1 - now)
            }
        }
    }

    private fun dispatchOp(op: PendingOp): Boolean = when (op.kind) {
        OpKind.WRITE -> {
            val payload = op.payload ?: ByteArray(0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                op.gatt.writeCharacteristic(op.characteristic, payload, op.writeType) == BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                op.characteristic.writeType = op.writeType
                @Suppress("DEPRECATION")
                op.characteristic.value = payload
                @Suppress("DEPRECATION")
                op.gatt.writeCharacteristic(op.characteristic)
            }
        }
        OpKind.SUBSCRIBE -> {
            val descriptor = op.descriptor
            if (descriptor == null) {
                false
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                op.gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ==
                    BluetoothGatt.GATT_SUCCESS
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                op.gatt.writeDescriptor(descriptor)
            }
        }
        OpKind.READ -> {
            @Suppress("DEPRECATION")
            op.gatt.readCharacteristic(op.characteristic)
        }
    }
}
