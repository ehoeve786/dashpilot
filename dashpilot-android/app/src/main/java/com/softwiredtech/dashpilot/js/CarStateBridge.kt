package com.softwiredtech.dashpilot.js

import android.webkit.JavascriptInterface
import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.datamodel.dash.DashState
import com.softwiredtech.dashpilot.datamodel.dash.DisplaySettings
import com.softwiredtech.dashpilot.datamodel.dash.speedLimitSignType
import com.softwiredtech.dashpilot.datamodel.dash.dashValues
import com.softwiredtech.dashpilot.datamodel.dash.secondsSinceLocalMidnight
import com.softwiredtech.dashpilot.datamodel.dash.SportRecords
import org.json.JSONObject

class CarStateBridge(
    private val loadAppData: () -> String = { "" },
    private val storeAppData: (String) -> Unit = {},
    // Raised while a dash-app's own editor is open, so the host can suspend
    // gestures of its own (the dashboard carousel) for the duration.
    private val onEditingChange: (Boolean) -> Unit = {},
) {

    @Volatile private var phoneBattery: Int = -1
    @Volatile private var currentTime: Long = 0L
    @Volatile private var showPhoneBattery: Boolean = true
    @Volatile private var showCarBattery: Boolean = true
    @Volatile private var showOdometer: Boolean = true
    @Volatile private var useImperial: Boolean = false
    @Volatile private var darkMode: Boolean = false
    @Volatile private var alwaysOnBlindSpotMonitor: Boolean = true
    @Volatile private var renderQuality: Int = 3
    @Volatile private var darkModeBackgroundGray: Int = 0
    @Volatile private var speedCameraDistance: Int = -1
    @Volatile private var dataSourceType: String = ""

    // The last state: the CarState getters below read it.
    @Volatile private var car = CarState()

    fun update(state: CarState) {
        car = state
    }

    // One getter per CarState value (bridge/car/car_state_fields.h; python3 scripts/gen_car_state.py).
    // BEGIN GENERATED car_state_fields: kotlin-js-getters
    @JavascriptInterface fun getEgoSteeringAngle(): Float = car.egoSteeringAngle
    @JavascriptInterface fun getEgoSpeed(): Float = car.egoSpeed
    @JavascriptInterface fun getLeftBlinker(): Float = car.leftBlinker
    @JavascriptInterface fun getRightBlinker(): Float = car.rightBlinker
    @JavascriptInterface fun getGear(): Float = car.gear
    @JavascriptInterface fun isAdasOn(): Boolean = car.adasOn
    @JavascriptInterface fun getLeftBlindSpot(): Float = car.leftBlindSpot
    @JavascriptInterface fun getRightBlindSpot(): Float = car.rightBlindSpot
    @JavascriptInterface fun getFusedSpeedLimit(): Float = car.fusedSpeedLimit
    @JavascriptInterface fun getStopLineDist(): Float = car.stopLineDist
    @JavascriptInterface fun getTrafficLightColor(): Float = car.trafficLightColor
    @JavascriptInterface fun getAnyDoorOpen(): Float = car.anyDoorOpen
    @JavascriptInterface fun getBuckleStatus(): Float = car.buckleStatus
    @JavascriptInterface fun getAccSetSpeed(): Float = car.accSetSpeed
    @JavascriptInterface fun getFullPackEnergy(): Float = car.fullPackEnergy
    @JavascriptInterface fun getNominalEnergyRemaining(): Float = car.nominalEnergyRemaining
    @JavascriptInterface fun getEnergyBuffer(): Float = car.energyBuffer
    @JavascriptInterface fun getMaxRegenPower(): Float = car.maxRegenPower
    @JavascriptInterface fun getMaxDischargePower(): Float = car.maxDischargePower
    @JavascriptInterface fun getPackVoltage(): Float = car.packVoltage
    @JavascriptInterface fun getPackCurrent(): Float = car.packCurrent
    @JavascriptInterface fun getPackTMin(): Float = car.packTMin
    @JavascriptInterface fun getPackTMax(): Float = car.packTMax
    @JavascriptInterface fun getOdometer(): Float = car.odometer
    @JavascriptInterface fun isSelfdriveActive(): Boolean = car.selfdriveActive
    @JavascriptInterface fun isExperimentalMode(): Boolean = car.experimentalMode
    @JavascriptInterface fun isMadsActive(): Boolean = car.madsActive
    @JavascriptInterface fun isChangingLane(): Boolean = car.changingLane
    @JavascriptInterface fun getAcTemp(): Float = car.acTemp
    @JavascriptInterface fun getAcTempRight(): Float = car.acTempRight
    @JavascriptInterface fun getHvacFanLevel(): Float = car.hvacFanLevel
    @JavascriptInterface fun getHvacPowerState(): Float = car.hvacPowerState
    @JavascriptInterface fun getHvacAcMode(): Float = car.hvacAcMode
    @JavascriptInterface fun getHvacRecirc(): Float = car.hvacRecirc
    @JavascriptInterface fun getHvacKeepClimateOn(): Float = car.hvacKeepClimateOn
    @JavascriptInterface fun getPowerLevel(): Float = car.powerLevel
    @JavascriptInterface fun getTpmsPressureFL(): Float = car.tpmsPressureFL
    @JavascriptInterface fun getTpmsPressureFR(): Float = car.tpmsPressureFR
    @JavascriptInterface fun getTpmsPressureRL(): Float = car.tpmsPressureRL
    @JavascriptInterface fun getTpmsPressureRR(): Float = car.tpmsPressureRR
    @JavascriptInterface fun getTpmsTempFL(): Float = car.tpmsTempFL
    @JavascriptInterface fun getTpmsTempFR(): Float = car.tpmsTempFR
    @JavascriptInterface fun getTpmsTempRL(): Float = car.tpmsTempRL
    @JavascriptInterface fun getTpmsTempRR(): Float = car.tpmsTempRR
    @JavascriptInterface fun getTpmsBattFL(): Float = car.tpmsBattFL
    @JavascriptInterface fun getTpmsBattFR(): Float = car.tpmsBattFR
    @JavascriptInterface fun getTpmsBattRL(): Float = car.tpmsBattRL
    @JavascriptInterface fun getTpmsBattRR(): Float = car.tpmsBattRR
    @JavascriptInterface fun getDoorOpenFL(): Float = car.doorOpenFL
    @JavascriptInterface fun getDoorOpenFR(): Float = car.doorOpenFR
    @JavascriptInterface fun getDoorOpenRL(): Float = car.doorOpenRL
    @JavascriptInterface fun getDoorOpenRR(): Float = car.doorOpenRR
    @JavascriptInterface fun getTrunkOpen(): Float = car.trunkOpen
    @JavascriptInterface fun getTrunkPosition(): Float = car.trunkPosition
    @JavascriptInterface fun getFrunkOpen(): Float = car.frunkOpen
    @JavascriptInterface fun isAmbientLightingAvailable(): Boolean = car.ambientLightingAvailable
    @JavascriptInterface fun getAmbientLightingBrightness(): Float = car.ambientLightingBrightness
    @JavascriptInterface fun getMirrorFoldedL(): Float = car.mirrorFoldedL
    @JavascriptInterface fun getMirrorFoldedR(): Float = car.mirrorFoldedR
    @JavascriptInterface fun getSeatHeatFL(): Float = car.seatHeatFL
    @JavascriptInterface fun getSeatHeatFR(): Float = car.seatHeatFR
    @JavascriptInterface fun getSeatHeatRL(): Float = car.seatHeatRL
    @JavascriptInterface fun getSeatHeatRC(): Float = car.seatHeatRC
    @JavascriptInterface fun getSeatHeatRR(): Float = car.seatHeatRR
    @JavascriptInterface fun getSeatBeltFL(): Float = car.seatBeltFL
    @JavascriptInterface fun getSeatBeltFR(): Float = car.seatBeltFR
    @JavascriptInterface fun getSeatBeltRL(): Float = car.seatBeltRL
    @JavascriptInterface fun getSeatBeltRC(): Float = car.seatBeltRC
    @JavascriptInterface fun getSeatBeltRR(): Float = car.seatBeltRR
    @JavascriptInterface fun getCellVoltMin(): Float = car.cellVoltMin
    @JavascriptInterface fun getCellVoltMax(): Float = car.cellVoltMax
    @JavascriptInterface fun getCoolantBatIn(): Float = car.coolantBatIn
    @JavascriptInterface fun getOutsideTemp(): Float = car.outsideTemp
    @JavascriptInterface fun getCabinTemp(): Float = car.cabinTemp
    @JavascriptInterface fun getCabinHumidity(): Float = car.cabinHumidity
    @JavascriptInterface fun getWheelTorque(): Float = car.wheelTorque
    @JavascriptInterface fun getAccelLong(): Float = car.accelLong
    @JavascriptInterface fun getAccelLat(): Float = car.accelLat
    @JavascriptInterface fun getAccelPedal(): Float = car.accelPedal
    @JavascriptInterface fun getChargeStatus(): Float = car.chargeStatus
    @JavascriptInterface fun getChargeLimit(): Float = car.chargeLimit
    @JavascriptInterface fun getTrafficControlType(): Float = car.trafficControlType
    @JavascriptInterface fun getBatteryHeatPower(): Float = car.batteryHeatPower
    @JavascriptInterface fun getDashkitPreheat(): Float = car.dashkitPreheat
    @JavascriptInterface fun getDashkitKickdown(): Float = car.dashkitKickdown
    @JavascriptInterface fun getRatedRange(): Float = car.ratedRange
    @JavascriptInterface fun getChargerPower(): Float = car.chargerPower
    @JavascriptInterface fun getLvVoltage(): Float = car.lvVoltage
    @JavascriptInterface fun getLvPower(): Float = car.lvPower
    @JavascriptInterface fun getUserPresent(): Float = car.userPresent
    @JavascriptInterface fun getLeadDist(): Float = car.leadDist
    @JavascriptInterface fun getLeadRelSpeed(): Float = car.leadRelSpeed
    @JavascriptInterface fun getLeadLeftDist(): Float = car.leadLeftDist
    @JavascriptInterface fun getLeadRightDist(): Float = car.leadRightDist
    @JavascriptInterface fun isAutosteerActive(): Boolean = car.autosteerActive
    @JavascriptInterface fun isCommaConnected(): Boolean = car.commaConnected
    @JavascriptInterface fun isChargeStationLimited(): Boolean = car.chargeStationLimited
    @JavascriptInterface fun getChargeCurrentTarget(): Float = car.chargeCurrentTarget
    @JavascriptInterface fun getHeatTargetT(): Float = car.heatTargetT
    @JavascriptInterface fun getChargeLimitMode(): Float = car.chargeLimitMode
    @JavascriptInterface fun getChargeUserLimitMode(): Float = car.chargeUserLimitMode
    @JavascriptInterface fun getAccelPedalPos(): Float = car.accelPedalPos
    @JavascriptInterface fun isAccelPedalAvailable(): Boolean = car.accelPedalAvailable
    // END GENERATED car_state_fields: kotlin-js-getters

    @JavascriptInterface fun getPhoneBattery(): Int = phoneBattery
    @JavascriptInterface fun getCurrentTime(): Long = currentTime
    // Seconds since local midnight on the phone's own clock; -1 until the first time arrives.
    @JavascriptInterface fun getLocalSeconds(): Float = if (currentTime > 0) secondsSinceLocalMidnight(currentTime) else -1f
    @JavascriptInterface fun getShowPhoneBattery(): Boolean = showPhoneBattery
    @JavascriptInterface fun getShowCarBattery(): Boolean = showCarBattery
    @JavascriptInterface fun getShowOdometer(): Boolean = showOdometer
    @JavascriptInterface fun isImperial(): Boolean = useImperial
    @JavascriptInterface fun isDarkMode(): Boolean = darkMode
    @JavascriptInterface fun isAlwaysOnBlindSpotMonitor(): Boolean = alwaysOnBlindSpotMonitor
    @JavascriptInterface fun getRenderQuality(): Int = renderQuality
    @JavascriptInterface fun getDarkModeBackgroundGray(): Int = darkModeBackgroundGray
    // Sport trip / park / last-trip records kept by the app (SportRecords), as JSON; "" before a DashKit session.
    @JavascriptInterface fun getSportRecords(): String = SportRecords.jsonOrEmpty()
    @JavascriptInterface fun getSpeedLimitSignType(): Float = speedLimitSignType()
    @JavascriptInterface fun getSpeedCameraDistance(): Int = speedCameraDistance

    fun updateSpeedCameraDistance(distanceMeters: Int) {
        speedCameraDistance = distanceMeters
    }

    fun updateDataSourceType(type: String) {
        dataSourceType = type
    }

    @Volatile private var dashState: DashState? = null

    fun updateDashState(state: DashState) {
        dashState = state
    }

    // Every value in one call, under the keys iOS passes to receiveMessage. Each getter call is a round trip
    // from the page's thread, so a page reading many values per update should read this instead.
    @JavascriptInterface fun getStateJson(): String = dashState?.let(::stateJson) ?: "{}"

    @JavascriptInterface fun getDataSourceType(): String = dataSourceType

    @JavascriptInterface fun getAppData(): String = loadAppData()

    @JavascriptInterface fun setAppData(json: String) = storeAppData(json)

    @JavascriptInterface fun setEditing(editing: Boolean) = onEditingChange(editing)

    fun updatePhoneBattery(level: Int) {
        phoneBattery = level
    }

    fun updateCurrentTime(time: Long) {
        currentTime = time
    }

    fun updateDisplaySettings(settings: DisplaySettings) {
        showPhoneBattery = settings.showPhoneBattery
        showCarBattery = settings.showCarBattery
        showOdometer = settings.showOdometer
        useImperial = settings.useImperial
        darkMode = settings.darkMode
        alwaysOnBlindSpotMonitor = settings.alwaysOnBlindSpotMonitor
        renderQuality = settings.renderQuality
        darkModeBackgroundGray = settings.darkModeBackgroundGray
    }
}

// DashState.dashValues() as JSON, with currentTime in epoch milliseconds as getCurrentTime() returns it. Written
// straight from the one map (no copies of its ~115 entries to override or add the two time keys).
private fun stateJson(state: DashState): String {
    val sb = StringBuilder(4096).append('{')
    fun put(k: String, v: Any) {
        if (sb.length > 1) sb.append(',')
        sb.append('"').append(k).append("\":")
        when (v) {
            is Float -> sb.append(if (v.isFinite()) v.toString() else "null")
            is Boolean, is Number -> sb.append(v.toString())
            else -> sb.append(JSONObject.quote(v.toString()))
        }
    }
    for ((k, v) in state.dashValues()) if (k != "currentTime") put(k, v)
    put("currentTime", state.currentTime)
    put("localSeconds", secondsSinceLocalMidnight(state.currentTime))
    return sb.append('}').toString()
}
