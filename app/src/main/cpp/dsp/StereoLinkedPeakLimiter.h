#ifndef TSROSSA_STEREO_LINKED_PEAK_LIMITER_H
#define TSROSSA_STEREO_LINKED_PEAK_LIMITER_H

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>

#include "DspTypes.h"

/**
 * Stereo-Linked Smooth Lookahead Peak Limiter (Zero-ILD-Shift, O(1) Sliding Window Max):
 * - 100.0000% bit-linear whenever stereo peak <= -0.10 dBFS.
 * - Zero heap allocation, zero locks (owned exclusively by real-time iso_callback thread).
 */
class StereoLinkedPeakLimiter {
public:
    static constexpr int kMaxLookahead = 512;
    static constexpr int kDequeCap = 1024; // Power-of-two >= kMaxLookahead + 1
    static constexpr int kDequeMask = kDequeCap - 1;
    // -0.10 dBFS linear ceiling (0.9885530946569389 * 2147483647.0)
    static constexpr double kCeilingPcm32 = 2122892279.0;

    static inline int computeLimiterLookaheadFrames(uint32_t sampleRate) {
        if (sampleRate > 240000U) return 512;
        if (sampleRate > 120000U) return 256;
        if (sampleRate > 60000U) return 128;
        return 64;
    }

    StereoLinkedPeakLimiter() {
        reset(48000);
    }

    void reset(uint32_t sampleRate) {
        if (sampleRate == 0) sampleRate = 48000;
        configuredSampleRate = sampleRate;
        // Scale lookahead proportionally (~1.45 ms across 44.1 kHz .. 384 kHz):
        // 44.1/48k -> 64, 88.2/96k -> 128, 176.4/192k -> 256, 352.8/384k -> 512
        lookaheadFrames = std::min(computeLimiterLookaheadFrames(sampleRate), kMaxLookahead);

        attackCoeff = std::exp(-3.0 / static_cast<double>(lookaheadFrames));
        releaseCoeff = std::exp(-1.0 / (static_cast<double>(sampleRate) * 0.060));

        std::memset(delayBuf, 0, sizeof(delayBuf));
        writePos = 0;
        dqHead = 0;
        dqTail = 0;
        frameCounter = 0;
        currentGain = 1.0;
    }

    inline int getLookaheadFrames() const { return lookaheadFrames; }

    inline double getCurrentGain() const { return currentGain; }

    inline void ensureSampleRate(uint32_t sampleRate) {
        if (sampleRate > 0 && sampleRate != configuredSampleRate) {
            reset(sampleRate);
        }
    }

    inline void processFrame(double *samples, uint32_t chCount) {
        const uint32_t safeCh = (chCount > static_cast<uint32_t>(kMaxPeqChannels))
                                    ? static_cast<uint32_t>(kMaxPeqChannels)
                                    : chCount;

        double curPeak = 0.0;
        double delayed[kMaxPeqChannels];
        for (uint32_t c = 0; c < safeCh; ++c) {
            const double inVal = samples[c];
            const double absIn = std::abs(inVal);
            if (absIn > curPeak) curPeak = absIn;
            delayed[c] = delayBuf[writePos][c];
            delayBuf[writePos][c] = inVal;
        }
        writePos++;
        if (writePos >= lookaheadFrames) writePos = 0;

        const uint64_t n = frameCounter++;
        while (dqHead != dqTail && dequeVal[(dqTail - 1) & kDequeMask] <= curPeak) {
            dqTail = (dqTail - 1) & kDequeMask;
        }
        dequePos[dqTail] = n;
        dequeVal[dqTail] = curPeak;
        dqTail = (dqTail + 1) & kDequeMask;

        while (dqHead != dqTail &&
               dequePos[dqHead] + static_cast<uint64_t>(lookaheadFrames) < n) {
            dqHead = (dqHead + 1) & kDequeMask;
        }
        const double windowPeak = (dqHead != dqTail) ? dequeVal[dqHead] : curPeak;

        const double targetGain = (windowPeak > kCeilingPcm32)
                                      ? (kCeilingPcm32 / windowPeak)
                                      : 1.0;

        if (targetGain < currentGain) {
            currentGain = targetGain + (currentGain - targetGain) * attackCoeff;
        } else if (currentGain < 1.0) {
            currentGain = targetGain + (currentGain - targetGain) * releaseCoeff;
            if (currentGain > 0.9999999 && targetGain >= 1.0) {
                currentGain = 1.0;
            }
        }

        double delayedPeak = 0.0;
        for (uint32_t c = 0; c < safeCh; ++c) {
            const double a = std::abs(delayed[c]);
            if (a > delayedPeak) delayedPeak = a;
        }
        if (delayedPeak * currentGain > kCeilingPcm32 && delayedPeak > 0.0) {
            currentGain = kCeilingPcm32 / delayedPeak;
        }

        for (uint32_t c = 0; c < safeCh; ++c) {
            samples[c] = delayed[c] * currentGain;
        }
    }

private:
    double delayBuf[kMaxLookahead][kMaxPeqChannels]{};
    uint64_t dequePos[kDequeCap]{};
    double dequeVal[kDequeCap]{};
    uint32_t dqHead = 0;
    uint32_t dqTail = 0;
    uint64_t frameCounter = 0;
    int lookaheadFrames = 64;
    int writePos = 0;
    uint32_t configuredSampleRate = 48000;
    double attackCoeff = 0.95;
    double releaseCoeff = 0.9996;
    double currentGain = 1.0;
};

#endif // TSROSSA_STEREO_LINKED_PEAK_LIMITER_H
