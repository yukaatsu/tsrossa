#include <jni.h>

#include "AudioEngineState.h"

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setPeqEnabled(JNIEnv *env, jobject thiz, jboolean enabled) {
    const bool enableBool = (enabled == JNI_TRUE);
    const bool wasEnabled = g_audioState.peqState.enabled.load(std::memory_order_relaxed);
    if (enableBool) {
        uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
        if (sr > 0) {
            g_audioState.peqState.updateCoefficients(sr);
        }
        if (!wasEnabled) {
            g_audioState.peqState.requestStateReset();
        }
    }
    g_audioState.peqState.enabled.store(enableBool, std::memory_order_release);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isPeqEnabled(JNIEnv *env, jobject thiz) {
    return g_audioState.peqState.enabled.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setPeqPreampDb(JNIEnv *env, jobject thiz, jfloat preampDb) {
    g_audioState.peqState.preampDb.store(preampDb, std::memory_order_release);
    uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
    if (sr > 0) {
        g_audioState.peqState.updateCoefficients(sr);
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setPeqBand(
    JNIEnv *env, jobject thiz,
    jint bandIndex, jfloat freqHz, jfloat gainDb, jfloat q, jint filterType, jboolean enabled) {
    uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
    g_audioState.peqState.setSingleBand(
        static_cast<int>(bandIndex),
        freqHz,
        gainDb,
        q,
        static_cast<int>(filterType),
        enabled == JNI_TRUE,
        sr
    );
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setPeqAllBands(
    JNIEnv *env, jobject thiz,
    jfloatArray freqs, jfloatArray gains, jfloatArray qs, jintArray filterTypes) {
    if (!freqs || !gains || !qs || !filterTypes) return;
    jsize len = env->GetArrayLength(freqs);
    if (len > kNumPeqBands) len = kNumPeqBands;

    jfloat *fBuf = env->GetFloatArrayElements(freqs, nullptr);
    jfloat *gBuf = env->GetFloatArrayElements(gains, nullptr);
    jfloat *qBuf = env->GetFloatArrayElements(qs, nullptr);
    jint *tBuf = env->GetIntArrayElements(filterTypes, nullptr);

    uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
    g_audioState.peqState.setAllBands(fBuf, gBuf, qBuf, tBuf, len, sr);

    env->ReleaseFloatArrayElements(freqs, fBuf, JNI_ABORT);
    env->ReleaseFloatArrayElements(gains, gBuf, JNI_ABORT);
    env->ReleaseFloatArrayElements(qs, qBuf, JNI_ABORT);
    env->ReleaseIntArrayElements(filterTypes, tBuf, JNI_ABORT);
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setPeqFullConfig(
    JNIEnv *env, jobject thiz,
    jboolean enabled, jfloat preampDb,
    jfloatArray freqs, jfloatArray gains, jfloatArray qs, jintArray filterTypes) {
    if (!freqs || !gains || !qs || !filterTypes) return;
    jsize len = env->GetArrayLength(freqs);
    if (len > kNumPeqBands) len = kNumPeqBands;

    jfloat *fBuf = env->GetFloatArrayElements(freqs, nullptr);
    jfloat *gBuf = env->GetFloatArrayElements(gains, nullptr);
    jfloat *qBuf = env->GetFloatArrayElements(qs, nullptr);
    jint *tBuf = env->GetIntArrayElements(filterTypes, nullptr);

    uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
    g_audioState.peqState.setFullConfig(
        enabled == JNI_TRUE,
        preampDb,
        fBuf,
        gBuf,
        qBuf,
        tBuf,
        len,
        sr
    );

    env->ReleaseFloatArrayElements(freqs, fBuf, JNI_ABORT);
    env->ReleaseFloatArrayElements(gains, gBuf, JNI_ABORT);
    env->ReleaseFloatArrayElements(qs, qBuf, JNI_ABORT);
    env->ReleaseIntArrayElements(filterTypes, tBuf, JNI_ABORT);
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_resetPeqState(JNIEnv *env, jobject thiz) {
    g_audioState.peqState.requestStateReset();
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setCompressorFullConfig(
    JNIEnv *env, jobject thiz,
    jboolean enabled,
    jfloat downThresholdDb,
    jfloat downRatio,
    jfloat upThresholdDb,
    jfloat upRatio,
    jfloat maxUpwardBoostDb,
    jfloat floorThresholdDb,
    jfloat kneeDb,
    jfloat attackMs,
    jfloat releaseMs,
    jfloat makeupGainDb,
    jfloat sidechainHpfHz,
    jboolean useRmsDetector
) {
    uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
    g_audioState.compressorState.setFullConfig(
        enabled == JNI_TRUE,
        downThresholdDb,
        downRatio,
        upThresholdDb,
        upRatio,
        maxUpwardBoostDb,
        floorThresholdDb,
        kneeDb,
        attackMs,
        releaseMs,
        makeupGainDb,
        sidechainHpfHz,
        useRmsDetector == JNI_TRUE,
        sr
    );
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_isCompressorEnabled(JNIEnv *env, jobject thiz) {
    return g_audioState.compressorState.enabled.load(std::memory_order_relaxed) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_resetCompressorState(JNIEnv *env, jobject thiz) {
    g_audioState.compressorState.requestStateReset();
    g_audioState.lastCompressorGainDb.store(0.0f, std::memory_order_relaxed);
}

extern "C" JNIEXPORT jfloat JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getCompressorGainDb(JNIEnv *env, jobject thiz) {
    return static_cast<jfloat>(g_audioState.lastCompressorGainDb.load(std::memory_order_relaxed));
}
