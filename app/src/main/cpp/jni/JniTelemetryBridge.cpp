#include <jni.h>
#include <algorithm>
#include <cmath>
#include <string>

#include "AudioCommon.h"
#include "AudioEngineState.h"
#include "UsbDacController.h"
#include "AudioStreamer.h"
#include "StereoLinkedPeakLimiter.h"

extern "C" JNIEXPORT jint JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getSampleRate(JNIEnv *env, jobject thiz) {
    return g_audioState.sampleRate.load();
}

extern "C" JNIEXPORT jint JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getNegotiatedBitDepth(JNIEnv *env, jobject thiz) {
    return g_audioState.subframeSize.load() * 8;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getUacVersion(JNIEnv *env, jobject thiz) {
    return g_audioState.uacVersion.load();
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getClaimedInterfaces(JNIEnv *env, jobject thiz) {
    std::string interfaces;
    {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        for (size_t i = 0; i < g_audioState.claimedInterfaces.size(); ++i) {
            interfaces += std::to_string(g_audioState.claimedInterfaces[i]);
            if (i < g_audioState.claimedInterfaces.size() - 1) interfaces += ", ";
        }
    }
    return env->NewStringUTF(interfaces.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getSourceBitDepth(JNIEnv *env, jobject thiz) {
    return g_audioState.sourceBitDepth.load();
}

extern "C" JNIEXPORT jint JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getRecentErrorCount(JNIEnv *env, jobject thiz) {
    return g_audioState.consecutiveErrors.load();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isDacConnected(JNIEnv *env, jobject thiz) {
    return g_audioState.usbHandle != nullptr ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isPlaying(JNIEnv *env, jobject thiz) {
    return g_audioState.isPlaying.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isFinished(JNIEnv *env, jobject thiz) {
    return g_audioState.isFinished.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isHardwareVolumeSupported(JNIEnv *env, jobject thiz) {
    return g_audioState.isHardwareVolumeSupported.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isHardwareVolumeEnabled(JNIEnv *env, jobject thiz) {
    return is_hardware_volume_enabled() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isHardwareVolumeActive(JNIEnv *env, jobject thiz) {
    return g_audioState.isHardwareVolumeActive.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isDeviceWedged(JNIEnv *env, jobject thiz) {
    return g_audioState.deviceWedged.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isSampleRateUnverified(JNIEnv *env, jobject thiz) {
    return g_audioState.sampleRateUnverified.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isHardwareVolumeLockedBySystem(JNIEnv *env, jobject thiz) {
    std::lock_guard<std::mutex> lock(g_stateMutex);
    bool acInterfaceClaimed = std::find(g_audioState.claimedInterfaces.begin(),
                                        g_audioState.claimedInterfaces.end(),
                                        g_audioState.acInterfaceNum.load()) !=
                              g_audioState.claimedInterfaces.end();
    return (g_audioState.featureUnitId != -1 && !acInterfaceClaimed) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isForceSoftwareVolume(JNIEnv *env, jobject thiz) {
    return g_audioState.isForceSoftwareVolume.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getSupportedBitDepths(JNIEnv *env, jobject thiz) {
    std::lock_guard<std::mutex> lock(g_stateMutex);
    std::string result;
    for (size_t i = 0; i < g_audioState.supportedBitDepths.size(); i++) {
        if (i > 0) result += " / ";
        result += std::to_string(g_audioState.supportedBitDepths[i]);
    }
    return env->NewStringUTF(result.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getSupportedSampleRates(JNIEnv *env, jobject thiz) {
    std::lock_guard<std::mutex> lock(g_stateMutex);
    std::string result;
    for (size_t i = 0; i < g_audioState.supportedSampleRates.size(); i++) {
        if (i > 0) result += ",";
        result += std::to_string(g_audioState.supportedSampleRates[i]);
    }
    return env->NewStringUTF(result.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getRefusedTrackHistory(JNIEnv *env, jobject thiz) {
    std::lock_guard<std::mutex> lock(g_audioState.refusedHistoryMutex);
    std::string json = "[";
    for (size_t i = 0; i < g_audioState.refusedTrackHistory.size(); i++) {
        const auto &entry = g_audioState.refusedTrackHistory[i];
        if (i > 0) json += ",";
        json += "{\"file\":\"" + json_escape(entry.filename) + "\",";
        json += "\"bits\":" + std::to_string(entry.bitDepth) + ",";
        json += "\"rate\":" + std::to_string(entry.sampleRate) + ",";
        json += "\"reason\":\"" + json_escape(entry.reason) + "\"}";
    }
    json += "]";
    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getDacInfo(JNIEnv *env, jobject thiz) {
    std::lock_guard<std::mutex> lock(g_stateMutex);
    if (g_audioState.usbHandle == nullptr) {
        return env->NewStringUTF("{}");
    }

    std::string json = "{";
    json += "\"productName\":\"" + json_escape(g_audioState.dacProductName) + "\",";
    json += "\"manufacturerName\":\"" + json_escape(g_audioState.dacManufacturerName) + "\",";
    json += "\"vid\":" + std::to_string(g_audioState.dacVid.load()) + ",";
    json += "\"pid\":" + std::to_string(g_audioState.dacPid.load()) + ",";
    json += "\"isHardwareVolumeActive\":" + std::string(g_audioState.isHardwareVolumeActive.load() ? "true" : "false") + ",";
    json += "\"isHardwareVolumeSupported\":" + std::string(g_audioState.isHardwareVolumeSupported.load() ? "true" : "false") + ",";
    json += "\"isHardwareVolumeEnabled\":" + std::string(g_audioState.preferHardwareVolume.load() ? "true" : "false") + ",";
    json += "\"isForceSoftwareVolume\":" + std::string(g_audioState.isForceSoftwareVolume.load() ? "true" : "false") + ",";
    json += "\"minVolumeDb\":" + std::to_string(g_audioState.minVolumeDb.load()) + ",";
    json += "\"maxVolumeDb\":" + std::to_string(g_audioState.maxVolumeDb.load()) + ",";
    json += "\"uacVersion\":" + std::to_string(g_audioState.uacVersion.load());
    json += "}";

    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getLastUsbDiagnostic(JNIEnv *env, jobject thiz) {
    std::lock_guard<std::mutex> lock(g_usbDiagMutex);
    return env->NewStringUTF(g_lastUsbDiagnostic.c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isWarmingUp(JNIEnv *env, jobject thiz) {
    return is_warming_up_internal() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isBitPerfectIntegerPassActive(JNIEnv *env, jobject thiz) {
    return g_audioState.bitPerfectDirectPassActive.load() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getTimingTelemetry(JNIEnv *env, jobject thiz) {
    std::string json = "{";
    json += "\"interfaceSettleUs\":" + std::to_string(g_audioState.lastInterfaceSettleUs.load()) + ",";
    json += "\"pllRelockUs\":" + std::to_string(g_audioState.lastPllRelockUs.load()) + ",";
    json += "\"antiPopPaddingUs\":" + std::to_string(g_audioState.lastAntiPopPaddingUs.load()) + ",";
    json += "\"maxIsoJitterNs\":" + std::to_string(g_audioState.maxIsoJitterNs.load());
    json += "}";
    return env->NewStringUTF(json.c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_readLiveSignalPathSnapshot(
    JNIEnv *env, jobject thiz, jfloatArray outFloats, jintArray outInts) {
    if (!outFloats || !outInts) return JNI_FALSE;
    if (env->GetArrayLength(outFloats) < 7 || env->GetArrayLength(outInts) < 6) {
        return JNI_FALSE;
    }

    const bool bitPerfect = g_audioState.bitPerfectDirectPassActive.load(std::memory_order_relaxed);
    const bool hwActive = g_audioState.isHardwareVolumeActive.load(std::memory_order_acquire);
    const bool peqEff = g_audioState.lastPeqEffective.load(std::memory_order_relaxed);
    const bool compEff = g_audioState.lastCompEffective.load(std::memory_order_relaxed);
    const bool hasNext = g_audioState.hasNextTrack.load(std::memory_order_relaxed);
    const bool isAsync = g_audioState.isAsync.load(std::memory_order_relaxed);
    const bool mlockOk = g_audioState.isMlockActive.load(std::memory_order_relaxed);
    const bool rtFifoOk = g_audioState.isRtSchedFifoActive.load(std::memory_order_relaxed);
    const bool isFloatPcm = g_audioState.sourceIsFloatPcm.load(std::memory_order_relaxed);

    const float appliedHwDb = hwActive ? g_audioState.appliedHardwareDb.load(std::memory_order_relaxed) : 0.0f;
    const float curVol = g_audioState.currentVolume.load();
    const float dspGainDb = (curVol >= 0.9999f)
        ? 0.0f
        : (curVol <= 0.00001f ? -128.0f : 20.0f * std::log10(curVol));
    const float compGainDb = g_audioState.lastCompressorGainDb.load(std::memory_order_relaxed);
    const float limiterGrDb = g_audioState.lastLimiterGainReductionDb.load(std::memory_order_relaxed);
    const float resVolDb = static_cast<float>(g_audioState.resVolumeDb.load(std::memory_order_relaxed)) / 256.0f;
    const float maxVolDb = static_cast<float>(g_audioState.maxVolumeDb.load(std::memory_order_relaxed)) / 256.0f;

    const int activeTransfers = g_audioState.activeIsoTransfers.load(std::memory_order_relaxed);
    const int activePkts = g_audioState.activeIsoPacketsPerTransfer.load(std::memory_order_relaxed);
    const int fps = g_audioState.usb_frames_per_sec.load(std::memory_order_relaxed);
    const uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);

    float latencyMs = 0.0f;
    if (activeTransfers > 0 && activePkts > 0 && fps > 0) {
        latencyMs = (static_cast<float>(activeTransfers * activePkts) * 1000.0f) / static_cast<float>(fps);
        if ((peqEff || compEff) && sr > 0U) {
            const int la = StereoLinkedPeakLimiter::computeLimiterLookaheadFrames(sr);
            latencyMs += (static_cast<float>(la) * 1000.0f) / static_cast<float>(sr);
        }
    }

    jfloat fBuf[7] = {
        appliedHwDb, dspGainDb, compGainDb, limiterGrDb, resVolDb, maxVolDb, latencyMs
    };
    jint flags = 0;
    if (bitPerfect) flags |= (1 << 0);
    if (hwActive)   flags |= (1 << 1);
    if (peqEff)     flags |= (1 << 2);
    if (compEff)    flags |= (1 << 3);
    if (hasNext)    flags |= (1 << 4);
    if (isAsync)    flags |= (1 << 5);
    if (mlockOk)    flags |= (1 << 6);
    if (rtFifoOk)   flags |= (1 << 7);
    if (isFloatPcm) flags |= (1 << 8);

    jint iBuf[6] = {
        flags,
        g_audioState.negotiatedBitResolution.load(std::memory_order_relaxed),
        static_cast<jint>(g_audioState.channels.load(std::memory_order_relaxed)),
        activeTransfers,
        activePkts,
        fps
    };

    env->SetFloatArrayRegion(outFloats, 0, 7, fBuf);
    env->SetIntArrayRegion(outInts, 0, 6, iBuf);
    return JNI_TRUE;
}
