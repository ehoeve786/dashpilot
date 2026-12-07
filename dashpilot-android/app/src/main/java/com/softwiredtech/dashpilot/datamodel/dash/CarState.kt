package com.softwiredtech.dashpilot.datamodel.dash

import java.util.Locale

data class CarState(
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
    val acTemp: Float = 0f,
    val acTempRight: Float = 0f,
    val hvacFanLevel: Float = 0f,
    val hvacPowerState: Float = 0f,
    val hvacAcMode: Float = 0f,
    val hvacRecirc: Float = 0f,
    val hvacKeepClimateOn: Float = 0f,
    val powerLevel: Float = 0f,
    // Openpilot
    val selfdriveActive: Boolean = false,
    val experimentalMode: Boolean = false,
    val commaConnected: Boolean = false,
    val madsActive: Boolean = false,

    val changingLane: Boolean = false,

    // TPMS: pressure (bar, -1 = none), temperature (degC, -100 = none) and sensor battery (V, -1 = none) per wheel.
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

    // Closures: 1 while the door/trunk latch is not closed, else 0. Trunk angle
    // in degrees from the powered liftgate (0 when closed or not powered).
    val doorOpenFL: Float = 0f,
    val doorOpenFR: Float = 0f,
    val doorOpenRL: Float = 0f,
    val doorOpenRR: Float = 0f,
    val trunkOpen: Float = 0f,
    val trunkPosition: Float = 0f,
    val frunkOpen: Float = 0f,

    // Cabin: mirrors 1 while folded, seat heaters 0-3, seat belts 0 empty, 1 occupied
    // but unbuckled, 2 buckled.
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

    // Driving data (see bridge/car/car_state.h): cell voltages V, temperatures, humidity %, wheel torque Nm,
    // acceleration m/s^2, pedal %, charge status 0-5 and the charge power the battery can take, kW.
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
    // 0 none / unknown, 2 stop sign, 3 traffic light, 14 all-way stop (see bridge/car/car_state.h).
    val trafficControlType: Float = 0f,
    // kW the car is putting into heating the battery (preconditioning); 0 when it is not.
    val batteryHeatPower: Float = 0f,
    // DashKit preheat injection: 1 on, 0 off, -1 not reported.
    val dashkitPreheat: Float = -1f,
    // DashKit sport kick-down injecting Standard: 1 Standard, 0 not, -1 not reported.
    val dashkitKickdown: Float = -1f,
    // The car's own rated range, km; 0 = not reported.
    val ratedRange: Float = 0f,
    // DC charger output, kW (0 = not DC charging); low-voltage battery volts and DC-DC output kW.
    val chargerPower: Float = 0f,
    // The DC charge is limited by the station (delivered current at its current limit); legacy Model Y only.
    val chargeStationLimited: Boolean = false,
    // The battery's DC charge current target (A) and the temperature it heats the pack to for charging (degC);
    // legacy Model Y only, 0 = not reported. Behind "Limited by" Battery / Cold battery on the Sport page.
    val chargeCurrentTarget: Float = 0f,
    val heatTargetT: Float = 0f,
    // Why the battery limits the DC charge current: 6 = cold battery; -1 = not reported (legacy Model Y only).
    val chargeLimitMode: Float = -1f,
    // Last multi-finger tap on the car's screen: its finger count (3-5, 0 = none yet) and a counter that goes up
    // once per tap. Only a change of gestureSeq is a new tap.
    val gestureFingers: Int = 0,
    val gestureSeq: Int = 0,
    val lvVoltage: Float = 0f,
    val lvPower: Float = 0f,
    // Someone in the car: 1 yes, 0 no, -1 not reported.
    val userPresent: Float = -1f,
    // Autopilot's closest car ahead: in our lane in m (0 = none) and its relative speed in m/s; next lanes in m.
    val leadDist: Float = 0f,
    val leadRelSpeed: Float = 0f,
    val leadLeftDist: Float = 0f,
    val leadRightDist: Float = 0f,
    // Tesla Autosteer controlling (ACTIVE_*), distinct from adasOn which is also TACC.
    val autosteerActive: Boolean = false,

    // Empty until fully assembled from the CAN stream by the native mapper.
    val vin: String = "",
    val ambientLightingAvailable: Boolean = false,
    val ambientLightingColor: Int = 0, // Packed RGB (0xRRGGBB).
    val ambientLightingBrightness: Float = 0f,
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
        const val FIELD_COUNT = 106
        private const val KM_TO_MILES = 0.621371f

        private val MILES_COUNTRIES = setOf("US", "GB", "MM", "LR")

        fun speedLimitSignsInKm(): Boolean =
            Locale.getDefault().country !in MILES_COUNTRIES
    }
}
