#include "AudioStreamer.h"
#include "AudioEngineState.h"
#include "AudioDecoder.h"

#include <algorithm>
#include <chrono>
#include <sys/prctl.h>
#include <sys/resource.h>
#include <thread>

void stop_and_join_decode_thread() {
    if (g_audioState.decodeThread != nullptr) {
        g_audioState.cancelDecoding.store(true);
        g_audioState.decoderCv.notify_all();
        if (g_audioState.decodeThread->joinable()) g_audioState.decodeThread->join();
        delete g_audioState.decodeThread;
        g_audioState.decodeThread = nullptr;
    }
    g_audioState.isDecoding.store(false);
}

void decoder_thread_func() {
    pthread_setname_np(pthread_self(), "TsrossaDecode");
    prctl(PR_SET_TIMERSLACK, 1, 0, 0, 0);
    setpriority(PRIO_PROCESS, 0, 0);

    for (int w = 0; w < 25; w++) {
        if (g_audioState.cancelDecoding.load() ||
            g_audioState.pcmIndex.load(std::memory_order_relaxed) > 48000) {
            break;
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }

    constexpr uint64_t CHUNK_FRAMES = 16384ULL;

    while (!g_audioState.cancelDecoding.load(std::memory_order_relaxed)) {
        if (g_audioState.needGaplessDecoderHandoff.load(std::memory_order_acquire)) {
            std::lock_guard<std::mutex> lock(g_audioState.decoderMutex);
            if (g_audioState.needGaplessDecoderHandoff.load(std::memory_order_acquire)) {
                if (g_audioState.activeDecoder != nullptr) g_audioState.activeDecoder->close();
                g_audioState.activeDecoder = std::move(g_audioState.nextActiveDecoder);
                g_audioState.needGaplessDecoderHandoff.store(false, std::memory_order_release);
            }
            continue;
        }

        uint64_t total = 0, current = 0, capacity = 0, mySeekGen = 0;
        uint32_t channels = 2;
        bool needWait = false;
        {
            std::lock_guard<std::mutex> lock(g_audioState.decoderMutex);
            if (g_audioState.needGaplessDecoderHandoff.load(std::memory_order_acquire)) continue;
            mySeekGen = g_audioState.seekGeneration.load(std::memory_order_acquire);
            total = g_audioState.totalFrames.load(std::memory_order_acquire);
            current = g_audioState.decodedFrames.load(std::memory_order_acquire);
            capacity = g_audioState.pcmBufferCapacityFrames.load(std::memory_order_acquire);
            channels = g_audioState.channels.load(std::memory_order_acquire);
            if (channels == 0) channels = 2;

            if (current >= total || g_audioState.activeDecoder == nullptr ||
                g_audioState.isInitializingTrack.load(std::memory_order_acquire)) {
                needWait = true;
            }
        }
        if (needWait) {
            g_audioState.isDecoding.store(false, std::memory_order_release);
            std::unique_lock<std::mutex> lock(g_audioState.decoderMutex);
            if (g_audioState.cancelDecoding.load()) break;
            g_audioState.decoderCv.wait_for(lock, std::chrono::milliseconds(50), [] {
                return g_audioState.cancelDecoding.load() ||
                       g_audioState.needGaplessDecoderHandoff.load(std::memory_order_acquire) ||
                       (!g_audioState.isInitializingTrack.load(std::memory_order_acquire) &&
                        g_audioState.activeDecoder != nullptr &&
                        g_audioState.decodedFrames.load(std::memory_order_acquire) <
                            g_audioState.totalFrames.load(std::memory_order_acquire));
            });
            continue;
        }

        uint64_t readIdx = g_audioState.pcmIndex.load(std::memory_order_acquire);
        if (capacity > 0 && current >= readIdx &&
            (current - readIdx) + CHUNK_FRAMES + RING_BUFFER_SAFETY_FRAMES > capacity) {
            g_audioState.isDecoding.store(false, std::memory_order_release);
            std::unique_lock<std::mutex> lock(g_audioState.decoderMutex);
            g_audioState.decoderCv.wait_for(lock, std::chrono::milliseconds(20));
            continue;
        }

        g_audioState.isDecoding.store(true, std::memory_order_release);
        uint64_t remaining = (total > current) ? (total - current) : 0;
        uint64_t framesToDecode = std::min<uint64_t>(CHUNK_FRAMES, remaining);
        if (framesToDecode == 0) {
            g_audioState.isDecoding.store(false, std::memory_order_release);
            continue;
        }

        uint64_t writeSlot = (capacity > 0) ? (current % capacity) : current;
        uint64_t contiguousSlots = (capacity > 0) ? (capacity - writeSlot) : framesToDecode;
        if (framesToDecode > contiguousSlots) framesToDecode = contiguousSlots;

        if (g_audioState.pcmBuffer.empty()) {
            g_audioState.isDecoding.store(false, std::memory_order_release);
            std::this_thread::sleep_for(std::chrono::milliseconds(5));
            continue;
        }

        uint64_t newDecoded = current;
        bool seekChangedOrAborted = false;
        {
            std::lock_guard<std::mutex> lock(g_audioState.decoderMutex);
            if (g_audioState.seekGeneration.load(std::memory_order_acquire) != mySeekGen ||
                g_audioState.needGaplessDecoderHandoff.load(std::memory_order_acquire) ||
                g_audioState.isInitializingTrack.load(std::memory_order_acquire) ||
                g_audioState.decodedFrames.load(std::memory_order_acquire) != current ||
                g_audioState.activeDecoder == nullptr ||
                g_audioState.pcmBuffer.empty()) {
                seekChangedOrAborted = true;
            } else {
                int32_t *writePtr = g_audioState.pcmBuffer.data() + (writeSlot * channels);
                size_t read = g_audioState.activeDecoder->read_pcm_frames_s32(framesToDecode, writePtr);
                if (read == 0) {
                    LOGI("[TsrossaDecode] Decoder reached EOF at frame %llu / %llu",
                         (unsigned long long)current, (unsigned long long)total);
                    uint64_t curPcmIdx = g_audioState.pcmIndex.load(std::memory_order_acquire);
                    if (current >= curPcmIdx && current > 0) {
                        g_audioState.totalFrames.store(current, std::memory_order_release);
                        g_audioState.decodedFrames.store(current, std::memory_order_release);
                    } else {
                        g_audioState.decodedFrames.store(total, std::memory_order_release);
                    }
                    g_audioState.isDecoding.store(false, std::memory_order_release);
                    seekChangedOrAborted = true;
                } else {
                    newDecoded = current + read;
                    g_audioState.decodedFrames.store(newDecoded, std::memory_order_release);
                    if (newDecoded >= total) g_audioState.isDecoding.store(false, std::memory_order_release);
                }
            }
        }

        if (seekChangedOrAborted) continue;

        uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
        uint64_t latestReadIdx = g_audioState.pcmIndex.load(std::memory_order_relaxed);
        if (sr > 0 && newDecoded > latestReadIdx + (uint64_t)sr * 3) {
            std::this_thread::sleep_for(std::chrono::milliseconds(2));
        }
    }

    g_audioState.isDecoding.store(false, std::memory_order_release);
    LOGI("[TsrossaDecode] Exiting background decode thread.");
}

void apply_pending_seek_before_start(uint32_t sr, uint64_t totalFrames, uint64_t capacityFrames) {
    double pendingSeek = g_audioState.pendingSeekSeconds.exchange(-1.0);
    if (pendingSeek < 0.0 || sr == 0 || totalFrames == 0) return;
    uint64_t seekFrame = static_cast<uint64_t>(pendingSeek * static_cast<double>(sr));
    if (totalFrames != kUnknownTotalFrames) {
        uint64_t safetyTail = std::min<uint64_t>(sr / 4, (totalFrames > 1) ? (totalFrames - 1) : 0);
        uint64_t maxSafeFrame = (totalFrames > safetyTail && safetyTail > 0) ? (totalFrames - safetyTail) : (totalFrames - 1);
        if (seekFrame > maxSafeFrame) seekFrame = maxSafeFrame;
    }

    std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
    g_audioState.seekGeneration.fetch_add(1, std::memory_order_acq_rel);
    uint64_t curDecoded = g_audioState.decodedFrames.load(std::memory_order_acquire);

    if (seekFrame < curDecoded && seekFrame < capacityFrames &&
        (totalFrames <= capacityFrames || curDecoded <= capacityFrames)) {
        g_audioState.pcmIndex.store(seekFrame, std::memory_order_release);
    } else {
        if (g_audioState.activeDecoder != nullptr) g_audioState.activeDecoder->seek(seekFrame);
        g_audioState.decodedFrames.store(seekFrame, std::memory_order_release);
        g_audioState.pcmIndex.store(seekFrame, std::memory_order_release);
    }
}

bool prepare_next_track_internal(const std::string &path) {
    uint32_t myGen = ++g_audioState.prepareNextGen;

    int waitTicks = 0;
    while (g_audioState.isDecoding.load(std::memory_order_acquire) && waitTicks < 20) {
        if (!g_audioState.isPlaying.load() || g_audioState.cancelDecoding.load()) return false;
        if (g_audioState.prepareNextGen.load() != myGen) return false;
        uint64_t decoded = g_audioState.decodedFrames.load(std::memory_order_relaxed);
        uint64_t readIdx = g_audioState.pcmIndex.load(std::memory_order_relaxed);
        uint32_t sr = g_audioState.sampleRate.load(std::memory_order_relaxed);
        if (sr > 0 && decoded > readIdx && (decoded - readIdx) >= static_cast<uint64_t>(sr) * 5) break;
        std::this_thread::sleep_for(std::chrono::milliseconds(50));
        waitTicks++;
    }

    auto nextDecoder = std::make_unique<AudioDecoder>();
    if (!nextDecoder->open(path.c_str())) return false;
    uint64_t totalFrames = nextDecoder->totalPCMFrameCount;
    int channels = nextDecoder->channels;
    int sampleRate = nextDecoder->sampleRate;
    int bitsPerSample = nextDecoder->bitsPerSample;
    bool isFloatPcm = nextDecoder->isFloatPcm;
    if (channels <= 0) channels = 2;

    uint64_t maxNextFrames = MAX_NEXT_RING_BUFFER_BYTES / ((uint64_t)channels * sizeof(int32_t));
    const bool unknownTotalFrames = (totalFrames == 0);
    uint64_t targetCapacityFrames = unknownTotalFrames ? maxNextFrames : std::min(totalFrames, maxNextFrames);

    std::vector<int32_t> tempBuffer;
    try {
        tempBuffer.resize(targetCapacityFrames * channels);
    } catch (const std::bad_alloc &) {
        LOGE("OOM: Not enough memory for next track pre-buffer (%llu frames)!", (unsigned long long)targetCapacityFrames);
        nextDecoder->close();
        return false;
    }

    size_t framesRead = 0;
    size_t chunkSize = sampleRate;
    while (framesRead < targetCapacityFrames) {
        if (g_audioState.prepareNextGen.load() != myGen) {
            nextDecoder->close();
            return false;
        }
        size_t toRead = std::min<size_t>(chunkSize, targetCapacityFrames - framesRead);
        size_t read = nextDecoder->read_pcm_frames_s32(toRead, tempBuffer.data() + (framesRead * channels));
        if (read == 0) break;
        framesRead += read;
        std::this_thread::sleep_for(std::chrono::milliseconds(2));
    }

    if (framesRead == 0 || g_audioState.prepareNextGen.load() != myGen) {
        if (nextDecoder != nullptr) nextDecoder->close();
        return false;
    }
    if (unknownTotalFrames) {
        totalFrames = (framesRead < targetCapacityFrames)
            ? static_cast<uint64_t>(framesRead)
            : kUnknownTotalFrames;
    }

    std::unique_lock<std::mutex> lock(g_apiMutex, std::defer_lock);
    bool acquired = false;
    for (int retry = 0; retry < 50; retry++) {
        if (g_audioState.prepareNextGen.load() != myGen) {
            if (nextDecoder != nullptr) nextDecoder->close();
            return false;
        }
        if (lock.try_lock()) { acquired = true; break; }
        std::this_thread::sleep_for(std::chrono::milliseconds(10));
    }
    if (!acquired || g_audioState.prepareNextGen.load() != myGen) {
        if (nextDecoder != nullptr) nextDecoder->close();
        return false;
    }

    if (!g_audioState.pcmBufferNext.empty()) g_audioState.pcmBufferNext.clear();
    g_audioState.sampleRateNext.store(sampleRate);
    g_audioState.channelsNext.store(channels);
    g_audioState.sourceBitDepthNext.store(bitsPerSample);
    g_audioState.sourceIsFloatPcmNext.store(isFloatPcm, std::memory_order_release);
    g_audioState.nextTotalFrames.store(totalFrames);
    g_audioState.nextDecodedFrames.store(framesRead);
    g_audioState.nextPcmBufferCapacityFrames.store(targetCapacityFrames);
    {
        std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
        g_audioState.nextActiveDecoder = std::move(nextDecoder);
    }
    g_audioState.pcmBufferNext = std::move(tempBuffer);
    g_audioState.nextFilePath = path;
    g_audioState.hasNextTrack = true;
    return true;
}

bool clear_next_track_internal() {
    g_audioState.prepareNextGen++;
    ApiMutexLock lock(__func__);
    g_audioState.hasNextTrack.store(false);
    g_audioState.nextFilePath = "";
    if (!g_audioState.pcmBufferNext.empty()) g_audioState.pcmBufferNext.clear();
    g_audioState.sampleRateNext.store(0);
    g_audioState.channelsNext.store(0);
    g_audioState.sourceBitDepthNext.store(0);
    g_audioState.sourceIsFloatPcmNext.store(false, std::memory_order_release);
    g_audioState.nextTotalFrames.store(0);
    g_audioState.nextDecodedFrames.store(0);
    g_audioState.nextPcmBufferCapacityFrames.store(0);
    {
        std::lock_guard<std::mutex> dlock(g_audioState.decoderMutex);
        if (g_audioState.needGaplessDecoderHandoff.exchange(false, std::memory_order_acq_rel)) {
            if (g_audioState.activeDecoder != nullptr) g_audioState.activeDecoder->close();
            g_audioState.activeDecoder = std::move(g_audioState.nextActiveDecoder);
        } else if (g_audioState.nextActiveDecoder != nullptr) {
            g_audioState.nextActiveDecoder->close();
            g_audioState.nextActiveDecoder.reset();
        }
    }
    return true;
}

void clean_garbage_internal() {
    std::vector<int32_t> localGarbage;
    {
        std::lock_guard<std::mutex> lock(g_stateMutex);
        localGarbage.swap(g_audioState.pcmBufferGarbage);
    }
    if (!localGarbage.empty()) {
        localGarbage.clear();
        localGarbage.shrink_to_fit();
    }
}

bool seek_to_internal(double targetSeconds) {
    if (targetSeconds < 0.0) targetSeconds = 0.0;
    uint32_t sr = g_audioState.sampleRate.load(std::memory_order_acquire);
    uint64_t total = g_audioState.totalFrames.load(std::memory_order_acquire);

    if (g_audioState.isInitializingTrack.load(std::memory_order_acquire) || sr == 0 || total == 0) {
        g_audioState.pendingSeekSeconds.store(targetSeconds, std::memory_order_release);
        return true;
    }

    uint64_t targetFrame = static_cast<uint64_t>(targetSeconds * static_cast<double>(sr));
    if (total != kUnknownTotalFrames) {
        uint64_t safetyTail = std::min<uint64_t>(sr / 4, (total > 1) ? (total - 1) : 0);
        uint64_t maxSafeFrame = (total > safetyTail && safetyTail > 0) ? (total - safetyTail) : (total - 1);
        if (targetFrame > maxSafeFrame) targetFrame = maxSafeFrame;
    }

    {
        std::lock_guard<std::mutex> lock(g_audioState.decoderMutex);
        if (g_audioState.needGaplessDecoderHandoff.exchange(false, std::memory_order_acq_rel)) {
            if (g_audioState.activeDecoder != nullptr) g_audioState.activeDecoder->close();
            g_audioState.activeDecoder = std::move(g_audioState.nextActiveDecoder);
        }

        g_audioState.seekGeneration.fetch_add(1, std::memory_order_acq_rel);
        uint64_t capacity = g_audioState.pcmBufferCapacityFrames.load(std::memory_order_acquire);
        uint64_t decoded = g_audioState.decodedFrames.load(std::memory_order_acquire);

        if (capacity > 0 && total <= capacity && decoded >= total) {
            g_audioState.pcmIndex.store(targetFrame, std::memory_order_release);
        } else if (g_audioState.activeDecoder != nullptr) {
            g_audioState.activeDecoder->seek(targetFrame);
            g_audioState.decodedFrames.store(targetFrame, std::memory_order_release);
            g_audioState.pcmIndex.store(targetFrame, std::memory_order_release);
            g_audioState.isDecoding.store(true, std::memory_order_release);
        } else if (targetFrame < decoded && capacity > 0 && decoded <= capacity) {
            g_audioState.pcmIndex.store(targetFrame, std::memory_order_release);
        }
        g_audioState.trackHardResetPending.store(true, std::memory_order_release);
        g_audioState.peqState.requestStateReset();
        g_audioState.compressorState.requestStateReset();
    }

    g_audioState.decoderCv.notify_one();
    return true;
}

double get_position_internal() {
    if (g_audioState.sampleRate == 0) return 0.0;
    return static_cast<double>(g_audioState.pcmIndex.load()) / static_cast<double>(g_audioState.sampleRate.load());
}
