package com.softwiredtech.dashpilot.jni

class VehicleBridge {
    init {
        System.loadLibrary("bridge")
    }

    // VehicleDecoder
    external fun nativeCreateVehicleDecoder(dbcContents: Array<String>, busIndices: IntArray, vehicleType: String): Long
    // Feeds frames i = 0..n-1 (data[i] is the next lengths[i] bytes of `data`), mapping once for the packet.
    external fun nativeDecodeCanFrames(
        decoderHandle: Long, buses: IntArray, addresses: IntArray, lengths: IntArray, data: ByteArray
    )
    // Writes the current CarState values (CarState.FIELD_COUNT) into `out`.
    external fun nativeReadState(decoderHandle: Long, out: DoubleArray)
    external fun nativeDestroyVehicleDecoder(decoderHandle: Long)
    // DashKit CAN filter payload: the (bus, id) list this decoder's mapper reads.
    external fun nativeCanFilterPayload(decoderHandle: Long): ByteArray

    // The background subset of nativeCanFilterPayload (see isBackgroundMessage in can_subscriptions.h).
    external fun nativeBackgroundCanFilterPayload(decoderHandle: Long): ByteArray
}
