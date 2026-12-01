#include "UsbDacController.h"
#include "AudioEngineState.h"

#include <cerrno>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <thread>
#include <linux/usbdevice_fs.h>
#include <sys/ioctl.h>

static void ensure_interface_claimed(int ifnum) {
    if (ifnum < 0 || g_audioState.usbHandle == nullptr) return;
    int cr = libusb_claim_interface(g_audioState.usbHandle, ifnum);
    if (cr != 0 && g_audioState.usbFd >= 0) {
        struct usbdevfs_disconnect_claim dc;
        std::memset(&dc, 0, sizeof(dc));
        dc.interface = static_cast<unsigned int>(ifnum);
        dc.flags = 0;
        if (ioctl(g_audioState.usbFd, USBDEVFS_DISCONNECT_CLAIM, &dc) < 0) {
            ioctl(g_audioState.usbFd, USBDEVFS_DISCONNECT, &ifnum);
            ioctl(g_audioState.usbFd, USBDEVFS_CLAIMINTERFACE, &ifnum);
        }
        libusb_claim_interface(g_audioState.usbHandle, ifnum);
    }
}

bool select_best_altsetting(int source_bytes, AltSettingInfo &out_alt) {
    if (g_audioState.validAlts.empty()) return false;

    const bool prefer_hw = g_audioState.preferHardwareVolume.load(std::memory_order_relaxed);
    const PeqCoeffBank peqSnap = g_audioState.peqState.snapshotActiveBank();
    const bool peq_active = !prefer_hw && g_audioState.peqState.enabled.load(std::memory_order_relaxed) && peqSnap.hasActiveFilter;
    const CompressorCoeffBank compSnap = g_audioState.compressorState.snapshotActiveBank();
    const bool comp_active = !prefer_hw && g_audioState.compressorState.enabled.load(std::memory_order_relaxed) && compSnap.hasActiveProcessing;
    const bool dsp_high_precision_alt = should_prefer_high_precision_altsetting(
        peq_active,
        comp_active,
        g_audioState.rawLinearVolume.load(std::memory_order_relaxed),
        prefer_hw,
        g_audioState.isHardwareVolumeSupported.load(std::memory_order_relaxed),
        g_audioState.minVolumeDb.load(std::memory_order_relaxed),
        g_audioState.maxVolumeDb.load(std::memory_order_relaxed),
        g_audioState.resVolumeDb.load(std::memory_order_relaxed)
    );

    AltSettingInfo best_alt = g_audioState.validAlts[0];
    int best_score = -1;
    for (const auto &a : g_audioState.validAlts) {
        int score = 0;
        if (!dsp_high_precision_alt) {
            if (a.subframe_size == source_bytes) {
                score = 1000;
            } else if (a.subframe_size > source_bytes) {
                score = 700 - (a.subframe_size - source_bytes) * 50;
            } else {
                score = 100 + a.subframe_size * 50;
            }
        } else {
            if (a.subframe_size >= source_bytes) {
                if (a.subframe_size == 4) score = 600;
                else if (a.subframe_size == 3) score = 550;
                else if (a.subframe_size == 2) score = 400;
                else score = 300;
            } else {
                if (a.subframe_size == 3) score = 250;
                else if (a.subframe_size == 2) score = 200;
                else score = 50;
            }
        }
        if (a.num_channels == 2) {
            score += 500;
        }
        score += a.bit_resolution;
        if (score > best_score) {
            best_score = score;
            best_alt = a;
        }
    }
    out_alt = best_alt;
    return true;
}

int activate_streaming_altsetting_with_retry(
    int iface_num,
    int altsetting,
    int &out_ioctl_res,
    int &out_ioctl_errno
) {
    out_ioctl_res = -999;
    out_ioctl_errno = 0;
    if (g_audioState.usbHandle == nullptr || iface_num < 0) {
        return LIBUSB_ERROR_NO_DEVICE;
    }

    int r = LIBUSB_ERROR_OTHER;
    for (int attempt = 0; attempt < 3; ++attempt) {
        errno = 0;
        r = libusb_set_interface_alt_setting(g_audioState.usbHandle, iface_num, altsetting);
        if (r == 0) {
            out_ioctl_res = -999;
            out_ioctl_errno = 0;
            return 0;
        }
        if (r == LIBUSB_ERROR_NO_DEVICE) {
            return r;
        }
        if (attempt < 2 &&
            (r == LIBUSB_ERROR_BUSY || r == LIBUSB_ERROR_PIPE ||
             r == LIBUSB_ERROR_IO || r == LIBUSB_ERROR_TIMEOUT)) {
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
        } else {
            break;
        }
    }

    if (r != 0 && g_audioState.usbFd >= 0) {
        for (int attempt = 0; attempt < 3; ++attempt) {
            struct usbdevfs_setinterface setintf;
            std::memset(&setintf, 0, sizeof(setintf));
            setintf.interface = static_cast<unsigned int>(iface_num);
            setintf.altsetting = static_cast<unsigned int>(altsetting);
            errno = 0;
            out_ioctl_res = ioctl(g_audioState.usbFd, USBDEVFS_SETINTERFACE, &setintf);
            out_ioctl_errno = (out_ioctl_res < 0) ? errno : 0;
            if (out_ioctl_res == 0) {
                return r;
            }
            if (out_ioctl_errno == ENODEV) {
                break;
            }
            if (attempt < 2 && (out_ioctl_errno == EAGAIN || out_ioctl_errno == EBUSY)) {
                std::this_thread::sleep_for(std::chrono::milliseconds(10));
            } else {
                break;
            }
        }
    }
    return r;
}

void negotiate_usb_format_and_clock(
    const AltSettingInfo &selected_alt,
    uint32_t newSampleRate,
    bool &out_altsetting_changed
) {
    char dbg[512];
    int iface_num = selected_alt.interface_num;
    if (iface_num < 0) iface_num = g_audioState.usbAudioInterface;

    // 1. Ensure both AUDIO_CONTROL (acInterfaceNum) and AUDIO_STREAMING (iface_num) are claimed
    ensure_interface_claimed(g_audioState.acInterfaceNum);
    ensure_interface_claimed(iface_num);

    // 2. Put DAC in hardware mute (altsetting 0) first
    if (iface_num >= 0 && g_audioState.currentAltSetting.load() != 0) {
        libusb_set_interface_alt_setting(g_audioState.usbHandle, iface_num, 0);
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
        g_audioState.currentAltSetting.store(0);
    }

    // 2b. If DAC has a UAC2 Clock Selector on the Playback path, select the Playback clock pin
    if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSelectorId.load() != -1) {
        uint8_t pin = (uint8_t)g_audioState.clockSelectorPin.load();
        if (pin == 0) pin = 1;
        libusb_control_transfer(
            g_audioState.usbHandle,
            0x21, 0x01, (0x01 << 8),
            (g_audioState.clockSelectorId.load() << 8) | g_audioState.acInterfaceNum,
            &pin, 1, 500);
    }

    // 3. Negotiate Hardware Sample Rate while still in altsetting 0 (DAC muted)
    if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSourceId != -1) {
        uint8_t data[4];
        data[0] = newSampleRate & 0xFF;
        data[1] = (newSampleRate >> 8) & 0xFF;
        data[2] = (newSampleRate >> 16) & 0xFF;
        data[3] = (newSampleRate >> 24) & 0xFF;

        int sr_res = -1;
        for (int retry = 0; retry < 3; retry++) {
            sr_res = libusb_control_transfer(
                g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
                data, 4, 1000);
            if (sr_res >= 0) break;
            std::this_thread::sleep_for(std::chrono::milliseconds(15));
        }

        uint8_t verify_data[4] = {0};
        int rv = -1;
        uint32_t verified_sr = 0;
        for (int retry = 0; retry < 5; retry++) {
            rv = libusb_control_transfer(
                g_audioState.usbHandle, 0xA1, 0x01, (0x01 << 8),
                (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
                verify_data, 4, 1000);
            if (rv >= 4) {
                verified_sr = verify_data[0] | (verify_data[1] << 8) |
                              (verify_data[2] << 16) | (verify_data[3] << 24);
                if (verified_sr == newSampleRate) break;
            }
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
        }
        if (rv >= 4) {
            g_audioState.lastKnownGoodSampleRate.store(newSampleRate);
            g_audioState.hasValidatedRate.store(true);
        } else {
            g_audioState.sampleRateUnverified.store(true);
            g_audioState.lastKnownGoodSampleRate.store(newSampleRate);
        }
        snprintf(dbg, sizeof(dbg),
                 "UAC2 Clock Reconfig (Muted): iface=%d alt=%d, SET_CUR=%d, GET_CUR=%d (verified_sr=%u)",
                 selected_alt.interface_num, selected_alt.altsetting, sr_res, rv, verified_sr);
        record_usb_diag(dbg);
    } else if (g_audioState.uacVersion.load() == 1) {
        unsigned char data[3];
        data[0] = newSampleRate & 0xFF;
        data[1] = (newSampleRate >> 8) & 0xFF;
        data[2] = (newSampleRate >> 16) & 0xFF;
        libusb_control_transfer(
            g_audioState.usbHandle, 0x22, 0x01, (0x01 << 8), selected_alt.ep_out, data, 3, 1000);
        g_audioState.lastKnownGoodSampleRate.store(newSampleRate);
    }

    // 4. Essential hardware PLL settling time while still in altsetting 0
    auto pll_start = std::chrono::steady_clock::now();
    std::this_thread::sleep_for(std::chrono::milliseconds(40));
    auto pll_end = std::chrono::steady_clock::now();
    g_audioState.lastPllRelockUs.store(
        std::chrono::duration_cast<std::chrono::microseconds>(pll_end - pll_start).count());

    // 5. Activate streaming altsetting as the FINAL hardware step
    LOGI("playAudio: Activating streaming altsetting %d (bit depth %d bytes)...",
         selected_alt.altsetting, selected_alt.subframe_size);
    auto settle_start = std::chrono::steady_clock::now();
    int ioctl_alt_res = -999;
    int ioctl_errno = 0;
    int r = activate_streaming_altsetting_with_retry(
        selected_alt.interface_num, selected_alt.altsetting, ioctl_alt_res, ioctl_errno);
    if (r == 0 && ioctl_alt_res == -999) {
        snprintf(dbg, sizeof(dbg),
                 "Activate Altsetting: iface=%d alt=%d ep=0x%02X maxPkt=%d pktsPerSec=%d -> libusb=0 (%s), ioctl=SKIPPED (errno=0 OK)",
                 selected_alt.interface_num, selected_alt.altsetting, selected_alt.ep_out,
                 selected_alt.max_packet_size, selected_alt.packets_per_sec,
                 libusb_error_name(r));
    } else {
        snprintf(dbg, sizeof(dbg),
                 "Activate Altsetting: iface=%d alt=%d ep=0x%02X maxPkt=%d pktsPerSec=%d -> libusb=%d (%s), ioctl=%d (errno=%d %s)",
                 selected_alt.interface_num, selected_alt.altsetting, selected_alt.ep_out,
                 selected_alt.max_packet_size, selected_alt.packets_per_sec,
                 r, libusb_error_name(r), ioctl_alt_res, ioctl_errno, strerror(ioctl_errno));
    }
    record_usb_diag(dbg);

    // TIER 1 SELF-HEALING NATIVE RESET
    if (r != 0 && ioctl_alt_res != 0 && g_audioState.usbFd >= 0) {
        snprintf(dbg, sizeof(dbg), "Tier 1 USB Recovery: Resetting USB device (FD=%d) via USBDEVFS_RESET...", g_audioState.usbFd);
        record_usb_diag(dbg);
        errno = 0;
        int reset_res = ioctl(g_audioState.usbFd, USBDEVFS_RESET, 0);
        int reset_errno = (reset_res < 0) ? errno : 0;
        snprintf(dbg, sizeof(dbg), "USBDEVFS_RESET result: %d (errno=%d %s)", reset_res, reset_errno, strerror(reset_errno));
        record_usb_diag(dbg);
        std::this_thread::sleep_for(std::chrono::milliseconds(30));

        ensure_interface_claimed(g_audioState.acInterfaceNum);
        ensure_interface_claimed(selected_alt.interface_num);

        libusb_set_interface_alt_setting(g_audioState.usbHandle, selected_alt.interface_num, 0);
        std::this_thread::sleep_for(std::chrono::milliseconds(15));

        if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSourceId != -1) {
            uint8_t data[4];
            data[0] = newSampleRate & 0xFF;
            data[1] = (newSampleRate >> 8) & 0xFF;
            data[2] = (newSampleRate >> 16) & 0xFF;
            data[3] = (newSampleRate >> 24) & 0xFF;
            libusb_control_transfer(
                g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
                data, 4, 1000);
            std::this_thread::sleep_for(std::chrono::milliseconds(25));
        }

        ioctl_alt_res = -999;
        ioctl_errno = 0;
        r = activate_streaming_altsetting_with_retry(
            selected_alt.interface_num, selected_alt.altsetting, ioctl_alt_res, ioctl_errno);
        if (r == 0 && ioctl_alt_res == -999) {
            snprintf(dbg, sizeof(dbg), "Tier 1 Recovery Altsetting retry -> libusb=0 (%s), ioctl=SKIPPED (errno=0 OK)",
                     libusb_error_name(r));
        } else {
            snprintf(dbg, sizeof(dbg), "Tier 1 Recovery Altsetting retry -> libusb=%d (%s), ioctl=%d (errno=%d %s)",
                     r, libusb_error_name(r), ioctl_alt_res, ioctl_errno, strerror(ioctl_errno));
        }
        record_usb_diag(dbg);
    }

    std::this_thread::sleep_for(std::chrono::milliseconds(5));
    auto settle_end = std::chrono::steady_clock::now();
    g_audioState.lastInterfaceSettleUs.store(
        std::chrono::duration_cast<std::chrono::microseconds>(settle_end - settle_start).count());

    g_audioState.usbAudioInterface = selected_alt.interface_num;
    g_audioState.epAddress = selected_alt.ep_out;
    g_audioState.epFeedback = selected_alt.ep_feedback;
    g_audioState.isAsync.store(selected_alt.is_async, std::memory_order_release);
    g_audioState.epFeedbackBInterval = selected_alt.ep_feedback_bInterval;
    g_audioState.epFeedbackMaxPkt = selected_alt.ep_feedback_max_pkt;
    g_audioState.negotiatedBitResolution.store(selected_alt.bit_resolution);
    g_audioState.maxPacketSize = selected_alt.max_packet_size;
    if (selected_alt.packets_per_sec > 0) {
        g_audioState.usb_frames_per_sec.store(selected_alt.packets_per_sec);
    } else if (g_audioState.uacVersion.load() == 2) {
        g_audioState.usb_frames_per_sec.store(8000);
    }
    g_audioState.subframeSize.store(selected_alt.subframe_size);
    g_audioState.currentAltSetting.store(selected_alt.altsetting);
    g_audioState.lastActiveAltSetting.store(selected_alt.altsetting);
    g_audioState.iso_fixed_rem = 0;
    out_altsetting_changed = true;
    set_volume(g_audioState.rawLinearVolume);
}
