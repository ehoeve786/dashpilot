import Foundation

enum DashValue {
    case number(Float)
    case bool(Bool)
    case string(String)
    case color(UInt32)
}

extension DashState {
    func dashValues(systemDarkMode: Bool? = nil, kickdownSettings: KickdownSettings = KickdownSettings()) -> [(String, DashValue)] {
        let c = carState
        let d = displaySettings
        var values: [(String, DashValue)] = [
            // BEGIN GENERATED car_state_fields: swift-dash-values
            ("egoSteeringAngle", .number(c.egoSteeringAngle)),
            ("egoSpeed", .number(c.egoSpeed)),
            ("leftBlinker", .number(c.leftBlinker)),
            ("rightBlinker", .number(c.rightBlinker)),
            ("gear", .number(c.gear)),
            ("adasOn", .bool(c.adasOn)),
            ("leftBlindSpot", .number(c.leftBlindSpot)),
            ("rightBlindSpot", .number(c.rightBlindSpot)),
            ("fusedSpeedLimit", .number(c.fusedSpeedLimit)),
            ("stopLineDist", .number(c.stopLineDist)),
            ("trafficLightColor", .number(c.trafficLightColor)),
            ("anyDoorOpen", .number(c.anyDoorOpen)),
            ("buckleStatus", .number(c.buckleStatus)),
            ("accSetSpeed", .number(c.accSetSpeed)),
            ("fullPackEnergy", .number(c.fullPackEnergy)),
            ("nominalEnergyRemaining", .number(c.nominalEnergyRemaining)),
            ("energyBuffer", .number(c.energyBuffer)),
            ("maxRegenPower", .number(c.maxRegenPower)),
            ("maxDischargePower", .number(c.maxDischargePower)),
            ("packVoltage", .number(c.packVoltage)),
            ("packCurrent", .number(c.packCurrent)),
            ("packTMin", .number(c.packTMin)),
            ("packTMax", .number(c.packTMax)),
            ("odometer", .number(c.odometer)),
            ("selfdriveActive", .bool(c.selfdriveActive)),
            ("experimentalMode", .bool(c.experimentalMode)),
            ("madsActive", .bool(c.madsActive)),
            ("changingLane", .bool(c.changingLane)),
            ("acTemp", .number(c.acTemp)),
            ("acTempRight", .number(c.acTempRight)),
            ("hvacFanLevel", .number(c.hvacFanLevel)),
            ("hvacPowerState", .number(c.hvacPowerState)),
            ("hvacAcMode", .number(c.hvacAcMode)),
            ("hvacRecirc", .number(c.hvacRecirc)),
            ("hvacKeepClimateOn", .number(c.hvacKeepClimateOn)),
            ("powerLevel", .number(c.powerLevel)),
            ("tpmsPressureFL", .number(c.tpmsPressureFL)),
            ("tpmsPressureFR", .number(c.tpmsPressureFR)),
            ("tpmsPressureRL", .number(c.tpmsPressureRL)),
            ("tpmsPressureRR", .number(c.tpmsPressureRR)),
            ("tpmsTempFL", .number(c.tpmsTempFL)),
            ("tpmsTempFR", .number(c.tpmsTempFR)),
            ("tpmsTempRL", .number(c.tpmsTempRL)),
            ("tpmsTempRR", .number(c.tpmsTempRR)),
            ("tpmsBattFL", .number(c.tpmsBattFL)),
            ("tpmsBattFR", .number(c.tpmsBattFR)),
            ("tpmsBattRL", .number(c.tpmsBattRL)),
            ("tpmsBattRR", .number(c.tpmsBattRR)),
            ("doorOpenFL", .number(c.doorOpenFL)),
            ("doorOpenFR", .number(c.doorOpenFR)),
            ("doorOpenRL", .number(c.doorOpenRL)),
            ("doorOpenRR", .number(c.doorOpenRR)),
            ("trunkOpen", .number(c.trunkOpen)),
            ("trunkPosition", .number(c.trunkPosition)),
            ("frunkOpen", .number(c.frunkOpen)),
            ("ambientLightingAvailable", .bool(c.ambientLightingAvailable)),
            ("ambientLightingBrightness", .number(c.ambientLightingBrightness)),
            ("mirrorFoldedL", .number(c.mirrorFoldedL)),
            ("mirrorFoldedR", .number(c.mirrorFoldedR)),
            ("seatHeatFL", .number(c.seatHeatFL)),
            ("seatHeatFR", .number(c.seatHeatFR)),
            ("seatHeatRL", .number(c.seatHeatRL)),
            ("seatHeatRC", .number(c.seatHeatRC)),
            ("seatHeatRR", .number(c.seatHeatRR)),
            ("seatBeltFL", .number(c.seatBeltFL)),
            ("seatBeltFR", .number(c.seatBeltFR)),
            ("seatBeltRL", .number(c.seatBeltRL)),
            ("seatBeltRC", .number(c.seatBeltRC)),
            ("seatBeltRR", .number(c.seatBeltRR)),
            ("cellVoltMin", .number(c.cellVoltMin)),
            ("cellVoltMax", .number(c.cellVoltMax)),
            ("coolantBatIn", .number(c.coolantBatIn)),
            ("outsideTemp", .number(c.outsideTemp)),
            ("cabinTemp", .number(c.cabinTemp)),
            ("cabinHumidity", .number(c.cabinHumidity)),
            ("wheelTorque", .number(c.wheelTorque)),
            ("accelLong", .number(c.accelLong)),
            ("accelLat", .number(c.accelLat)),
            ("accelPedal", .number(c.accelPedal)),
            ("chargeStatus", .number(c.chargeStatus)),
            ("chargeLimit", .number(c.chargeLimit)),
            ("trafficControlType", .number(c.trafficControlType)),
            ("batteryHeatPower", .number(c.batteryHeatPower)),
            ("dashkitPreheat", .number(c.dashkitPreheat)),
            ("dashkitKickdown", .number(c.dashkitKickdown)),
            ("ratedRange", .number(c.ratedRange)),
            ("chargerPower", .number(c.chargerPower)),
            ("lvVoltage", .number(c.lvVoltage)),
            ("lvPower", .number(c.lvPower)),
            ("userPresent", .number(c.userPresent)),
            ("leadDist", .number(c.leadDist)),
            ("leadRelSpeed", .number(c.leadRelSpeed)),
            ("leadLeftDist", .number(c.leadLeftDist)),
            ("leadRightDist", .number(c.leadRightDist)),
            ("autosteerActive", .bool(c.autosteerActive)),
            ("commaConnected", .bool(c.commaConnected)),
            ("chargeStationLimited", .bool(c.chargeStationLimited)),
            ("chargeCurrentTarget", .number(c.chargeCurrentTarget)),
            ("heatTargetT", .number(c.heatTargetT)),
            ("chargeLimitMode", .number(c.chargeLimitMode)),
            ("chargeUserLimitMode", .number(c.chargeUserLimitMode)),
            ("accelPedalPos", .number(c.accelPedalPos)),
            ("accelPedalAvailable", .bool(c.accelPedalAvailable)),
            // END GENERATED car_state_fields: swift-dash-values
            // Upstream #304: the Sport kick-down settings for Rive dashboards.
            ("kickdownEnabled", .bool(kickdownSettings.enabled)),
            ("kickdownThreshold", .number(Float(min(95, max(10, kickdownSettings.thresholdPercent))))),
            // Rive numbers are 32-bit floats, too coarse for epoch milliseconds.
            ("currentTime", .number(Self.secondsSinceLocalMidnight(currentTime))),
            ("phoneBattery", .number(Float(phoneBattery))),
            ("isImperial", .bool(d.useImperial)),
            ("darkMode", .bool(systemDarkMode ?? d.darkMode)),
            ("darkModeBackgroundGray", .number(Float(d.darkModeBackgroundGray))),
            ("showPhoneBattery", .bool(d.showPhoneBattery)),
            ("showCarBattery", .bool(d.showCarBattery)),
            ("showOdometer", .bool(d.showOdometer)),
            ("alwaysOnBlindSpotMonitor", .bool(d.alwaysOnBlindSpotMonitor)),
            ("renderQuality", .number(Float(d.renderQuality))),
            ("dataSourceType", .string(dataSourceType?.rawValue ?? "")),
            ("speedLimitSignType", .number(Self.speedLimitSignType())),
        ]
        if c.ambientLightingAvailable {
            values.append(("ambientLightingColor", .color(c.ambientLightingColor)))
        }
        return values
    }

    // 0 = round (Vienna convention), 1 = US, 2 = Canada; from the phone's region, like the speed limit units.
    static func speedLimitSignType() -> Float {
        switch Locale.current.region?.identifier {
        case "US": return 1
        case "CA": return 2
        default: return 0
        }
    }

    private static func secondsSinceLocalMidnight(_ epochMillis: Int64) -> Float {
        let date = Date(timeIntervalSince1970: Double(epochMillis) / 1000)
        return Float(date.timeIntervalSince(Calendar.current.startOfDay(for: date)))
    }
}
