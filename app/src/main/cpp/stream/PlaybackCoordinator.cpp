#include "AudioStreamer.h"
#include "AudioEngineState.h"
#include "AudioDecoder.h"
#include "UsbDacController.h"

#include <algorithm>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <thread>

void playAudio_cleanup_on_negotiation_failure() {
    stop_and_join_decode_thread();
    {
        std::lock_guard<std::mutex> lock(g_audioState.decoderMutex);
        if (g_audioState.activeDecoder != nullptr) {
            g_audioState.activeDecoder->close();
            g_audioState.activeDecoder.reset();
        }
    }
    if (!g_audioState.pcmBuffer.empty()) g_audioState.pcmBuffer.clear();
    g_audioState.currentFilePath = "";
    g_audioState.isPlaying.store(false);
    g_audioState.isSwapping.store(false);
}

struct InitializingTrackGuard {
    InitializingTrackGuard() { g_audioState.isInitializingTrack.store(true, std::memory_order_release); }
    ~InitializingTrackGuard() { g_audioState.isInitializingTrack.store(false, std::memory_order_release); }
};

int play_audio_internal(const std::string &savedPath, jobject thiz, JNIEnv *env) {
    if (g_audioState.deviceWedged.load()) {
        LOGE("Refusing to start playAudio because device is wedged from previous timeout. Reconnect required.");
        return -4;
    }
    if (g_audioState.usbHandle == nullptr) {
        g_audioState.isPlaying.store(false);
        record_usb_diag("playAudio ERROR: USB DAC handle is null (disconnected)");
        return -3;
    }
    InitializingTrackGuard initGuard;
    g_audioState.pausedZeroUrbCount.store(0);
    g_audioState.isAutoSuspending.store(false);
    g_audioState.resetErrorCounters();
    g_audioState.seekGeneration.fetch_add(1, std::memory_order_acq_rel);
    g_audioState.sampleRateUnverified.store(false);
    g_audioState.isFinished = false;
    g_audioState.pendingSeekSeconds.store(-1.0);

    if (g_audioState.callbackObj != nullptr) env->DeleteGlobalRef(g_audioState.callbackObj);
    g_audioState.callbackObj = env->NewGlobalRef(thiz);

    bool reusedPrebuffer = false;
    uint32_t newSampleRate = 0, newChannels = 0, newSourceBitDepth = 0;
    bool newSourceIsFloatPcm = false;
    uint64_t totalFrames = 0;
    size_t initialRead = 0;

    if (g_audioState.hasNextTrack.load() &&
        g_audioState.nextFilePath == savedPath &&
        !g_audioState.pcmBufferNext.empty()) {
        bool format_match = (g_audioState.sampleRate.load() == g_audioState.sampleRateNext.load()) &&
                            (g_audioState.channels.load() == g_audioState.channelsNext.load()) &&
                            (g_audioState.sourceBitDepth.load() == g_audioState.sourceBitDepthNext.load());
        if (format_match && g_audioState.isoThread != nullptr &&
            !g_audioState.isoThreadExited.load() &&
            !g_audioState.stopIsoThread.load() &&
            !g_audioState.isAutoSuspending.load() &&
            g_audioState.activeIsoTransfers.load() > 0) {
            LOGI("playAudio: INSTANT GAPLESS HANDOVER for manual Next -> %s", savedPath.c_str());

            g_audioState.swappingZeroUrbCount.store(0);
            g_audioState.isSwappingAck.store(false);
            g_audioState.isSwapping.store(true);
            auto wait_start = std::chrono::steady_clock::now();
            bool ack_timeout = false;
            while (!g_audioState.isSwappingAck.load() && !g_audioState.stopIsoThread.load()) {
                std::this_thread::sleep_for(std::chrono::milliseconds(1));
                if (std::chrono::duration_cast<std::chrono::milliseconds>(
                        std::chrono::steady_clock::now() - wait_start).count() > 60) {
                    ack_timeout = true;
                    break;
                }
            }
            if (ack_timeout) {
                LOGW("playAudio: isSwappingAck timeout during gapless handover, safely restarting isoThread");
                stop_and_join_iso_thread("gapless handover timeout");
            }

            stop_and_join_decode_thread();
            {
                std::lock_guard<std::mutex> lock(g_stateMutex);
                g_audioState.pcmBufferGarbage = std::move(g_audioState.pcmBuffer);
            }
            g_audioState.pcmBuffer = std::move(g_audioState.pcmBufferNext);
            g_audioState.pcmBufferCapacityFrames.store(g_audioState.nextPcmBufferCapacityFrames.load());
            g_audioState.sampleRate.store(g_audioState.sampleRateNext.load());
            g_audioState.channels.store(g_audioState.channelsNext.load());
            g_audioState.sourceBitDepth.store(g_audioState.sourceBitDepthNext.load());
            g_audioState.sourceIsFloatPcm.store(g_audioState.sourceIsFloatPcmNext.load(std::memory_order_relaxed), std::memory_order_release);
            g_audioState.hasNextTrack.store(false);
            g_audioState.trackHardResetPending.store(true, std::memory_order_release);
            g_audioState.peqState.requestStateReset();
            g_audioState.peqState.updateCoefficients(g_audioState.sampleRate.load());
            g_audioState.compressorState.requestStateReset();
            g_audioState.compressorState.updateCoefficients(g_audioState.sampleRate.load());
            size_t handoverFrames = g_audioState.pcmBuffer.size() / g_audioState.channels.load();
            uint64_t handoverTotal = g_audioState.nextTotalFrames.load();
            uint64_t handoverDecoded = g_audioState.nextDecodedFrames.load();
            if (handoverTotal == 0) handoverTotal = handoverFrames;
            if (handoverDecoded == 0) handoverDecoded = handoverFrames;
            g_audioState.decodedFrames.store(handoverDecoded);
            g_audioState.totalFrames.store(handoverTotal);
            g_audioState.pcmIndex.store(0);
            g_audioState.currentFilePath = savedPath;
            g_audioState.nextFilePath = "";
            {
                std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
                g_audioState.activeDecoder = std::move(g_audioState.nextActiveDecoder);
                g_audioState.needGaplessDecoderHandoff.store(false, std::memory_order_release);
            }
            apply_pending_seek_before_start(g_audioState.sampleRate.load(), handoverTotal, g_audioState.pcmBufferCapacityFrames.load());
            uint64_t finalDecoded = g_audioState.decodedFrames.load(std::memory_order_acquire);
            g_audioState.isDecoding.store(finalDecoded < handoverTotal, std::memory_order_release);
            if (g_audioState.decodeThread == nullptr) {
                g_audioState.cancelDecoding.store(false);
                g_audioState.decodeThread = new std::thread(decoder_thread_func);
            } else {
                g_audioState.decoderCv.notify_one();
            }
            uint32_t handover_sr = g_audioState.sampleRate.load();
            if (handover_sr == 0) handover_sr = 44100;
            g_audioState.warmupSilenceFrames.store(static_cast<uint32_t>(handover_sr * 0.015));
            g_audioState.currentVolume.store(0.0f);
            g_audioState.isSwapping.store(false);
            g_audioState.isPlaying.store(true);
            if (ack_timeout) start_iso_streaming_thread("TsrossaIso");
            return 0;
        } else {
            LOGI("playAudio: Reusing pre-buffered pcmBufferNext across format change for %s", savedPath.c_str());
            stop_and_join_decode_thread();
            if (g_audioState.isoThread != nullptr) stop_and_join_iso_thread("reusing next buffer across format change");
            {
                std::lock_guard<std::mutex> lock(g_stateMutex);
                g_audioState.pcmBufferGarbage = std::move(g_audioState.pcmBuffer);
            }
            g_audioState.pcmBuffer = std::move(g_audioState.pcmBufferNext);
            g_audioState.pcmBufferCapacityFrames.store(g_audioState.nextPcmBufferCapacityFrames.load());
            newSampleRate = g_audioState.sampleRateNext.load();
            newChannels = g_audioState.channelsNext.load();
            newSourceBitDepth = g_audioState.sourceBitDepthNext.load();
            newSourceIsFloatPcm = g_audioState.sourceIsFloatPcmNext.load(std::memory_order_relaxed);
            totalFrames = g_audioState.nextTotalFrames.load();
            initialRead = g_audioState.nextDecodedFrames.load();
            if (totalFrames == 0) totalFrames = g_audioState.pcmBuffer.size() / (newChannels > 0 ? newChannels : 2);
            if (initialRead == 0) initialRead = totalFrames;
            g_audioState.hasNextTrack.store(false);
            g_audioState.decodedFrames.store(initialRead);
            g_audioState.totalFrames.store(totalFrames);
            g_audioState.pcmIndex.store(0);
            {
                std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
                g_audioState.activeDecoder = std::move(g_audioState.nextActiveDecoder);
                g_audioState.needGaplessDecoderHandoff.store(false, std::memory_order_release);
            }
            reusedPrebuffer = true;
        }
    }

    if (!reusedPrebuffer) {
        auto dec = std::make_unique<AudioDecoder>();
        if (!dec->open(savedPath.c_str())) {
            char errDiag[512];
            snprintf(errDiag, sizeof(errDiag), "playAudio ERROR: %s -> %s", dec->lastOpenError.c_str(), savedPath.c_str());
            record_usb_diag(errDiag);
            LOGE("%s", errDiag);
            return -1;
        }
        newSampleRate = dec->sampleRate;
        newChannels = dec->channels;
        newSourceBitDepth = dec->bitsPerSample;
        newSourceIsFloatPcm = dec->isFloatPcm;
        totalFrames = dec->totalPCMFrameCount;
        stop_and_join_decode_thread();
        {
            std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
            g_audioState.activeDecoder = std::move(dec);
        }
    }

    g_audioState.currentFilePath = savedPath;
    g_audioState.nextFilePath = "";
    g_audioState.prepareNextGen.fetch_add(1);

    char dbg[512];
    snprintf(dbg, sizeof(dbg), "=== playAudio START: rate=%u, bitDepth=%u (sf=%d, frames=%llu, reused=%d) ===",
             newSampleRate, newSourceBitDepth, (int)(newSourceBitDepth / 8), (unsigned long long)totalFrames, reusedPrebuffer ? 1 : 0);
    record_usb_diag(dbg);

    if (g_audioState.usbHandle != nullptr) {
        bool bitDepthSupported = false;
        for (int bd : g_audioState.supportedBitDepths) {
            if (bd >= static_cast<int>(newSourceBitDepth)) { bitDepthSupported = true; break; }
        }
        bool sampleRateSupported = false;
        if (g_audioState.sampleRateQuerySuccess) {
            for (uint32_t sr : g_audioState.supportedSampleRates) {
                if (sr == newSampleRate) { sampleRateSupported = true; break; }
            }
        } else {
            static const uint32_t kUac2FallbackRates[] = {
                44100, 48000, 88200, 96000, 176400, 192000, 352800, 384000
            };
            static const uint32_t kUac1FallbackRates[] = {44100, 48000, 88200, 96000};
            const bool isUac2 = (g_audioState.uacVersion.load() == 2);
            const uint32_t *rates = isUac2 ? kUac2FallbackRates : kUac1FallbackRates;
            const size_t count = isUac2 ? (sizeof(kUac2FallbackRates) / sizeof(uint32_t))
                                        : (sizeof(kUac1FallbackRates) / sizeof(uint32_t));
            for (size_t idx = 0; idx < count; ++idx) {
                if (rates[idx] == newSampleRate) {
                    sampleRateSupported = true;
                    break;
                }
            }
        }

        if (!bitDepthSupported || !sampleRateSupported) {
            std::string reason = (!bitDepthSupported && !sampleRateSupported)
                ? (std::to_string(newSourceBitDepth) + "-Bit/" + std::to_string(newSampleRate) + "Hz not supported")
                : (!bitDepthSupported
                    ? (std::to_string(newSourceBitDepth) + "-Bit not supported")
                    : (std::to_string(newSampleRate) + "Hz not supported"));
            LOGE("FORMAT REFUSED: %s — File: %s", reason.c_str(), savedPath.c_str());

            std::string filename = get_file_basename(savedPath);
            {
                std::lock_guard<std::mutex> hlock(g_audioState.refusedHistoryMutex);
                g_audioState.refusedTrackHistory.push_back(
                    {filename, static_cast<int>(newSourceBitDepth), static_cast<int>(newSampleRate), "format_incompatible"});
                if (g_audioState.refusedTrackHistory.size() > 5) {
                    g_audioState.refusedTrackHistory.erase(g_audioState.refusedTrackHistory.begin());
                }
            }

            if (g_jvm && g_audioState.callbackObj) {
                jclass clazz = env->GetObjectClass(g_audioState.callbackObj);
                jmethodID methodId = env->GetMethodID(clazz, "onFormatIncompatible",
                                                      "(Ljava/lang/String;IILjava/lang/String;)V");
                if (methodId) {
                    jstring jFilename = env->NewStringUTF(filename.c_str());
                    jstring jReason = env->NewStringUTF(reason.c_str());
                    env->CallVoidMethod(g_audioState.callbackObj, methodId,
                                        jFilename, (jint)newSourceBitDepth, (jint)newSampleRate, jReason);
                    env->DeleteLocalRef(jFilename);
                    env->DeleteLocalRef(jReason);
                }
            }

            {
                std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
                if (g_audioState.activeDecoder != nullptr) {
                    g_audioState.activeDecoder->close();
                    g_audioState.activeDecoder.reset();
                }
            }
            g_audioState.currentFilePath = "";
            return -2;
        }
    }

    if (!reusedPrebuffer) {
        bool iso_running_for_swap = (g_audioState.isoThread != nullptr &&
                                     !g_audioState.isoThreadExited.load() &&
                                     !g_audioState.stopIsoThread.load() &&
                                     !g_audioState.isAutoSuspending.load() &&
                                     g_audioState.activeIsoTransfers.load() > 0);
        if (iso_running_for_swap) {
            g_audioState.swappingZeroUrbCount.store(0);
            g_audioState.isSwappingAck.store(false);
            g_audioState.isSwapping.store(true);
        }

        uint64_t maxRingFrames = MAX_RING_BUFFER_BYTES / ((uint64_t)newChannels * sizeof(int32_t));
        const bool unknownTotalFrames = (totalFrames == 0);
        size_t initialFrames = unknownTotalFrames
            ? std::min<size_t>(static_cast<size_t>(newSampleRate) * 5, static_cast<size_t>(maxRingFrames))
            : std::min<size_t>(static_cast<size_t>(newSampleRate) * 5, static_cast<size_t>(totalFrames));
        std::vector<int32_t> stagingBuffer;
        try {
            stagingBuffer.resize(initialFrames * newChannels);
        } catch (const std::bad_alloc &) {
            std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
            if (g_audioState.activeDecoder != nullptr) { g_audioState.activeDecoder->close(); g_audioState.activeDecoder.reset(); }
            g_audioState.isSwapping.store(false);
            return -1;
        }
        {
            std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
            if (g_audioState.activeDecoder != nullptr) {
                initialRead = g_audioState.activeDecoder->read_pcm_frames_s32(initialFrames, stagingBuffer.data());
            }
        }

        if (iso_running_for_swap && g_audioState.isoThread != nullptr) {
            auto swap_start = std::chrono::steady_clock::now();
            bool swap_ack_timeout = false;
            while (!g_audioState.isSwappingAck.load() && !g_audioState.stopIsoThread.load()) {
                std::this_thread::sleep_for(std::chrono::milliseconds(1));
                if (std::chrono::duration_cast<std::chrono::milliseconds>(
                        std::chrono::steady_clock::now() - swap_start).count() > 120) {
                    swap_ack_timeout = true;
                    break;
                }
            }
            if (swap_ack_timeout) {
                LOGW("playAudio: isSwappingAck timeout (120ms); stopping isoThread cleanly before resizing pcmBuffer.");
                stop_and_join_iso_thread("playAudio swap ack timeout");
            }
        }

        if (initialRead == 0) {
            record_usb_diag("playAudio ERROR: Decoder returned 0 PCM frames");
            stop_and_join_iso_thread("decoder returned zero frames");
            playAudio_cleanup_on_negotiation_failure();
            return -1;
        }

        if (initialRead < initialFrames) {
            totalFrames = initialRead;
        } else if (unknownTotalFrames) {
            totalFrames = kUnknownTotalFrames;
        }

        clean_garbage_internal();
        uint64_t capacityFrames = (totalFrames == kUnknownTotalFrames)
            ? maxRingFrames
            : std::min(totalFrames, maxRingFrames);
        try {
            g_audioState.pcmBuffer.resize(capacityFrames * newChannels);
        } catch (const std::bad_alloc &) {
            std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
            if (g_audioState.activeDecoder != nullptr) { g_audioState.activeDecoder->close(); g_audioState.activeDecoder.reset(); }
            g_audioState.isSwapping.store(false);
            return -1;
        }
        g_audioState.pcmBufferCapacityFrames.store(capacityFrames);

        if (initialRead > 0 && !stagingBuffer.empty()) {
            size_t copyFrames = std::min<size_t>(initialRead, capacityFrames);
            std::memcpy(g_audioState.pcmBuffer.data(), stagingBuffer.data(), copyFrames * newChannels * sizeof(int32_t));
        }
        stagingBuffer.clear();
        stagingBuffer.shrink_to_fit();

        g_audioState.decodedFrames.store(initialRead, std::memory_order_release);
        g_audioState.totalFrames.store(totalFrames, std::memory_order_release);
        g_audioState.pcmIndex.store(0, std::memory_order_release);
    } else {
        clean_garbage_internal();
    }

    {
        std::lock_guard<std::mutex> lock(g_controlMutex);
        std::queue<ControlRequest> filteredQueue;
        while (!g_controlQueue.empty()) {
            auto ev = g_controlQueue.front();
            g_controlQueue.pop();
            if (ev.type != REQ_EVENT_TRACK_FINISHED) filteredQueue.push(ev);
        }
        g_controlQueue = std::move(filteredQueue);
    }

    int target_sf = std::max(2, std::min(4, static_cast<int>(newSourceBitDepth / 8)));
    if (g_audioState.peqState.snapshotActiveBank().sampleRate != newSampleRate) g_audioState.peqState.updateCoefficients(newSampleRate);
    if (g_audioState.compressorState.snapshotActiveBank().sampleRate != newSampleRate) g_audioState.compressorState.updateCoefficients(newSampleRate);

    std::vector<AltSettingInfo> ranked_alts = select_ranked_altsettings(target_sf);
    const bool has_selected_alt = !ranked_alts.empty();
    const AltSettingInfo primary_alt = has_selected_alt ? ranked_alts.front() : AltSettingInfo{};

    uint32_t oldSampleRate = g_audioState.sampleRate.load();
    int oldSubframeSize = g_audioState.subframeSize.load();
    int oldAltSetting = g_audioState.currentAltSetting.load();
    bool rate_changed = (oldSampleRate != newSampleRate);
    bool alt_changed = has_selected_alt && (primary_alt.subframe_size != oldSubframeSize || primary_alt.altsetting != oldAltSetting);
    bool altsetting_changed = false;
    bool stream_was_stopped = (g_audioState.isoThread == nullptr ||
                               g_audioState.isoThreadExited.load() ||
                               g_audioState.stopIsoThread.load() ||
                               g_audioState.isAutoSuspending.load() ||
                               g_audioState.activeIsoTransfers.load() == 0);
    bool needs_reconfig = alt_changed || rate_changed || stream_was_stopped || g_audioState.isWarmingUp.load();

    if (needs_reconfig) {
        if (g_audioState.isWarmingUp.load()) {
            g_audioState.isWarmingUp.store(false);
            g_audioState.warmupSilenceFrames.store(0);
        }
        stop_and_join_iso_thread("format or rate reconfiguration");
    }

    g_audioState.sampleRate.store(newSampleRate);
    g_audioState.channels.store(newChannels);
    g_audioState.sourceBitDepth.store(newSourceBitDepth);
    g_audioState.sourceIsFloatPcm.store(newSourceIsFloatPcm, std::memory_order_release);
    g_audioState.trackHardResetPending.store(true, std::memory_order_release);
    g_audioState.peqState.requestStateReset();
    g_audioState.peqState.updateCoefficients(newSampleRate);
    g_audioState.compressorState.requestStateReset();
    g_audioState.compressorState.updateCoefficients(newSampleRate);

    g_audioState.isSwapping.store(false);
    g_audioState.swappingZeroUrbCount.store(0);
    g_audioState.isSwappingAck.store(false);

    apply_pending_seek_before_start(newSampleRate, totalFrames, g_audioState.pcmBufferCapacityFrames.load());

    if (needs_reconfig) {
        bool started = false;
        auto try_candidate_alt = [&](const AltSettingInfo &cand, bool allow_reset) -> bool {
            if (g_audioState.usbHandle == nullptr) return false;
            bool this_alt_changed = false;
            if (!negotiate_usb_format_and_clock(cand, newSampleRate, this_alt_changed, allow_reset)) {
                return false;
            }
            altsetting_changed = this_alt_changed;
            double silence_duration = (rate_changed || altsetting_changed) ? 0.20 : (stream_was_stopped ? 0.08 : 0.015);
            g_audioState.warmupSilenceFrames.store(static_cast<uint32_t>(newSampleRate * silence_duration));
            g_audioState.lastAntiPopPaddingUs.store(static_cast<int64_t>(silence_duration * 1000000.0));
            g_audioState.currentVolume = 0.0f;
            g_audioState.isPlaying.store(true);
            start_iso_streaming_thread("TsrossaIso");
            if (g_audioState.activeIsoTransfers.load() > 0) {
                return true;
            }
            stop_and_join_iso_thread("altsetting candidate zero transfers");
            g_audioState.isPlaying.store(false);
            return false;
        };

        if (has_selected_alt) {
            std::vector<AltSettingInfo> candidate_alts;
            for (const auto &a : ranked_alts) {
                if (a.subframe_size >= target_sf) {
                    candidate_alts.push_back(a);
                }
            }
            if (candidate_alts.empty()) {
                candidate_alts = ranked_alts;
            }
            for (size_t idx = 0; idx < candidate_alts.size(); ++idx) {
                if (g_audioState.usbHandle == nullptr) break;
                if (idx > 0) {
                    snprintf(dbg, sizeof(dbg),
                             "Altsetting fallback[%zu]: trying iface=%d alt=%d sf=%d maxPkt=%d",
                             idx, candidate_alts[idx].interface_num, candidate_alts[idx].altsetting,
                             candidate_alts[idx].subframe_size, candidate_alts[idx].max_packet_size);
                    record_usb_diag(dbg);
                }
                if (try_candidate_alt(candidate_alts[idx], /*allow_reset=*/false)) {
                    started = true;
                    break;
                }
            }
            if (!started && g_audioState.usbHandle != nullptr) {
                started = try_candidate_alt(candidate_alts.front(), /*allow_reset=*/true);
            }
        }
        (void)started;
    } else {
        g_audioState.warmupSilenceFrames.store(static_cast<uint32_t>(newSampleRate * 0.015));
        g_audioState.currentVolume = 0.0f;
        g_audioState.isPlaying.store(true);
        if (g_audioState.isoThread == nullptr) start_iso_streaming_thread("TsrossaIso");
    }

    if (g_audioState.usbHandle == nullptr || g_audioState.activeIsoTransfers.load() == 0) {
        snprintf(dbg, sizeof(dbg),
                 "=== playAudio ERROR: 0 active Isochronous transfers! (iface=%d alt=%d ep=0x%02X handleNull=%d) ===",
                 g_audioState.usbAudioInterface, g_audioState.currentAltSetting.load(), g_audioState.epAddress,
                 g_audioState.usbHandle == nullptr ? 1 : 0);
        record_usb_diag(dbg);
        stop_and_join_iso_thread("zero active transfers");
        {
            std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
            if (g_audioState.activeDecoder != nullptr) { g_audioState.activeDecoder->close(); g_audioState.activeDecoder.reset(); }
        }
        playAudio_cleanup_on_negotiation_failure();
        return -3;
    }

    bool needMoreDecode = (g_audioState.decodedFrames.load(std::memory_order_relaxed) <
                           g_audioState.totalFrames.load(std::memory_order_relaxed));
    g_audioState.cancelDecoding.store(false);
    g_audioState.isDecoding.store(needMoreDecode, std::memory_order_release);
    if (g_audioState.decodeThread == nullptr) {
        g_audioState.decodeThread = new std::thread(decoder_thread_func);
    } else {
        g_audioState.decoderCv.notify_one();
    }

    snprintf(dbg, sizeof(dbg), "=== playAudio SUCCESS: isPlaying=true, activeIsoTransfers=%d ===",
             g_audioState.activeIsoTransfers.load());
    record_usb_diag(dbg);
    return 0;
}

void pause_audio_internal() {
    g_audioState.isPlaying.store(false);
}

bool resume_audio_internal() {
    if (g_audioState.deviceWedged.load()) {
        LOGW("resumeAudio: Device is wedged. Falling back to playAudio restart.");
        g_audioState.isPlaying.store(false);
        return false;
    }

    uint64_t decoded = g_audioState.decodedFrames.load(std::memory_order_acquire);
    uint64_t total = g_audioState.totalFrames.load(std::memory_order_acquire);
    uint64_t currentPos = g_audioState.pcmIndex.load(std::memory_order_acquire);
    if (g_audioState.pcmBuffer.empty() || decoded == 0 || total == 0 ||
        g_audioState.isFinished.load() || currentPos >= total) {
        g_audioState.isPlaying.store(false);
        return false;
    }

    g_audioState.isSwapping.store(false);
    g_audioState.pausedZeroUrbCount.store(0);
    g_audioState.resetErrorCounters();

    if ((g_audioState.isoThread == nullptr ||
         g_audioState.isoThreadExited.load() ||
         g_audioState.stopIsoThread.load() ||
         g_audioState.isAutoSuspending.load() ||
         g_audioState.activeIsoTransfers.load() == 0) &&
        g_audioState.usbHandle != nullptr) {
        LOGI("resumeAudio: Waking isochronous stream from >3s pause auto-suspend at frame %llu / %llu",
             (unsigned long long)currentPos, (unsigned long long)total);

        stop_and_join_iso_thread("wake from pause auto-suspend");

        int iface = g_audioState.usbAudioInterface;
        int alt = g_audioState.currentAltSetting.load();
        if (alt <= 0) alt = g_audioState.lastActiveAltSetting.load();
        if (iface >= 0 && alt > 0) {
            std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
            int ioctl_res = -999, ioctl_err = 0;
            activate_streaming_altsetting_with_retry(iface, alt, ioctl_res, ioctl_err);
            g_audioState.currentAltSetting.store(alt);
            g_audioState.lastActiveAltSetting.store(alt);
            set_volume(g_audioState.rawLinearVolume.load(std::memory_order_relaxed));
        }

        uint32_t sr = g_audioState.sampleRate.load();
        if (sr == 0) sr = 44100;
        g_audioState.warmupSilenceFrames.store(static_cast<uint32_t>(sr * 0.015));
        g_audioState.currentVolume = 0.0f;
        g_audioState.isPlaying.store(true);

        start_iso_streaming_thread("TsrossaIso");
        if (g_audioState.activeIsoTransfers.load() == 0) {
            stop_and_join_iso_thread("resume zero active transfers");
            g_audioState.isPlaying.store(false);
            return false;
        }
        g_audioState.decoderCv.notify_one();
        return true;
    }

    g_audioState.isPlaying.store(true);
    g_audioState.decoderCv.notify_one();
    return true;
}

void stop_audio_internal() {
    g_audioState.isPlaying = false;
    g_audioState.isSwapping.store(false);
    g_audioState.isAutoSuspending.store(false);
    g_audioState.needGaplessDecoderHandoff.store(false);
    stop_and_join_decode_thread();
    {
        std::lock_guard<std::mutex> lock(g_audioState.decoderMutex);
        if (g_audioState.activeDecoder != nullptr) {
            g_audioState.activeDecoder->close();
            g_audioState.activeDecoder.reset();
        }
    }
    stop_and_join_iso_thread("stopAudio");
    g_audioState.resetErrorCounters();
    if (g_audioState.usbHandle != nullptr && g_audioState.usbAudioInterface >= 0) {
        std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
        if (g_audioState.usbHandle != nullptr) {
            libusb_set_interface_alt_setting(g_audioState.usbHandle, g_audioState.usbAudioInterface, 0);
        }
        g_audioState.currentAltSetting.store(0);
    }
}

bool trigger_warmup_internal(int durationMs) {
    if (g_audioState.usbHandle == nullptr) return false;
    if (g_audioState.isWarmingUp.load()) {
        cancel_warmup_internal();
        return false;
    }
    if (g_audioState.isPlaying.load()) return true;

    if (g_audioState.isoThread != nullptr) stop_and_join_iso_thread("warmup start");

    uint32_t sr = g_audioState.sampleRate.load();
    if (sr == 0) {
        sr = g_audioState.lastKnownGoodSampleRate.load();
        if (sr == 0) sr = 48000;
        g_audioState.sampleRate.store(sr);
    }
    if (g_audioState.channels.load() == 0) g_audioState.channels.store(2);

    if (!g_audioState.validAlts.empty()) {
        const auto &alt = g_audioState.validAlts[0];
        g_audioState.subframeSize.store(alt.subframe_size);
        g_audioState.negotiatedBitResolution.store(alt.bit_resolution);
        g_audioState.maxPacketSize = alt.max_packet_size;
        g_audioState.epAddress = alt.ep_out;
        g_audioState.epFeedback = alt.ep_feedback;
        g_audioState.isAsync.store(alt.is_async, std::memory_order_release);
        g_audioState.epFeedbackBInterval = alt.ep_feedback_bInterval;
        g_audioState.epFeedbackMaxPkt = alt.ep_feedback_max_pkt;
        g_audioState.usbAudioInterface = alt.interface_num;

        {
            std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
            libusb_claim_interface(g_audioState.usbHandle, alt.interface_num);
            libusb_set_interface_alt_setting(g_audioState.usbHandle, alt.interface_num, 0);
            std::this_thread::sleep_for(std::chrono::milliseconds(10));
            g_audioState.currentAltSetting.store(0);

            if (g_audioState.uacVersion.load() == 2 &&
                g_audioState.clockSourceProgrammable &&
                g_audioState.clockSourceId != -1) {
                uint8_t data[4] = {
                    static_cast<uint8_t>(sr & 0xFF), static_cast<uint8_t>((sr >> 8) & 0xFF),
                    static_cast<uint8_t>((sr >> 16) & 0xFF), static_cast<uint8_t>((sr >> 24) & 0xFF)
                };
                libusb_control_transfer(g_audioState.usbHandle, 0x21, 0x01, (0x01 << 8),
                                        (g_audioState.clockSourceId << 8) | g_audioState.acInterfaceNum, data, 4, 400);
            } else if (g_audioState.uacVersion.load() == 1) {
                unsigned char data[3] = {
                    static_cast<unsigned char>(sr & 0xFF), static_cast<unsigned char>((sr >> 8) & 0xFF),
                    static_cast<unsigned char>((sr >> 16) & 0xFF)
                };
                libusb_control_transfer(g_audioState.usbHandle, 0x22, 0x01, (0x01 << 8), g_audioState.epAddress, data, 3, 400);
            }

            std::this_thread::sleep_for(std::chrono::milliseconds(25));
            int warmup_ioctl_res = -999, warmup_ioctl_err = 0;
            activate_streaming_altsetting_with_retry(alt.interface_num, alt.altsetting, warmup_ioctl_res, warmup_ioctl_err);
            std::this_thread::sleep_for(std::chrono::milliseconds(5));
            g_audioState.currentAltSetting.store(alt.altsetting);
            g_audioState.lastActiveAltSetting.store(alt.altsetting);
        }
    } else if (g_audioState.subframeSize.load() == 0) {
        g_audioState.subframeSize.store(4);
    }

    int dur = (durationMs > 0) ? durationMs : 1500;
    uint32_t silenceFrames = static_cast<uint32_t>((static_cast<uint64_t>(sr) * dur) / 1000);
    g_audioState.warmupSilenceFrames.store(silenceFrames);
    g_audioState.isWarmingUp.store(true);

    if (g_audioState.currentFilePath.empty() && g_audioState.pcmBuffer.empty()) {
        g_audioState.pcmIndex.store(0);
        g_audioState.decodedFrames.store(0);
        g_audioState.hasNextTrack.store(false);
    }

    start_iso_streaming_thread("TsrossaIsoWarm");
    std::thread([dur]() {
        std::this_thread::sleep_for(std::chrono::milliseconds(dur + 100));
        ApiMutexLock lock("warmup_watchdog");
        if (g_audioState.isWarmingUp.load()) {
            g_audioState.isWarmingUp.store(false);
            if (!g_audioState.isPlaying.load()) {
                stop_and_join_iso_thread("warmup complete");
                if (g_audioState.usbHandle != nullptr && g_audioState.usbAudioInterface >= 0) {
                    std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
                    if (g_audioState.usbHandle != nullptr) {
                        libusb_set_interface_alt_setting(g_audioState.usbHandle, g_audioState.usbAudioInterface, 0);
                    }
                    g_audioState.currentAltSetting.store(0);
                }
            }
            LOGI("DAC Warmup completed.");
        }
    }).detach();
    return true;
}

bool cancel_warmup_internal() {
    if (!g_audioState.isWarmingUp.load()) return false;
    g_audioState.isWarmingUp.store(false);
    g_audioState.warmupSilenceFrames.store(0);
    if (!g_audioState.isPlaying.load()) {
        stop_and_join_iso_thread("warmup cancelled");
        if (g_audioState.usbHandle != nullptr && g_audioState.usbAudioInterface >= 0) {
            std::lock_guard<std::recursive_mutex> usbCtrlLock(g_usbControlMutex);
            if (g_audioState.usbHandle != nullptr) {
                libusb_set_interface_alt_setting(g_audioState.usbHandle, g_audioState.usbAudioInterface, 0);
            }
            g_audioState.currentAltSetting.store(0);
        }
    }
    LOGI("DAC Warmup cancelled.");
    return true;
}

bool is_warming_up_internal() {
    return g_audioState.isWarmingUp.load();
}
