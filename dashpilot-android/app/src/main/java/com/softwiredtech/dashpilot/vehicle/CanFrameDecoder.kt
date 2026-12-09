package com.softwiredtech.dashpilot.vehicle

import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.datasource.CanPacket
import com.softwiredtech.dashpilot.jni.VehicleBridge

// Wrapper for the C++ VehicleDecoder so Kotlin data sources can decode CAN frames.
class CanFrameDecoder(
    private val bridge: VehicleBridge,
    profile: VehicleProfile
) {
    var decoderHandle: Long = bridge.nativeCreateVehicleDecoder(
        profile.dbcContents, profile.busIndices, profile.type
    )

    /** Runs one BLE packet's frames through the mapper in a single JNI call. False once destroyed. */
    @Synchronized fun decode(packet: CanPacket): Boolean {
        if (decoderHandle == 0L) return false
        bridge.nativeDecodeCanFrames(decoderHandle, packet.buses, packet.addresses, packet.lengths, packet.data)
        return true
    }

    /** Writes the current state into [out] (CarState.FIELD_COUNT values; see arrayToCarState). False once destroyed. */
    @Synchronized fun readState(out: DoubleArray): Boolean {
        if (decoderHandle == 0L) return false
        bridge.nativeReadState(decoderHandle, out)
        return true
    }

    /** The CAN ids this vehicle's mapper reads, in the DashKit CAN filter wire
     * format; empty when there is nothing to subscribe to. */
    @Synchronized fun canFilterPayload(): ByteArray {
        if (decoderHandle == 0L) return ByteArray(0)
        return bridge.nativeCanFilterPayload(decoderHandle)
    }

    /** The background subset of [canFilterPayload]: what the records and Home Assistant taps need. */
    @Synchronized fun backgroundCanFilterPayload(): ByteArray {
        if (decoderHandle == 0L) return ByteArray(0)
        return bridge.nativeBackgroundCanFilterPayload(decoderHandle)
    }

    @Synchronized fun destroy() {
        bridge.nativeDestroyVehicleDecoder(decoderHandle)
        decoderHandle = 0
    }

    companion object {
        fun arrayToCarState(values: DoubleArray): CarState {
            return CarState(
                egoSteeringAngle = values[0].toFloat(),
                egoSpeed = values[1].toFloat(),
                leftBlinker = values[2].toFloat(),
                rightBlinker = values[3].toFloat(),
                gear = values[4].toFloat(),
                adasOn = values[5] > 0,
                leftBlindSpot = values[6].toFloat(),
                rightBlindSpot = values[7].toFloat(),
                fusedSpeedLimit = values[8].toFloat(),
                stopLineDist = values[9].toFloat(),
                trafficLightColor = values[10].toFloat(),
                anyDoorOpen = values[11].toFloat(),
                buckleStatus = values[12].toFloat(),
                accSetSpeed = values[13].toFloat(),
                // Vehicle bus
                fullPackEnergy = values[14].toFloat(),
                nominalEnergyRemaining = values[15].toFloat(),
                energyBuffer = values[16].toFloat(),
                maxRegenPower = values[17].toFloat(),
                maxDischargePower = values[18].toFloat(),
                packVoltage = values[19].toFloat(),
                packCurrent = values[20].toFloat(),
                packTMin = values[21].toFloat(),
                packTMax = values[22].toFloat(),
                odometer = values[23].toFloat(),
                //Openpilot
                selfdriveActive = values[24] > 0,
                experimentalMode = values[25] > 0,
                madsActive = values[26] > 0,
                changingLane = values[27] > 0,
                acTemp = values[28].toFloat(),
                acTempRight = values[29].toFloat(),
                hvacFanLevel = values[30].toFloat(),
                hvacPowerState = values[31].toFloat(),
                hvacAcMode = values[32].toFloat(),
                hvacRecirc = values[33].toFloat(),
                hvacKeepClimateOn = values[34].toFloat(),
                powerLevel = values[35].toFloat(),
                vin = decodeVin(values, offset = 36),
                // TPMS after VIN (see CarState::TPMS_OFFSET): pressures, temperatures, sensor batteries; FL FR RL RR each.
                tpmsPressureFL = values[39].toFloat(),
                tpmsPressureFR = values[40].toFloat(),
                tpmsPressureRL = values[41].toFloat(),
                tpmsPressureRR = values[42].toFloat(),
                tpmsTempFL = values[43].toFloat(),
                tpmsTempFR = values[44].toFloat(),
                tpmsTempRL = values[45].toFloat(),
                tpmsTempRR = values[46].toFloat(),
                tpmsBattFL = values[47].toFloat(),
                tpmsBattFR = values[48].toFloat(),
                tpmsBattRL = values[49].toFloat(),
                tpmsBattRR = values[50].toFloat(),
                // Closures after TPMS (see CarState::DOOR_OFFSET): doors FL FR RL RR, trunk open, trunk angle, frunk open.
                doorOpenFL = values[51].toFloat(),
                doorOpenFR = values[52].toFloat(),
                doorOpenRL = values[53].toFloat(),
                doorOpenRR = values[54].toFloat(),
                trunkOpen = values[55].toFloat(),
                trunkPosition = values[56].toFloat(),
                frunkOpen = values[57].toFloat(),
                ambientLightingAvailable = values[58] > 0,
                ambientLightingColor = values[59].toInt(),
                ambientLightingBrightness = values[60].toFloat(),
                // Cabin after ambient lighting (see CarState::CABIN_OFFSET): mirrors, seat heaters, seat belts.
                mirrorFoldedL = values[61].toFloat(),
                mirrorFoldedR = values[62].toFloat(),
                seatHeatFL = values[63].toFloat(),
                seatHeatFR = values[64].toFloat(),
                seatHeatRL = values[65].toFloat(),
                seatHeatRC = values[66].toFloat(),
                seatHeatRR = values[67].toFloat(),
                seatBeltFL = values[68].toFloat(),
                seatBeltFR = values[69].toFloat(),
                seatBeltRL = values[70].toFloat(),
                seatBeltRC = values[71].toFloat(),
                seatBeltRR = values[72].toFloat(),
                // Driving data after the cabin (CarState::DRIVE_OFFSET).
                cellVoltMin = values[73].toFloat(),
                cellVoltMax = values[74].toFloat(),
                coolantBatIn = values[75].toFloat(),
                outsideTemp = values[76].toFloat(),
                cabinTemp = values[77].toFloat(),
                cabinHumidity = values[78].toFloat(),
                wheelTorque = values[79].toFloat(),
                accelLong = values[80].toFloat(),
                accelLat = values[81].toFloat(),
                accelPedal = values[82].toFloat(),
                chargeStatus = values[83].toFloat(),
                chargeLimit = values[84].toFloat(),
                trafficControlType = values[85].toFloat(),
                batteryHeatPower = values[86].toFloat(),
                dashkitPreheat = values[87].toFloat(),
                dashkitKickdown = values[88].toFloat(),
                ratedRange = values[89].toFloat(),
                chargerPower = values[90].toFloat(),
                lvVoltage = values[91].toFloat(),
                lvPower = values[92].toFloat(),
                userPresent = values[93].toFloat(),
                leadDist = values[94].toFloat(),
                leadRelSpeed = values[95].toFloat(),
                leadLeftDist = values[96].toFloat(),
                leadRightDist = values[97].toFloat(),
                autosteerActive = values[98] > 0,
                commaConnected = values[99] > 0,
                chargeStationLimited = values[100] > 0,
                gestureFingers = values[101].toInt(),
                gestureSeq = values[102].toInt(),
                chargeCurrentTarget = values[103].toFloat(),
                heatTargetT = values[104].toFloat(),
                chargeLimitMode = values[105].toFloat()
            )
        }

        // VIN chars arrive bit-cast into doubles, 8 ASCII bytes per double,
        // little-endian; see CarState::toArray in bridge/car/car_state.h.
        private fun decodeVin(values: DoubleArray, offset: Int): String {
            val bytes = ByteArray(VIN_DOUBLE_COUNT * 8)
            for (chunk in 0 until VIN_DOUBLE_COUNT) {
                val bits = values[offset + chunk].toRawBits()
                for (b in 0 until 8) {
                    bytes[chunk * 8 + b] = (bits ushr (8 * b)).toByte()
                }
            }
            val length = bytes.indexOf(0).let { if (it < 0) bytes.size else it }
            return String(bytes, 0, length, Charsets.US_ASCII)
        }

        private const val VIN_DOUBLE_COUNT = 3
    }
}
