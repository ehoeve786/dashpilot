import Foundation

enum DashValue {
    case number(Float)
    case bool(Bool)
    case string(String)
    case color(UInt32)
}

extension DashState {
    func dashValues(systemDarkMode: Bool? = nil) -> [(String, DashValue)] {
        let c = carState
        let d = displaySettings
        var values: [(String, DashValue)] = [
            ("ambientLightingAvailable", .bool(c.ambientLightingAvailable)),
            ("ambientLightingBrightness", .number(c.ambientLightingBrightness)),
            ("egoSpeed", .number(c.egoSpeed)),
            ("gear", .number(c.gear)),
            ("egoSteeringAngle", .number(c.egoSteeringAngle)),
            ("leftBlinker", .number(c.leftBlinker)),
            ("rightBlinker", .number(c.rightBlinker)),
            ("anyDoorOpen", .number(c.anyDoorOpen)),
            ("doorOpenFL", .number(c.doorOpenFL)),
            ("doorOpenFR", .number(c.doorOpenFR)),
            ("doorOpenRL", .number(c.doorOpenRL)),
            ("doorOpenRR", .number(c.doorOpenRR)),
            ("trunkOpen", .number(c.trunkOpen)),
            ("trunkPosition", .number(c.trunkPosition)),
            ("frunkOpen", .number(c.frunkOpen)),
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
            ("dashkitKickdown", .number(c.dashkitKickdown)),
            ("ratedRange", .number(c.ratedRange)),
            ("chargerPower", .number(c.chargerPower)),
            ("chargeStationLimited", .bool(c.chargeStationLimited)),
            ("chargeCurrentTarget", .number(c.chargeCurrentTarget)),
            ("heatTargetT", .number(c.heatTargetT)),
            ("chargeLimitMode", .number(c.chargeLimitMode)),
            ("lvVoltage", .number(c.lvVoltage)),
            ("lvPower", .number(c.lvPower)),
            ("userPresent", .number(c.userPresent)),
            ("leadDist", .number(c.leadDist)),
            ("leadRelSpeed", .number(c.leadRelSpeed)),
            ("leadLeftDist", .number(c.leadLeftDist)),
            ("leadRightDist", .number(c.leadRightDist)),
            ("buckleStatus", .number(c.buckleStatus)),
            ("odometer", .number(c.odometer)),
            ("adasOn", .bool(c.adasOn)),
            ("accSetSpeed", .number(c.accSetSpeed)),
            ("fusedSpeedLimit", .number(c.fusedSpeedLimit)),
            ("leftBlindSpot", .number(c.leftBlindSpot)),
            ("rightBlindSpot", .number(c.rightBlindSpot)),
            ("trafficLightColor", .number(c.trafficLightColor)),
            ("stopLineDist", .number(c.stopLineDist)),
            ("changingLane", .bool(c.changingLane)),
            ("madsActive", .bool(c.madsActive)),
            ("experimentalMode", .bool(c.experimentalMode)),
            ("commaConnected", .bool(c.commaConnected)),
            ("autosteerActive", .bool(c.autosteerActive)),
            ("selfdriveActive", .bool(c.selfdriveActive)),
            ("nominalEnergyRemaining", .number(c.nominalEnergyRemaining)),
            ("fullPackEnergy", .number(c.fullPackEnergy)),
            ("energyBuffer", .number(c.energyBuffer)),
            ("powerLevel", .number(c.powerLevel)),
            ("packVoltage", .number(c.packVoltage)),
            ("packCurrent", .number(c.packCurrent)),
            ("maxRegenPower", .number(c.maxRegenPower)),
            ("maxDischargePower", .number(c.maxDischargePower)),
            ("packTMin", .number(c.packTMin)),
            ("packTMax", .number(c.packTMax)),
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
