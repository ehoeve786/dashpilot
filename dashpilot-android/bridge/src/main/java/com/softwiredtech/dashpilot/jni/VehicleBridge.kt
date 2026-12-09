package com.softwiredtech.dashpilot.jni

class VehicleBridge {
    init {
        System.loadLibrary("bridge")
    }

    // VehicleDecoder
    external fun nativeCreateVehicleDecoder(dbcContents: Array<String>, busIndices: IntArray, vehicleType: String): Long
    // One DashKit BLE notification as received (both wire formats, parsed in C++): decodes the frames the mapper
    // reads and maps once. True if any frame was decoded.
    external fun nativeDecodeBlePacket(decoderHandle: Long, payload: ByteArray): Boolean
    // Writes the current CarState values (CarState.FIELD_COUNT) into `out`.
    external fun nativeReadState(decoderHandle: Long, out: DoubleArray)
    external fun nativeDestroyVehicleDecoder(decoderHandle: Long)
    // DashKit CAN filter payload: the (bus, id) list this decoder's mapper reads.
    external fun nativeCanFilterPayload(decoderHandle: Long): ByteArray

    // The background subset of nativeCanFilterPayload (see isBackgroundMessage in can_subscriptions.h).
    external fun nativeBackgroundCanFilterPayload(decoderHandle: Long): ByteArray
}
