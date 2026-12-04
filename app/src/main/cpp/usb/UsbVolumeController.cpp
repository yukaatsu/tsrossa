#include "UsbDacController.h"
#include "AudioEngineState.h"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstring>
#include <queue>
#include <thread>

void set_volume(float volume) {
    g_audioState.rawLinearVolume = volume;
    ControlRequest req;
    req.type = 1; // SET_CUR Volume
    req.volume = volume;
    {
        std::lock_guard<std::mutex> lock(g_controlMutex);
        std::queue<ControlRequest> new_queue;
        while (!g_controlQueue.empty()) {
            ControlRequest r = g_controlQueue.front();
            g_controlQueue.pop();
            if (r.type != 1) new_queue.push(r);
        }
        new_queue.push(req);
        g_controlQueue = new_queue;
        g_controlCv.notify_one();
    }
}

void set_hardware_volume_enabled(bool enabled) {
    bool prevPrefer = g_audioState.preferHardwareVolume.exchange(enabled, std::memory_order_acq_rel);
    float raw_vol = g_audioState.rawLinearVolume.load();
    if (!enabled) {
        // Switching Hybrid Hardware UAC -> Universal 64-Bit DSP (BUG-VOL-02 protection):
        // 1. Pre-clear hardware volume flags before queueing USB control transfer.
        // 2. Snap software DSP currentVolume to target attenuated gain immediately.
        // 3. Arm pendingHwToDspDrain so in-flight 1.0f URBs drain before EP0 raises DAC PGA to maxVolumeDb.
        bool wasHwActive = g_audioState.isHardwareVolumeActive.exchange(false, std::memory_order_acq_rel);
        g_audioState.appliedHardwareDb.store(0.0f, std::memory_order_release);
        float dsp_gain = 1.0f;
        if (raw_vol <= 0.0f) {
            dsp_gain = 0.0f;
        } else if (raw_vol < 1.0f) {
            dsp_gain = db_to_linear_gain(compute_perceptual_db(raw_vol));
        }
        g_audioState.currentVolume.store(dsp_gain);
        if ((wasHwActive || prevPrefer) && g_audioState.isPlaying.load() && raw_vol < 0.99f) {
            g_audioState.pendingHwToDspDrain.store(true, std::memory_order_release);
        }
    } else {
        g_audioState.pendingHwToDspDrain.store(false, std::memory_order_release);
    }
    set_volume(raw_vol);
}

bool is_hardware_volume_enabled() {
    return g_audioState.preferHardwareVolume.load();
}

bool should_prefer_high_precision_altsetting(
    bool peq_active,
    bool comp_active,
    float raw_vol,
    bool prefer_hw,
    bool hw_supported,
    int16_t min_db,
    int16_t max_db,
    int16_t res_db
) {
    if (peq_active || comp_active) return true;
    if (raw_vol >= 0.999f || raw_vol <= 0.0f) return false;
    if (!prefer_hw || !hw_supported) return true;
    const float desired_db = compute_perceptual_db(raw_vol);
    int32_t raw_target = static_cast<int32_t>(max_db) +
                         static_cast<int32_t>(std::lround(desired_db * 256.0f));
    const int16_t step = (res_db > 0) ? res_db : 1;
    if (step > 1) {
        raw_target = ((raw_target - max_db) / step) * step + max_db;
    }
    if (raw_target < min_db) raw_target = min_db;
    if (raw_target > max_db) raw_target = max_db;
    const float applied_hw_db = static_cast<float>(raw_target - max_db) / 256.0f;
    const float residual_db = desired_db - applied_hw_db;
    return residual_db < -0.05f;
}

void handle_set_volume_request(const ControlRequest &req) {
    if (g_audioState.usbHandle != nullptr &&
        g_audioState.isHardwareVolumeSupported.load() &&
        g_audioState.featureUnitId.load() > 0) {
        // ATTENUATE-FIRST, BOOST-SECOND HANDSHAKE (BUG-VOL-02):
        // Wait for in-flight full-scale URBs (80-280ms bounded drain) before raising PGA to max_db.
        if (!g_audioState.preferHardwareVolume.load() &&
            g_audioState.pendingHwToDspDrain.exchange(false, std::memory_order_acq_rel) &&
            g_audioState.isPlaying.load()) {
            int fps = g_audioState.usb_frames_per_sec.load();
            if (fps <= 0) fps = 8000;
            int active_urbs = g_audioState.activeIsoTransfers.load();
            if (active_urbs <= 0) active_urbs = (fps >= 8000) ? 24 : 16;
            int pkts_per_urb = g_audioState.isoPacketsCount.load();
            if (pkts_per_urb <= 0) pkts_per_urb = (fps >= 8000) ? 64 : 16;
            int drain_ms = (active_urbs * pkts_per_urb * 1000) / fps + 20;
            if (drain_ms < 80) drain_ms = 80;
            if (drain_ms > 280) drain_ms = 280;
            LOGI("[VolumeSync] Draining in-flight 1.0f URBs (%d ms) before raising DAC hardware to maxVolumeDb", drain_ms);
            for (int waited = 0; waited < drain_ms; waited += 10) {
                if (g_audioState.stopControlThread.load() ||
                    g_audioState.usbHandle == nullptr ||
                    g_audioState.preferHardwareVolume.load()) {
                    break;
                }
                std::this_thread::sleep_for(std::chrono::milliseconds(10));
            }
            if (g_audioState.stopControlThread.load() ||
                g_audioState.usbHandle == nullptr ||
                g_audioState.preferHardwareVolume.load()) {
                return;
            }
        }

        int16_t min_db = g_audioState.minVolumeDb.load();
        int16_t max_db = g_audioState.maxVolumeDb.load();
        int16_t target_db = max_db;

        if (!g_audioState.preferHardwareVolume.load()) {
            target_db = max_db;
        } else if (req.volume <= 0.0f) {
            target_db = min_db;
        } else {
            float desired_db = compute_perceptual_db(req.volume);
            int32_t raw_target = (int32_t)max_db + (int32_t)std::lround(desired_db * 256.0f);
            int16_t step = (g_audioState.resVolumeDb.load() > 0) ? g_audioState.resVolumeDb.load() : 1;
            if (step > 1) {
                raw_target = ((raw_target - max_db) / step) * step + max_db;
            }
            if (raw_target < min_db) raw_target = min_db;
            if (raw_target > max_db) raw_target = max_db;
            target_db = (int16_t)raw_target;
        }

        uint8_t vol_buf[2] = {(uint8_t)(target_db & 0xFF), (uint8_t)((target_db >> 8) & 0xFF)};
        int r_master = -1;
        int r_ch = -1;
        uint8_t ac_iface = (uint8_t)(g_audioState.acInterfaceNum.load() & 0xFF);
        uint16_t wIndex = (uint16_t)((g_audioState.featureUnitId.load() << 8) | ac_iface);

        bool usbAborted = false;
        bool wasAlreadyActiveSnapshot = false;
        int16_t actual_target_db = target_db;
        bool preferHwSnapshot = g_audioState.preferHardwareVolume.load();
        {
            std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
            if (g_audioState.stopControlThread.load() || g_audioState.usbHandle == nullptr) {
                usbAborted = true;
            } else {
                // Explicitly unmute Master (0), Left (1), Right (2)
                uint8_t unmute_val = 0;
                libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8) | 0x00, wIndex, &unmute_val, 1, 100);
                libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8) | 0x01, wIndex, &unmute_val, 1, 100);
                libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8) | 0x02, wIndex, &unmute_val, 1, 100);

                if (g_audioState.volumeMasterSupported.load() || g_audioState.volumeChannel.load() == 0) {
                    r_master = libusb_control_transfer(
                        g_audioState.usbHandle, 0x21, 0x01, (0x02 << 8) | 0x00, wIndex, vol_buf, 2, 200);
                }
                if (g_audioState.volumePerChannelSupported.load() || g_audioState.volumeChannel.load() != 0 || r_master < 0) {
                    int r1 = libusb_control_transfer(
                        g_audioState.usbHandle, 0x21, 0x01, (0x02 << 8) | 0x01, wIndex, vol_buf, 2, 200);
                    int r2 = libusb_control_transfer(
                        g_audioState.usbHandle, 0x21, 0x01, (0x02 << 8) | 0x02, wIndex, vol_buf, 2, 200);
                    r_ch = (r1 >= 0 || r2 >= 0) ? 2 : -1;
                }

                preferHwSnapshot = g_audioState.preferHardwareVolume.load();
                if ((r_master >= 0 || r_ch >= 0) && preferHwSnapshot) {
                    wasAlreadyActiveSnapshot = g_audioState.isHardwareVolumeActive.load(std::memory_order_relaxed);
                    uint8_t cur_buf[2] = {0, 0};
                    int ch_to_read = (r_master >= 0) ? 0 : 1;
                    uint8_t req_cur = (g_audioState.uacVersion.load() == 1) ? 0x81 : 0x01;
                    int r_cur = libusb_control_transfer(
                        g_audioState.usbHandle, 0xA1, req_cur, (0x02 << 8) | ch_to_read, wIndex, cur_buf, 2, 100);
                    if (r_cur == 2) {
                        actual_target_db = (int16_t)(cur_buf[0] | (cur_buf[1] << 8));
                    }
                }
            }
        }

        if (usbAborted) return;

        if (r_master >= 0 || r_ch >= 0) {
            if (preferHwSnapshot) {
                if (!wasAlreadyActiveSnapshot && g_audioState.isPlaying.load()) {
                    // 15ms PGA settle guard before digital DSP ramps back up to 1.0f
                    std::this_thread::sleep_for(std::chrono::milliseconds(15));
                }
                float actual_hw_db = (float)(actual_target_db - max_db) / 256.0f;
                g_audioState.appliedHardwareDb.store(actual_hw_db, std::memory_order_release);
                g_audioState.isHardwareVolumeActive.store(true, std::memory_order_release);
            } else {
                g_audioState.appliedHardwareDb.store(0.0f, std::memory_order_release);
                g_audioState.isHardwareVolumeActive.store(false, std::memory_order_release);
            }
        } else {
            LOGW("Hardware volume SET_CUR failed, falling back to 64-bit DSP volume");
            g_audioState.appliedHardwareDb.store(0.0f, std::memory_order_release);
            g_audioState.isHardwareVolumeActive.store(false, std::memory_order_release);
        }
    } else if (g_audioState.usbHandle != nullptr && g_audioState.featureUnitId.load() > 0) {
        std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
        if (g_audioState.stopControlThread.load() || g_audioState.usbHandle == nullptr) return;
        uint8_t ac_iface = (uint8_t)(g_audioState.acInterfaceNum.load() & 0xFF);
        uint16_t wIndex = (uint16_t)((g_audioState.featureUnitId.load() << 8) | ac_iface);
        uint8_t unmute_val = 0;
        libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8) | 0x00, wIndex, &unmute_val, 1, 100);
        libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8) | 0x01, wIndex, &unmute_val, 1, 100);
        libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8) | 0x02, wIndex, &unmute_val, 1, 100);
        uint8_t zero_db[2] = {0, 0};
        libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x02 << 8) | 0x00, wIndex, zero_db, 2, 100);
        libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x02 << 8) | 0x01, wIndex, zero_db, 2, 100);
        libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x02 << 8) | 0x02, wIndex, zero_db, 2, 100);
        g_audioState.appliedHardwareDb.store(0.0f);
        g_audioState.isHardwareVolumeActive.store(false);
    } else {
        g_audioState.appliedHardwareDb.store(0.0f);
        g_audioState.isHardwareVolumeActive.store(false);
    }
}

void probe_hardware_volume_range() {
    bool acInterfaceClaimed = std::find(g_audioState.claimedInterfaces.begin(),
                                        g_audioState.claimedInterfaces.end(),
                                        g_audioState.acInterfaceNum.load()) !=
                              g_audioState.claimedInterfaces.end();
    if (g_audioState.isHardwareVolumeSupported.load() &&
        g_audioState.featureUnitId.load() > 0 && acInterfaceClaimed) {
        std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
        if (g_audioState.usbHandle == nullptr) return;
        bool rangeValid = false;
        uint8_t ac_iface = (uint8_t)(g_audioState.acInterfaceNum.load() & 0xFF);
        uint16_t wIndex = (uint16_t)((g_audioState.featureUnitId.load() << 8) | ac_iface);
        int ch = g_audioState.volumeChannel.load();

        if (g_audioState.uacVersion.load() == 1) {
            uint8_t min_buf[2] = {0, 0};
            uint8_t max_buf[2] = {0, 0};
            uint8_t res_buf[2] = {0, 1};
            int rMin = libusb_control_transfer(
                g_audioState.usbHandle, 0xA1, 0x82, (0x02 << 8) | ch, wIndex, min_buf, 2, 1000);
            if (rMin == LIBUSB_ERROR_NO_DEVICE) return;

            int rMax = libusb_control_transfer(
                g_audioState.usbHandle, 0xA1, 0x83, (0x02 << 8) | ch, wIndex, max_buf, 2, 1000);
            if (rMax == LIBUSB_ERROR_NO_DEVICE) return;

            int rRes = libusb_control_transfer(
                g_audioState.usbHandle, 0xA1, 0x84, (0x02 << 8) | ch, wIndex, res_buf, 2, 1000);
            if (rRes == LIBUSB_ERROR_NO_DEVICE) return;

            if (rMin == 2 && rMax == 2) {
                g_audioState.minVolumeDb.store((int16_t)((min_buf[1] << 8) | min_buf[0]));
                g_audioState.maxVolumeDb.store((int16_t)((max_buf[1] << 8) | max_buf[0]));
                int16_t res = (rRes == 2) ? (int16_t)((res_buf[1] << 8) | res_buf[0]) : 256;
                if (res <= 0) res = 256;
                g_audioState.resVolumeDb.store(res);
                rangeValid = (g_audioState.minVolumeDb.load() < g_audioState.maxVolumeDb.load()) &&
                             ((g_audioState.maxVolumeDb.load() - g_audioState.minVolumeDb.load()) >= (6 * 256));
            }
        } else {
            uint8_t range_buf[64];
            std::memset(range_buf, 0, sizeof(range_buf));
            int r = libusb_control_transfer(
                g_audioState.usbHandle, 0xA1, 0x02, (0x02 << 8) | ch, wIndex, range_buf, sizeof(range_buf), 1000);
            if (r == LIBUSB_ERROR_NO_DEVICE) return;
            if (r < 0) {
                r = libusb_control_transfer(
                    g_audioState.usbHandle, 0xA1, 0x82, (0x02 << 8) | ch, wIndex, range_buf, sizeof(range_buf), 1000);
                if (r == LIBUSB_ERROR_NO_DEVICE) return;
            }
            if (r >= 8) {
                uint16_t num_subranges = range_buf[0] | (range_buf[1] << 8);
                if (num_subranges >= 1) {
                    g_audioState.minVolumeDb.store((int16_t)(range_buf[2] | (range_buf[3] << 8)));
                    g_audioState.maxVolumeDb.store((int16_t)(range_buf[4] | (range_buf[5] << 8)));
                    int16_t res = (int16_t)(range_buf[6] | (range_buf[7] << 8));
                    if (res <= 0) res = 256;
                    g_audioState.resVolumeDb.store(res);

                    for (int i = 1; i < num_subranges && (2 + i * 6 + 5) < r; i++) {
                        int16_t next_min = (int16_t)(range_buf[2 + i * 6] | (range_buf[2 + i * 6 + 1] << 8));
                        int16_t next_max = (int16_t)(range_buf[2 + i * 6 + 2] | (range_buf[2 + i * 6 + 3] << 8));
                        if (next_min < g_audioState.minVolumeDb.load()) g_audioState.minVolumeDb.store(next_min);
                        if (next_max > g_audioState.maxVolumeDb.load()) g_audioState.maxVolumeDb.store(next_max);
                    }
                    rangeValid = (g_audioState.minVolumeDb.load() < g_audioState.maxVolumeDb.load()) &&
                                 ((g_audioState.maxVolumeDb.load() - g_audioState.minVolumeDb.load()) >= (6 * 256));
                }
            }
        }

        if (!rangeValid) {
            LOGW("DAC reported invalid/shallow UAC volume range (min=%d, max=%d). Using standard fallback.",
                 g_audioState.minVolumeDb.load(), g_audioState.maxVolumeDb.load());
            g_audioState.minVolumeDb.store(-16384); // -64 dB
            g_audioState.maxVolumeDb.store(0);      //   0 dB
            g_audioState.resVolumeDb.store(256);    //   1 dB
        }

        LOGI("Hardware Volume Initialized: min=%.2fdB, max=%.2fdB, res=%.2fdB, preferHw=%d",
             (float)g_audioState.minVolumeDb.load() / 256.0f,
             (float)g_audioState.maxVolumeDb.load() / 256.0f,
             (float)g_audioState.resVolumeDb.load() / 256.0f,
             g_audioState.preferHardwareVolume.load());
        set_volume(g_audioState.rawLinearVolume);
    } else {
        g_audioState.isHardwareVolumeActive.store(false);
        g_audioState.appliedHardwareDb.store(0.0f);
    }
}
