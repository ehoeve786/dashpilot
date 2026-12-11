package com.softwiredtech.dashpilot.datamodel.dash

import java.time.Instant
import java.time.ZoneId
import java.util.Locale

fun DashState.dashValues(systemDarkMode: Boolean? = null): Map<String, Any> {
    val c = carState
    val d = displaySettings
    val values = mutableMapOf<String, Any>(
        // BEGIN GENERATED car_state_fields: kotlin-dash-values
        "egoSteeringAngle" to c.egoSteeringAngle,
        "egoSpeed" to c.egoSpeed,
        "leftBlinker" to c.leftBlinker,
        "rightBlinker" to c.rightBlinker,
        "gear" to c.gear,
        "adasOn" to c.adasOn,
        "leftBlindSpot" to c.leftBlindSpot,
        "rightBlindSpot" to c.rightBlindSpot,
        "fusedSpeedLimit" to c.fusedSpeedLimit,
        "stopLineDist" to c.stopLineDist,
        "trafficLightColor" to c.trafficLightColor,
        "anyDoorOpen" to c.anyDoorOpen,
        "buckleStatus" to c.buckleStatus,
        "accSetSpeed" to c.accSetSpeed,
        "fullPackEnergy" to c.fullPackEnergy,
        "nominalEnergyRemaining" to c.nominalEnergyRemaining,
        "energyBuffer" to c.energyBuffer,
        "maxRegenPower" to c.maxRegenPower,
        "maxDischargePower" to c.maxDischargePower,
        "packVoltage" to c.packVoltage,
        "packCurrent" to c.packCurrent,
        "packTMin" to c.packTMin,
        "packTMax" to c.packTMax,
        "odometer" to c.odometer,
        "selfdriveActive" to c.selfdriveActive,
        "experimentalMode" to c.experimentalMode,
        "madsActive" to c.madsActive,
        "changingLane" to c.changingLane,
        "acTemp" to c.acTemp,
        "acTempRight" to c.acTempRight,
        "hvacFanLevel" to c.hvacFanLevel,
        "hvacPowerState" to c.hvacPowerState,
        "hvacAcMode" to c.hvacAcMode,
        "hvacRecirc" to c.hvacRecirc,
        "hvacKeepClimateOn" to c.hvacKeepClimateOn,
        "powerLevel" to c.powerLevel,
        "tpmsPressureFL" to c.tpmsPressureFL,
        "tpmsPressureFR" to c.tpmsPressureFR,
        "tpmsPressureRL" to c.tpmsPressureRL,
        "tpmsPressureRR" to c.tpmsPressureRR,
        "tpmsTempFL" to c.tpmsTempFL,
        "tpmsTempFR" to c.tpmsTempFR,
        "tpmsTempRL" to c.tpmsTempRL,
        "tpmsTempRR" to c.tpmsTempRR,
        "tpmsBattFL" to c.tpmsBattFL,
        "tpmsBattFR" to c.tpmsBattFR,
        "tpmsBattRL" to c.tpmsBattRL,
        "tpmsBattRR" to c.tpmsBattRR,
        "doorOpenFL" to c.doorOpenFL,
        "doorOpenFR" to c.doorOpenFR,
        "doorOpenRL" to c.doorOpenRL,
        "doorOpenRR" to c.doorOpenRR,
        "trunkOpen" to c.trunkOpen,
        "trunkPosition" to c.trunkPosition,
        "frunkOpen" to c.frunkOpen,
        "ambientLightingAvailable" to c.ambientLightingAvailable,
        "ambientLightingBrightness" to c.ambientLightingBrightness,
        "mirrorFoldedL" to c.mirrorFoldedL,
        "mirrorFoldedR" to c.mirrorFoldedR,
        "seatHeatFL" to c.seatHeatFL,
        "seatHeatFR" to c.seatHeatFR,
        "seatHeatRL" to c.seatHeatRL,
        "seatHeatRC" to c.seatHeatRC,
        "seatHeatRR" to c.seatHeatRR,
        "seatBeltFL" to c.seatBeltFL,
        "seatBeltFR" to c.seatBeltFR,
        "seatBeltRL" to c.seatBeltRL,
        "seatBeltRC" to c.seatBeltRC,
        "seatBeltRR" to c.seatBeltRR,
        "cellVoltMin" to c.cellVoltMin,
        "cellVoltMax" to c.cellVoltMax,
        "coolantBatIn" to c.coolantBatIn,
        "outsideTemp" to c.outsideTemp,
        "cabinTemp" to c.cabinTemp,
        "cabinHumidity" to c.cabinHumidity,
        "wheelTorque" to c.wheelTorque,
        "accelLong" to c.accelLong,
        "accelLat" to c.accelLat,
        "accelPedal" to c.accelPedal,
        "chargeStatus" to c.chargeStatus,
        "chargeLimit" to c.chargeLimit,
        "trafficControlType" to c.trafficControlType,
        "batteryHeatPower" to c.batteryHeatPower,
        "dashkitPreheat" to c.dashkitPreheat,
        "dashkitKickdown" to c.dashkitKickdown,
        "ratedRange" to c.ratedRange,
        "chargerPower" to c.chargerPower,
        "lvVoltage" to c.lvVoltage,
        "lvPower" to c.lvPower,
        "userPresent" to c.userPresent,
        "leadDist" to c.leadDist,
        "leadRelSpeed" to c.leadRelSpeed,
        "leadLeftDist" to c.leadLeftDist,
        "leadRightDist" to c.leadRightDist,
        "autosteerActive" to c.autosteerActive,
        "commaConnected" to c.commaConnected,
        "chargeStationLimited" to c.chargeStationLimited,
        "chargeCurrentTarget" to c.chargeCurrentTarget,
        "heatTargetT" to c.heatTargetT,
        "chargeLimitMode" to c.chargeLimitMode,
        "chargeUserLimitMode" to c.chargeUserLimitMode,
        "accelPedalPos" to c.accelPedalPos,
        "accelPedalAvailable" to c.accelPedalAvailable,
        // END GENERATED car_state_fields: kotlin-dash-values
        // Upstream #304: the Sport kick-down settings for Rive dashboards.
        "kickdownEnabled" to kickdownSettings.enabled,
        "kickdownThreshold" to kickdownSettings.thresholdPercent.coerceIn(10, 95).toFloat(),
        // Rive numbers are 32-bit floats, too coarse for epoch milliseconds.
        "currentTime" to secondsSinceLocalMidnight(currentTime),
        "phoneBattery" to phoneBattery.toFloat(),
        "isImperial" to d.useImperial,
        "darkMode" to (systemDarkMode ?: d.darkMode),
        "darkModeBackgroundGray" to d.darkModeBackgroundGray.toFloat(),
        "showPhoneBattery" to d.showPhoneBattery,
        "showCarBattery" to d.showCarBattery,
        "showOdometer" to d.showOdometer,
        "alwaysOnBlindSpotMonitor" to d.alwaysOnBlindSpotMonitor,
        "renderQuality" to d.renderQuality.toFloat(),
        "dataSourceType" to dataSourceType,
        "speedCameraDistance" to speedCameraDistance.toFloat(),
        "speedLimitSignType" to speedLimitSignType(),
    )
    if (c.ambientLightingAvailable) {
        values["ambientLightingColor"] = c.ambientLightingColor or 0xFF000000.toInt()
    }
    return values
}

// 0 = round (Vienna convention), 1 = US, 2 = Canada; from the phone's region, like the speed limit units.
internal fun speedLimitSignType(): Float = when (Locale.getDefault().country) {
    "US" -> 1f
    "CA" -> 2f
    else -> 0f
}

// The phone's own zone (the system clock's), so a web dash can show the time without its WebView's zone.
internal fun secondsSinceLocalMidnight(epochMillis: Long): Float =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalTime().toSecondOfDay().toFloat()
