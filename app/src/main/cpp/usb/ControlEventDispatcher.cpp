#include "UsbDacController.h"
#include "AudioEngineState.h"

#include <jni.h>

bool dispatch_jni_playback_event(const ControlRequest &req) {
    if (req.type != REQ_EVENT_TRACK_FINISHED &&
        req.type != REQ_EVENT_TRACK_TRANSITION &&
        req.type != REQ_EVENT_USB_STALL_FAULT) {
        return false;
    }

    if (g_jvm && g_audioState.callbackObj) {
        JNIEnv *env = nullptr;
        bool needDetach = false;
        if (g_jvm->GetEnv((void **)&env, JNI_VERSION_1_6) == JNI_EDETACHED) {
            if (g_jvm->AttachCurrentThread(&env, NULL) == 0) {
                needDetach = true;
            }
        }
        if (env && g_audioState.callbackObj) {
            jclass clazz = env->GetObjectClass(g_audioState.callbackObj);
            if (req.type == REQ_EVENT_TRACK_FINISHED) {
                jmethodID methodId = env->GetMethodID(clazz, "onTrackFinished", "()V");
                if (methodId) {
                    LOGI("[JNI] Dispatching onTrackFinished to Kotlin callback");
                    env->CallVoidMethod(g_audioState.callbackObj, methodId);
                    if (env->ExceptionCheck()) {
                        LOGE("[JNI] Exception occurred during onTrackFinished callback!");
                        env->ExceptionDescribe();
                        env->ExceptionClear();
                    }
                } else {
                    LOGE("[JNI] Failed to find method onTrackFinished ()V");
                }
            } else if (req.type == REQ_EVENT_TRACK_TRANSITION) {
                jmethodID methodId = env->GetMethodID(clazz, "onTrackTransition", "(Ljava/lang/String;)V");
                if (methodId) {
                    LOGI("[JNI] Dispatching onTrackTransition to Kotlin callback: %s", req.eventArg.c_str());
                    jstring pathStr = env->NewStringUTF(req.eventArg.c_str());
                    env->CallVoidMethod(g_audioState.callbackObj, methodId, pathStr);
                    if (env->ExceptionCheck()) {
                        LOGE("[JNI] Exception occurred during onTrackTransition callback!");
                        env->ExceptionDescribe();
                        env->ExceptionClear();
                    }
                    env->DeleteLocalRef(pathStr);
                } else {
                    LOGE("[JNI] Failed to find method onTrackTransition (Ljava/lang/String;)V");
                }
            } else if (req.type == REQ_EVENT_USB_STALL_FAULT) {
                jmethodID methodId = env->GetMethodID(clazz, "onUsbStallFault", "()V");
                if (methodId) {
                    LOGI("[JNI] Dispatching onUsbStallFault to Kotlin callback");
                    env->CallVoidMethod(g_audioState.callbackObj, methodId);
                    if (env->ExceptionCheck()) {
                        LOGE("[JNI] Exception occurred during onUsbStallFault callback!");
                        env->ExceptionDescribe();
                        env->ExceptionClear();
                    }
                }
            }
            if (needDetach) {
                g_jvm->DetachCurrentThread();
            }
        }
    }
    return true;
}

void control_thread_func() {
    while (!g_audioState.stopControlThread.load()) {
        ControlRequest req;
        {
            std::unique_lock<std::mutex> lock(g_controlMutex);
            g_controlCv.wait(lock, [] {
                return !g_controlQueue.empty() || g_audioState.stopControlThread.load();
            });

            if (g_audioState.stopControlThread.load()) {
                while (!g_controlQueue.empty()) g_controlQueue.pop();
                break;
            }

            req = g_controlQueue.front();
            g_controlQueue.pop();
        }

        if (dispatch_jni_playback_event(req)) {
            continue;
        }

        if (g_audioState.usbHandle == nullptr) {
            continue;
        }

        if (req.type == 1) { // SET_CUR Volume
            handle_set_volume_request(req);
        } else if (req.type == REQ_SET_SAMPLE_RATE) {
            std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
            if (g_audioState.stopControlThread.load() || g_audioState.usbHandle == nullptr) continue;
            unsigned char data[4] = {0};
            if (g_audioState.uacVersion == 1) {
                data[0] = req.sampleRate & 0xFF;
                data[1] = (req.sampleRate >> 8) & 0xFF;
                data[2] = (req.sampleRate >> 16) & 0xFF;
                libusb_control_transfer(
                    g_audioState.usbHandle, 0x22, 0x01, (0x01 << 8),
                    g_audioState.epAddress, data, 3, 200);
            } else if (g_audioState.uacVersion == 2 && g_audioState.clockSourceId != -1) {
                data[0] = req.sampleRate & 0xFF;
                data[1] = (req.sampleRate >> 8) & 0xFF;
                data[2] = (req.sampleRate >> 16) & 0xFF;
                data[3] = (req.sampleRate >> 24) & 0xFF;
                libusb_control_transfer(
                    g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                    (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
                    data, 4, 200);
            }
        } else if (req.type == REQ_SET_INTERFACE) {
            std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
            if (g_audioState.stopControlThread.load() || g_audioState.usbHandle == nullptr) continue;
            libusb_set_interface_alt_setting(
                g_audioState.usbHandle, req.interfaceNum, req.altSetting);
        } else if (req.type == REQ_CLEAR_ENDPOINT_HALT) {
            if ((req.endpoint & 0x7F) != 0) {
                std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
                if (!g_audioState.stopControlThread.load() && g_audioState.usbHandle != nullptr) {
                    libusb_clear_halt(g_audioState.usbHandle, req.endpoint);
                }
            }
            g_audioState.clearHaltPending.store(false, std::memory_order_release);
        }
    }
}
