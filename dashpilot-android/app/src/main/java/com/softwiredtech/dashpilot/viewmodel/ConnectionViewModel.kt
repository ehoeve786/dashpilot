package com.softwiredtech.dashpilot.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.softwiredtech.dashpilot.datamodel.dash.DASH_PREFS_NAME
import com.softwiredtech.dashpilot.datamodel.dash.getAutoStartDrive
import com.softwiredtech.dashpilot.datamodel.dash.setAutoStartDrive
import com.softwiredtech.dashpilot.navigation.AutoStartDriveGate
import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.datamodel.dash.DashState
import com.softwiredtech.dashpilot.datamodel.dash.KickdownSettings
import com.softwiredtech.dashpilot.datamodel.dash.DisplaySettings
import com.softwiredtech.dashpilot.datamodel.dash.PREF_ALWAYS_ON_BLIND_SPOT_MONITOR
import com.softwiredtech.dashpilot.datamodel.dash.PREF_DARK_MODE
import com.softwiredtech.dashpilot.datamodel.dash.PREF_DARK_MODE_BACKGROUND_GRAY
import com.softwiredtech.dashpilot.datamodel.dash.CarModel
import com.softwiredtech.dashpilot.datamodel.dash.getCarModel
import com.softwiredtech.dashpilot.datamodel.dash.profileConfigFile
import com.softwiredtech.dashpilot.datamodel.dash.setCarModel
import com.softwiredtech.dashpilot.datamodel.dash.PREF_RENDER_QUALITY
import com.softwiredtech.dashpilot.datamodel.dash.PREF_SHOW_CAR_BATTERY
import com.softwiredtech.dashpilot.datamodel.dash.PREF_SHOW_ODOMETER
import com.softwiredtech.dashpilot.datamodel.dash.PREF_SHOW_PHONE_BATTERY
import com.softwiredtech.dashpilot.datamodel.dash.PREF_USE_IMPERIAL
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_ALWAYS_ON_BLIND_SPOT_MONITOR
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_DARK_MODE
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_DARK_MODE_BACKGROUND_GRAY
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_RENDER_QUALITY
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_SHOW_CAR_BATTERY
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_SHOW_ODOMETER
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_SHOW_PHONE_BATTERY
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_USE_IMPERIAL
import com.softwiredtech.dashpilot.datamodel.dash.getPinnedControl
import com.softwiredtech.dashpilot.datamodel.dash.setPinnedControl
import com.softwiredtech.dashpilot.datamodel.dash.getFingerActions
import com.softwiredtech.dashpilot.datamodel.dash.setFingerActions
import com.softwiredtech.dashpilot.datamodel.dash.getSignalOffAutomation
import com.softwiredtech.dashpilot.datamodel.dash.getTouchAutoHighBeamAutomation
import com.softwiredtech.dashpilot.datamodel.dash.getWiperOffAutomation
import com.softwiredtech.dashpilot.datamodel.dash.setSignalOffAutomation
import com.softwiredtech.dashpilot.datamodel.dash.setTouchAutoHighBeamAutomation
import com.softwiredtech.dashpilot.datamodel.dash.setWiperOffAutomation
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_CLIMATE_KEEP_MINUTES
import com.softwiredtech.dashpilot.datamodel.dash.getClimateKeepAutomation
import com.softwiredtech.dashpilot.datamodel.dash.setClimateKeepAutomation
import com.softwiredtech.dashpilot.datamodel.dash.getClimateKeepMinutes
import com.softwiredtech.dashpilot.datamodel.dash.setClimateKeepMinutes
import com.softwiredtech.dashpilot.datamodel.dash.DEFAULT_SPORT_KICKDOWN_PERCENT
import com.softwiredtech.dashpilot.datamodel.dash.getSportKickdownAutomation
import com.softwiredtech.dashpilot.datamodel.dash.setSportKickdownAutomation
import com.softwiredtech.dashpilot.datamodel.dash.getSportKickdownPercent
import com.softwiredtech.dashpilot.datamodel.dash.ApReengageMode
import com.softwiredtech.dashpilot.datamodel.dash.getApReengageMode
import com.softwiredtech.dashpilot.datamodel.dash.setApReengageMode
import com.softwiredtech.dashpilot.datamodel.dash.AcSwingSettings
import com.softwiredtech.dashpilot.datamodel.dash.getAcSwing
import com.softwiredtech.dashpilot.datamodel.dash.setAcSwing
import com.softwiredtech.dashpilot.datamodel.dash.setSportKickdownPercent
import com.softwiredtech.dashpilot.ui.controls.ControlsState
import com.softwiredtech.dashpilot.ui.controls.controlById
import com.softwiredtech.dashpilot.api.HomeAssistantWebhooks
import com.softwiredtech.dashpilot.api.watchHomeAssistantTaps
import com.softwiredtech.dashpilot.datasource.DataSourceType
import com.softwiredtech.dashpilot.datasource.cacheForConnection
import com.softwiredtech.dashpilot.datasource.ConnectionStatus
import com.softwiredtech.dashpilot.datasource.IDataSource
import com.softwiredtech.dashpilot.datasource.DashKitBleManager
import com.softwiredtech.dashpilot.datasource.DashKitDataSource
import com.softwiredtech.dashpilot.datasource.DemoDataSource
import com.softwiredtech.dashpilot.datasource.WebsocketDataSource
import com.softwiredtech.dashpilot.ble.VehicleControl
import com.softwiredtech.dashpilot.jni.VehicleBridge
import com.softwiredtech.dashpilot.datamodel.dash.SportRecords
import com.softwiredtech.dashpilot.service.DashKitLinkService
import com.softwiredtech.dashpilot.vehicle.CanFrameDecoder
import com.softwiredtech.dashpilot.vehicle.VehicleProfileLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import com.softwiredtech.dashpilot.R

class ConnectionViewModel : ViewModel() {
    private val _dataSource = MutableStateFlow<IDataSource?>(null)
    private var connectionJob: Job? = null

    private val _connectionStatus = MutableStateFlow<ConnectionStatus>(ConnectionStatus.Disconnected)
    val connectionStatus = _connectionStatus.asStateFlow()

    private val _bleManager = MutableStateFlow<DashKitBleManager?>(null)
    val bleManager: StateFlow<DashKitBleManager?> = _bleManager.asStateFlow()

    var blePermissionGate: ((onGranted: () -> Unit) -> Unit)? = null

    private val _hasAutoNavigatedToDashboard = MutableStateFlow(false)
    val hasAutoNavigatedToDashboard = _hasAutoNavigatedToDashboard.asStateFlow()

    fun markAutoNavigated() {
        _hasAutoNavigatedToDashboard.value = true
    }

    private val _pinnedControl = MutableStateFlow<String?>(null)
    private val _autoStartDrive = MutableStateFlow(false)
    val autoStartDrive = _autoStartDrive.asStateFlow()
    val autoStartDriveGate = AutoStartDriveGate()

    fun loadAutoStartDrive(context: Context) {
        _autoStartDrive.value = getAutoStartDrive(context)
    }

    fun updateAutoStartDrive(context: Context, enabled: Boolean) {
        setAutoStartDrive(context, enabled)
        _autoStartDrive.value = enabled
    }

    val pinnedControl = _pinnedControl.asStateFlow()

    fun loadPinnedControl(context: Context) {
        _pinnedControl.value = getPinnedControl(context)
    }

    fun togglePinnedControl(context: Context, id: String) {
        val next = if (_pinnedControl.value == id) null else id
        setPinnedControl(context, next)
        _pinnedControl.value = next
    }

    private val _wiperOffAutomation = MutableStateFlow(false)
    val wiperOffAutomation = _wiperOffAutomation.asStateFlow()
    private val _signalOffAutomation = MutableStateFlow(false)
    val signalOffAutomation = _signalOffAutomation.asStateFlow()
    private val _touchAutoHighBeamAutomation = MutableStateFlow(false)
    val touchAutoHighBeamAutomation = _touchAutoHighBeamAutomation.asStateFlow()

    private val _climateKeepAutomation = MutableStateFlow(false)
    val climateKeepAutomation = _climateKeepAutomation.asStateFlow()

    private val _climateKeepMinutes = MutableStateFlow(DEFAULT_CLIMATE_KEEP_MINUTES)
    val climateKeepMinutes = _climateKeepMinutes.asStateFlow()

    private val _sportKickdownAutomation = MutableStateFlow(false)
    val sportKickdownAutomation = _sportKickdownAutomation.asStateFlow()

    private val _sportKickdownPercent = MutableStateFlow(DEFAULT_SPORT_KICKDOWN_PERCENT)
    val sportKickdownPercent = _sportKickdownPercent.asStateFlow()

    private val _apReengageMode = MutableStateFlow(ApReengageMode.OFF)
    val apReengageMode = _apReengageMode.asStateFlow()

    private val _acSwing = MutableStateFlow(AcSwingSettings())
    val acSwing = _acSwing.asStateFlow()

    private val _fingerActions = MutableStateFlow<Map<Int, String>>(emptyMap())
    val fingerActions = _fingerActions.asStateFlow()

    // Home Assistant webhooks (Commands > Controls), offered as 3-, 4- and 5-finger tap actions.
    private val _haWebhooks = MutableStateFlow<List<HomeAssistantWebhooks.Hook>>(emptyList())
    val haWebhooks = _haWebhooks.asStateFlow()

    private val _carModel = MutableStateFlow(CarModel.TESLA_LEGACY)
    val carModel = _carModel.asStateFlow()

    fun loadAutomations(context: Context) {
        _carModel.value = getCarModel(context)
        _wiperOffAutomation.value = getWiperOffAutomation(context)
        _signalOffAutomation.value = getSignalOffAutomation(context)
        _touchAutoHighBeamAutomation.value = getTouchAutoHighBeamAutomation(context)
        _climateKeepAutomation.value = getClimateKeepAutomation(context)
        _climateKeepMinutes.value = getClimateKeepMinutes(context)
        _sportKickdownAutomation.value = getSportKickdownAutomation(context)
        _sportKickdownPercent.value = getSportKickdownPercent(context)
        _apReengageMode.value = getApReengageMode(context)
        _acSwing.value = getAcSwing(context)
        _fingerActions.value = getFingerActions(context)
        _haWebhooks.value = HomeAssistantWebhooks.list(context)
    }

    fun addHaWebhook(context: Context, label: String, url: String): Boolean {
        val ok = HomeAssistantWebhooks.add(context, label, url) != null
        _haWebhooks.value = HomeAssistantWebhooks.list(context)
        return ok
    }

    fun updateHaWebhook(context: Context, hookId: String, label: String, url: String): Boolean {
        val ok = HomeAssistantWebhooks.update(context, hookId, label, url)
        _haWebhooks.value = HomeAssistantWebhooks.list(context)
        return ok
    }

    /** Deletes a webhook and every tap bound to it. */
    fun deleteHaWebhook(context: Context, hookId: String) {
        HomeAssistantWebhooks.delete(context, hookId)
        _haWebhooks.value = HomeAssistantWebhooks.list(context)
        val controlId = HomeAssistantWebhooks.controlId(hookId)
        _fingerActions.value.filterValues { it == controlId }.keys.forEach { setFingerAction(context, it, null) }
    }

    /** Switch cars. The DBC/mapper is picked in connect(), so a live session is restarted. */
    fun updateCarModel(context: Context, model: CarModel) {
        if (getCarModel(context) == model) return
        setCarModel(context, model)
        _carModel.value = model
        val type = lastDataSourceType ?: return
        if (_connectionStatus.value !is ConnectionStatus.Disconnected) reconnect(context, type)
    }

    fun updateWiperOffAutomation(context: Context, value: Boolean) {
        setWiperOffAutomation(context, value)
        _wiperOffAutomation.value = value
        pushWiperOff(value)
    }

    fun updateSignalOffAutomation(context: Context, value: Boolean) {
        setSignalOffAutomation(context, value)
        _signalOffAutomation.value = value
        _bleManager.value?.let { VehicleControl.sendSignalOff(it, value) }
    }

    fun updateTouchAutoHighBeamAutomation(context: Context, value: Boolean) {
        setTouchAutoHighBeamAutomation(context, value)
        _touchAutoHighBeamAutomation.value = value
        _bleManager.value?.let { VehicleControl.sendTouchAutoHighBeamEnable(it, value) }
    }

    private fun pushWiperOff(enabled: Boolean) {
        _bleManager.value?.let { VehicleControl.sendWiperOff(it, enabled) }
    }

    fun updateClimateKeepAutomation(context: Context, value: Boolean) {
        setClimateKeepAutomation(context, value)
        _climateKeepAutomation.value = value
        _bleManager.value?.let { VehicleControl.sendClimateKeep(it, value) }
    }

    private var climateKeepMinutesPush: Job? = null

    fun updateClimateKeepMinutes(context: Context, value: Int) {
        setClimateKeepMinutes(context, value)
        _climateKeepMinutes.value = value
        // Debounced: the wheel picker fires once per detent while spinning.
        climateKeepMinutesPush?.cancel()
        climateKeepMinutesPush = viewModelScope.launch {
            delay(400)
            _bleManager.value?.let { VehicleControl.sendClimateKeepDuration(it, value) }
        }
    }

    fun updateSportKickdownAutomation(context: Context, value: Boolean) {
        setSportKickdownAutomation(context, value)
        _sportKickdownAutomation.value = value
        _bleManager.value?.let { VehicleControl.sendSportKickdown(it, value) }
    }

    fun updateApReengageMode(context: Context, value: Int) {
        val mode = ApReengageMode.clamp(value)
        setApReengageMode(context, mode)
        _apReengageMode.value = mode
        _bleManager.value?.let { VehicleControl.sendApReengage(it, mode) }
    }

    fun updateAcSwing(context: Context, value: AcSwingSettings) {
        val previous = _acSwing.value
        setAcSwing(context, value)
        _acSwing.value = value
        _bleManager.value?.let { pushAcSwing(it, value, previous) }
    }

    private fun pushAcSwing(manager: DashKitBleManager, value: AcSwingSettings, previous: AcSwingSettings? = null) {
        if (value.side != previous?.side) VehicleControl.sendAcSwingSide(manager, value.side)
        if (value.intensity != previous?.intensity) VehicleControl.sendAcSwingIntensity(manager, value.intensity)
    }

    private var sportKickdownPercentPush: Job? = null

    fun updateSportKickdownPercent(context: Context, value: Int) {
        setSportKickdownPercent(context, value)
        _sportKickdownPercent.value = value
        sportKickdownPercentPush?.cancel()
        sportKickdownPercentPush = viewModelScope.launch {
            delay(400)
            _bleManager.value?.let { VehicleControl.sendSportKickdownThreshold(it, value) }
        }
    }

    fun setFingerAction(context: Context, fingers: Int, id: String?) {
        val next = _fingerActions.value.toMutableMap()
        if (id.isNullOrBlank()) next.remove(fingers) else next[fingers] = id
        _fingerActions.value = next
        setFingerActions(context, next)
        pushFingerAction(fingers, id)
    }

    fun changeFingerCount(context: Context, from: Int, to: Int) {
        if (from == to) return
        val current = _fingerActions.value
        val id = current[from] ?: return
        val next = current.toMutableMap()
        next.remove(from)
        next[to] = id
        _fingerActions.value = next
        setFingerActions(context, next)
        pushFingerAction(from, null)  // clear the old slot on the firmware
        pushFingerAction(to, id)
    }

    fun removeFingerAction(context: Context, fingers: Int) {
        setFingerAction(context, fingers, null)
    }

    private fun pushFingerAction(fingers: Int, id: String?) {
        val actionValue = controlById(id)?.gestureValue ?: VehicleControl.GESTURE_ACTION_NONE
        _bleManager.value?.let { VehicleControl.sendFingerAction(it, fingers, actionValue) }
    }

    enum class StartupRoute { LOADING, ONBOARDING_DASHKIT, AUTOCONNECT_DASHKIT, DEFAULT }

    // generation increments on every discovery run so the UI's routing effect
    // re-fires even when two consecutive runs resolve to the same route.
    data class StartupTarget(val route: StartupRoute, val generation: Int)

    private val _startupTarget = MutableStateFlow(StartupTarget(StartupRoute.LOADING, 0))
    val startupTarget = _startupTarget.asStateFlow()
    private var startupDiscoveryStarted = false
    private var discoveryGeneration = 0

    private val _activeSourceType = MutableStateFlow<String?>(null)
    val activeSourceType = _activeSourceType.asStateFlow()
    private var lastDataSourceType: String? = null
    private var lastServerAddress: String = ""

    // Data source the user explicitly chose this session (via the data source
    // menu). Restored on foreground instead of being overridden by discovery.
    private var userSelectedType: String? = null

    // Briefly scan for an advertising DashKit and decide the launch route:
    //  - found + bonded   -> auto-connect DashKit
    //  - found + unbonded -> open onboarding (pair flow)
    //  - not found / no permission -> default (stay disconnected)
    fun runStartupDiscovery(context: Context, hasBlePermission: Boolean) {
        if (startupDiscoveryStarted) return
        startupDiscoveryStarted = true
        val generation = ++discoveryGeneration

        if (!hasBlePermission) {
            _startupTarget.value = StartupTarget(StartupRoute.DEFAULT, generation)
            return
        }

        // The DashKit link is held by the service (phone boot, or the app was swiped away): the DashKit is connected,
        // so a scan is not needed. Connect straight away: the app's session joins the live link and the headless one
        // lets go once it is connected (DashKitLinkService.appSessionConnected).
        if (DashKitLinkService.hasBackgroundSession()) {
            _startupTarget.value = StartupTarget(StartupRoute.AUTOCONNECT_DASHKIT, generation)
            return
        }

        val context = context.applicationContext
        viewModelScope.launch {
            val route = withTimeoutOrNull(STARTUP_SCAN_TIMEOUT_MS) {
                scanForDashKit(context)
            } ?: StartupRoute.DEFAULT
            _startupTarget.value = StartupTarget(route, generation)
        }
    }

    // The bonded DashKit the startup scan found, for the first connect (STARTUP_DEVICE_MAX_AGE_MS at most).
    @Volatile private var startupDevice: BluetoothDevice? = null
    @Volatile private var startupDeviceAtMs = 0L

    private fun takeStartupDevice(): BluetoothDevice? {
        val device = startupDevice ?: return null
        startupDevice = null
        return device.takeIf { SystemClock.elapsedRealtime() - startupDeviceAtMs < STARTUP_DEVICE_MAX_AGE_MS }
    }

    @SuppressLint("MissingPermission")
    private suspend fun scanForDashKit(context: Context): StartupRoute =
        suspendCancellableCoroutine { cont ->
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)
                ?.adapter
            val scanner = adapter?.bluetoothLeScanner
            if (scanner == null) {
                if (cont.isActive) cont.resume(StartupRoute.DEFAULT)
                return@suspendCancellableCoroutine
            }

            val callback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val name = result.device.name ?: result.scanRecord?.deviceName
                    if (name != DASHKIT_DEVICE_NAME) return
                    val bonded = result.device.bondState == BluetoothDevice.BOND_BONDED
                    if (bonded) {
                        startupDevice = result.device
                        startupDeviceAtMs = SystemClock.elapsedRealtime()
                    }
                    try { scanner.stopScan(this) } catch (_: Exception) {}
                    if (cont.isActive) {
                        cont.resume(
                            if (bonded) StartupRoute.AUTOCONNECT_DASHKIT
                            else StartupRoute.ONBOARDING_DASHKIT
                        )
                    }
                }

                override fun onScanFailed(errorCode: Int) {
                    Log.e("ConnectionViewModel", "Startup scan failed: $errorCode")
                    if (cont.isActive) cont.resume(StartupRoute.DEFAULT)
                }
            }

            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            // Filtered on the name, as the BLE manager's scan: no callback for every other advertiser nearby.
            val filters = listOf(ScanFilter.Builder().setDeviceName(DASHKIT_DEVICE_NAME).build())
            try {
                scanner.startScan(filters, settings, callback)
            } catch (e: Exception) {
                Log.e("ConnectionViewModel", "Startup scan could not start: ${e.message}")
                if (cont.isActive) cont.resume(StartupRoute.DEFAULT)
                return@suspendCancellableCoroutine
            }

            cont.invokeOnCancellation {
                try { scanner.stopScan(callback) } catch (_: Exception) {}
            }
        }

    private val _displaySettings = MutableStateFlow(DisplaySettings())
    private val _speedCameraDistance = MutableStateFlow(-1)

    private val _dashState = MutableStateFlow<StateFlow<DashState>?>(null)
    val dashState = _dashState.asStateFlow()

    // Vehicle VIN from CarState (assembled by the native mapper); null until known.
    private val _vehicleVin = MutableStateFlow<String?>(null)
    val vehicleVin: StateFlow<String?> = _vehicleVin.asStateFlow()

    private fun phoneBatteryFlow(context: Context): Flow<Int> = flow {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        while (true) {
            // Only the dash shows it: off screen the loop waits here instead of waking every 30 s (the dash state is
            // collected eagerly, so the flow itself never stops).
            _inForeground.first { it }
            val level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            emit(level)
            delay(30_000)
        }
    }

    private fun hasBluetoothPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
    }

    fun connect(
        context: Context,
        manualServerAddress: String,
        dataSourceType: String,
        userInitiated: Boolean = false,
    ) {
        if (dataSourceType == DataSourceType.DASHKIT && !hasBluetoothPermission(context)) {
            val gate = blePermissionGate
            if (gate != null) {
                gate { connect(context, manualServerAddress, dataSourceType, userInitiated) }
            } else {
                _connectionStatus.value = ConnectionStatus.Error(context.getString(R.string.ble_missing_permission))
            }
            return
        }

        val current = _connectionStatus.value
        if (current !is ConnectionStatus.Disconnected && current !is ConnectionStatus.Error) return

        if (userInitiated) userSelectedType = dataSourceType
        lastDataSourceType = dataSourceType
        _activeSourceType.value = dataSourceType
        lastServerAddress = manualServerAddress

        _connectionStatus.value = ConnectionStatus.Connecting
        // The session outlives the Activity it was started from (rebuilt on a dark-mode, language or font change), so
        // nothing below may hold it. Swap it for the app context before the launch: a coroutine keeps every variable
        // its block mentions for as long as it runs, so converting inside the block would still pin the Activity.
        val context = context.applicationContext
        appContext = context
        connectionJob = viewModelScope.launch(Dispatchers.IO) {
            val vehicleName = "tesla" // TODO: make configurable via UI
            val prefs = context.getSharedPreferences(DASH_PREFS_NAME, Context.MODE_PRIVATE)
            val carModel = getCarModel(context)
            _carModel.value = carModel
            val profile = VehicleProfileLoader.loadProfile(context, vehicleName, carModel.profileConfigFile)
            val bridge = VehicleBridge()
            val ds = when (dataSourceType) {
                DataSourceType.DASHKIT -> {
                    val manager = DashKitBleManager(context)
                    // The startup scan just found it: connect to it instead of scanning for it again.
                    takeStartupDevice()?.let { manager.knownDevice = it }
                    _bleManager.value = manager
                    // The session carries on while the app is closed: DashKitLinkService keeps the process in the
                    // foreground, and the manager keeps pinging and reconnecting in the background.
                    manager.keepAliveInBackground = true
                    DashKitLinkService.start(context.applicationContext)
                    launch {
                        var bleStarted = false
                        manager.connectionState.collect { st ->
                            if (_bleManager.value !== manager) return@collect
                            if (st !is ConnectionStatus.Disconnected) {
                                bleStarted = true
                            } else if (!bleStarted) {
                                return@collect
                            }
                            // Given up (DashKit not found, refused): a headless session waits for the bonded DashKit
                            // without scanning. Stop only when it could not (Bluetooth off, permission revoked).
                            if (st is ConnectionStatus.Error) {
                                val app = context.applicationContext
                                if (DashKitLinkService.canHoldInBackground(app)) DashKitLinkService.handOff(app)
                                else DashKitLinkService.stop(app, "error_cannot_hold")
                            } else {
                                DashKitLinkService.setStatus(context.applicationContext, st)
                                if (st is ConnectionStatus.Connected) DashKitLinkService.appSessionConnected()
                            }
                            if (st !is ConnectionStatus.Connected && _connectionStatus.value != st) {
                                _connectionStatus.value = st
                            }
                            // Gave up while a headless session already holds the link: no new Connected will come
                            // from it, so rejoin now (once; see resumeAfterHeadless).
                            if (st is ConnectionStatus.Error && DashKitLinkService.headlessLinkUp()) {
                                viewModelScope.launch { resumeAfterHeadless() }
                            }
                        }
                    }
                    val decoder = CanFrameDecoder(bridge, profile)
                    DashKitDataSource(manager, decoder).also { it.setBackground(!_inForeground.value) }
                }
                DataSourceType.WEBSOCKET -> WebsocketDataSource()
                else -> DemoDataSource()
            }

            _dataSource.value = ds
            // One upstream for every reader below: each collection of incomingMessages runs its own throttle.
            val messages = ds.incomingMessages.conflate().shareIn(this, SharingStarted.WhileSubscribed(), replay = 1)

            launch {
                messages
                    .map { it.vin }
                    .filter { it.isNotEmpty() }
                    .distinctUntilChanged()
                    .collect { if (_dataSource.value === ds) _vehicleVin.value = it }
            }

            // Multi-finger taps bound to Home Assistant: the bridge counts each completed 3-5 finger tap
            // (gestureSeq); the DashKit's own slot for that count is cleared, so only the app acts on it.
            // Acted on only from a DashKit, as on iOS (upstream #302 review).
            if (dataSourceType == DataSourceType.DASHKIT) {
                launch { watchHomeAssistantTaps(context.applicationContext, messages, { _fingerActions.value[it] }) { _dataSource.value === ds } }
            }

            // Sport trip / park / last-trip records, kept by the app so they stay right while the dash is not on
            // screen. Only a real car: the demo's odometer would start trips of its own.
            if (dataSourceType == DataSourceType.DASHKIT) launch {
                val records = SportRecords.get(context)
                messages.collect { if (_dataSource.value === ds) records.update(it, System.currentTimeMillis()) }
            }

            _displaySettings.value = DisplaySettings(
                showPhoneBattery = prefs.getBoolean(PREF_SHOW_PHONE_BATTERY, DEFAULT_SHOW_PHONE_BATTERY),
                showCarBattery = prefs.getBoolean(PREF_SHOW_CAR_BATTERY, DEFAULT_SHOW_CAR_BATTERY),
                showOdometer = prefs.getBoolean(PREF_SHOW_ODOMETER, DEFAULT_SHOW_ODOMETER),
                useImperial = prefs.getBoolean(PREF_USE_IMPERIAL, DEFAULT_USE_IMPERIAL),
                darkMode = prefs.getBoolean(PREF_DARK_MODE, DEFAULT_DARK_MODE),
                alwaysOnBlindSpotMonitor = prefs.getBoolean(PREF_ALWAYS_ON_BLIND_SPOT_MONITOR, DEFAULT_ALWAYS_ON_BLIND_SPOT_MONITOR),
                renderQuality = prefs.getInt(PREF_RENDER_QUALITY, DEFAULT_RENDER_QUALITY),
                darkModeBackgroundGray = prefs.getInt(PREF_DARK_MODE_BACKGROUND_GRAY, DEFAULT_DARK_MODE_BACKGROUND_GRAY),
            )

            // The dashboard state only feeds the screen: while the app is in the background nothing is built
            // (the records, Home Assistant taps and connection status read messages directly).
            @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
            val onScreen = _inForeground.flatMapLatest { if (it) messages else emptyFlow() }
            val kickdown = combine(_sportKickdownAutomation, _sportKickdownPercent) { enabled, percent ->
                KickdownSettings(enabled, percent)
            }
            val combined = combine(
                onScreen,
                phoneBatteryFlow(context),
                _displaySettings,
                _speedCameraDistance,
                kickdown
            ) { carState, battery, settings, camDist, kickdownSettings ->
                // The Preheat button follows the DashKit when it reports its state (reconnect, app restart, gesture).
                if (carState.dashkitPreheat >= 0f) ControlsState.preheatOn = carState.dashkitPreheat > 0f
                val converted = if (settings.useImperial) carState.toImperial() else carState
                DashState(
                    carState = converted,
                    phoneBattery = battery,
                    currentTime = System.currentTimeMillis(),
                    displaySettings = settings,
                    speedCameraDistance = camDist,
                    dataSourceType = dataSourceType,
                    kickdownSettings = kickdownSettings
                )
            }
            _dashState.value = combined.cacheForConnection(
                scope = this,
                initial = DashState(displaySettings = _displaySettings.value, dataSourceType = dataSourceType,
                    kickdownSettings = KickdownSettings(_sportKickdownAutomation.value, _sportKickdownPercent.value))
            )

            launch(Dispatchers.IO) { ds.connect(manualServerAddress) }
            messages.collect {
                if (_dataSource.value !== ds ||
                    _connectionStatus.value == ConnectionStatus.Connected ||
                    (dataSourceType == DataSourceType.DASHKIT &&
                        _bleManager.value?.connectionState?.value != ConnectionStatus.Connected)
                ) {
                    return@collect
                }
                _connectionStatus.value = ConnectionStatus.Connected

                // The firmware also persists the bindings in NVS, but re-sync every
                // finger count on each connect so its state matches the app exactly
                // (e.g. after a DashKit reboot or an edit made while disconnected).
                // The GATT services are discovered by the time the first CAN frame
                // arrives above.
                _bleManager.value?.let { mgr ->
                    val actions = getFingerActions(context)
                    _fingerActions.value = actions
                    for (fingers in 3..5) {
                        val actionValue = controlById(actions[fingers])?.gestureValue
                            ?: VehicleControl.GESTURE_ACTION_NONE
                        VehicleControl.sendFingerAction(mgr, fingers, actionValue)
                    }

                    // Re-sync the wiper-off automation flag for the same reason.
                    val wiperOff = getWiperOffAutomation(context)
                    _wiperOffAutomation.value = wiperOff
                    VehicleControl.sendWiperOff(mgr, wiperOff)
                    val signalOff = getSignalOffAutomation(context)
                    _signalOffAutomation.value = signalOff
                    VehicleControl.sendSignalOff(mgr, signalOff)
                    val touchAutoHighBeam = getTouchAutoHighBeamAutomation(context)
                    _touchAutoHighBeamAutomation.value = touchAutoHighBeam
                    VehicleControl.sendTouchAutoHighBeamEnable(mgr, touchAutoHighBeam)

                    // Re-sync the climate-keep automation the same way.
                    val climateKeep = getClimateKeepAutomation(context)
                    _climateKeepAutomation.value = climateKeep
                    VehicleControl.sendClimateKeep(mgr, climateKeep)
                    val climateKeepMin = getClimateKeepMinutes(context)
                    _climateKeepMinutes.value = climateKeepMin
                    VehicleControl.sendClimateKeepDuration(mgr, climateKeepMin)

                    val sportKickdown = getSportKickdownAutomation(context)
                    _sportKickdownAutomation.value = sportKickdown
                    VehicleControl.sendSportKickdown(mgr, sportKickdown)
                    val sportKickdownPct = getSportKickdownPercent(context)
                    _sportKickdownPercent.value = sportKickdownPct
                    VehicleControl.sendSportKickdownThreshold(mgr, sportKickdownPct)

                    val apReengage = getApReengageMode(context)
                    _apReengageMode.value = apReengage
                    VehicleControl.sendApReengage(mgr, apReengage)

                    val acSwing = getAcSwing(context)
                    _acSwing.value = acSwing
                    pushAcSwing(mgr, acSwing)
                }
            }
        }
    }

    fun updateDisplaySettings(settings: DisplaySettings) {
        _displaySettings.value = settings
    }

    // Called from MainActivity.onCreate, again on every Activity rebuild; this ViewModel outlives those, so bind once.
    private var speedCameraBound = false

    fun bindSpeedCamera(flow: StateFlow<Pair<*, Int>?>) {
        if (speedCameraBound) return
        speedCameraBound = true
        viewModelScope.launch {
            flow.collect { _speedCameraDistance.value = it?.second ?: -1 }
        }
    }

    // Whether the app is on screen (onStart / onStop): the background runs a lighter session.
    private val _inForeground = MutableStateFlow(true)

    // Application context of the current session, to stop DashKitLinkService when it ends.
    private var appContext: Context? = null

    override fun onCleared() {
        // The activity is finishing (swiped from Recents, or closed with Back). A live DashKit session does not end
        // with it: the service carries on with a headless session (autoConnect, records, taps) until the user stops it.
        val ctx = appContext
        // After an error too, as long as a headless session can hold the bonded DashKit.
        val handOff = ctx != null &&
            _activeSourceType.value == DataSourceType.DASHKIT &&
            (_connectionStatus.value !is ConnectionStatus.Error || DashKitLinkService.canHoldInBackground(ctx))
        if (handOff && ctx != null) {
            // Make before break: keep the app's client open until the headless session is connected on the same
            // link, then close it (close only: no CCCD, role or filter write; see DashKitLinkService).
            val ds = _dataSource.value
            val manager = _bleManager.value
            _dataSource.value = null
            _bleManager.value = null
            teardownConnection(stopService = false)
            DashKitLinkService.handOff(ctx) {
                ds?.disconnect()
                manager?.disconnect()
            }
        } else {
            teardownConnection(stopService = true)
        }
        super.onCleared()
    }

    private fun teardownConnection(stopService: Boolean = true) {
        if (stopService) appContext?.let { DashKitLinkService.stop(it) }
        connectionJob?.cancel()
        connectionJob = null
        _dataSource.value?.disconnect()
        _dataSource.value = null
        _bleManager.value?.disconnect()
        _bleManager.value = null
        _activeSourceType.value = null
        _dashState.value = null
        _vehicleVin.value = null
        _hasAutoNavigatedToDashboard.value = false
    }

    fun disconnect(context: Context) {
        val wasConnecting = _connectionStatus.value is ConnectionStatus.Connecting
        teardownConnection()
        _connectionStatus.value = if (wasConnecting) {
            ConnectionStatus.Error(context.getString(R.string.connection_discovery_cancelled))
        } else {
            ConnectionStatus.Disconnected
        }
    }

    fun onAppForegrounded(context: Context, hasBlePermission: Boolean) {
        _inForeground.value = true
        (_dataSource.value as? DashKitDataSource)?.setBackground(false)
        // Restart the keepalive before the firmware's timeout evicts a
        // surviving link.
        _bleManager.value?.onAppForegrounded()

        // First onStart after a cold launch (or while the permission dialog is
        // up): startup discovery is still deciding the route — let it finish.
        if (_startupTarget.value.route == StartupRoute.LOADING) return

        val type = lastDataSourceType
        if (type != null && (type == DataSourceType.DASHKIT || type == userSelectedType)) {
            if (type == DataSourceType.DASHKIT) {
                // The BLE link survives backgrounding. If it is still up (or
                // the manager is already connecting/auto-reconnecting), keep
                // it: a teardown + rescan here would drop a healthy link, and
                // rescanning on every foreground burns through Android's
                // 5-scans-per-30s budget, after which scans silently return
                // nothing and the app hangs in "Connecting…".
                val bleState = _bleManager.value?.connectionState?.value
                if (bleState == ConnectionStatus.Connected ||
                    bleState == ConnectionStatus.Connecting
                ) {
                    return
                }
            }
            // A dead DashKit session, or a source the user picked by hand:
            // restore it directly instead of re-running discovery. A headless session holding the DashKit keeps it
            // until the app is connected (make before break), so the service is not stopped then.
            reconnect(context, type, stopService = !(type == DataSourceType.DASHKIT && DashKitLinkService.headlessLinkUp()))
            return
        }

        if (!hasBlePermission) {
            // Can't scan for DashKit; just restore whatever ran before.
            if (type != null) reconnect(context, type)
            return
        }

        // No DashKit session and no explicit user choice — the app may have
        // been opened away from the car, so decide the route again exactly
        // like a fresh launch: auto-connect a bonded DashKit, onboard an
        // unbonded one, otherwise fall back to the default source.
        teardownConnection()
        _connectionStatus.value = ConnectionStatus.Disconnected
        startupDiscoveryStarted = false
        _startupTarget.value = StartupTarget(StartupRoute.LOADING, discoveryGeneration)
        runStartupDiscovery(context, hasBlePermission)
    }

    fun onAppBackgrounded() {
        _inForeground.value = false
        (_dataSource.value as? DashKitDataSource)?.setBackground(true)
        _bleManager.value?.onAppBackgrounded()
    }

    // One rejoin per headless connect: if it fails, the Error stays (no retry loop) until the headless session
    // connects again, Retry, or the next foreground.
    private var headlessResumeTried = false

    init {
        viewModelScope.launch {
            DashKitLinkService.headlessConnects.collect {
                headlessResumeTried = false
                resumeAfterHeadless()
            }
        }
    }

    // Rejoin the link the headless session got back (HeadlessResume). The service keeps running: the headless session
    // holds the link until this connect is up (make before break).
    private fun resumeAfterHeadless() {
        val ctx = appContext ?: return
        if (headlessResumeTried) return
        if (!HeadlessResume.shouldResume(_connectionStatus.value, lastDataSourceType, _inForeground.value)) return
        headlessResumeTried = true
        Log.w("ConnectionViewModel", "headless session reconnected: rejoining it")
        reconnect(ctx, DataSourceType.DASHKIT, stopService = false)
    }

    private fun reconnect(context: Context, type: String, stopService: Boolean = true) {
        val address = lastServerAddress
        teardownConnection(stopService)
        _connectionStatus.value = ConnectionStatus.Disconnected
        connect(context, address, type)
    }

    companion object {
        private const val DASHKIT_DEVICE_NAME = "DashKit"
        private const val STARTUP_DEVICE_MAX_AGE_MS = 60_000L
        private const val STARTUP_SCAN_TIMEOUT_MS = 3000L
    }
}
