#include <jni.h>

#include "bridge_engine.h"

using ds4x::BridgeEngine;

namespace {

jboolean nativeStart(JNIEnv*, jclass) { return BridgeEngine::instance().start() ? JNI_TRUE : JNI_FALSE; }

void nativeStop(JNIEnv*, jclass) { BridgeEngine::instance().stop(); }

jboolean nativeIsRunning(JNIEnv*, jclass) {
    return BridgeEngine::instance().isRunning() ? JNI_TRUE : JNI_FALSE;
}

void nativeSetConfig(JNIEnv*, jclass, jfloat dzLeft, jfloat dzRight, jint flags, jint profile) {
    BridgeEngine::instance().setConfig(dzLeft, dzRight, static_cast<uint32_t>(flags), profile);
}

// Preenche out[0..8] = LX, LY, RX, RY, LT, RT, hatX, hatY, buttons. Retorna true se a ponte está Running.
jboolean nativeReadState(JNIEnv* env, jclass, jintArray out) {
    if (out == nullptr || env->GetArrayLength(out) < 9) return JNI_FALSE;
    int32_t tmp[9];
    const bool running = BridgeEngine::instance().readState(tmp);
    env->SetIntArrayRegion(out, 0, 9, reinterpret_cast<const jint*>(tmp));
    return running ? JNI_TRUE : JNI_FALSE;
}

jstring nativeGetStatus(JNIEnv* env, jclass) {
    return env->NewStringUTF(BridgeEngine::instance().statusJson().c_str());
}

jstring nativeProbe(JNIEnv* env, jclass) {
    return env->NewStringUTF(BridgeEngine::instance().probeJson().c_str());
}

const JNINativeMethod kMethods[] = {
    {"nativeStart", "()Z", reinterpret_cast<void*>(nativeStart)},
    {"nativeStop", "()V", reinterpret_cast<void*>(nativeStop)},
    {"nativeIsRunning", "()Z", reinterpret_cast<void*>(nativeIsRunning)},
    {"nativeSetConfig", "(FFII)V", reinterpret_cast<void*>(nativeSetConfig)},
    {"nativeReadState", "([I)Z", reinterpret_cast<void*>(nativeReadState)},
    {"nativeGetStatus", "()Ljava/lang/String;", reinterpret_cast<void*>(nativeGetStatus)},
    {"nativeProbe", "()Ljava/lang/String;", reinterpret_cast<void*>(nativeProbe)},
};

}  // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void*) {
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
    jclass cls = env->FindClass("com/ds4xbox/bridge/nativebridge/NativeBridge");
    if (cls == nullptr) return JNI_ERR;
    if (env->RegisterNatives(cls, kMethods, sizeof(kMethods) / sizeof(kMethods[0])) != JNI_OK) return JNI_ERR;
    return JNI_VERSION_1_6;
}
