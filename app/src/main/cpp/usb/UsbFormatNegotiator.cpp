#include "UsbDacController.h"
#include "AudioEngineState.h"

#include <algorithm>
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
    if (cr != 0 && cr != LIBUSB_ERROR_NO_DEVICE && g_audioState.usbFd >= 0) {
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

static int score_altsetting(
    const AltSettingInfo &a,
    int source_bytes,
    bool dsp_high_precision_alt
) {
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
    return score;
}

std::vector<AltSettingInfo> select_ranked_altsettings(int source_bytes) {
    std::vector<AltSettingInfo> alts;
    {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        alts = g_audioState.validAlts;
    }
    if (alts.empty()) return {};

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

    std::stable_sort(alts.begin(), alts.end(), [&](const AltSettingInfo &lhs, const AltSettingInfo &rhs) {
        const int ls = score_altsetting(lhs, source_bytes, dsp_high_precision_alt);
        const int rs = score_altsetting(rhs, source_bytes, dsp_high_precision_alt);
        return ls > rs;
    });
    return alts;
}

bool select_best_altsetting(int source_bytes, AltSettingInfo &out_alt) {
    std::vector<AltSettingInfo> ranked = select_ranked_altsettings(source_bytes);
    if (ranked.empty()) return false;
    out_alt = ranked.front();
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
    for (int attempt = 0; attempt < 2; ++attempt) {
        errno = 0;
        r = libusb_set_interface_alt_setting(g_audioState.usbHandle, iface_num, altsetting);
        if (r == 0) {
            out_ioctl_res = -999;
            out_ioctl_errno = 0;
            return 0;
        }
        if (r == LIBUSB_ERROR_NO_DEVICE ||
            r == LIBUSB_ERROR_NOT_FOUND ||
            r == LIBUSB_ERROR_INVALID_PARAM ||
            r == LIBUSB_ERROR_TIMEOUT) {
            return r;
        }
        if (attempt == 0 &&
            (r == LIBUSB_ERROR_BUSY || r == LIBUSB_ERROR_IO || r == LIBUSB_ERROR_PIPE)) {
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
        } else {
            break;
        }
    }

    if (r != 0 && r != LIBUSB_ERROR_NO_DEVICE && r != LIBUSB_ERROR_TIMEOUT && g_audioState.usbFd >= 0) {
        struct usbdevfs_setinterface setintf;
        std::memset(&setintf, 0, sizeof(setintf));
        setintf.interface = static_cast<unsigned int>(iface_num);
        setintf.altsetting = static_cast<unsigned int>(altsetting);
        errno = 0;
        out_ioctl_res = ioctl(g_audioState.usbFd, USBDEVFS_SETINTERFACE, &setintf);
        out_ioctl_errno = (out_ioctl_res < 0) ? errno : 0;
        if (out_ioctl_res == 0) {
            return 0;
        }
    }
    return r;
}

static void encode_uac2_rate(uint32_t sr, uint8_t out[4]) {
    out[0] = sr & 0xFF;
    out[1] = (sr >> 8) & 0xFF;
    out[2] = (sr >> 16) & 0xFF;
    out[3] = (sr >> 24) & 0xFF;
}

static int verify_uac2_sample_rate(uint32_t expected_sr, uint32_t &out_verified_sr, int max_attempts) {
    uint8_t verify_data[4] = {0};
    int rv = -1;
    out_verified_sr = 0;
    for (int retry = 0; retry < max_attempts; retry++) {
        rv = libusb_control_transfer(
            g_audioState.usbHandle, 0xA1, 0x01, (0x01 << 8),
            (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
            verify_data, 4, 1000);
        if (rv == LIBUSB_ERROR_NO_DEVICE || rv == LIBUSB_ERROR_PIPE || rv == LIBUSB_ERROR_INVALID_PARAM) break;
        if (rv >= 4) {
            out_verified_sr = verify_data[0] | (verify_data[1] << 8) |
                              (verify_data[2] << 16) | (verify_data[3] << 24);
            if (out_verified_sr == expected_sr) break;
        }
        if (retry + 1 < max_attempts) {
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
        }
    }
    return rv;
}

bool negotiate_usb_format_and_clock(
    const AltSettingInfo &selected_alt,
    uint32_t newSampleRate,
    bool &out_altsetting_changed,
    bool allow_usb_reset
) {
    out_altsetting_changed = false;
    {
        std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
        if (g_audioState.usbHandle == nullptr) {
            return false;
        }

        char dbg[512];
        int iface_num = selected_alt.interface_num;
        if (iface_num < 0) iface_num = g_audioState.usbAudioInterface;

        // 1. Ensure both AUDIO_CONTROL (acInterfaceNum) and AUDIO_STREAMING (iface_num) are claimed
        ensure_interface_claimed(g_audioState.acInterfaceNum);
        ensure_interface_claimed(iface_num);

        // 2. Put DAC in hardware mute (altsetting 0) first
        if (iface_num >= 0 && g_audioState.currentAltSetting.load() != 0) {
            int alt0_res = libusb_set_interface_alt_setting(g_audioState.usbHandle, iface_num, 0);
            if (alt0_res == LIBUSB_ERROR_NO_DEVICE) {
                record_usb_diag("negotiate aborted: altsetting 0 failed with NO_DEVICE");
                return false;
            }
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
            g_audioState.currentAltSetting.store(0);
        }

        // 2b. If DAC has a UAC2 Clock Selector on the Playback path, select the Playback clock pin
        if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSelectorId.load() != -1) {
            uint8_t pin = (uint8_t)g_audioState.clockSelectorPin.load();
            if (pin == 0) pin = 1;
            int csel_res = libusb_control_transfer(
                g_audioState.usbHandle,
                0x21, 0x01, (0x01 << 8),
                (g_audioState.clockSelectorId.load() << 8) | g_audioState.acInterfaceNum,
                &pin, 1, 500);
            if (csel_res == LIBUSB_ERROR_NO_DEVICE) {
                record_usb_diag("negotiate aborted: clockSelector SET_CUR NO_DEVICE");
                return false;
            }
        }

        // 3. Negotiate Hardware Sample Rate while still in altsetting 0 (DAC muted)
        bool sr_cmd_ok = false;
        bool sr_mismatch = false;
        int uac1_sr_res = 0;
        if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSourceId != -1) {
            uint8_t data[4];
            encode_uac2_rate(newSampleRate, data);

            int sr_res = -1;
            for (int retry = 0; retry < 3; retry++) {
                sr_res = libusb_control_transfer(
                    g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                    (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
                    data, 4, 1000);
                if (sr_res >= 0 || sr_res == LIBUSB_ERROR_NO_DEVICE ||
                    sr_res == LIBUSB_ERROR_PIPE || sr_res == LIBUSB_ERROR_INVALID_PARAM) {
                    break;
                }
                std::this_thread::sleep_for(std::chrono::milliseconds(15));
            }
            if (sr_res == LIBUSB_ERROR_NO_DEVICE) {
                record_usb_diag("negotiate aborted: UAC2 clock SET_CUR NO_DEVICE");
                return false;
            }

            uint32_t verified_sr = 0;
            int rv = verify_uac2_sample_rate(newSampleRate, verified_sr, 5);
            if (rv == LIBUSB_ERROR_NO_DEVICE) {
                record_usb_diag("negotiate aborted: UAC2 clock GET_CUR NO_DEVICE");
                return false;
            }

            sr_cmd_ok = (sr_res >= 0);
            sr_mismatch = (rv >= 4 && verified_sr > 0 && verified_sr != newSampleRate);
            if (rv >= 4 && verified_sr == newSampleRate) {
                g_audioState.lastKnownGoodSampleRate.store(newSampleRate);
                g_audioState.hasValidatedRate.store(true);
                g_audioState.sampleRateUnverified.store(false);
            } else {
                g_audioState.sampleRateUnverified.store(true);
                if (sr_cmd_ok && rv < 4) {
                    g_audioState.lastKnownGoodSampleRate.store(newSampleRate);
                }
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
            uac1_sr_res = libusb_control_transfer(
                g_audioState.usbHandle, 0x22, 0x01, (0x01 << 8), selected_alt.ep_out, data, 3, 1000);
            if (uac1_sr_res == LIBUSB_ERROR_NO_DEVICE) {
                return false;
            }
            g_audioState.lastKnownGoodSampleRate.store(newSampleRate);
        }

        // 4. Essential hardware PLL settling time while still in altsetting 0
        auto pll_start = std::chrono::steady_clock::now();
        std::this_thread::sleep_for(std::chrono::milliseconds(40));
        auto pll_end = std::chrono::steady_clock::now();
        g_audioState.lastPllRelockUs.store(
            std::chrono::duration_cast<std::chrono::microseconds>(pll_end - pll_start).count());

        // 5. Activate streaming altsetting
        LOGI("playAudio: Activating streaming altsetting %d (bit depth %d bytes)...",
             selected_alt.altsetting, selected_alt.subframe_size);
        auto settle_start = std::chrono::steady_clock::now();
        int ioctl_alt_res = -999;
        int ioctl_errno = 0;
        int r = activate_streaming_altsetting_with_retry(
            iface_num, selected_alt.altsetting, ioctl_alt_res, ioctl_errno);
        if (r == 0 && ioctl_alt_res == -999) {
            snprintf(dbg, sizeof(dbg),
                     "Activate Altsetting: iface=%d alt=%d ep=0x%02X maxPkt=%d sf=%d pktsPerSec=%d -> libusb=0 (%s), ioctl=SKIPPED",
                     iface_num, selected_alt.altsetting, selected_alt.ep_out,
                     selected_alt.max_packet_size, selected_alt.subframe_size, selected_alt.packets_per_sec,
                     libusb_error_name(r));
        } else {
            snprintf(dbg, sizeof(dbg),
                     "Activate Altsetting: iface=%d alt=%d ep=0x%02X maxPkt=%d sf=%d pktsPerSec=%d -> libusb=%d (%s), ioctl=%d (errno=%d %s)",
                     iface_num, selected_alt.altsetting, selected_alt.ep_out,
                     selected_alt.max_packet_size, selected_alt.subframe_size, selected_alt.packets_per_sec,
                     r, libusb_error_name(r), ioctl_alt_res, ioctl_errno, strerror(ioctl_errno));
        }
        record_usb_diag(dbg);

        if (r == LIBUSB_ERROR_NO_DEVICE || ioctl_errno == ENODEV) {
            return false;
        }

        // TIER 1 SELF-HEALING NATIVE RESET (controlled single fallback when allowed and device not detached)
        if (r != 0 && ioctl_alt_res != 0 && allow_usb_reset && g_audioState.usbFd >= 0) {
            snprintf(dbg, sizeof(dbg), "Tier 1 USB Recovery: Resetting USB device (FD=%d) via USBDEVFS_RESET...", g_audioState.usbFd);
            record_usb_diag(dbg);
            errno = 0;
            int reset_res = ioctl(g_audioState.usbFd, USBDEVFS_RESET, 0);
            int reset_errno = (reset_res < 0) ? errno : 0;
            snprintf(dbg, sizeof(dbg), "USBDEVFS_RESET result: %d (errno=%d %s)", reset_res, reset_errno, strerror(reset_errno));
            record_usb_diag(dbg);
            if (reset_errno == ENODEV) {
                return false;
            }
            std::this_thread::sleep_for(std::chrono::milliseconds(30));

            ensure_interface_claimed(g_audioState.acInterfaceNum);
            ensure_interface_claimed(iface_num);

            libusb_set_interface_alt_setting(g_audioState.usbHandle, iface_num, 0);
            std::this_thread::sleep_for(std::chrono::milliseconds(15));

            if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSourceId != -1) {
                uint8_t data[4];
                encode_uac2_rate(newSampleRate, data);
                int reset_sr = libusb_control_transfer(
                    g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                    (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
                    data, 4, 1000);
                sr_cmd_ok = (reset_sr >= 0);
                sr_mismatch = false;
                std::this_thread::sleep_for(std::chrono::milliseconds(25));
            }

            ioctl_alt_res = -999;
            ioctl_errno = 0;
            r = activate_streaming_altsetting_with_retry(
                iface_num, selected_alt.altsetting, ioctl_alt_res, ioctl_errno);
            snprintf(dbg, sizeof(dbg), "Tier 1 Recovery Altsetting retry -> libusb=%d (%s), ioctl=%d (errno=%d %s)",
                     r, libusb_error_name(r), ioctl_alt_res, ioctl_errno, strerror(ioctl_errno));
            record_usb_diag(dbg);
        }

        if (r != 0 && ioctl_alt_res != 0) {
            return false;
        }

        // 5b. Post-Altsetting Clock Quirk ONLY when alt=0 SET_CUR failed or GET_CUR reported explicit mismatch
        if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSourceId != -1 && (!sr_cmd_ok || sr_mismatch)) {
            uint8_t data[4];
            encode_uac2_rate(newSampleRate, data);
            int post_sr = libusb_control_transfer(
                g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum,
                data, 4, 1000);
            if (post_sr == LIBUSB_ERROR_NO_DEVICE) return false;
            std::this_thread::sleep_for(std::chrono::milliseconds(40));
            uint32_t post_verified_sr = 0;
            int post_rv = verify_uac2_sample_rate(newSampleRate, post_verified_sr, 2);
            if (post_rv == LIBUSB_ERROR_NO_DEVICE) return false;
            const bool post_ok = (post_rv >= 4 && post_verified_sr == newSampleRate);
            g_audioState.sampleRateUnverified.store(!post_ok);
            if (post_ok) {
                g_audioState.lastKnownGoodSampleRate.store(newSampleRate);
                g_audioState.hasValidatedRate.store(true);
            }
            snprintf(dbg, sizeof(dbg),
                     "UAC2 Post-Alt Clock Reconfig: iface=%d alt=%d, SET_CUR=%d, GET_CUR=%d (verified_sr=%u)",
                     iface_num, selected_alt.altsetting, post_sr, post_rv, post_verified_sr);
            record_usb_diag(dbg);
        } else if (g_audioState.uacVersion.load() == 1 && uac1_sr_res < 0) {
            unsigned char data[3];
            data[0] = newSampleRate & 0xFF;
            data[1] = (newSampleRate >> 8) & 0xFF;
            data[2] = (newSampleRate >> 16) & 0xFF;
            int post_uac1 = libusb_control_transfer(
                g_audioState.usbHandle, 0x22, 0x01, (0x01 << 8), selected_alt.ep_out, data, 3, 1000);
            if (post_uac1 >= 0) {
                std::this_thread::sleep_for(std::chrono::milliseconds(25));
            }
            snprintf(dbg, sizeof(dbg), "UAC1 Post-Alt Ep Clock SET_CUR(ep=0x%02X, sr=%u) -> %d",
                     selected_alt.ep_out, newSampleRate, post_uac1);
            record_usb_diag(dbg);
        }

        std::this_thread::sleep_for(std::chrono::milliseconds(5));
        auto settle_end = std::chrono::steady_clock::now();
        g_audioState.lastInterfaceSettleUs.store(
            std::chrono::duration_cast<std::chrono::microseconds>(settle_end - settle_start).count());

        g_audioState.usbAudioInterface = iface_num;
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
    }

    set_volume(g_audioState.rawLinearVolume);
    return true;
}
