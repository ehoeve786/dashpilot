import Foundation

struct CarState: Codable {
    // The fields: bridge/car/car_state_fields.h (python3 scripts/gen_car_state.py).
    // BEGIN GENERATED car_state_fields: swift-fields
    // Party bus
    var egoSteeringAngle: Float = 0
    var egoSpeed: Float = 0
    var leftBlinker: Float = 0
    var rightBlinker: Float = 0
    var gear: Float = 0
    var adasOn: Bool = false
    var leftBlindSpot: Float = 0
    var rightBlindSpot: Float = 0
    var fusedSpeedLimit: Float = 0
    var stopLineDist: Float = 0
    var trafficLightColor: Float = 0
    var anyDoorOpen: Float = 0
    var buckleStatus: Float = 0
    var accSetSpeed: Float = 0
    // Vehicle bus
    var fullPackEnergy: Float = 0
    var nominalEnergyRemaining: Float = 0
    var energyBuffer: Float = 0
    var maxRegenPower: Float = 0
    var maxDischargePower: Float = 0
    var packVoltage: Float = 0
    var packCurrent: Float = 0
    var packTMin: Float = 0
    var packTMax: Float = 0
    var odometer: Float = 0
    // Assist state (openpilot via the comma 3X).
    var selfdriveActive: Bool = false
    var experimentalMode: Bool = false
    var madsActive: Bool = false
    var changingLane: Bool = false
    // Climate (vehicle bus).
    var acTemp: Float = 0
    var acTempRight: Float = 0
    var hvacFanLevel: Float = 0
    var hvacPowerState: Float = 0
    var hvacAcMode: Float = 0
    var hvacRecirc: Float = 0
    var hvacKeepClimateOn: Float = 0
    var powerLevel: Float = 0
    // Tyre pressure (bar), temperature (degC) and sensor battery (V) per wheel from VCSEC_TPMSData; pressure -1,
    // temperature -100 and battery -1 = no reading.
    var tpmsPressureFL: Float = -1
    var tpmsPressureFR: Float = -1
    var tpmsPressureRL: Float = -1
    var tpmsPressureRR: Float = -1
    var tpmsTempFL: Float = -100
    var tpmsTempFR: Float = -100
    var tpmsTempRL: Float = -100
    var tpmsTempRR: Float = -100
    var tpmsBattFL: Float = -1
    var tpmsBattFR: Float = -1
    var tpmsBattRL: Float = -1
    var tpmsBattRR: Float = -1
    // Closures from VCLEFT_doorStatus / VCRIGHT_doorStatus latch state: 1 while the latch is anything but closed
    // (opened, opening, ajar, closing), else 0.
    var doorOpenFL: Float = 0
    var doorOpenFR: Float = 0
    var doorOpenRL: Float = 0
    var doorOpenRR: Float = 0
    var trunkOpen: Float = 0
    // Powered liftgate angle in degrees from VCLEFT_liftgateStatus (mux 1); 0 when closed or when the car has no
    // powered liftgate.
    var trunkPosition: Float = 0
    // Frunk latch from VCFRONT_status (mux 0), same rule as the doors; it has no position.
    var frunkOpen: Float = 0
    var ambientLightingAvailable: Bool = false
    // Packed RGB (0xRRGGBB).
    var ambientLightingColor: UInt32 = 0
    var ambientLightingBrightness: Float = 0
    // Cabin, from the vehicle bus. Mirrors 1 while folded or folding, else 0 (VCLEFT/VCRIGHT_mirrorFoldState). Seat
    // heaters 0-3, the level the screen asks for (UI_vehicleControl). Seat belts 0 empty or unknown, 1 occupied but
    // unbuckled, 2 buckled (VCLEFT_switchStatus mux 0, VCRIGHT_restraintStatus).
    var mirrorFoldedL: Float = 0
    var mirrorFoldedR: Float = 0
    var seatHeatFL: Float = 0
    var seatHeatFR: Float = 0
    var seatHeatRL: Float = 0
    var seatHeatRC: Float = 0
    var seatHeatRR: Float = 0
    var seatBeltFL: Float = 0
    var seatBeltFR: Float = 0
    var seatBeltRL: Float = 0
    var seatBeltRC: Float = 0
    var seatBeltRR: Float = 0
    // Driving data for the Sport dashboard. Cell voltage min/max (V, BMS_bmbMinMax mux 1); battery coolant inlet,
    // outside and cabin temperatures (degC); cabin humidity (%); wheel torque (Nm, at the axle: DI_torque);
    // longitudinal and lateral acceleration (m/s^2, RCM_inertial2); accelerator pedal (%); charge status
    // (BMS_uiChargeStatus: 0 disconnected, 1 no power, 2 about to charge, 3 charging, 4 complete, 5 stopped);
    // charge power the battery can take (kW, 0 when not available); traffic control type.
    var cellVoltMin: Float = 0
    var cellVoltMax: Float = 0
    var coolantBatIn: Float = 0
    var outsideTemp: Float = 0
    var cabinTemp: Float = 0
    var cabinHumidity: Float = 0
    var wheelTorque: Float = 0
    var accelLong: Float = 0
    var accelLat: Float = 0
    var accelPedal: Float = 0
    var chargeStatus: Float = 0
    var chargeLimit: Float = 0
    // What the stop line belongs to (DAS_road, Autopilot's traffic control): 0 none, 2 stop sign, 3 traffic light,
    // 14 all-way stop; others are yields, crosswalks, junctions. 0 also from sources that do not report it.
    var trafficControlType: Float = 0
    // Battery heating power the thermal controller is aiming for (kW, VCFRONT_vehicleStatus): above 0 while the
    // battery is preconditioned, by the car (Supercharger navigation) or by the DashKit's preheat command.
    var batteryHeatPower: Float = 0
    // Whether the DashKit is injecting its battery preheat request (DASHKIT_status): 1 on, 0 off, -1 not reported
    // (firmware without it, or another source).
    var dashkitPreheat: Float = -1
    // Whether the car is in Standard: the DashKit's sport kick-down injecting it over Chill (DASHKIT_status; the
    // car's UI_pedalMap keeps saying Chill meanwhile) or the car set to Standard (UI_pedalMap). 1 Standard, 0
    // Chill, -1 neither reported.
    var dashkitKickdown: Float = -1
    // The car's own rated range (UI_range, 0x33A), km; 0 = not reported.
    var ratedRange: Float = 0
    // DC charger output (CP_dcChargeStatus, 0x29D), kW; 0 when not DC charging.
    var chargerPower: Float = 0
    // Low-voltage system (PCS_dcdcRailStatus, 0x2B4): battery volts and DC-DC output, kW.
    var lvVoltage: Float = 0
    var lvPower: Float = 0
    // Someone in the car (UI_userPresent, 0x3B3): 1 yes, 0 no, -1 not reported.
    var userPresent: Float = -1
    // Autopilot's closest car ahead (DAS_carLog): in our lane, m (0 = none), its speed relative to ours, m/s, and
    // the closest in the lane to the left and to the right, m (0 = none).
    var leadDist: Float = 0
    var leadRelSpeed: Float = 0
    var leadLeftDist: Float = 0
    var leadRightDist: Float = 0
    // Tesla Autosteer actually controlling (DAS_autopilotState ACTIVE_*), separate from adasOn, which is also true
    // for TACC / cruise alone.
    var autosteerActive: Bool = false
    // A comma 3X is on the DashKit link: DASHKIT_status (0x7F3) bit 2, DASHKIT_comma (see TeslaDashKitMapper).
    var commaConnected: Bool = false
    // The DC charge is limited by the charging station: the delivered current is at the station's own current limit
    // (CP_dcChargeLimits, 0x27D, vehicle bus). 0 otherwise, and when that message is not in the DBC or not
    // arriving.
    var chargeStationLimited: Bool = false
    // Multi-finger tap on the car's screen (UI_status2.UI_activeTouchPoints, 0x3DF, chassis bus): the most fingers
    // down during the last completed touch (3-5, else 0), and a counter that goes up once per completed tap, so the
    // app can tell a new tap from the same one read again.
    var gestureFingers: Int = 0
    var gestureSeq: Int = 0
    // The battery's own DC charge current target (BMS_chargeInfo.BMS_voltageRegCurrentTarget, 0x472), A: the pack
    // current follows it while the battery sets the rate. And the cell temperature the BMS heats the pack towards
    // for charging (BMS_thermalStatus.BMS_activeHeatCellTargetT, 0x312 page 1), degC. Both legacy Model Y vehicle
    // bus only; 0 = not reported.
    var chargeCurrentTarget: Float = 0
    var heatTargetT: Float = 0
    // Why the battery limits the DC charge current (BMS_chargeInfo.BMS_chargeCurrentLimitMode, 0x472), mapped by
    // CANLens from two full Supercharger sessions: 13 ramp after plug-in, 6 cold pack ("Battery Temperature Low"),
    // 1 warm pack at full rate, 7 taper from ~74 %, 4 the 20 A hold at 99.4-100 %, 0 not charging. -1 = not
    // reported.
    var chargeLimitMode: Float = -1
    // BMS_userChargeCurrentLimitMode, same frame: 2 with mode 6, 1 with mode 1, 0 after the switch to 7, 3 from ~80
    // % to the end ("Battery Almost Full"). -1 = not reported.
    var chargeUserLimitMode: Float = -1
    // Upstream #304 (Rive dashboards): accelerator pedal travel 0-100 % from DI_systemStatus (0x118) byte 4, raw
    // 251-255 invalid (then 0 and accelPedalAvailable 0). The fork's own accelPedal above reads the same signal
    // without the validity check; the Sport page keeps using it.
    var accelPedalPos: Float = 0
    var accelPedalAvailable: Bool = false
    // END GENERATED car_state_fields: swift-fields

    init() {}

    init(from bridge: BridgeCarState) {
        // BEGIN GENERATED car_state_fields: swift-from-bridge
        egoSteeringAngle = Float(bridge.egoSteeringAngle)
        egoSpeed = Float(bridge.egoSpeed)
        leftBlinker = Float(bridge.leftBlinker)
        rightBlinker = Float(bridge.rightBlinker)
        gear = Float(bridge.gear)
        adasOn = bridge.adasOn > 0
        leftBlindSpot = Float(bridge.leftBlindSpot)
        rightBlindSpot = Float(bridge.rightBlindSpot)
        fusedSpeedLimit = Float(bridge.fusedSpeedLimit)
        stopLineDist = Float(bridge.stopLineDist)
        trafficLightColor = Float(bridge.trafficLightColor)
        anyDoorOpen = Float(bridge.anyDoorOpen)
        buckleStatus = Float(bridge.buckleStatus)
        accSetSpeed = Float(bridge.accSetSpeed)
        fullPackEnergy = Float(bridge.fullPackEnergy)
        nominalEnergyRemaining = Float(bridge.nominalEnergyRemaining)
        energyBuffer = Float(bridge.energyBuffer)
        maxRegenPower = Float(bridge.maxRegenPower)
        maxDischargePower = Float(bridge.maxDischargePower)
        packVoltage = Float(bridge.packVoltage)
        packCurrent = Float(bridge.packCurrent)
        packTMin = Float(bridge.packTMin)
        packTMax = Float(bridge.packTMax)
        odometer = Float(bridge.odometer)
        selfdriveActive = bridge.selfdriveActive > 0
        experimentalMode = bridge.experimentalMode > 0
        madsActive = bridge.madsActive > 0
        changingLane = bridge.changingLane > 0
        acTemp = Float(bridge.acTemp)
        acTempRight = Float(bridge.acTempRight)
        hvacFanLevel = Float(bridge.hvacFanLevel)
        hvacPowerState = Float(bridge.hvacPowerState)
        hvacAcMode = Float(bridge.hvacAcMode)
        hvacRecirc = Float(bridge.hvacRecirc)
        hvacKeepClimateOn = Float(bridge.hvacKeepClimateOn)
        powerLevel = Float(bridge.powerLevel)
        tpmsPressureFL = Float(bridge.tpmsPressureFL)
        tpmsPressureFR = Float(bridge.tpmsPressureFR)
        tpmsPressureRL = Float(bridge.tpmsPressureRL)
        tpmsPressureRR = Float(bridge.tpmsPressureRR)
        tpmsTempFL = Float(bridge.tpmsTempFL)
        tpmsTempFR = Float(bridge.tpmsTempFR)
        tpmsTempRL = Float(bridge.tpmsTempRL)
        tpmsTempRR = Float(bridge.tpmsTempRR)
        tpmsBattFL = Float(bridge.tpmsBattFL)
        tpmsBattFR = Float(bridge.tpmsBattFR)
        tpmsBattRL = Float(bridge.tpmsBattRL)
        tpmsBattRR = Float(bridge.tpmsBattRR)
        doorOpenFL = Float(bridge.doorOpenFL)
        doorOpenFR = Float(bridge.doorOpenFR)
        doorOpenRL = Float(bridge.doorOpenRL)
        doorOpenRR = Float(bridge.doorOpenRR)
        trunkOpen = Float(bridge.trunkOpen)
        trunkPosition = Float(bridge.trunkPosition)
        frunkOpen = Float(bridge.frunkOpen)
        ambientLightingAvailable = bridge.ambientLightingAvailable > 0
        ambientLightingColor = bridge.ambientLightingColor
        ambientLightingBrightness = Float(bridge.ambientLightingBrightness)
        mirrorFoldedL = Float(bridge.mirrorFoldedL)
        mirrorFoldedR = Float(bridge.mirrorFoldedR)
        seatHeatFL = Float(bridge.seatHeatFL)
        seatHeatFR = Float(bridge.seatHeatFR)
        seatHeatRL = Float(bridge.seatHeatRL)
        seatHeatRC = Float(bridge.seatHeatRC)
        seatHeatRR = Float(bridge.seatHeatRR)
        seatBeltFL = Float(bridge.seatBeltFL)
        seatBeltFR = Float(bridge.seatBeltFR)
        seatBeltRL = Float(bridge.seatBeltRL)
        seatBeltRC = Float(bridge.seatBeltRC)
        seatBeltRR = Float(bridge.seatBeltRR)
        cellVoltMin = Float(bridge.cellVoltMin)
        cellVoltMax = Float(bridge.cellVoltMax)
        coolantBatIn = Float(bridge.coolantBatIn)
        outsideTemp = Float(bridge.outsideTemp)
        cabinTemp = Float(bridge.cabinTemp)
        cabinHumidity = Float(bridge.cabinHumidity)
        wheelTorque = Float(bridge.wheelTorque)
        accelLong = Float(bridge.accelLong)
        accelLat = Float(bridge.accelLat)
        accelPedal = Float(bridge.accelPedal)
        chargeStatus = Float(bridge.chargeStatus)
        chargeLimit = Float(bridge.chargeLimit)
        trafficControlType = Float(bridge.trafficControlType)
        batteryHeatPower = Float(bridge.batteryHeatPower)
        dashkitPreheat = Float(bridge.dashkitPreheat)
        dashkitKickdown = Float(bridge.dashkitKickdown)
        ratedRange = Float(bridge.ratedRange)
        chargerPower = Float(bridge.chargerPower)
        lvVoltage = Float(bridge.lvVoltage)
        lvPower = Float(bridge.lvPower)
        userPresent = Float(bridge.userPresent)
        leadDist = Float(bridge.leadDist)
        leadRelSpeed = Float(bridge.leadRelSpeed)
        leadLeftDist = Float(bridge.leadLeftDist)
        leadRightDist = Float(bridge.leadRightDist)
        autosteerActive = bridge.autosteerActive > 0
        commaConnected = bridge.commaConnected > 0
        chargeStationLimited = bridge.chargeStationLimited > 0
        gestureFingers = Int(bridge.gestureFingers)
        gestureSeq = Int(bridge.gestureSeq)
        chargeCurrentTarget = Float(bridge.chargeCurrentTarget)
        heatTargetT = Float(bridge.heatTargetT)
        chargeLimitMode = Float(bridge.chargeLimitMode)
        chargeUserLimitMode = Float(bridge.chargeUserLimitMode)
        accelPedalPos = Float(bridge.accelPedalPos)
        accelPedalAvailable = bridge.accelPedalAvailable > 0
        // END GENERATED car_state_fields: swift-from-bridge
    }

    private static let kmToMiles: Float = 0.621371

    private static let milesCountries: Set<String> = ["US", "GB", "MM", "LR"]

    /// Whether speed-limit signs are in km/h in the phone's region. Reads the locale: call it once and pass the
    /// result to toImperial on a hot path.
    static func speedLimitSignsInKm() -> Bool {
        let country = Locale.current.region?.identifier ?? ""
        return !milesCountries.contains(country)
    }

    func toImperial(signsInKm: Bool = CarState.speedLimitSignsInKm()) -> CarState {
        var c = self
        c.odometer = odometer * Self.kmToMiles
        c.packTMin = packTMin != 0 ? packTMin * 1.8 + 32 : 0
        c.heatTargetT = heatTargetT != 0 ? heatTargetT * 1.8 + 32 : 0
        c.packTMax = packTMax != 0 ? packTMax * 1.8 + 32 : 0
        c.acTemp = acTemp != 0 ? acTemp * 1.8 + 32 : 0
        c.acTempRight = acTempRight != 0 ? acTempRight * 1.8 + 32 : 0
        c.coolantBatIn = coolantBatIn != 0 ? coolantBatIn * 1.8 + 32 : 0
        c.outsideTemp = outsideTemp != 0 ? outsideTemp * 1.8 + 32 : 0
        c.cabinTemp = cabinTemp != 0 ? cabinTemp * 1.8 + 32 : 0
        if signsInKm {
            c.fusedSpeedLimit = fusedSpeedLimit * Self.kmToMiles
        }
        return c
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        // BEGIN GENERATED car_state_fields: swift-decode
        egoSteeringAngle = try c.decodeIfPresent(Float.self, forKey: .egoSteeringAngle) ?? 0
        egoSpeed = try c.decodeIfPresent(Float.self, forKey: .egoSpeed) ?? 0
        leftBlinker = try c.decodeIfPresent(Float.self, forKey: .leftBlinker) ?? 0
        rightBlinker = try c.decodeIfPresent(Float.self, forKey: .rightBlinker) ?? 0
        gear = try c.decodeIfPresent(Float.self, forKey: .gear) ?? 0
        adasOn = try c.decodeIfPresent(Bool.self, forKey: .adasOn) ?? false
        leftBlindSpot = try c.decodeIfPresent(Float.self, forKey: .leftBlindSpot) ?? 0
        rightBlindSpot = try c.decodeIfPresent(Float.self, forKey: .rightBlindSpot) ?? 0
        fusedSpeedLimit = try c.decodeIfPresent(Float.self, forKey: .fusedSpeedLimit) ?? 0
        stopLineDist = try c.decodeIfPresent(Float.self, forKey: .stopLineDist) ?? 0
        trafficLightColor = try c.decodeIfPresent(Float.self, forKey: .trafficLightColor) ?? 0
        anyDoorOpen = try c.decodeIfPresent(Float.self, forKey: .anyDoorOpen) ?? 0
        buckleStatus = try c.decodeIfPresent(Float.self, forKey: .buckleStatus) ?? 0
        accSetSpeed = try c.decodeIfPresent(Float.self, forKey: .accSetSpeed) ?? 0
        fullPackEnergy = try c.decodeIfPresent(Float.self, forKey: .fullPackEnergy) ?? 0
        nominalEnergyRemaining = try c.decodeIfPresent(Float.self, forKey: .nominalEnergyRemaining) ?? 0
        energyBuffer = try c.decodeIfPresent(Float.self, forKey: .energyBuffer) ?? 0
        maxRegenPower = try c.decodeIfPresent(Float.self, forKey: .maxRegenPower) ?? 0
        maxDischargePower = try c.decodeIfPresent(Float.self, forKey: .maxDischargePower) ?? 0
        packVoltage = try c.decodeIfPresent(Float.self, forKey: .packVoltage) ?? 0
        packCurrent = try c.decodeIfPresent(Float.self, forKey: .packCurrent) ?? 0
        packTMin = try c.decodeIfPresent(Float.self, forKey: .packTMin) ?? 0
        packTMax = try c.decodeIfPresent(Float.self, forKey: .packTMax) ?? 0
        odometer = try c.decodeIfPresent(Float.self, forKey: .odometer) ?? 0
        selfdriveActive = try c.decodeIfPresent(Bool.self, forKey: .selfdriveActive) ?? false
        experimentalMode = try c.decodeIfPresent(Bool.self, forKey: .experimentalMode) ?? false
        madsActive = try c.decodeIfPresent(Bool.self, forKey: .madsActive) ?? false
        changingLane = try c.decodeIfPresent(Bool.self, forKey: .changingLane) ?? false
        acTemp = try c.decodeIfPresent(Float.self, forKey: .acTemp) ?? 0
        acTempRight = try c.decodeIfPresent(Float.self, forKey: .acTempRight) ?? 0
        hvacFanLevel = try c.decodeIfPresent(Float.self, forKey: .hvacFanLevel) ?? 0
        hvacPowerState = try c.decodeIfPresent(Float.self, forKey: .hvacPowerState) ?? 0
        hvacAcMode = try c.decodeIfPresent(Float.self, forKey: .hvacAcMode) ?? 0
        hvacRecirc = try c.decodeIfPresent(Float.self, forKey: .hvacRecirc) ?? 0
        hvacKeepClimateOn = try c.decodeIfPresent(Float.self, forKey: .hvacKeepClimateOn) ?? 0
        powerLevel = try c.decodeIfPresent(Float.self, forKey: .powerLevel) ?? 0
        tpmsPressureFL = try c.decodeIfPresent(Float.self, forKey: .tpmsPressureFL) ?? -1
        tpmsPressureFR = try c.decodeIfPresent(Float.self, forKey: .tpmsPressureFR) ?? -1
        tpmsPressureRL = try c.decodeIfPresent(Float.self, forKey: .tpmsPressureRL) ?? -1
        tpmsPressureRR = try c.decodeIfPresent(Float.self, forKey: .tpmsPressureRR) ?? -1
        tpmsTempFL = try c.decodeIfPresent(Float.self, forKey: .tpmsTempFL) ?? -100
        tpmsTempFR = try c.decodeIfPresent(Float.self, forKey: .tpmsTempFR) ?? -100
        tpmsTempRL = try c.decodeIfPresent(Float.self, forKey: .tpmsTempRL) ?? -100
        tpmsTempRR = try c.decodeIfPresent(Float.self, forKey: .tpmsTempRR) ?? -100
        tpmsBattFL = try c.decodeIfPresent(Float.self, forKey: .tpmsBattFL) ?? -1
        tpmsBattFR = try c.decodeIfPresent(Float.self, forKey: .tpmsBattFR) ?? -1
        tpmsBattRL = try c.decodeIfPresent(Float.self, forKey: .tpmsBattRL) ?? -1
        tpmsBattRR = try c.decodeIfPresent(Float.self, forKey: .tpmsBattRR) ?? -1
        doorOpenFL = try c.decodeIfPresent(Float.self, forKey: .doorOpenFL) ?? 0
        doorOpenFR = try c.decodeIfPresent(Float.self, forKey: .doorOpenFR) ?? 0
        doorOpenRL = try c.decodeIfPresent(Float.self, forKey: .doorOpenRL) ?? 0
        doorOpenRR = try c.decodeIfPresent(Float.self, forKey: .doorOpenRR) ?? 0
        trunkOpen = try c.decodeIfPresent(Float.self, forKey: .trunkOpen) ?? 0
        trunkPosition = try c.decodeIfPresent(Float.self, forKey: .trunkPosition) ?? 0
        frunkOpen = try c.decodeIfPresent(Float.self, forKey: .frunkOpen) ?? 0
        ambientLightingAvailable = try c.decodeIfPresent(Bool.self, forKey: .ambientLightingAvailable) ?? false
        ambientLightingColor = try c.decodeIfPresent(UInt32.self, forKey: .ambientLightingColor) ?? 0
        ambientLightingBrightness = try c.decodeIfPresent(Float.self, forKey: .ambientLightingBrightness) ?? 0
        mirrorFoldedL = try c.decodeIfPresent(Float.self, forKey: .mirrorFoldedL) ?? 0
        mirrorFoldedR = try c.decodeIfPresent(Float.self, forKey: .mirrorFoldedR) ?? 0
        seatHeatFL = try c.decodeIfPresent(Float.self, forKey: .seatHeatFL) ?? 0
        seatHeatFR = try c.decodeIfPresent(Float.self, forKey: .seatHeatFR) ?? 0
        seatHeatRL = try c.decodeIfPresent(Float.self, forKey: .seatHeatRL) ?? 0
        seatHeatRC = try c.decodeIfPresent(Float.self, forKey: .seatHeatRC) ?? 0
        seatHeatRR = try c.decodeIfPresent(Float.self, forKey: .seatHeatRR) ?? 0
        seatBeltFL = try c.decodeIfPresent(Float.self, forKey: .seatBeltFL) ?? 0
        seatBeltFR = try c.decodeIfPresent(Float.self, forKey: .seatBeltFR) ?? 0
        seatBeltRL = try c.decodeIfPresent(Float.self, forKey: .seatBeltRL) ?? 0
        seatBeltRC = try c.decodeIfPresent(Float.self, forKey: .seatBeltRC) ?? 0
        seatBeltRR = try c.decodeIfPresent(Float.self, forKey: .seatBeltRR) ?? 0
        cellVoltMin = try c.decodeIfPresent(Float.self, forKey: .cellVoltMin) ?? 0
        cellVoltMax = try c.decodeIfPresent(Float.self, forKey: .cellVoltMax) ?? 0
        coolantBatIn = try c.decodeIfPresent(Float.self, forKey: .coolantBatIn) ?? 0
        outsideTemp = try c.decodeIfPresent(Float.self, forKey: .outsideTemp) ?? 0
        cabinTemp = try c.decodeIfPresent(Float.self, forKey: .cabinTemp) ?? 0
        cabinHumidity = try c.decodeIfPresent(Float.self, forKey: .cabinHumidity) ?? 0
        wheelTorque = try c.decodeIfPresent(Float.self, forKey: .wheelTorque) ?? 0
        accelLong = try c.decodeIfPresent(Float.self, forKey: .accelLong) ?? 0
        accelLat = try c.decodeIfPresent(Float.self, forKey: .accelLat) ?? 0
        accelPedal = try c.decodeIfPresent(Float.self, forKey: .accelPedal) ?? 0
        chargeStatus = try c.decodeIfPresent(Float.self, forKey: .chargeStatus) ?? 0
        chargeLimit = try c.decodeIfPresent(Float.self, forKey: .chargeLimit) ?? 0
        trafficControlType = try c.decodeIfPresent(Float.self, forKey: .trafficControlType) ?? 0
        batteryHeatPower = try c.decodeIfPresent(Float.self, forKey: .batteryHeatPower) ?? 0
        dashkitPreheat = try c.decodeIfPresent(Float.self, forKey: .dashkitPreheat) ?? -1
        dashkitKickdown = try c.decodeIfPresent(Float.self, forKey: .dashkitKickdown) ?? -1
        ratedRange = try c.decodeIfPresent(Float.self, forKey: .ratedRange) ?? 0
        chargerPower = try c.decodeIfPresent(Float.self, forKey: .chargerPower) ?? 0
        lvVoltage = try c.decodeIfPresent(Float.self, forKey: .lvVoltage) ?? 0
        lvPower = try c.decodeIfPresent(Float.self, forKey: .lvPower) ?? 0
        userPresent = try c.decodeIfPresent(Float.self, forKey: .userPresent) ?? -1
        leadDist = try c.decodeIfPresent(Float.self, forKey: .leadDist) ?? 0
        leadRelSpeed = try c.decodeIfPresent(Float.self, forKey: .leadRelSpeed) ?? 0
        leadLeftDist = try c.decodeIfPresent(Float.self, forKey: .leadLeftDist) ?? 0
        leadRightDist = try c.decodeIfPresent(Float.self, forKey: .leadRightDist) ?? 0
        autosteerActive = try c.decodeIfPresent(Bool.self, forKey: .autosteerActive) ?? false
        commaConnected = try c.decodeIfPresent(Bool.self, forKey: .commaConnected) ?? false
        chargeStationLimited = try c.decodeIfPresent(Bool.self, forKey: .chargeStationLimited) ?? false
        gestureFingers = try c.decodeIfPresent(Int.self, forKey: .gestureFingers) ?? 0
        gestureSeq = try c.decodeIfPresent(Int.self, forKey: .gestureSeq) ?? 0
        chargeCurrentTarget = try c.decodeIfPresent(Float.self, forKey: .chargeCurrentTarget) ?? 0
        heatTargetT = try c.decodeIfPresent(Float.self, forKey: .heatTargetT) ?? 0
        chargeLimitMode = try c.decodeIfPresent(Float.self, forKey: .chargeLimitMode) ?? -1
        chargeUserLimitMode = try c.decodeIfPresent(Float.self, forKey: .chargeUserLimitMode) ?? -1
        accelPedalPos = try c.decodeIfPresent(Float.self, forKey: .accelPedalPos) ?? 0
        accelPedalAvailable = try c.decodeIfPresent(Bool.self, forKey: .accelPedalAvailable) ?? false
        // END GENERATED car_state_fields: swift-decode
    }
}
