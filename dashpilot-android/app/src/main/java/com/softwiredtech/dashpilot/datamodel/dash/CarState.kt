package com.softwiredtech.dashpilot.datamodel.dash

import java.util.Locale

data class CarState(
    // The numeric fields: bridge/car/car_state_fields.h (python3 scripts/gen_car_state.py).
    // BEGIN GENERATED car_state_fields: kotlin-fields
    // Party bus
    val egoSteeringAngle: Float = 0f,
    val egoSpeed: Float = 0f,
    val leftBlinker: Float = 0f,
    val rightBlinker: Float = 0f,
    val gear: Float = 0f,
    val adasOn: Boolean = false,
    val leftBlindSpot: Float = 0f,
    val rightBlindSpot: Float = 0f,
    val fusedSpeedLimit: Float = 0f,
    val stopLineDist: Float = 0f,
    val trafficLightColor: Float = 0f,
    val anyDoorOpen: Float = 0f,
    val buckleStatus: Float = 0f,
    val accSetSpeed: Float = 0f,
    // Vehicle bus
    val fullPackEnergy: Float = 0f,
    val nominalEnergyRemaining: Float = 0f,
    val energyBuffer: Float = 0f,
    val maxRegenPower: Float = 0f,
    val maxDischargePower: Float = 0f,
    val packVoltage: Float = 0f,
    val packCurrent: Float = 0f,
    val packTMin: Float = 0f,
    val packTMax: Float = 0f,
    val odometer: Float = 0f,
    // Assist state (openpilot via the comma 3X).
    val selfdriveActive: Boolean = false,
    val experimentalMode: Boolean = false,
    val madsActive: Boolean = false,
    val changingLane: Boolean = false,
    // Climate (vehicle bus).
    val acTemp: Float = 0f,
    val acTempRight: Float = 0f,
    val hvacFanLevel: Float = 0f,
    val hvacPowerState: Float = 0f,
    val hvacAcMode: Float = 0f,
    val hvacRecirc: Float = 0f,
    val hvacKeepClimateOn: Float = 0f,
    val powerLevel: Float = 0f,
    // Tyre pressure (bar), temperature (degC) and sensor battery (V) per wheel from VCSEC_TPMSData; pressure -1,
    // temperature -100 and battery -1 = no reading.
    val tpmsPressureFL: Float = -1f,
    val tpmsPressureFR: Float = -1f,
    val tpmsPressureRL: Float = -1f,
    val tpmsPressureRR: Float = -1f,
    val tpmsTempFL: Float = -100f,
    val tpmsTempFR: Float = -100f,
    val tpmsTempRL: Float = -100f,
    val tpmsTempRR: Float = -100f,
    val tpmsBattFL: Float = -1f,
    val tpmsBattFR: Float = -1f,
    val tpmsBattRL: Float = -1f,
    val tpmsBattRR: Float = -1f,
    // Closures from VCLEFT_doorStatus / VCRIGHT_doorStatus latch state: 1 while the latch is anything but closed
    // (opened, opening, ajar, closing), else 0.
    val doorOpenFL: Float = 0f,
    val doorOpenFR: Float = 0f,
    val doorOpenRL: Float = 0f,
    val doorOpenRR: Float = 0f,
    val trunkOpen: Float = 0f,
    // Powered liftgate angle in degrees from VCLEFT_liftgateStatus (mux 1); 0 when closed or when the car has no
    // powered liftgate.
    val trunkPosition: Float = 0f,
    // Frunk latch from VCFRONT_status (mux 0), same rule as the doors; it has no position.
    val frunkOpen: Float = 0f,
    val ambientLightingAvailable: Boolean = false,
    // Packed RGB (0xRRGGBB).
    val ambientLightingColor: Int = 0,
    val ambientLightingBrightness: Float = 0f,
    // Cabin, from the vehicle bus. Mirrors 1 while folded or folding, else 0 (VCLEFT/VCRIGHT_mirrorFoldState). Seat
    // heaters 0-3, the level the screen asks for (UI_vehicleControl). Seat belts 0 empty or unknown, 1 occupied but
    // unbuckled, 2 buckled (VCLEFT_switchStatus mux 0, VCRIGHT_restraintStatus).
    val mirrorFoldedL: Float = 0f,
    val mirrorFoldedR: Float = 0f,
    val seatHeatFL: Float = 0f,
    val seatHeatFR: Float = 0f,
    val seatHeatRL: Float = 0f,
    val seatHeatRC: Float = 0f,
    val seatHeatRR: Float = 0f,
    val seatBeltFL: Float = 0f,
    val seatBeltFR: Float = 0f,
    val seatBeltRL: Float = 0f,
    val seatBeltRC: Float = 0f,
    val seatBeltRR: Float = 0f,
    // Driving data for the Sport dashboard. Cell voltage min/max (V, BMS_bmbMinMax mux 1); battery coolant inlet,
    // outside and cabin temperatures (degC); cabin humidity (%); wheel torque (Nm, at the axle: DI_torque);
    // longitudinal and lateral acceleration (m/s^2, RCM_inertial2); accelerator pedal (%); charge status
    // (BMS_uiChargeStatus: 0 disconnected, 1 no power, 2 about to charge, 3 charging, 4 complete, 5 stopped);
    // charge power the battery can take (kW, 0 when not available); traffic control type.
    val cellVoltMin: Float = 0f,
    val cellVoltMax: Float = 0f,
    val coolantBatIn: Float = 0f,
    val outsideTemp: Float = 0f,
    val cabinTemp: Float = 0f,
    val cabinHumidity: Float = 0f,
    val wheelTorque: Float = 0f,
    val accelLong: Float = 0f,
    val accelLat: Float = 0f,
    val accelPedal: Float = 0f,
    val chargeStatus: Float = 0f,
    val chargeLimit: Float = 0f,
    // What the stop line belongs to (DAS_road, Autopilot's traffic control): 0 none, 2 stop sign, 3 traffic light,
    // 14 all-way stop; others are yields, crosswalks, junctions. 0 also from sources that do not report it.
    val trafficControlType: Float = 0f,
    // Battery heating power the thermal controller is aiming for (kW, VCFRONT_vehicleStatus): above 0 while the
    // battery is preconditioned, by the car (Supercharger navigation) or by the DashKit's preheat command.
    val batteryHeatPower: Float = 0f,
    // Whether the DashKit is injecting its battery preheat request (DASHKIT_status): 1 on, 0 off, -1 not reported
    // (firmware without it, or another source).
    val dashkitPreheat: Float = -1f,
    // Whether the car is in Standard: the DashKit's sport kick-down injecting it over Chill (DASHKIT_status; the
    // car's UI_pedalMap keeps saying Chill meanwhile) or the car set to Standard (UI_pedalMap). 1 Standard, 0
    // Chill, -1 neither reported.
    val dashkitKickdown: Float = -1f,
    // The car's own rated range (UI_range, 0x33A), km; 0 = not reported.
    val ratedRange: Float = 0f,
    // DC charger output (CP_dcChargeStatus, 0x29D), kW; 0 when not DC charging.
    val chargerPower: Float = 0f,
    // Low-voltage system (PCS_dcdcRailStatus, 0x2B4): battery volts and DC-DC output, kW.
    val lvVoltage: Float = 0f,
    val lvPower: Float = 0f,
    // Someone in the car (UI_userPresent, 0x3B3): 1 yes, 0 no, -1 not reported.
    val userPresent: Float = -1f,
    // Autopilot's closest car ahead (DAS_carLog): in our lane, m (0 = none), its speed relative to ours, m/s, and
    // the closest in the lane to the left and to the right, m (0 = none).
    val leadDist: Float = 0f,
    val leadRelSpeed: Float = 0f,
    val leadLeftDist: Float = 0f,
    val leadRightDist: Float = 0f,
    // Tesla Autosteer actually controlling (DAS_autopilotState ACTIVE_*), separate from adasOn, which is also true
    // for TACC / cruise alone.
    val autosteerActive: Boolean = false,
    // A comma 3X is on the DashKit link: DASHKIT_status (0x7F3) bit 2, DASHKIT_comma (see TeslaDashKitMapper).
    val commaConnected: Boolean = false,
    // The DC charge is limited by the charging station: the delivered current is at the station's own current limit
    // (CP_dcChargeLimits, 0x27D, vehicle bus). 0 otherwise, and when that message is not in the DBC or not
    // arriving.
    val chargeStationLimited: Boolean = false,
    // Multi-finger tap on the car's screen (UI_status2.UI_activeTouchPoints, 0x3DF, chassis bus): the most fingers
    // down during the last completed touch (3-5, else 0), and a counter that goes up once per completed tap, so the
    // app can tell a new tap from the same one read again.
    val gestureFingers: Int = 0,
    val gestureSeq: Int = 0,
    // The battery's own DC charge current target (BMS_chargeInfo.BMS_voltageRegCurrentTarget, 0x472), A: the pack
    // current follows it while the battery sets the rate. And the cell temperature the BMS heats the pack towards
    // for charging (BMS_thermalStatus.BMS_activeHeatCellTargetT, 0x312 page 1), degC. Both legacy Model Y vehicle
    // bus only; 0 = not reported.
    val chargeCurrentTarget: Float = 0f,
    val heatTargetT: Float = 0f,
    // Why the battery limits the DC charge current (BMS_chargeInfo.BMS_chargeCurrentLimitMode, 0x472), mapped by
    // CANLens from two full Supercharger sessions: 13 ramp after plug-in, 6 cold pack ("Battery Temperature Low"),
    // 1 warm pack at full rate, 7 taper from ~74 %, 4 the 20 A hold at 99.4-100 %, 0 not charging. -1 = not
    // reported.
    val chargeLimitMode: Float = -1f,
    // BMS_userChargeCurrentLimitMode, same frame: 2 with mode 6, 1 with mode 1, 0 after the switch to 7, 3 from ~80
    // % to the end ("Battery Almost Full"). -1 = not reported.
    val chargeUserLimitMode: Float = -1f,
    // Upstream #304 (Rive dashboards): accelerator pedal travel 0-100 % from DI_systemStatus (0x118) byte 4, raw
    // 251-255 invalid (then 0 and accelPedalAvailable 0). The fork's own accelPedal above reads the same signal
    // without the validity check; the Sport page keeps using it.
    val accelPedalPos: Float = 0f,
    val accelPedalAvailable: Boolean = false,
    // END GENERATED car_state_fields: kotlin-fields
    // Empty until fully assembled from the CAN stream by the native mapper.
    val vin: String = "",
) {
    fun toImperial(): CarState = copy(
        odometer = odometer * KM_TO_MILES,
        packTMin = if (packTMin != 0f) packTMin * 1.8f + 32f else 0f,
        packTMax = if (packTMax != 0f) packTMax * 1.8f + 32f else 0f,
        heatTargetT = if (heatTargetT != 0f) heatTargetT * 1.8f + 32f else 0f,
        acTemp = if (acTemp != 0f) acTemp * 1.8f + 32f else 0f,
        acTempRight = if (acTempRight != 0f) acTempRight * 1.8f + 32f else 0f,
        coolantBatIn = if (coolantBatIn != 0f) coolantBatIn * 1.8f + 32f else 0f,
        outsideTemp = if (outsideTemp != 0f) outsideTemp * 1.8f + 32f else 0f,
        cabinTemp = if (cabinTemp != 0f) cabinTemp * 1.8f + 32f else 0f,
        fusedSpeedLimit = if (speedLimitSignsInKm()) fusedSpeedLimit * KM_TO_MILES else fusedSpeedLimit,
    )

    companion object {
        // BEGIN GENERATED car_state_fields: kotlin-field-count
        const val FIELD_COUNT = 109
        // END GENERATED car_state_fields: kotlin-field-count
        private const val KM_TO_MILES = 0.621371f

        private val MILES_COUNTRIES = setOf("US", "GB", "MM", "LR")

        fun speedLimitSignsInKm(): Boolean =
            Locale.getDefault().country !in MILES_COUNTRIES
    }
}
