#include "AudioStreamer.h"
#include "AudioEngineState.h"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <pthread.h>
#include <sched.h>
#include <sys/mman.h>
#include <sys/prctl.h>
#include <sys/resource.h>
#include <thread>
#include <unistd.h>
#include <vector>

static inline void request_endpoint_clear_halt_async(uint8_t ep) {
    if (ep == 0 || g_audioState.usbHandle == nullptr) return;
    if (g_audioState.clearHaltPending.exchange(true, std::memory_order_acq_rel)) return;
    std::unique_lock<std::mutex> lock(g_controlMutex, std::try_to_lock);
    if (lock.owns_lock()) {
        ControlRequest req;
        req.type = REQ_CLEAR_ENDPOINT_HALT;
        req.endpoint = ep;
        g_controlQueue.push(req);
        g_controlCv.notify_one();
    } else {
        g_audioState.clearHaltPending.store(false, std::memory_order_release);
    }
}

static inline void fill_silence_urb_packets(
    struct libusb_transfer *transfer,
    uint8_t *buffer,
    int num_packets,
    uint32_t base_frames,
    uint32_t remainder_rate,
    uint32_t usb_frames_per_sec
) {
    int data_offset = 0;
    const int bytes_per_frame = g_audioState.channels.load() * g_audioState.subframeSize.load();
    for (int i = 0; i < num_packets; i++) {
        int audio_frames_to_send = static_cast<int>(base_frames);
        g_audioState.iso_fixed_rem += remainder_rate;
        if (g_audioState.iso_fixed_rem >= usb_frames_per_sec) {
            audio_frames_to_send++;
            g_audioState.iso_fixed_rem -= usb_frames_per_sec;
        }
        int bytes_to_send = audio_frames_to_send * bytes_per_frame;
        if (bytes_to_send > g_audioState.maxPacketSize && bytes_per_frame > 0) {
            // Round DOWN to exact whole-frame multiple so stereo channels & MSB/LSB never misalign
            bytes_to_send = (g_audioState.maxPacketSize / bytes_per_frame) * bytes_per_frame;
        }
        std::memset(buffer + data_offset, 0, bytes_to_send);
        transfer->iso_packet_desc[i].length = bytes_to_send;
        data_offset += bytes_to_send;
    }
}

bool start_iso_streaming_thread(const char *thread_name) {
    if (g_audioState.isoThread != nullptr || g_audioState.usbHandle == nullptr) {
        return false;
    }
    if (g_audioState.usb_frames_per_sec.load() <= 0) {
        libusb_device *dev = libusb_get_device(g_audioState.usbHandle);
        if (dev) {
            int dev_speed = libusb_get_device_speed(dev);
            if (dev_speed == LIBUSB_SPEED_UNKNOWN && g_audioState.uacVersion.load() == 2) {
                dev_speed = LIBUSB_SPEED_HIGH;
            }
            int dev_fps = (dev_speed == LIBUSB_SPEED_HIGH || dev_speed == LIBUSB_SPEED_SUPER || dev_speed == 5) ? 8000 : 1000;
            g_audioState.usb_frames_per_sec.store(dev_fps);
        } else {
            g_audioState.usb_frames_per_sec.store((g_audioState.uacVersion.load() == 2) ? 8000 : 1000);
        }
    }
    g_audioState.stopIsoThread.store(false);
    g_audioState.isAutoSuspending.store(false);
    g_audioState.isoThreadStarted.store(false);
    g_audioState.isoThreadExited.store(false);
    g_audioState.stallFaultReported.store(false);
    g_audioState.resetErrorCounters();
    g_audioState.isSwapping.store(false);
    g_audioState.swappingZeroUrbCount.store(0);
    g_audioState.isSwappingAck.store(false);
    g_audioState.lastIsoPacketTimeNs.store(0);

    std::string name_copy = thread_name ? thread_name : "TsrossaIso";
    g_audioState.isoThread = new std::thread([name_copy]() {
        pthread_setname_np(pthread_self(), name_copy.c_str());

        prctl(PR_SET_TIMERSLACK, 1, 0, 0, 0);
        setpriority(PRIO_PROCESS, 0, -20);
        struct sched_param param;
        param.sched_priority = sched_get_priority_max(SCHED_FIFO);
        if (param.sched_priority > 2) param.sched_priority = 2;
        const int schedRc = pthread_setschedparam(pthread_self(), SCHED_FIFO, &param);
        g_audioState.isRtSchedFifoActive.store(schedRc == 0, std::memory_order_release);

        long num_cpus = sysconf(_SC_NPROCESSORS_ONLN);
        cpu_set_t cpuset;
        CPU_ZERO(&cpuset);
        for (int c = 0; c < num_cpus; c++) CPU_SET(c, &cpuset);
        sched_setaffinity(0, sizeof(cpu_set_t), &cpuset);

        // Synopsys DWC3 xHCI FRINDEX hardware boundary <= 2048 microframes
        int req_transfers = g_audioState.isoTransfersCount.load();
        int req_packets = g_audioState.isoPacketsCount.load();
        int fps = g_audioState.usb_frames_per_sec.load();
        if (fps >= 8000) {
            if (req_transfers <= 0 || req_transfers > 32) req_transfers = 24;
            if (req_packets <= 0 || req_packets > 64) req_packets = 64;
        } else if (fps >= 4000) {
            if (req_transfers <= 0 || req_transfers > 24) req_transfers = 20;
            if (req_packets <= 0 || req_packets > 32) req_packets = 32;
        } else {
            if (req_transfers <= 0 || req_transfers > 24) req_transfers = 16;
            if (req_packets <= 0 || req_packets > 16) req_packets = 16;
        }
        int packet_size = g_audioState.maxPacketSize;
        if (packet_size <= 0) packet_size = 1024;

        struct IsoGeometry { int transfers; int packets; };
        std::vector<IsoGeometry> candidates;
        candidates.push_back({req_transfers, req_packets});
        auto append_fallback = [&](int t, int p) {
            for (const auto &existing : candidates) {
                if (existing.transfers == t && existing.packets == p) return;
            }
            if (t <= req_transfers && p <= req_packets && (t < req_transfers || p < req_packets)) {
                candidates.push_back({t, p});
            }
        };
        if (fps >= 4000) {
            append_fallback(16, 32);
            append_fallback(12, 16);
            append_fallback(8, 16);
        } else {
            append_fallback(8, 8);
            append_fallback(4, 4);
        }

        g_audioState.activeIsoTransfers.store(0);
        g_audioState.clearHaltPending.store(false);
        g_audioState.trackHardResetPending.store(true, std::memory_order_release);
        g_audioState.dspPipeline.resetRuntimeState(g_audioState.sampleRate.load());

        uint32_t init_sr = g_audioState.sampleRate.load();
        if (init_sr == 0) init_sr = 44100;
        uint32_t init_fps = static_cast<uint32_t>(fps);
        if (init_fps == 0) init_fps = 8000;
        uint32_t init_base_frames = init_sr / init_fps;
        uint32_t init_remainder = init_sr % init_fps;
        int init_channels = g_audioState.channels.load();
        if (init_channels <= 0) init_channels = 2;
        int init_sf = g_audioState.subframeSize.load();
        if (init_sf <= 0) init_sf = 2;
        const int init_bpf = init_channels * init_sf;

        uint32_t init_rem_acc = 0;
        bool allMlocked = false;

        for (size_t cand_idx = 0; cand_idx < candidates.size(); ++cand_idx) {
            if (g_audioState.stopIsoThread.load() || g_audioState.usbHandle == nullptr) break;
            const int num_transfers = candidates[cand_idx].transfers;
            const int num_packets = candidates[cand_idx].packets;
            g_audioState.activeIsoPacketsPerTransfer.store(num_packets, std::memory_order_release);
            g_audioState.activeIsoTransfers.store(0);
            init_rem_acc = 0;
            int first_sub_err = 0;
            int first_sub_errno = 0;
            int consecutive_sub_failures = 0;
            allMlocked = (num_transfers > 0);

            for (int i = 0; i < num_transfers; i++) {
                struct libusb_transfer *transfer = libusb_alloc_transfer(num_packets);
                uint8_t *buffer = nullptr;
                const size_t buf_bytes = static_cast<size_t>(num_packets) * static_cast<size_t>(packet_size);
                if (posix_memalign((void **)&buffer, 64, buf_bytes) != 0 || buffer == nullptr) {
                    buffer = static_cast<uint8_t *>(calloc(num_packets, packet_size));
                } else {
                    std::memset(buffer, 0, buf_bytes);
                }
                if (transfer == nullptr || buffer == nullptr) {
                    if (buffer) free(buffer);
                    if (transfer) libusb_free_transfer(transfer);
                    allMlocked = false;
                    if (first_sub_err == 0) first_sub_err = LIBUSB_ERROR_NO_MEM;
                    break;
                }
                if (mlock(buffer, buf_bytes) != 0) allMlocked = false;

                libusb_fill_iso_transfer(
                    transfer, g_audioState.usbHandle, g_audioState.epAddress, buffer,
                    static_cast<int>(buf_bytes), num_packets, iso_callback, nullptr, 1000);

                for (int p = 0; p < num_packets; p++) {
                    int audio_frames = static_cast<int>(init_base_frames);
                    init_rem_acc += init_remainder;
                    if (init_rem_acc >= init_fps) {
                        audio_frames++;
                        init_rem_acc -= init_fps;
                    }
                    int bytes_to_send = audio_frames * init_bpf;
                    if (bytes_to_send > packet_size && init_bpf > 0) {
                        bytes_to_send = (packet_size / init_bpf) * init_bpf;
                    }
                    transfer->iso_packet_desc[p].length = bytes_to_send;
                }

                g_audioState.activeIsoTransfers.fetch_add(1);
                errno = 0;
                int sub_res = libusb_submit_transfer(transfer);
                int sub_errno = (sub_res < 0) ? errno : 0;
                if (sub_res < 0) {
                    g_audioState.activeIsoTransfers.fetch_sub(1);
                    munlock(buffer, buf_bytes);
                    free(buffer);
                    libusb_free_transfer(transfer);
                    if (first_sub_err == 0) {
                        first_sub_err = sub_res;
                        first_sub_errno = sub_errno;
                    }
                    consecutive_sub_failures++;
                    if (sub_res == LIBUSB_ERROR_NO_DEVICE || sub_res == LIBUSB_ERROR_NOT_FOUND ||
                        (g_audioState.activeIsoTransfers.load() == 0 && consecutive_sub_failures >= 4)) {
                        break;
                    }
                } else {
                    consecutive_sub_failures = 0;
                    g_audioState.transfers.push_back(transfer);
                }
            }

            if (g_audioState.activeIsoTransfers.load() > 0) {
                char infoBuf[256];
                snprintf(infoBuf, sizeof(infoBuf),
                         "ISO stream started: active=%zu/%d URBs x %d pkts (fallback=%zu, sf=%d, sr=%u, pktSize=%d, ep=0x%02X)",
                         g_audioState.transfers.size(), num_transfers, num_packets,
                         cand_idx, init_sf, init_sr, packet_size, g_audioState.epAddress);
                record_usb_diag(infoBuf);
                break;
            }

            char errBuf[256];
            snprintf(errBuf, sizeof(errBuf),
                     "ISO URB attempt[%zu] failed: %dx%d pkts (pktSize=%d, ep=0x%02X) -> %d (%s, errno=%d)",
                     cand_idx, num_transfers, num_packets, packet_size, g_audioState.epAddress,
                     first_sub_err, libusb_error_name(first_sub_err), first_sub_errno);
            record_usb_diag(errBuf);

            if (first_sub_err == LIBUSB_ERROR_NO_DEVICE || first_sub_err == LIBUSB_ERROR_NOT_FOUND) {
                break;
            }
        }
        g_audioState.iso_fixed_rem = init_rem_acc;
        g_audioState.isMlockActive.store(allMlocked, std::memory_order_release);

        if (g_audioState.activeIsoTransfers.load() == 0) {
            g_audioState.transfers.clear();
            g_audioState.isMlockActive.store(false, std::memory_order_release);
            g_audioState.isRtSchedFifoActive.store(false, std::memory_order_release);
            g_audioState.activeIsoPacketsPerTransfer.store(0, std::memory_order_release);
            g_audioState.lastLimiterGainReductionDb.store(0.0f, std::memory_order_relaxed);
            g_audioState.lastPeqEffective.store(false, std::memory_order_relaxed);
            g_audioState.lastCompEffective.store(false, std::memory_order_relaxed);
            g_audioState.bitPerfectDirectPassActive.store(false, std::memory_order_relaxed);

            g_audioState.isoThreadExited.store(true);
            {
                std::lock_guard<std::mutex> lk(g_isoStartMutex);
                g_isoStartCv.notify_all();
            }
            return;
        }

        g_audioState.isoThreadStarted.store(true);
        {
            std::lock_guard<std::mutex> lk(g_isoStartMutex);
            g_isoStartCv.notify_all();
        }

        while (!g_audioState.stopIsoThread.load()) {
            struct timeval tv = {0, 1000};
            auto poll_start = std::chrono::steady_clock::now();
            libusb_handle_events_timeout_completed(g_audioState.usbContext, &tv, nullptr);
            auto poll_dur_us = std::chrono::duration_cast<std::chrono::microseconds>(
                std::chrono::steady_clock::now() - poll_start).count();
            if (poll_dur_us > 25000) {
                __android_log_print(ANDROID_LOG_WARN, "TSROSSA_DIAG",
                                    "STALL in libusb_handle_events: %lld us on CPU %d (activeUrbs=%d)",
                                    (long long)poll_dur_us, sched_getcpu(), g_audioState.activeIsoTransfers.load());
            }
        }

        for (auto *t : g_audioState.transfers) {
            libusb_cancel_transfer(t);
        }

        auto start_time = std::chrono::steady_clock::now();
        bool timeout_hit = false;
        while (g_audioState.activeIsoTransfers.load() > 0) {
            struct timeval tv = {0, 10000};
            libusb_handle_events_timeout_completed(g_audioState.usbContext, &tv, nullptr);
            if (std::chrono::duration_cast<std::chrono::milliseconds>(
                    std::chrono::steady_clock::now() - start_time).count() > 1000) {
                LOGE("CRITICAL: Timeout waiting for transfers to cancel! Leaking memory to prevent DMA UAF.");
                timeout_hit = true;
                break;
            }
        }

        if (timeout_hit) {
            g_audioState.deviceWedged.store(true);
            for (auto *t : g_audioState.transfers) g_audioState.orphanTransfers.push_back(t);
            g_audioState.transfers.clear();
        } else {
            for (auto *t : g_audioState.transfers) {
                if (t->buffer) {
                    munlock(t->buffer, t->length);
                    free(t->buffer);
                }
                libusb_free_transfer(t);
            }
            g_audioState.transfers.clear();
        }

        if (g_audioState.isAutoSuspending.load(std::memory_order_acquire) &&
            !g_audioState.isPlaying.load(std::memory_order_acquire) &&
            g_audioState.usbHandle != nullptr &&
            g_audioState.usbAudioInterface >= 0) {
            int curAlt = g_audioState.currentAltSetting.load(std::memory_order_relaxed);
            if (curAlt > 0) g_audioState.lastActiveAltSetting.store(curAlt, std::memory_order_release);
            libusb_set_interface_alt_setting(g_audioState.usbHandle, g_audioState.usbAudioInterface, 0);
            g_audioState.currentAltSetting.store(0, std::memory_order_release);
            g_audioState.resetErrorCounters();
            LOGI("[AudioStreamer] Isochronous stream auto-suspended to UAC altsetting=0 (hardware standby).");
        }

        if (g_audioState.stallFaultReported.load()) {
            g_audioState.stallFaultReported.store(false);
            std::lock_guard<std::mutex> lock(g_controlMutex);
            ControlRequest req;
            req.type = REQ_EVENT_USB_STALL_FAULT;
            g_controlQueue.push(req);
            g_controlCv.notify_one();
        }

        g_audioState.isMlockActive.store(false, std::memory_order_release);
        g_audioState.isRtSchedFifoActive.store(false, std::memory_order_release);
        g_audioState.activeIsoPacketsPerTransfer.store(0, std::memory_order_release);
        g_audioState.lastLimiterGainReductionDb.store(0.0f, std::memory_order_relaxed);
        g_audioState.lastPeqEffective.store(false, std::memory_order_relaxed);
        g_audioState.lastCompEffective.store(false, std::memory_order_relaxed);
        g_audioState.bitPerfectDirectPassActive.store(false, std::memory_order_relaxed);

        g_audioState.isoThreadExited.store(true);
        {
            std::lock_guard<std::mutex> lk(g_isoStartMutex);
            g_isoStartCv.notify_all();
        }
    });

    {
        std::unique_lock<std::mutex> lk(g_isoStartMutex);
        g_isoStartCv.wait_for(lk, std::chrono::milliseconds(500), [] {
            return g_audioState.isoThreadStarted.load() || g_audioState.isoThreadExited.load();
        });
    }
    return true;
}

void stop_and_join_iso_thread(const char *caller_reason) {
    g_audioState.stopIsoThread.store(true);
    std::thread *t = g_audioState.isoThread;
    if (t != nullptr) {
        g_audioState.isoThread = nullptr;
        if (t->joinable()) {
            LOGI("[Thread] Waiting for isoThread from %s...", caller_reason);
            bool exited = false;
            for (int i = 0; i < 200; i++) {
                if (g_audioState.isoThreadExited.load()) { exited = true; break; }
                std::this_thread::sleep_for(std::chrono::milliseconds(10));
            }
            if (!exited) {
                LOGE("FATAL: isoThread did not exit! Detaching to prevent ANR.");
                g_audioState.deviceWedged.store(true);
                t->detach();
            } else {
                t->join();
                LOGI("[Thread] Joined isoThread successfully in %s", caller_reason);
            }
        }
        delete t;
    }
    g_audioState.transfers.clear();
    g_audioState.activeIsoTransfers.store(0);
    g_audioState.isAutoSuspending.store(false);
    g_audioState.resetErrorCounters();
}

void LIBUSB_CALL iso_callback(struct libusb_transfer *transfer) {
    if (transfer->status == LIBUSB_TRANSFER_NO_DEVICE || g_audioState.usbHandle == nullptr) {
        g_audioState.stallFaultReported.store(false, std::memory_order_release);
        g_audioState.activeIsoTransfers.fetch_sub(1);
        return;
    }
    if (g_audioState.stopIsoThread.load() ||
        transfer->status == LIBUSB_TRANSFER_CANCELLED) {
        g_audioState.activeIsoTransfers.fetch_sub(1);
        return;
    }

    bool transfer_had_error = false;
    if (transfer->status == LIBUSB_TRANSFER_ERROR ||
        transfer->status == LIBUSB_TRANSFER_TIMED_OUT ||
        transfer->status == LIBUSB_TRANSFER_STALL ||
        transfer->status == LIBUSB_TRANSFER_OVERFLOW) {
        if (g_audioState.stopIsoThread.load() || g_audioState.usbHandle == nullptr) {
            g_audioState.activeIsoTransfers.fetch_sub(1);
            return;
        }
        transfer_had_error = true;
        if (transfer->status == LIBUSB_TRANSFER_STALL) {
            request_endpoint_clear_halt_async(g_audioState.epAddress);
        }

        uint64_t now = get_time_ms();
        if (now - g_audioState.lastErrorTimeMs > 100) g_audioState.consecutiveErrors.store(0);
        g_audioState.lastErrorTimeMs = now;

        int err_count = g_audioState.consecutiveErrors.fetch_add(1) + 1;
        if (err_count > 50) {
            LOGE("USBExclusive: CRITICAL THRESHOLD REACHED (>50 errors in 100ms)! Aborting transfer. Status: %d", transfer->status);
            g_audioState.activeIsoTransfers.fetch_sub(1);
            g_audioState.stopIsoThread.store(true);
            if (g_audioState.usbHandle != nullptr && g_audioState.isPlaying.load()) {
                g_audioState.stallFaultReported.store(true);
            }
            return;
        }
        LOGW("USBExclusive: Transient USB error %d (count=%d/50). Recovering...", transfer->status, err_count);
    } else {
        g_audioState.consecutiveErrors.store(0);
    }

    int num_packets = transfer->num_iso_packets;
    uint8_t *buffer = transfer->buffer;

    uint32_t sr = g_audioState.sampleRate.load();
    uint32_t usb_frames_per_sec = static_cast<uint32_t>(g_audioState.usb_frames_per_sec.load());
    if (usb_frames_per_sec == 0) usb_frames_per_sec = (g_audioState.uacVersion.load() == 2) ? 8000 : 1000;
    uint32_t base_frames = sr / usb_frames_per_sec;
    uint32_t remainder_rate = sr % usb_frames_per_sec;

    auto now_ns = std::chrono::duration_cast<std::chrono::nanoseconds>(
        std::chrono::steady_clock::now().time_since_epoch()).count();
    int64_t last_ns = g_audioState.lastIsoPacketTimeNs.exchange(now_ns);
    if (last_ns > 0) {
        int64_t delta_ns = now_ns - last_ns;
        int64_t expected_ns = (1000000000LL / usb_frames_per_sec) * num_packets;
        int64_t jitter = std::abs(delta_ns - expected_ns);
        if (jitter > g_audioState.maxIsoJitterNs.load()) g_audioState.maxIsoJitterNs.store(jitter);
        if (delta_ns > 20000000LL) {
            __android_log_print(ANDROID_LOG_WARN, "TSROSSA_DIAG",
                                "CALLBACK STALL: gap=%lld us (expected %lld us) on CPU %d, activeUrbs=%d",
                                (long long)(delta_ns / 1000), (long long)(expected_ns / 1000),
                                sched_getcpu(), g_audioState.activeIsoTransfers.load());
        }
    }

    int bad_packets = 0, first_bad_status = 0;
    for (int p = 0; p < num_packets; p++) {
        int st = transfer->iso_packet_desc[p].status;
        if (st != LIBUSB_TRANSFER_COMPLETED) {
            bad_packets++;
            if (first_bad_status == 0) first_bad_status = st;
        }
    }
    if (bad_packets > 0) {
        static int64_t last_packet_err_log_ns = 0;
        if (now_ns - last_packet_err_log_ns > 200000000LL) {
            last_packet_err_log_ns = now_ns;
            __android_log_print(ANDROID_LOG_WARN, "TSROSSA_DIAG",
                                "PACKET ERROR: badPackets=%d/%d, firstStatus=%d (activeUrbs=%d)",
                                bad_packets, num_packets, first_bad_status, g_audioState.activeIsoTransfers.load());
        }
    }

    if (g_audioState.isSwapping.load()) {
        if (g_audioState.swappingZeroUrbCount.fetch_add(1) >= 6) {
            g_audioState.isSwappingAck.store(true);
        }
        fill_silence_urb_packets(transfer, buffer, num_packets, base_frames, remainder_rate, usb_frames_per_sec);
        if (!g_audioState.stopIsoThread.load()) libusb_submit_transfer(transfer);
        return;
    }

    if (!g_audioState.isPlaying.load() && !g_audioState.isSwapping.load() && !g_audioState.isWarmingUp.load()) {
        uint64_t pausedUrbs = g_audioState.pausedZeroUrbCount.fetch_add(1) + 1;
        uint32_t pauseLimitUrbs = (usb_frames_per_sec >= 8000) ? 375 : 50;
        if (pausedUrbs > pauseLimitUrbs) {
            g_audioState.isAutoSuspending.store(true, std::memory_order_release);
            g_audioState.stopIsoThread.store(true, std::memory_order_release);
            int active = g_audioState.activeIsoTransfers.fetch_sub(1) - 1;
            if (active <= 0) LOGI("[AudioStreamer] Isochronous stream paused idle auto-suspend draining complete.");
            return;
        }
    } else {
        g_audioState.pausedZeroUrbCount.store(0);
    }

    g_audioState.isSwappingAck.store(false);

    if (transfer_had_error) {
        fill_silence_urb_packets(transfer, buffer, num_packets, base_frames, remainder_rate, usb_frames_per_sec);
    } else {
        int data_offset = 0;
        const uint32_t urb_channels = g_audioState.channels.load(std::memory_order_relaxed);
        const int urb_sf_size = g_audioState.subframeSize.load(std::memory_order_relaxed);
        const int urb_bit_res = g_audioState.negotiatedBitResolution.load(std::memory_order_relaxed);
        const int urb_src_bits = g_audioState.sourceBitDepth.load(std::memory_order_relaxed);
        const uint32_t active_sr = (sr > 0) ? sr : 48000U;

        const bool urb_hw_vol_active = g_audioState.isHardwareVolumeActive.load(std::memory_order_acquire);
        float raw_vol = g_audioState.rawLinearVolume.load(std::memory_order_relaxed);
        float target_vol = 1.0f;
        if (raw_vol <= 0.0f) {
            target_vol = 0.0f;
        } else if (raw_vol < 1.0f) {
            float desired_db = compute_perceptual_db(raw_vol);
            float hw_db = urb_hw_vol_active ? g_audioState.appliedHardwareDb.load(std::memory_order_relaxed) : 0.0f;
            float residual_db = desired_db - hw_db;
            target_vol = (residual_db < -0.05f) ? db_to_linear_gain(residual_db) : 1.0f;
        }

        bool urb_hard_reset = g_audioState.trackHardResetPending.exchange(false, std::memory_order_acq_rel);
        bool urb_peq_reset = g_audioState.peqState.consumeStateResetIfPending();
        bool urb_comp_reset = g_audioState.compressorState.consumeStateResetIfPending();
        const bool urb_peq_enabled = !urb_hw_vol_active && g_audioState.peqState.enabled.load(std::memory_order_acquire);
        const PeqCoeffBank urb_peq_bank = g_audioState.peqState.snapshotActiveBank();
        const bool urb_comp_enabled = !urb_hw_vol_active && g_audioState.compressorState.enabled.load(std::memory_order_acquire);
        const CompressorCoeffBank urb_comp_bank = g_audioState.compressorState.snapshotActiveBank();

        double urb_cur_vol = static_cast<double>(g_audioState.currentVolume.load());
        bool urb_bit_perfect = false, urb_peq_effective = false, urb_comp_effective = false, urb_processed_audio = false;
        float urb_comp_gain_db = 0.0f, urb_limiter_gr_db = 0.0f;

        for (int i = 0; i < num_packets; i++) {
            int audio_frames_to_send = static_cast<int>(base_frames);
            g_audioState.iso_fixed_rem += remainder_rate;
            if (g_audioState.iso_fixed_rem >= usb_frames_per_sec) {
                audio_frames_to_send++;
                g_audioState.iso_fixed_rem -= usb_frames_per_sec;
            }

            const int bytes_per_frame = static_cast<int>(urb_channels) * urb_sf_size;
            int bytes_to_send = audio_frames_to_send * bytes_per_frame;
            if (bytes_to_send > g_audioState.maxPacketSize && bytes_per_frame > 0) {
                bytes_to_send = (g_audioState.maxPacketSize / bytes_per_frame) * bytes_per_frame;
            }
            int bytes_filled = 0;

            uint32_t silenceRemaining = g_audioState.warmupSilenceFrames.load(std::memory_order_relaxed);
            if (silenceRemaining > 0 && (g_audioState.isPlaying.load() || g_audioState.isWarmingUp.load()) && bytes_per_frame > 0) {
                int frames_needed = (bytes_to_send - bytes_filled) / bytes_per_frame;
                int frames_to_zero = std::min(static_cast<int>(silenceRemaining), frames_needed);
                if (frames_to_zero > 0) {
                    int zero_bytes = frames_to_zero * bytes_per_frame;
                    std::memset(buffer + data_offset + bytes_filled, 0, zero_bytes);
                    bytes_filled += zero_bytes;
                    g_audioState.warmupSilenceFrames.fetch_sub(frames_to_zero);
                }
            }

            while (bytes_filled < bytes_to_send && g_audioState.isPlaying.load() && !g_audioState.pcmBuffer.empty()) {
                size_t currentIndex = g_audioState.pcmIndex.load(std::memory_order_relaxed);
                size_t totalDecoded = g_audioState.decodedFrames.load(std::memory_order_acquire);
                size_t dst_bytes_per_frame = static_cast<size_t>(urb_channels) * static_cast<size_t>(urb_sf_size);
                size_t bytes_needed = bytes_to_send - bytes_filled;
                size_t frames_needed = bytes_needed / dst_bytes_per_frame;
                size_t frames_avail = (totalDecoded > currentIndex) ? (totalDecoded - currentIndex) : 0;
                size_t frames_to_read = std::min(frames_needed, frames_avail);

                if (frames_to_read == 0 && (g_audioState.isDecoding.load() || totalDecoded < g_audioState.totalFrames.load())) {
                    std::memset(buffer + data_offset + bytes_filled, 0, bytes_needed);
                    bytes_filled += bytes_needed;
                    break;
                }
                if (frames_to_read == 0) break;

                uint64_t cap = g_audioState.pcmBufferCapacityFrames.load(std::memory_order_relaxed);
                uint64_t bufFrame = (cap > 0) ? (currentIndex % cap) : currentIndex;
                size_t contiguous = (cap > 0) ? static_cast<size_t>(cap - bufFrame) : frames_to_read;
                if (frames_to_read > contiguous) frames_to_read = contiguous;

                if (frames_to_read > 0) {
                    DspProcessParams dspParams;
                    dspParams.src = g_audioState.pcmBuffer.data() + (bufFrame * urb_channels);
                    dspParams.dstBytes = reinterpret_cast<uint8_t *>(buffer + data_offset + bytes_filled);
                    dspParams.frames = frames_to_read;
                    dspParams.channels = urb_channels;
                    dspParams.sampleRate = active_sr;
                    dspParams.subframeSize = urb_sf_size;
                    dspParams.bitResolution = urb_bit_res;
                    dspParams.sourceBitDepth = urb_src_bits;
                    dspParams.currentVolume = urb_cur_vol;
                    dspParams.targetVolume = static_cast<double>(target_vol);
                    dspParams.peqEnabled = urb_peq_enabled;
                    dspParams.compEnabled = urb_comp_enabled;
                    dspParams.forceStateReset = urb_hard_reset;
                    dspParams.peqForceStateReset = urb_peq_reset;
                    dspParams.compForceStateReset = urb_comp_reset;
                    urb_hard_reset = false;
                    urb_peq_reset = false;
                    urb_comp_reset = false;

                    DspProcessResult dspResult;
                    g_audioState.dspPipeline.processBlock(
                        dspParams, urb_peq_bank, g_audioState.peqState.filterStates, urb_comp_bank, dspResult);

                    urb_cur_vol = dspResult.finalVolume;
                    urb_bit_perfect = dspResult.bitPerfectDirectPass;
                    urb_comp_gain_db = dspResult.compressorGainDb;
                    urb_limiter_gr_db = std::min(urb_limiter_gr_db, dspResult.limiterGainReductionDb);
                    urb_peq_effective = dspResult.peqEffective;
                    urb_comp_effective = dspResult.compEffective;
                    urb_processed_audio = true;

                    uint64_t expectedPcmIdx = static_cast<uint64_t>(currentIndex);
                    g_audioState.pcmIndex.compare_exchange_strong(
                        expectedPcmIdx, expectedPcmIdx + frames_to_read,
                        std::memory_order_release, std::memory_order_relaxed);
                    bytes_filled += frames_to_read * urb_channels * urb_sf_size;
                }

                size_t nowIndex = g_audioState.pcmIndex.load(std::memory_order_relaxed);
                size_t trackTotal = g_audioState.totalFrames.load(std::memory_order_acquire);
                size_t nowDecoded = g_audioState.decodedFrames.load(std::memory_order_acquire);

                if (nowIndex >= trackTotal) {
                    LOGI("[AudioStreamer] Track reached end of stream (nowIndex=%zu, trackTotal=%zu, hasNext=%d)",
                         nowIndex, trackTotal, g_audioState.hasNextTrack.load() ? 1 : 0);

                    if (g_audioState.hasNextTrack.load()) {
                        bool format_changed =
                            (g_audioState.sampleRate.load() != g_audioState.sampleRateNext.load()) ||
                            (g_audioState.channels.load() != g_audioState.channelsNext.load()) ||
                            (g_audioState.sourceBitDepth.load() != g_audioState.sourceBitDepthNext.load());

                        if (format_changed) {
                            LOGW("Gapless aborted due to format change. Preserving pre-buffered pcmBufferNext for fast advance.");
                            g_audioState.isFinished.store(true);
                            g_audioState.isPlaying.store(false);
                            std::lock_guard<std::mutex> lock(g_controlMutex);
                            ControlRequest evReq;
                            evReq.type = REQ_EVENT_TRACK_FINISHED;
                            g_controlQueue.push(evReq);
                            g_controlCv.notify_one();
                            break;
                        }

                        LOGI("[AudioStreamer] Performing seamless gapless transition to: %s", g_audioState.nextFilePath.c_str());
                        {
                            std::unique_lock<std::mutex> lock(g_stateMutex, std::try_to_lock);
                            if (lock.owns_lock()) g_audioState.pcmBufferGarbage = std::move(g_audioState.pcmBuffer);
                            else g_audioState.pcmBuffer.clear();
                        }
                        g_audioState.pcmBuffer = std::move(g_audioState.pcmBufferNext);
                        g_audioState.pcmBufferCapacityFrames.store(g_audioState.nextPcmBufferCapacityFrames.load());
                        g_audioState.sampleRate.store(g_audioState.sampleRateNext.load());
                        g_audioState.channels.store(g_audioState.channelsNext.load());
                        g_audioState.sourceBitDepth.store(g_audioState.sourceBitDepthNext.load());
                        g_audioState.sourceIsFloatPcm.store(g_audioState.sourceIsFloatPcmNext.load(std::memory_order_relaxed), std::memory_order_release);
                        g_audioState.hasNextTrack.store(false);
                        urb_hard_reset = true;
                        urb_peq_reset = true;
                        urb_comp_reset = true;
                        g_audioState.peqState.updateCoefficients(g_audioState.sampleRate.load());
                        g_audioState.compressorState.updateCoefficients(g_audioState.sampleRate.load());

                        uint64_t nextTotal = g_audioState.nextTotalFrames.load();
                        uint64_t nextDecoded = g_audioState.nextDecodedFrames.load();

                        g_audioState.seekGeneration.fetch_add(1, std::memory_order_acq_rel);
                        g_audioState.needGaplessDecoderHandoff.store(true, std::memory_order_release);

                        g_audioState.totalFrames.store(nextTotal, std::memory_order_release);
                        g_audioState.decodedFrames.store(nextDecoded, std::memory_order_release);
                        g_audioState.pendingSeekSeconds.store(-1.0);
                        g_audioState.pcmIndex.store(0, std::memory_order_release);
                        g_audioState.currentFilePath = g_audioState.nextFilePath;
                        g_audioState.nextFilePath = "";

                        g_audioState.decoderCv.notify_one();

                        {
                            std::lock_guard<std::mutex> lock(g_controlMutex);
                            ControlRequest evReq;
                            evReq.type = REQ_EVENT_TRACK_TRANSITION;
                            evReq.eventArg = g_audioState.currentFilePath;
                            g_controlQueue.push(evReq);
                            g_controlCv.notify_one();
                        }
                    } else {
                        LOGI("[AudioStreamer] No next track pre-buffered. Emitting REQ_EVENT_TRACK_FINISHED.");
                        g_audioState.isFinished.store(true);
                        g_audioState.isPlaying.store(false);
                        std::lock_guard<std::mutex> lock(g_controlMutex);
                        ControlRequest evReq;
                        evReq.type = REQ_EVENT_TRACK_FINISHED;
                        g_controlQueue.push(evReq);
                        g_controlCv.notify_one();
                        break;
                    }
                } else if (nowIndex >= nowDecoded) {
                    size_t remainingBytes = bytes_to_send - bytes_filled;
                    if (remainingBytes > 0) {
                        std::memset(buffer + data_offset + bytes_filled, 0, remainingBytes);
                        bytes_filled += remainingBytes;
                    }
                    break;
                }
            }

            if (bytes_filled < bytes_to_send) {
                std::memset(buffer + data_offset + bytes_filled, 0, bytes_to_send - bytes_filled);
            }

            transfer->iso_packet_desc[i].length = bytes_to_send;
            data_offset += bytes_to_send;
        }

        if (urb_processed_audio) {
            g_audioState.currentVolume.store(static_cast<float>(urb_cur_vol));
            g_audioState.bitPerfectDirectPassActive.store(urb_bit_perfect, std::memory_order_relaxed);
            g_audioState.lastCompressorGainDb.store(urb_comp_gain_db, std::memory_order_relaxed);
            g_audioState.lastLimiterGainReductionDb.store(urb_limiter_gr_db, std::memory_order_relaxed);
            g_audioState.lastPeqEffective.store(urb_peq_effective, std::memory_order_relaxed);
            g_audioState.lastCompEffective.store(urb_comp_effective, std::memory_order_relaxed);
        }
        if (urb_hard_reset) g_audioState.trackHardResetPending.store(true, std::memory_order_release);
        if (urb_peq_reset) g_audioState.peqState.requestStateReset();
        if (urb_comp_reset) g_audioState.compressorState.requestStateReset();
    }

    if (!g_audioState.stopIsoThread.load()) {
        int r = libusb_submit_transfer(transfer);
        if (r == LIBUSB_ERROR_PIPE) {
            request_endpoint_clear_halt_async(g_audioState.epAddress);
            r = libusb_submit_transfer(transfer);
        }
        if (r == LIBUSB_ERROR_NO_DEVICE || r == LIBUSB_ERROR_NOT_FOUND || g_audioState.usbHandle == nullptr) {
            g_audioState.activeIsoTransfers.fetch_sub(1);
            g_audioState.stallFaultReported.store(false, std::memory_order_release);
            g_audioState.stopIsoThread.store(true, std::memory_order_release);
            g_audioState.resetErrorCounters();
        } else if (r != 0) {
            LOGE("libusb_submit_transfer failed: %d", r);
            int remaining = g_audioState.activeIsoTransfers.fetch_sub(1) - 1;
            int errStreak = g_audioState.consecutiveSubmitErrors.fetch_add(1) + 1;
            if (remaining <= 0 || errStreak >= 5) {
                g_audioState.stopIsoThread.store(true, std::memory_order_release);
                if (g_audioState.isPlaying.load() && g_audioState.usbHandle != nullptr) {
                    g_audioState.stallFaultReported.store(true, std::memory_order_release);
                }
            }
        } else {
            g_audioState.consecutiveSubmitErrors.store(0);
        }
    } else {
        g_audioState.activeIsoTransfers.fetch_sub(1);
    }
}
