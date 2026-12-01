#ifndef TSROSSA_DYNAMICS_COMPRESSOR_STATE_H
#define TSROSSA_DYNAMICS_COMPRESSOR_STATE_H

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <mutex>

#include "DspTypes.h"

/**
 * Lock-free 4-slot coefficient ring state for [DynamicsCompressor].
 * `snapshotActiveBank()` is 100% zero-alloc and lock-free for real-time audio threads.
 */
struct DynamicsCompressorState {
    static constexpr uint32_t kNumBanks = 4;

    std::atomic<bool> enabled{false};
    std::atomic<bool> stateResetPending{true};

    DynamicsCompressorConfig config;
    CompressorCoeffBank banks[kNumBanks];
    std::atomic<uint32_t> activeBankIndex{0};
    std::mutex coeffWriteMutex;

    DynamicsCompressorState() {
        updateCoefficients(48000U);
    }

    void requestStateReset() {
        stateResetPending.store(true, std::memory_order_release);
    }

    bool consumeStateResetIfPending() {
        return stateResetPending.exchange(false, std::memory_order_acq_rel);
    }

    CompressorCoeffBank snapshotActiveBank() const {
        const uint32_t idx = activeBankIndex.load(std::memory_order_acquire) & (kNumBanks - 1U);
        return banks[idx];
    }

    void setFullConfig(
        bool isEnabled,
        float downThresholdDb,
        float downRatio,
        float upThresholdDb,
        float upRatio,
        float maxUpwardBoostDb,
        float floorThresholdDb,
        float kneeDb,
        float attackMs,
        float releaseMs,
        float makeupGainDb,
        float sidechainHpfHz,
        bool useRmsDetector,
        uint32_t currentSampleRate
    ) {
        const bool wasEnabled = enabled.load(std::memory_order_relaxed);
        {
            std::lock_guard<std::mutex> lock(coeffWriteMutex);
            config.downThresholdDb = static_cast<double>(downThresholdDb);
            config.downRatio = static_cast<double>(downRatio);
            config.upThresholdDb = static_cast<double>(upThresholdDb);
            config.upRatio = static_cast<double>(upRatio);
            config.maxUpwardBoostDb = static_cast<double>(maxUpwardBoostDb);
            config.floorThresholdDb = static_cast<double>(floorThresholdDb);
            config.kneeDb = static_cast<double>(kneeDb);
            config.attackMs = static_cast<double>(attackMs);
            config.releaseMs = static_cast<double>(releaseMs);
            config.makeupGainDb = static_cast<double>(makeupGainDb);
            config.sidechainHpfHz = static_cast<double>(sidechainHpfHz);
            config.useRmsDetector = useRmsDetector;
            const uint32_t sr = (currentSampleRate > 0U) ? currentSampleRate : 48000U;
            updateCoefficientsLocked(sr);
        }
        if (isEnabled && !wasEnabled) {
            requestStateReset();
        }
        enabled.store(isEnabled, std::memory_order_release);
    }

    void updateCoefficients(uint32_t targetSampleRate) {
        if (targetSampleRate == 0U) return;
        std::lock_guard<std::mutex> lock(coeffWriteMutex);
        updateCoefficientsLocked(targetSampleRate);
    }

private:
    void updateCoefficientsLocked(uint32_t targetSampleRate) {
        if (targetSampleRate == 0U) return;
        const uint32_t nextIdx = (activeBankIndex.load(std::memory_order_relaxed) + 1U) & (kNumBanks - 1U);
        CompressorCoeffBank &bank = banks[nextIdx];

        const double sr = static_cast<double>(targetSampleRate);
        const double downThresh = std::max(-40.0, std::min(0.0, config.downThresholdDb));
        const double downRat = std::max(1.0, std::min(20.0, config.downRatio));
        const double upThresh = std::max(-54.0, std::min(downThresh, std::min(-6.0, config.upThresholdDb)));
        const double upRat = std::max(1.0, std::min(10.0, config.upRatio));
        const double maxUp = std::max(0.0, std::min(12.0, config.maxUpwardBoostDb));
        const double floorThresh = std::max(-80.0, std::min(upThresh - 6.0, std::min(-30.0, config.floorThresholdDb)));
        const double knee = std::max(0.0, std::min(12.0, config.kneeDb));
        const double attMs = std::max(0.5, std::min(100.0, config.attackMs));
        const double relMs = std::max(20.0, std::min(1000.0, config.releaseMs));
        const double makeupDb = std::max(-6.0, std::min(12.0, config.makeupGainDb));
        const double hpfHz = (config.sidechainHpfHz <= 1.0) ? 0.0 : std::max(20.0, std::min(250.0, config.sidechainHpfHz));

        bank.downThresholdDb = downThresh;
        bank.downRatio = downRat;
        bank.upThresholdDb = upThresh;
        bank.upRatio = upRat;
        bank.maxUpwardBoostDb = maxUp;
        bank.floorThresholdDb = floorThresh;
        bank.gateTransitionDb = 6.0;
        bank.kneeDb = knee;
        bank.attackCoeff = std::exp(-1.0 / (sr * attMs * 0.001));
        bank.releaseCoeff = std::exp(-1.0 / (sr * relMs * 0.001));
        bank.fastUpwardRetractCoeff = std::exp(-1.0 / (sr * 0.0012));
        bank.rmsCoeff = std::exp(-1.0 / (sr * 0.030));
        bank.peakHoldFrames = std::max(1, static_cast<int>(std::llround(sr * 0.012)));
        bank.peakReleaseCoeff = std::exp(-1.0 / (sr * 0.050));

        if (hpfHz > 0.0) {
            const double safeHpf = std::min(hpfHz, sr * 0.40);
            const double w0 = 2.0 * 3.14159265358979323846 * safeHpf / sr;
            const double cosW0 = std::cos(w0);
            const double sinW0 = std::sin(w0);
            const double alpha = sinW0 / (2.0 * 0.7071067811865475);
            const double a0 = 1.0 + alpha;
            const double invA0 = 1.0 / a0;
            bank.scHpfB0 = ((1.0 + cosW0) * 0.5) * invA0;
            bank.scHpfB1 = -(1.0 + cosW0) * invA0;
            bank.scHpfB2 = ((1.0 + cosW0) * 0.5) * invA0;
            bank.scHpfA1 = (-2.0 * cosW0) * invA0;
            bank.scHpfA2 = (1.0 - alpha) * invA0;
            bank.scHpfEnabled = true;
        } else {
            bank.scHpfB0 = 1.0;
            bank.scHpfB1 = 0.0;
            bank.scHpfB2 = 0.0;
            bank.scHpfA1 = 0.0;
            bank.scHpfA2 = 0.0;
            bank.scHpfEnabled = false;
        }
        bank.makeupGainDb = makeupDb;
        bank.makeupSmoothCoeff = std::exp(-1.0 / (sr * 0.015));
        bank.sampleRate = targetSampleRate;
        bank.useRmsDetector = config.useRmsDetector;
        bank.hasActiveProcessing =
            (downRat > 1.001) || (upRat > 1.001 && maxUp > 0.01) || (std::abs(makeupDb) > 0.01);

        activeBankIndex.store(nextIdx, std::memory_order_release);
    }
};

#endif // TSROSSA_DYNAMICS_COMPRESSOR_STATE_H
