#include <jni.h>
#include <algorithm>
#include <string>

#include "AudioCommon.h"
#include "AudioEngineState.h"
#include "AudioDecoder.h"
#include "UsbDacController.h"
#include "AudioStreamer.h"

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    g_jvm = vm;
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_initUsbDac(JNIEnv *env, jobject thiz, jint fd) {
    ApiMutexLock lock(__func__);
    return init_usb_dac_internal(fd) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_closeUsbDac(JNIEnv *env, jobject thiz) {
    ApiMutexLock lock(__func__);
    close_usb_dac_internal();
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_closeUsbDacForFd(JNIEnv *env, jobject thiz, jint expectedFd) {
    ApiMutexLock lock(__func__);
    close_usb_dac_if_fd_matches_internal(static_cast<int>(expectedFd));
}

extern "C" JNIEXPORT jint JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_playAudio(JNIEnv *env, jobject thiz, jstring filePath) {
    ApiMutexLock lock(__func__);
    const char *path = env->GetStringUTFChars(filePath, 0);
    std::string savedPath = path;
    env->ReleaseStringUTFChars(filePath, path);

    return play_audio_internal(savedPath, thiz, env);
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_pauseAudio(JNIEnv *env, jobject thiz) {
    pause_audio_internal();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_resumeAudio(JNIEnv *env, jobject thiz) {
    ApiMutexLock lock(__func__);
    return resume_audio_internal() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_stopAudio(JNIEnv *env, jobject thiz) {
    ApiMutexLock lock(__func__);
    stop_audio_internal();
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setSoftwareVolume(JNIEnv *env, jobject thiz, jfloat vol) {
    const float clampedVol = std::max(0.0f, std::min(1.0f, static_cast<float>(vol)));
    g_audioState.rawLinearVolume.store(clampedVol, std::memory_order_release);

    if (g_audioState.preferHardwareVolume.load(std::memory_order_acquire) &&
        g_audioState.isHardwareVolumeSupported.load(std::memory_order_acquire)) {
        set_volume(clampedVol);
    }
}

extern "C" JNIEXPORT jdouble JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_getPosition(JNIEnv *env, jobject thiz) {
    return get_position_internal();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_seekTo(JNIEnv *env, jobject thiz, jdouble targetSeconds) {
    return seek_to_internal(targetSeconds) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_cleanGarbage(JNIEnv *env, jobject thiz) {
    clean_garbage_internal();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_clearNextTrack(JNIEnv *env, jobject thiz) {
    return clear_next_track_internal() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_prepareNextTrack(JNIEnv *env, jobject thiz, jstring filePath) {
    const char *path = env->GetStringUTFChars(filePath, 0);
    std::string savedPath = path;
    env->ReleaseStringUTFChars(filePath, path);

    return prepare_next_track_internal(savedPath) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setHardwareVolumeEnabled(JNIEnv *env, jobject thiz, jboolean enabled) {
    ApiMutexLock lock(__func__);
    set_hardware_volume_enabled(enabled == JNI_TRUE);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_triggerWarmup(JNIEnv *env, jobject thiz, jint durationMs) {
    ApiMutexLock lock(__func__);
    return trigger_warmup_internal(durationMs) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_cancelWarmup(JNIEnv *env, jobject thiz) {
    ApiMutexLock lock(__func__);
    return cancel_warmup_internal() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_yuka_musicplayer_audio_AudioEngine_setUsbBufferProfile(JNIEnv *env, jobject thiz, jint transfers, jint packets) {
    if (transfers >= 4 && transfers <= 64) {
        g_audioState.isoTransfersCount.store(transfers);
    }
    if (packets >= 4 && packets <= 128) {
        g_audioState.isoPacketsCount.store(packets);
    }
}
