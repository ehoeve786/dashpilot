#include <jni.h>
#include <android/log.h>
#include <string>
#include <vector>
#include "common/vehicle_decoder.h"

#define BRIDGE_LOG(fmt, ...) __android_log_print(ANDROID_LOG_INFO, "Bridge", fmt, ##__VA_ARGS__)

extern "C" {

// === VehicleDecoder ===
JNIEXPORT jlong JNICALL
Java_com_softwiredtech_dashpilot_jni_VehicleBridge_nativeCreateVehicleDecoder(
        JNIEnv* env, jobject thiz,
        jobjectArray dbcContents,
        jintArray busIndices,
        jstring vehicleType) {

    int dbcCount = env->GetArrayLength(dbcContents);
    std::vector<std::string> dbcVec;
    std::vector<int> busVec;

    jint* busArr = env->GetIntArrayElements(busIndices, nullptr);
    for (int i = 0; i < dbcCount; i++) {
        auto jstr = (jstring) env->GetObjectArrayElement(dbcContents, i);
        const char* str = env->GetStringUTFChars(jstr, nullptr);
        dbcVec.emplace_back(str);
        env->ReleaseStringUTFChars(jstr, str);
        busVec.push_back(busArr[i]);
    }
    env->ReleaseIntArrayElements(busIndices, busArr, 0);

    const char* typeStr = env->GetStringUTFChars(vehicleType, nullptr);
    std::string type(typeStr);
    env->ReleaseStringUTFChars(vehicleType, typeStr);

    auto* decoder = new VehicleDecoder(dbcVec, busVec, type);
    BRIDGE_LOG("VehicleDecoder created: type=%s, %d buses", type.c_str(), dbcCount);
    return reinterpret_cast<jlong>(decoder);
}

JNIEXPORT void JNICALL
Java_com_softwiredtech_dashpilot_jni_VehicleBridge_nativeDecodeCanFrames(
        JNIEnv* env, jobject thiz,
        jlong decoderHandle,
        jintArray buses,
        jintArray addresses,
        jintArray lengths,
        jbyteArray data) {

    auto* decoder = reinterpret_cast<VehicleDecoder*>(decoderHandle);
    jsize count = env->GetArrayLength(buses);
    std::vector<jint> bus(count), address(count), length(count);
    env->GetIntArrayRegion(buses, 0, count, bus.data());
    env->GetIntArrayRegion(addresses, 0, count, address.data());
    env->GetIntArrayRegion(lengths, 0, count, length.data());
    jsize dataLen = env->GetArrayLength(data);
    jbyte* dataBytes = env->GetByteArrayElements(data, nullptr);

    // One BLE packet carries several frames; the mapper runs once for them
    // (see VehicleDecoder::addPacketFrame).
    jsize offset = 0;
    for (jsize i = 0; i < count; i++) {
        if (length[i] < 0 || length[i] > dataLen - offset) break;
        decoder->addPacketFrame(bus[i], static_cast<uint32_t>(address[i]),
                                reinterpret_cast<const uint8_t*>(dataBytes + offset), length[i]);
        offset += length[i];
    }
    decoder->finishPacket();

    env->ReleaseByteArrayElements(data, dataBytes, JNI_ABORT);  // read-only: no copy back
}

// Writes the current CarState into `out` (CarState::FIELD_COUNT values): only when a state is shown, not per packet.
JNIEXPORT void JNICALL
Java_com_softwiredtech_dashpilot_jni_VehicleBridge_nativeReadState(
        JNIEnv* env, jobject thiz,
        jlong decoderHandle,
        jdoubleArray out) {
    if (decoderHandle == 0 || env->GetArrayLength(out) < static_cast<jsize>(CarState::FIELD_COUNT)) return;
    double values[CarState::FIELD_COUNT];
    reinterpret_cast<VehicleDecoder*>(decoderHandle)->state().toArray(values);
    env->SetDoubleArrayRegion(out, 0, CarState::FIELD_COUNT, values);
}

static jbyteArray toByteArray(JNIEnv* env, const std::vector<uint8_t>& bytes) {
    jbyteArray result = env->NewByteArray(static_cast<jsize>(bytes.size()));
    if (result != nullptr && !bytes.empty()) {
        env->SetByteArrayRegion(result, 0, static_cast<jsize>(bytes.size()), reinterpret_cast<const jbyte*>(bytes.data()));
    }
    return result;
}

// DashKit CAN filter payload for this decoder's vehicle (the ids its mapper
// reads); empty if there is nothing to subscribe to.
JNIEXPORT jbyteArray JNICALL
Java_com_softwiredtech_dashpilot_jni_VehicleBridge_nativeCanFilterPayload(
        JNIEnv* env, jobject thiz,
        jlong decoderHandle) {
    if (decoderHandle == 0) return toByteArray(env, {});
    return toByteArray(env, reinterpret_cast<VehicleDecoder*>(decoderHandle)->canFilterPayload());
}

JNIEXPORT jbyteArray JNICALL
Java_com_softwiredtech_dashpilot_jni_VehicleBridge_nativeBackgroundCanFilterPayload(
        JNIEnv* env, jobject thiz,
        jlong decoderHandle) {
    if (decoderHandle == 0) return toByteArray(env, {});
    return toByteArray(env, reinterpret_cast<VehicleDecoder*>(decoderHandle)->backgroundCanFilterPayload());
}

JNIEXPORT void JNICALL
Java_com_softwiredtech_dashpilot_jni_VehicleBridge_nativeDestroyVehicleDecoder(
        JNIEnv* env, jobject thiz,
        jlong decoderHandle) {
    if (decoderHandle == 0) return;
    delete reinterpret_cast<VehicleDecoder*>(decoderHandle);
}

}
