#include "UsbDacController.h"
#include "AudioEngineState.h"
#include "AudioStreamer.h"

#include <algorithm>
#include <cerrno>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <set>
#include <thread>
#include <linux/usbdevice_fs.h>
#include <sys/ioctl.h>
#include <sys/mman.h>

void close_usb_dac_internal() {
    if (g_audioState.usbHandle != nullptr) {
        stop_and_join_iso_thread("closeUsbDac");
        stop_and_join_decode_thread();

        g_audioState.stopControlThread.store(true);
        g_controlCv.notify_all();
        if (g_audioState.controlThread != nullptr &&
            g_audioState.controlThread->joinable()) {
            g_audioState.controlThread->join();
            delete g_audioState.controlThread;
            g_audioState.controlThread = nullptr;
        }

        {
            std::lock_guard<std::mutex> lock(g_stateMutex);
            for (int iface : g_audioState.claimedInterfaces) {
                int rr = libusb_release_interface(g_audioState.usbHandle, iface);
                if (rr != 0 && rr != LIBUSB_ERROR_NO_DEVICE && rr != LIBUSB_ERROR_NOT_FOUND)
                    LOGE("libusb_release_interface error: %s", libusb_error_name(rr));
            }
            g_audioState.claimedInterfaces.clear();
            g_audioState.supportedBitDepths.clear();
            g_audioState.supportedSampleRates.clear();
        }
        libusb_close(g_audioState.usbHandle);
        g_audioState.usbHandle = nullptr;
        g_audioState.usbFd = -1;

        g_audioState.subframeSize.store(0);
        g_audioState.negotiatedBitResolution.store(0);
        g_audioState.epFeedback = 0;
        g_audioState.isAsync.store(false, std::memory_order_release);
        g_audioState.epFeedbackBInterval = 0;
        g_audioState.epFeedbackMaxPkt = 0;
        g_audioState.clearHaltPending.store(false);
        g_audioState.lastCompressorGainDb.store(0.0f);
        g_audioState.lastLimiterGainReductionDb.store(0.0f, std::memory_order_relaxed);
        g_audioState.lastPeqEffective.store(false, std::memory_order_relaxed);
        g_audioState.lastCompEffective.store(false, std::memory_order_relaxed);
        g_audioState.bitPerfectDirectPassActive.store(false, std::memory_order_relaxed);
        g_audioState.isMlockActive.store(false, std::memory_order_release);
        g_audioState.isRtSchedFifoActive.store(false, std::memory_order_release);
        g_audioState.activeIsoPacketsPerTransfer.store(0, std::memory_order_release);
        g_audioState.sourceIsFloatPcm.store(false, std::memory_order_release);
        g_audioState.sourceIsFloatPcmNext.store(false, std::memory_order_release);
        g_audioState.compressorState.requestStateReset();
        g_audioState.dspPipeline.resetRuntimeState(0);
        g_audioState.sampleRate.store(0);
        g_audioState.channels.store(0);
        g_audioState.currentAltSetting.store(0);
        g_audioState.lastActiveAltSetting.store(0);
        g_audioState.isAutoSuspending.store(false);
        g_audioState.resetErrorCounters();
        g_audioState.hasValidatedRate.store(false);
        g_audioState.isPlaying.store(false);
        g_audioState.isSwapping.store(false);
        g_audioState.swappingZeroUrbCount.store(0);
        g_audioState.isSwappingAck.store(false);
        g_audioState.lastIsoPacketTimeNs.store(0);
        g_audioState.isWarmingUp.store(false);
        g_audioState.warmupSilenceFrames.store(0);
        g_audioState.isHardwareVolumeActive.store(false);
        g_audioState.isHardwareVolumeSupported.store(false);
        g_audioState.appliedHardwareDb.store(0.0f);
        g_audioState.pendingHwToDspDrain.store(false);
        g_audioState.volumeMasterSupported.store(false);
        g_audioState.volumePerChannelSupported.store(false);
        g_audioState.featureUnitId.store(-1);
        g_audioState.currentFilePath = "";
        g_audioState.nextFilePath = "";
        g_audioState.hasNextTrack.store(false);
        g_audioState.totalFrames.store(0);
        g_audioState.decodedFrames.store(0);
        g_audioState.pendingSeekSeconds.store(-1.0);
        g_audioState.pcmIndex.store(0);

        if (!g_audioState.pcmBuffer.empty()) {
            munlock(g_audioState.pcmBuffer.data(), g_audioState.pcmBuffer.size() * sizeof(int32_t));
            g_audioState.pcmBuffer.clear();
        }
        if (!g_audioState.pcmBufferNext.empty()) {
            munlock(g_audioState.pcmBufferNext.data(), g_audioState.pcmBufferNext.size() * sizeof(int32_t));
            g_audioState.pcmBufferNext.clear();
        }

        if (g_audioState.callbackObj != nullptr && g_jvm != nullptr) {
            JNIEnv *env = nullptr;
            bool needDetach = false;
            if (g_jvm->GetEnv((void **)&env, JNI_VERSION_1_6) == JNI_EDETACHED) {
                if (g_jvm->AttachCurrentThread(&env, NULL) == 0) needDetach = true;
            }
            if (env != nullptr) {
                env->DeleteGlobalRef(g_audioState.callbackObj);
                g_audioState.callbackObj = nullptr;
                if (needDetach) g_jvm->DetachCurrentThread();
            }
        }
        LOGI("[Thread] Cleanup finished successfully in closeUsbDac");
    }
}

void close_usb_dac_if_fd_matches_internal(int expected_fd) {
    if (expected_fd >= 0 && g_audioState.usbFd != expected_fd) {
        return;
    }
    close_usb_dac_internal();
}

bool init_usb_dac_internal(int fd) {
    char dbg[512];
    snprintf(dbg, sizeof(dbg), "=== initUsbDac(FD=%d) START ===", fd);
    record_usb_diag(dbg);

    if (g_audioState.usbHandle != nullptr) {
        if (g_audioState.usbFd == fd) {
            record_usb_diag("initUsbDac: usbHandle != nullptr with identical FD. Preserving existing connection.");
            return true;
        }
        snprintf(dbg, sizeof(dbg), "initUsbDac: Replacing previous connection (old FD=%d -> new FD=%d)", g_audioState.usbFd, fd);
        record_usb_diag(dbg);
        close_usb_dac_internal();
    }

    if (!g_audioState.orphanTransfers.empty()) {
        snprintf(dbg, sizeof(dbg), "Cleaning up %zu orphan transfers from previous deadlocks.", g_audioState.orphanTransfers.size());
        record_usb_diag(dbg);
        for (auto t : g_audioState.orphanTransfers) {
            if (t) {
                free(t->buffer);
                libusb_free_transfer(t);
            }
        }
        g_audioState.orphanTransfers.clear();
    }

    if (g_audioState.usbContext == nullptr) {
        libusb_set_option(nullptr, LIBUSB_OPTION_NO_DEVICE_DISCOVERY, 1);
        const struct libusb_init_option options[] = {
            { LIBUSB_OPTION_NO_DEVICE_DISCOVERY, { .ival = 1 } }
        };
        int init_res = libusb_init_context(&g_audioState.usbContext, options, 1);
        snprintf(dbg, sizeof(dbg), "libusb_init_context(NO_DEVICE_DISCOVERY) -> %d (%s)", init_res, libusb_error_name(init_res));
        record_usb_diag(dbg);
        if (init_res < 0) {
            init_res = libusb_init(&g_audioState.usbContext);
            snprintf(dbg, sizeof(dbg), "Fallback libusb_init() -> %d (%s)", init_res, libusb_error_name(init_res));
            record_usb_diag(dbg);
            if (init_res < 0) {
                record_usb_diag("FATAL: libusb_init_context failed!");
                return false;
            }
        }
    } else {
        record_usb_diag("libusb_init: Reusing existing usbContext.");
    }

    int wrap_res = libusb_wrap_sys_device(g_audioState.usbContext, (intptr_t)fd, &g_audioState.usbHandle);
    snprintf(dbg, sizeof(dbg), "libusb_wrap_sys_device(FD=%d) -> %d (%s)", fd, wrap_res, libusb_error_name(wrap_res));
    record_usb_diag(dbg);
    if (wrap_res < 0 || g_audioState.usbHandle == nullptr) {
        record_usb_diag("FATAL: libusb_wrap_sys_device failed! Check usbfs/SELinux permissions on FD.");
        return false;
    }
    g_audioState.usbFd = fd;

    libusb_device *dev = libusb_get_device(g_audioState.usbHandle);
    int raw_speed = libusb_get_device_speed(dev);
    int dev_speed = raw_speed;
    struct libusb_device_descriptor dev_desc;
    if (libusb_get_device_descriptor(dev, &dev_desc) == 0) {
        if (dev_speed == LIBUSB_SPEED_UNKNOWN && dev_desc.bcdUSB >= 0x0200) {
            dev_speed = LIBUSB_SPEED_HIGH;
        }
    }
    int dev_fps = (dev_speed == LIBUSB_SPEED_HIGH || dev_speed == LIBUSB_SPEED_SUPER || dev_speed == 5) ? 8000 : 1000;
    g_audioState.usb_frames_per_sec.store(dev_fps);
    snprintf(dbg, sizeof(dbg), "Device speed=%d (initial_resolved=%d) -> default usb_frames_per_sec=%d", raw_speed, dev_speed, dev_fps);
    record_usb_diag(dbg);

    struct libusb_config_descriptor *config = nullptr;
    int act_cfg_res = libusb_get_active_config_descriptor(dev, &config);
    snprintf(dbg, sizeof(dbg), "libusb_get_active_config_descriptor() -> %d (%s)", act_cfg_res, libusb_error_name(act_cfg_res));
    record_usb_diag(dbg);

    if (act_cfg_res < 0 || config == nullptr) {
        int cfg0_res = libusb_get_config_descriptor(dev, 0, &config);
        snprintf(dbg, sizeof(dbg), "libusb_get_config_descriptor(idx=0) -> %d (%s)", cfg0_res, libusb_error_name(cfg0_res));
        record_usb_diag(dbg);
        if (cfg0_res < 0 || config == nullptr) {
            record_usb_diag("FATAL: Failed to get any USB config descriptor!");
            libusb_close(g_audioState.usbHandle);
            g_audioState.usbHandle = nullptr;
            return false;
        }
        int set_cfg = libusb_set_configuration(g_audioState.usbHandle, config->bConfigurationValue);
        snprintf(dbg, sizeof(dbg), "libusb_set_configuration(%d) -> %d (%s)", config->bConfigurationValue, set_cfg, libusb_error_name(set_cfg));
        record_usb_diag(dbg);
    }

    snprintf(dbg, sizeof(dbg), "Active Config: bConfigurationValue=%d, bNumInterfaces=%d", config->bConfigurationValue, config->bNumInterfaces);
    record_usb_diag(dbg);

    g_audioState.uacVersion = 1;
    g_audioState.featureUnitId = -1;
    g_audioState.clockSourceId = -1;
    g_audioState.clockSelectorId = -1;
    g_audioState.clockSelectorPin = 1;
    g_audioState.sourceBitDepthNext.store(0);
    g_audioState.sourceIsFloatPcm.store(false);
    g_audioState.sourceIsFloatPcmNext.store(false);
    g_audioState.isHardwareVolumeActive.store(false);
    g_audioState.isHardwareVolumeSupported.store(false);
    g_audioState.volumeMasterSupported.store(false);
    g_audioState.volumePerChannelSupported.store(false);
    g_audioState.appliedHardwareDb.store(0.0f);
    g_audioState.pendingHwToDspDrain.store(false);
    g_audioState.deviceWedged.store(false);
    g_audioState.isSwapping.store(false);
    g_audioState.swappingZeroUrbCount.store(0);
    g_audioState.isSwappingAck.store(false);
    g_audioState.lastIsoPacketTimeNs.store(0);
    g_audioState.sampleRateUnverified.store(false);
    g_audioState.currentAltSetting.store(0);
    g_audioState.lastActiveAltSetting.store(0);
    g_audioState.isAutoSuspending.store(false);
    g_audioState.negotiatedBitResolution.store(0);
    g_audioState.epFeedback = 0;
    g_audioState.isAsync.store(false, std::memory_order_release);
    g_audioState.epFeedbackBInterval = 0;
    g_audioState.epFeedbackMaxPkt = 0;
    g_audioState.clearHaltPending.store(false);
    g_audioState.lastCompressorGainDb.store(0.0f);
    g_audioState.compressorState.requestStateReset();
    g_audioState.dspPipeline.resetRuntimeState(0);
    g_audioState.resetErrorCounters();
    g_audioState.volumeChannel = 0;

    struct ClockSourceCandidate { int id; uint8_t bmControls; };
    struct ClockSelectorCandidate { int id; std::vector<int> pins; };
    struct FeatureUnitCandidate { int id; int sourceId; int volumeChannel; bool masterSupported; bool perChannelSupported; };

    std::vector<ClockSourceCandidate> clockSources;
    std::vector<ClockSelectorCandidate> clockSelectors;
    std::vector<FeatureUnitCandidate> featureUnits;
    int playbackInputTerminalId = -1, playbackInputClockId = -1;
    int playbackOutputSourceId = -1, playbackOutputClockId = -1;

    for (int i = 0; i < config->bNumInterfaces; i++) {
        for (int j = 0; j < config->interface[i].num_altsetting; j++) {
            const struct libusb_interface_descriptor *alt = &config->interface[i].altsetting[j];
            if (alt->bInterfaceClass == 1 && alt->bInterfaceSubClass == 1) {
                g_audioState.acInterfaceNum = alt->bInterfaceNumber;
                int pos = 0;
                while (pos + 2 < alt->extra_length) {
                    int len = alt->extra[pos];
                    if (len < 3 || pos + len > alt->extra_length) break;
                    int d_type = alt->extra[pos + 1];
                    int subtype = alt->extra[pos + 2];
                    if (d_type == 0x24) {
                        if (subtype == 0x01 && len >= 6) {
                            g_audioState.uacVersion.store(
                                (alt->extra[pos + 3] == 0x00 && alt->extra[pos + 4] == 0x02) ? 2 : 1);
                        } else if (subtype == 0x02 && len >= 8) {
                            int termId = alt->extra[pos + 3];
                            uint16_t termType = alt->extra[pos + 4] | (alt->extra[pos + 5] << 8);
                            if (termType == 0x0101 && playbackInputTerminalId == -1) {
                                playbackInputTerminalId = termId;
                                if (g_audioState.uacVersion.load() == 2 && len >= 9) playbackInputClockId = alt->extra[pos + 7];
                            }
                        } else if (subtype == 0x03 && len >= 9) {
                            uint16_t termType = alt->extra[pos + 4] | (alt->extra[pos + 5] << 8);
                            int srcId = alt->extra[pos + 7];
                            if (termType != 0x0101 && playbackOutputSourceId == -1) {
                                playbackOutputSourceId = srcId;
                                if (g_audioState.uacVersion.load() == 2 && len >= 10) playbackOutputClockId = alt->extra[pos + 8];
                            }
                        } else if (subtype == 0x06) {
                            int unitId = alt->extra[pos + 3];
                            int srcId = (len >= 5) ? alt->extra[pos + 4] : -1;
                            bool masterVol = false, ch1Vol = false;
                            if (g_audioState.uacVersion.load() == 1) {
                                int bControlSize = (len >= 6) ? alt->extra[pos + 5] : 1;
                                if (bControlSize <= 0) bControlSize = 1;
                                int masterPos = pos + 6;
                                uint8_t masterControls = (masterPos < pos + len) ? alt->extra[masterPos] : 0;
                                int ch1Pos = masterPos + bControlSize;
                                uint8_t ch1Controls = (ch1Pos < pos + len) ? alt->extra[ch1Pos] : 0;
                                int numChannels = (len > 7 && bControlSize > 0) ? ((len - 7) / bControlSize) : 0;
                                masterVol = (masterControls & 0x02) != 0;
                                ch1Vol = (numChannels >= 1) && ((ch1Controls & 0x02) != 0);
                            } else {
                                int masterPos = pos + 5;
                                uint8_t masterControls = (masterPos < pos + len) ? alt->extra[masterPos] : 0;
                                int ch1Pos = masterPos + 4;
                                uint8_t ch1Controls = (ch1Pos < pos + len) ? alt->extra[ch1Pos] : 0;
                                int numChannels = (len >= 9) ? ((len - 5) / 4 - 1) : 0;
                                masterVol = (masterControls & 0x0C) != 0;
                                ch1Vol = (numChannels >= 1) && ((ch1Controls & 0x0C) != 0);
                            }
                            featureUnits.push_back({unitId, srcId, masterVol ? 0 : (ch1Vol ? 1 : 0), masterVol, ch1Vol});
                        } else if (subtype == 0x0A && g_audioState.uacVersion.load() == 2) {
                            clockSources.push_back({alt->extra[pos + 3], (pos + 6 <= pos + len) ? alt->extra[pos + 5] : (uint8_t)0});
                        } else if (subtype == 0x0B && g_audioState.uacVersion.load() == 2) {
                            uint8_t clockSelId = alt->extra[pos + 3];
                            uint8_t numPins = (pos + 4 < pos + len) ? alt->extra[pos + 4] : 0;
                            std::vector<int> pins;
                            for (int p = 0; p < numPins && pos + 5 + p < pos + len; p++) pins.push_back(alt->extra[pos + 5 + p]);
                            clockSelectors.push_back({clockSelId, pins});
                            LOGI("USBExclusive: Found CLOCK_SELECTOR ID=%d with %d input pins", clockSelId, numPins);
                        }
                    }
                    pos += len;
                }
            }
        }
    }

    if (!featureUnits.empty()) {
        FeatureUnitCandidate chosenFu = featureUnits[0];
        for (const auto &fu : featureUnits) {
            if ((playbackOutputSourceId != -1 && fu.id == playbackOutputSourceId) ||
                (playbackInputTerminalId != -1 && fu.sourceId == playbackInputTerminalId)) {
                chosenFu = fu;
                break;
            }
        }
        g_audioState.featureUnitId.store(chosenFu.id);
        g_audioState.volumeChannel.store(chosenFu.volumeChannel);
        g_audioState.volumeMasterSupported.store(chosenFu.masterSupported);
        g_audioState.volumePerChannelSupported.store(chosenFu.perChannelSupported);
        g_audioState.isHardwareVolumeSupported.store(chosenFu.masterSupported || chosenFu.perChannelSupported);
    } else {
        g_audioState.featureUnitId.store(-1);
        g_audioState.volumeChannel.store(0);
        g_audioState.volumeMasterSupported.store(false);
        g_audioState.volumePerChannelSupported.store(false);
        g_audioState.isHardwareVolumeSupported.store(false);
    }

    if (g_audioState.uacVersion.load() == 2 && !clockSources.empty()) {
        int targetClockEntity = (playbackInputClockId != -1) ? playbackInputClockId : playbackOutputClockId;
        for (const auto &csel : clockSelectors) {
            if (csel.id == targetClockEntity || targetClockEntity == -1) {
                g_audioState.clockSelectorId.store(csel.id);
                g_audioState.clockSelectorPin.store(1);
                if (csel.id == targetClockEntity && !csel.pins.empty()) targetClockEntity = csel.pins[0];
                break;
            }
        }
        ClockSourceCandidate chosenCs = clockSources[0];
        for (const auto &cs : clockSources) {
            if (cs.id == targetClockEntity) { chosenCs = cs; break; }
        }
        g_audioState.clockSourceId.store(chosenCs.id);
        g_audioState.clockSourceProgrammable.store((chosenCs.bmControls & 0x03) != 0);
        snprintf(dbg, sizeof(dbg),
                 "UAC2 AudioControl resolved: clockSourceId=%d bmControls=0x%02X (total=%zu, inClk=%d, outClk=%d), featureUnitId=%d (total=%zu)",
                 chosenCs.id, chosenCs.bmControls, clockSources.size(), playbackInputClockId, playbackOutputClockId,
                 g_audioState.featureUnitId.load(), featureUnits.size());
        record_usb_diag(dbg);
    }

    if (g_audioState.controlThread != nullptr && g_audioState.controlThread->joinable()) {
        g_audioState.stopControlThread.store(true);
        g_controlCv.notify_all();
        g_audioState.controlThread->join();
        delete g_audioState.controlThread;
    }
    g_audioState.stopControlThread.store(false);
    while (!g_controlQueue.empty()) g_controlQueue.pop();
    g_audioState.controlThread = new std::thread(control_thread_func);

    int as_interface = -1, as_altsetting = -1, max_packet_size = 0;
    uint8_t ep_out = 0;
    AltSettingInfo init_selected_alt{};
    bool has_init_selected_alt = false;

    {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        g_audioState.validAlts.clear();
        g_audioState.supportedBitDepths.clear();
        g_audioState.supportedSampleRates.clear();
    }
    g_audioState.sampleRateQuerySuccess = false;
    {
        std::lock_guard<std::mutex> lock(g_audioState.refusedHistoryMutex);
        g_audioState.refusedTrackHistory.clear();
    }

    std::set<int> bitDepthSet;
    std::set<uint32_t> sampleRateSet;

    for (int i = 0; i < config->bNumInterfaces; i++) {
        for (int j = 0; j < config->interface[i].num_altsetting; j++) {
            const struct libusb_interface_descriptor *alt = &config->interface[i].altsetting[j];
            if (alt->bInterfaceClass == 1 && alt->bInterfaceSubClass == 2) {
                AltAudioFormatInfo fmt = parse_alt_audio_format(alt, g_audioState.uacVersion.load());
                if (!fmt.is_pcm) {
                    snprintf(dbg, sizeof(dbg), "  Alt[iface=%d, alt=%d]: Skipping non-PCM altsetting", alt->bInterfaceNumber, alt->bAlternateSetting);
                    record_usb_diag(dbg);
                    continue;
                }
                int subframe_size = fmt.subframe_size;

                for (int k = 0; k < alt->bNumEndpoints; k++) {
                    if ((alt->endpoint[k].bEndpointAddress & 0x80) == 0 && (alt->endpoint[k].bmAttributes & 0x03) == 1) {
                        bitDepthSet.insert(subframe_size * 8);
                        if (g_audioState.uacVersion.load() == 1) {
                            for (auto r : get_uac1_sample_rates(alt)) sampleRateSet.insert(r);
                        }
                        uint16_t raw_wMax = alt->endpoint[k].wMaxPacketSize;
                        int pk_size = static_cast<int>(raw_wMax & 0x07FF) * (1 + static_cast<int>((raw_wMax >> 11) & 0x03));
                        if (pk_size <= 0) pk_size = libusb_get_max_iso_packet_size(dev, alt->endpoint[k].bEndpointAddress);
                        if (pk_size <= 0) pk_size = 1024;

                        uint8_t ep_addr = alt->endpoint[k].bEndpointAddress;
                        uint8_t ep_sync = alt->endpoint[k].bSynchAddress;
                        bool is_async = ((alt->endpoint[k].bmAttributes & 0x0C) == 0x04);
                        uint8_t ep_bInterval = alt->endpoint[k].bInterval;
                        int effective_speed = resolve_effective_usb_speed(dev, g_audioState.usbHandle, g_audioState.uacVersion.load(), sampleRateSet);
                        int alt_fps = 1000;
                        if (effective_speed == LIBUSB_SPEED_HIGH || effective_speed == LIBUSB_SPEED_SUPER || effective_speed == 5) {
                            int shift = (ep_bInterval >= 1 && ep_bInterval <= 16) ? (ep_bInterval - 1) : 0;
                            alt_fps = 8000 / (1 << shift);
                            if (alt_fps < 125) alt_fps = 8000;
                        }

                        uint8_t ep_fb = 0, ep_fb_bInterval = 0;
                        int ep_fb_max_pkt = 0;
                        for (int fb_idx = 0; fb_idx < alt->bNumEndpoints; fb_idx++) {
                            const auto &ep = alt->endpoint[fb_idx];
                            if (((ep.bEndpointAddress & 0x80) != 0) && ((ep.bmAttributes & 0x03) == 0x01)) {
                                int fb_pkt = static_cast<int>(ep.wMaxPacketSize & 0x07FF);
                                if (((ep_sync != 0 && ep.bEndpointAddress == ep_sync) || ((ep.bmAttributes & 0x30) == 0x10)) && fb_pkt > 0 && fb_pkt <= 8) {
                                    ep_fb = ep.bEndpointAddress; ep_fb_bInterval = ep.bInterval; ep_fb_max_pkt = fb_pkt; break;
                                }
                            }
                        }
                        if (ep_fb == 0 && ep_sync != 0) {
                            ep_fb = ep_sync;
                            ep_fb_bInterval = (effective_speed == LIBUSB_SPEED_HIGH || effective_speed == LIBUSB_SPEED_SUPER || effective_speed == 5) ? 4 : 1;
                            ep_fb_max_pkt = (g_audioState.uacVersion.load() == 2) ? 4 : 3;
                        }
                        g_audioState.validAlts.push_back({alt->bInterfaceNumber, alt->bAlternateSetting, ep_addr, pk_size, subframe_size, ep_fb, is_async, alt_fps, fmt.bit_resolution, fmt.num_channels, ep_fb_bInterval, ep_fb_max_pkt});
                        snprintf(dbg, sizeof(dbg), "  Alt[iface=%d, alt=%d]: ep=0x%02X maxPkt=%d sf=%d (%d/%d-bit, %dch) fps=%d async=%d fb=0x%02X",
                                 alt->bInterfaceNumber, alt->bAlternateSetting, ep_addr, pk_size, subframe_size, fmt.bit_resolution, subframe_size * 8, fmt.num_channels, alt_fps, is_async ? 1 : 0, ep_fb);
                        record_usb_diag(dbg);
                    }
                }
            }
        }
    }

    { std::lock_guard<std::mutex> lock(g_stateMutex); g_audioState.supportedBitDepths.assign(bitDepthSet.begin(), bitDepthSet.end()); }
    snprintf(dbg, sizeof(dbg), "Valid streaming altsettings found: %zu", g_audioState.validAlts.size());
    record_usb_diag(dbg);

    int source_bytes = std::max(2, std::min(4, g_audioState.sourceBitDepth.load() / 8));
    AltSettingInfo best_alt{};
    if (select_best_altsetting(source_bytes, best_alt)) {
        as_interface = best_alt.interface_num;
        as_altsetting = best_alt.altsetting;
        ep_out = best_alt.ep_out;
        max_packet_size = best_alt.max_packet_size;
        init_selected_alt = best_alt;
        has_init_selected_alt = true;
        if (best_alt.packets_per_sec > 0) g_audioState.usb_frames_per_sec.store(best_alt.packets_per_sec);
    }

    if (as_interface == -1 || ep_out == 0) {
        record_usb_diag("FATAL: No valid audio streaming endpoint found!");
        libusb_free_config_descriptor(config); libusb_close(g_audioState.usbHandle); g_audioState.usbHandle = nullptr; return false;
    }

    libusb_set_auto_detach_kernel_driver(g_audioState.usbHandle, 1);
    { std::lock_guard<std::mutex> lock(g_stateMutex); g_audioState.claimedInterfaces.clear(); }

    for (int i = 0; i < config->bNumInterfaces; i++) {
        for (int j = 0; j < config->interface[i].num_altsetting; j++) {
            const struct libusb_interface_descriptor *alt = &config->interface[i].altsetting[j];
            if (alt->bInterfaceClass == 1) {
                int iface_num = alt->bInterfaceNumber;
                if (std::find(g_audioState.claimedInterfaces.begin(), g_audioState.claimedInterfaces.end(), iface_num) == g_audioState.claimedInterfaces.end()) {
                    int detach_res = libusb_detach_kernel_driver(g_audioState.usbHandle, iface_num);
                    int claim_res = libusb_claim_interface(g_audioState.usbHandle, iface_num);
                    int ioctl_res = -999, ioctl_errno = 0;
                    if (claim_res == LIBUSB_ERROR_BUSY) {
                        ioctl(fd, USBDEVFS_RELEASEINTERFACE, &iface_num);
                        claim_res = libusb_claim_interface(g_audioState.usbHandle, iface_num);
                        if (claim_res == LIBUSB_ERROR_BUSY) {
                            struct usbdevfs_disconnect_claim dc{}; dc.interface = (unsigned int)iface_num;
                            ioctl_res = ioctl(fd, USBDEVFS_DISCONNECT_CLAIM, &dc);
                            if (ioctl_res != 0) ioctl_errno = errno;
                            claim_res = libusb_claim_interface(g_audioState.usbHandle, iface_num);
                        }
                    }
                    snprintf(dbg, sizeof(dbg), " Claim Iface %d: detach=%d (%s), claim=%d (%s), ioctl_dc=%d (errno=%d)",
                             iface_num, detach_res, libusb_error_name(detach_res), claim_res, libusb_error_name(claim_res), ioctl_res, ioctl_errno);
                    record_usb_diag(dbg);
                    if (claim_res == 0) { std::lock_guard<std::mutex> lock(g_stateMutex); g_audioState.claimedInterfaces.push_back(iface_num); }
                }
            }
        }
    }

    if (g_audioState.uacVersion.load() == 2 && g_audioState.clockSourceId != -1) {
        std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
        if (g_audioState.clockSelectorId.load() != -1) {
            uint8_t pin = (uint8_t)g_audioState.clockSelectorPin.load();
            libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                                    (g_audioState.clockSelectorId.load() << 8) | g_audioState.acInterfaceNum.load(), &pin, 1, 500);
        }
        auto parse_uac2_range_buf = [&](const unsigned char *range_buf, int r, std::set<uint32_t> &outRates) -> int {
            if (r < 2) return 0;
            int num_subranges = range_buf[0] | (range_buf[1] << 8);
            for (int s = 0; s < num_subranges; s++) {
                int offset = 2 + (s * 12);
                if (offset + 11 < r) {
                    uint32_t sr_min = range_buf[offset] | (range_buf[offset+1] << 8) | (range_buf[offset+2] << 16) | (range_buf[offset+3] << 24);
                    uint32_t sr_max = range_buf[offset+4] | (range_buf[offset+5] << 8) | (range_buf[offset+6] << 16) | (range_buf[offset+7] << 24);
                    uint32_t sr_res = range_buf[offset+8] | (range_buf[offset+9] << 8) | (range_buf[offset+10] << 16) | (range_buf[offset+11] << 24);
                    if (sr_res == 0 || sr_min == sr_max) { if (sr_min > 0) outRates.insert(sr_min); }
                    else if (sr_res <= 100) {
                        static const uint32_t std_rates[] = {44100, 48000, 88200, 96000, 176400, 192000, 352800, 384000, 705600, 768000};
                        for (uint32_t rate : std_rates) if (rate >= sr_min && rate <= sr_max) outRates.insert(rate);
                        if (sr_min > 0) outRates.insert(sr_min); if (sr_max > 0) outRates.insert(sr_max);
                    } else {
                        for (uint32_t freq = sr_min; freq <= sr_max; freq += sr_res) if (freq > 0) outRates.insert(freq);
                        if (sr_max > 0) outRates.insert(sr_max);
                    }
                }
            }
            return num_subranges;
        };
        auto query_clock_rates = [&](int clkId, std::set<uint32_t> &outRates) -> bool {
            unsigned char range_buf[256] = {0};
            int r = -1;
            int num_subranges = 0;
            for (int retry = 0; retry < 2; retry++) {
                r = libusb_control_transfer(g_audioState.usbHandle, 0xA1, 0x02, (0x01 << 8),
                                            (clkId << 8) | g_audioState.acInterfaceNum.load(), range_buf, sizeof(range_buf), 1000);
                if (r >= 2 || r == LIBUSB_ERROR_NO_DEVICE || r == LIBUSB_ERROR_PIPE || r == LIBUSB_ERROR_INVALID_PARAM) break;
                std::this_thread::sleep_for(std::chrono::milliseconds(50));
            }
            if (r < 2 && r != LIBUSB_ERROR_NO_DEVICE) {
                unsigned char hdr[2] = {0, 0};
                int rHdr = libusb_control_transfer(g_audioState.usbHandle, 0xA1, 0x02, (0x01 << 8),
                                                   (clkId << 8) | g_audioState.acInterfaceNum.load(), hdr, 2, 1000);
                if (rHdr == 2) {
                    int expectedSubranges = hdr[0] | (hdr[1] << 8);
                    int reqLen = std::min<int>(sizeof(range_buf), 2 + expectedSubranges * 12);
                    if (reqLen > 2) {
                        r = libusb_control_transfer(g_audioState.usbHandle, 0xA1, 0x02, (0x01 << 8),
                                                    (clkId << 8) | g_audioState.acInterfaceNum.load(), range_buf, reqLen, 1000);
                    }
                }
            }
            if (r >= 2) {
                num_subranges = parse_uac2_range_buf(range_buf, r, outRates);
            }
            snprintf(dbg, sizeof(dbg), "UAC2 Clock RANGE(clk=%d): res=%d subranges=%d parsedRates=%zu",
                     clkId, r, num_subranges, outRates.size());
            record_usb_diag(dbg);
            return !outRates.empty();
        };
        if (query_clock_rates(g_audioState.clockSourceId.load(), sampleRateSet)) g_audioState.sampleRateQuerySuccess = true;
        else for (const auto &cs : clockSources) {
            if (cs.id != g_audioState.clockSourceId.load() && query_clock_rates(cs.id, sampleRateSet)) {
                g_audioState.clockSourceId.store(cs.id);
                g_audioState.clockSourceProgrammable.store((cs.bmControls & 0x03) != 0);
                g_audioState.sampleRateQuerySuccess = true;
                snprintf(dbg, sizeof(dbg), "UAC2 Clock fallback selected clk=%d (bmControls=0x%02X)", cs.id, cs.bmControls);
                record_usb_diag(dbg);
                break;
            }
        }
        if (!g_audioState.sampleRateQuerySuccess) {
            uint8_t curBuf[4] = {0};
            int rCur = libusb_control_transfer(g_audioState.usbHandle, 0xA1, 0x01, (0x01 << 8),
                                               (g_audioState.clockSourceId.load() << 8) | g_audioState.acInterfaceNum.load(), curBuf, 4, 500);
            uint32_t curSr = (rCur >= 4) ? (curBuf[0] | (curBuf[1] << 8) | (curBuf[2] << 16) | (curBuf[3] << 24)) : 0;
            if (curSr > 0) g_audioState.lastKnownGoodSampleRate.store(curSr);
            snprintf(dbg, sizeof(dbg), "UAC2 Clock RANGE unavailable; GET_CUR(clk=%d) res=%d sr=%u",
                     g_audioState.clockSourceId.load(), rCur, curSr);
            record_usb_diag(dbg);
        }
    } else if (g_audioState.uacVersion.load() == 1 && !sampleRateSet.empty()) {
        g_audioState.sampleRateQuerySuccess = true;
    }

    {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        g_audioState.supportedSampleRates.assign(sampleRateSet.begin(), sampleRateSet.end());
    }
    {
        std::string rateListStr;
        for (uint32_t r : sampleRateSet) {
            if (!rateListStr.empty()) rateListStr += ",";
            rateListStr += std::to_string(r);
            if (rateListStr.size() > 140) { rateListStr += ",..."; break; }
        }
        snprintf(dbg, sizeof(dbg), "SampleRates: querySuccess=%d, count=%zu [%s]",
                 g_audioState.sampleRateQuerySuccess ? 1 : 0, sampleRateSet.size(), rateListStr.c_str());
        record_usb_diag(dbg);
    }
    libusb_free_config_descriptor(config);

    if (std::find(g_audioState.claimedInterfaces.begin(), g_audioState.claimedInterfaces.end(), as_interface) == g_audioState.claimedInterfaces.end()) {
        struct usbdevfs_disconnect_claim dc{}; dc.interface = (unsigned int)as_interface;
        int ioctl_res = ioctl(fd, USBDEVFS_DISCONNECT_CLAIM, &dc);
        int claim_res = libusb_claim_interface(g_audioState.usbHandle, as_interface);
        if (ioctl_res == 0 || claim_res == 0) { std::lock_guard<std::mutex> lock(g_stateMutex); g_audioState.claimedInterfaces.push_back(as_interface); }
    }

    if (std::find(g_audioState.claimedInterfaces.begin(), g_audioState.claimedInterfaces.end(), as_interface) == g_audioState.claimedInterfaces.end()) {
        for (int iface : g_audioState.claimedInterfaces) libusb_release_interface(g_audioState.usbHandle, iface);
        g_audioState.claimedInterfaces.clear(); libusb_close(g_audioState.usbHandle); g_audioState.usbHandle = nullptr; return false;
    }

    int alt0_res = libusb_set_interface_alt_setting(g_audioState.usbHandle, as_interface, 0);
    snprintf(dbg, sizeof(dbg), "libusb_set_interface_alt_setting(iface=%d, alt=0) -> %d (%s)", as_interface, alt0_res, libusb_error_name(alt0_res));
    record_usb_diag(dbg);

    g_audioState.usbAudioInterface = as_interface; g_audioState.epAddress = ep_out; g_audioState.maxPacketSize = max_packet_size;
    if (has_init_selected_alt) {
        g_audioState.epFeedback = init_selected_alt.ep_feedback;
        g_audioState.isAsync.store(init_selected_alt.is_async, std::memory_order_release);
        g_audioState.epFeedbackBInterval = init_selected_alt.ep_feedback_bInterval;
        g_audioState.epFeedbackMaxPkt = init_selected_alt.ep_feedback_max_pkt;
        g_audioState.negotiatedBitResolution.store(init_selected_alt.bit_resolution);
    }

    g_audioState.isForceSoftwareVolume.store(false);
    struct libusb_device_descriptor desc;
    if (libusb_get_device_descriptor(dev, &desc) == 0) {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        g_audioState.dacVid.store(desc.idVendor); g_audioState.dacPid.store(desc.idProduct);
        g_audioState.dacProductName = ""; g_audioState.dacManufacturerName = "";
        unsigned char sbuf[256];
        if (desc.iProduct > 0) {
            int n = libusb_get_string_descriptor_ascii(g_audioState.usbHandle, desc.iProduct, sbuf, sizeof(sbuf));
            if (n > 0) g_audioState.dacProductName = std::string(reinterpret_cast<char*>(sbuf), n);
        }
        if (desc.iManufacturer > 0) {
            int n = libusb_get_string_descriptor_ascii(g_audioState.usbHandle, desc.iManufacturer, sbuf, sizeof(sbuf));
            if (n > 0) g_audioState.dacManufacturerName = std::string(reinterpret_cast<char*>(sbuf), n);
        }
    }

    probe_hardware_volume_range();

    snprintf(dbg, sizeof(dbg), "=== initUsbDac SUCCESS: VID=%04X, PID=%04X, Product='%s', Manufacturer='%s', UAC=%d, Claimed=%zu ifaces ===",
             g_audioState.dacVid.load(), g_audioState.dacPid.load(), g_audioState.dacProductName.c_str(),
             g_audioState.dacManufacturerName.c_str(), g_audioState.uacVersion.load(), g_audioState.claimedInterfaces.size());
    record_usb_diag(dbg);

    (void)as_altsetting;
    return true;
}
