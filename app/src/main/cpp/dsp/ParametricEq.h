#ifndef TSROSSA_PARAMETRIC_EQ_H
#define TSROSSA_PARAMETRIC_EQ_H

#include <algorithm>
#include <atomic>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <mutex>

#include "DspTypes.h"

class ParametricEqEngine {
public:
    static void computeBiquad(
        int filterType,
        double freqHz,
        double gainDb,
        double q,
        double sampleRate,
        BiquadCoeffs &out
    ) {
        if (sampleRate <= 0.0 || freqHz <= 10.0 || freqHz >= 0.49 * sampleRate || std::abs(gainDb) < 0.005) {
            out.b0 = 1.0;
            out.b1 = 0.0;
            out.b2 = 0.0;
            out.a1 = 0.0;
            out.a2 = 0.0;
            out.isIdentity = true;
            return;
        }

        const double maxFreq = sampleRate * 0.45;
        const double safeFreq = std::max(10.0, std::min(freqHz, maxFreq));
        const double safeQ = std::max(0.1, std::min(q, 18.0));

        const double w0 = 2.0 * kPi * (safeFreq / sampleRate);
        const double cos_w0 = std::cos(w0);
        const double sin_w0 = std::sin(w0);
        const double A = std::pow(10.0, gainDb / 40.0);

        // RBJ Cookbook bandwidth with Nyquist air-preservation decramping above 0.16 * Fs
        double alpha = sin_w0 / (2.0 * safeQ);
        if (filterType == PEQ_FILTER_PEAKING && safeFreq > 0.16 * sampleRate) {
            alpha *= std::pow(std::cos(w0 * 0.5), 0.18);
        }

        double b0 = 1.0, b1 = 0.0, b2 = 0.0, a0 = 1.0, a1 = 0.0, a2 = 0.0;

        switch (filterType) {
            case PEQ_FILTER_LOW_SHELF: {
                const double two_sqrt_A_alpha = 2.0 * std::sqrt(A) * alpha;
                b0 = A * ((A + 1.0) - (A - 1.0) * cos_w0 + two_sqrt_A_alpha);
                b1 = 2.0 * A * ((A - 1.0) - (A + 1.0) * cos_w0);
                b2 = A * ((A + 1.0) - (A - 1.0) * cos_w0 - two_sqrt_A_alpha);
                a0 = (A + 1.0) + (A - 1.0) * cos_w0 + two_sqrt_A_alpha;
                a1 = -2.0 * ((A - 1.0) + (A + 1.0) * cos_w0);
                a2 = (A + 1.0) + (A - 1.0) * cos_w0 - two_sqrt_A_alpha;
                break;
            }
            case PEQ_FILTER_HIGH_SHELF: {
                const double two_sqrt_A_alpha = 2.0 * std::sqrt(A) * alpha;
                b0 = A * ((A + 1.0) + (A - 1.0) * cos_w0 + two_sqrt_A_alpha);
                b1 = -2.0 * A * ((A - 1.0) + (A + 1.0) * cos_w0);
                b2 = A * ((A + 1.0) + (A - 1.0) * cos_w0 - two_sqrt_A_alpha);
                a0 = (A + 1.0) - (A - 1.0) * cos_w0 + two_sqrt_A_alpha;
                a1 = 2.0 * ((A - 1.0) - (A + 1.0) * cos_w0);
                a2 = (A + 1.0) - (A - 1.0) * cos_w0 - two_sqrt_A_alpha;
                break;
            }
            case PEQ_FILTER_PEAKING:
            default: {
                b0 = 1.0 + alpha * A;
                b1 = -2.0 * cos_w0;
                b2 = 1.0 - alpha * A;
                a0 = 1.0 + alpha / A;
                a1 = -2.0 * cos_w0;
                a2 = 1.0 - alpha / A;
                break;
            }
        }

        if (std::abs(a0) > 1e-12) {
            const double inv_a0 = 1.0 / a0;
            out.b0 = b0 * inv_a0;
            out.b1 = b1 * inv_a0;
            out.b2 = b2 * inv_a0;
            out.a1 = a1 * inv_a0;
            out.a2 = a2 * inv_a0;
            out.isIdentity = false;
        } else {
            out.b0 = 1.0;
            out.b1 = 0.0;
            out.b2 = 0.0;
            out.a1 = 0.0;
            out.a2 = 0.0;
            out.isIdentity = true;
        }
    }
};

struct ParametricEqState {
    static constexpr uint32_t kNumCoeffBanks = 4;

    std::atomic<bool> enabled{false};
    std::atomic<float> preampDb{0.0f};
    std::atomic<bool> stateResetPending{true};

    PeqBandParams bandParams[kNumPeqBands];
    PeqCoeffBank banks[kNumCoeffBanks];
    std::atomic<uint32_t> activeBankIndex{0};
    std::mutex coeffWriteMutex;
    BiquadState filterStates[kMaxPeqChannels][kNumPeqBands];

    ParametricEqState() {
        const double defaultFreqs[kNumPeqBands] = {
            31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0
        };
        for (int i = 0; i < kNumPeqBands; ++i) {
            bandParams[i].freqHz = defaultFreqs[i];
            bandParams[i].gainDb = 0.0;
            bandParams[i].q = (i == 0 || i == 9) ? 0.707 : 1.41;
            bandParams[i].filterType = (i == 0) ? PEQ_FILTER_LOW_SHELF :
                                       (i == 9) ? PEQ_FILTER_HIGH_SHELF : PEQ_FILTER_PEAKING;
            bandParams[i].enabled = true;
        }
        resetFilterStates();
    }

    void resetFilterStates() {
        for (int ch = 0; ch < kMaxPeqChannels; ++ch) {
            for (int b = 0; b < kNumPeqBands; ++b) {
                filterStates[ch][b].reset();
            }
        }
    }

    void requestStateReset() {
        stateResetPending.store(true, std::memory_order_release);
    }

    bool consumeStateResetIfPending() {
        return stateResetPending.exchange(false, std::memory_order_acq_rel);
    }

    PeqCoeffBank snapshotActiveBank() const {
        const uint32_t idx = activeBankIndex.load(std::memory_order_acquire) & (kNumCoeffBanks - 1U);
        return banks[idx];
    }

    void setFullConfig(
        bool isEnabled,
        float newPreampDb,
        const float *freqs,
        const float *gains,
        const float *qs,
        const int *types,
        int count,
        uint32_t currentSampleRate
    ) {
        const bool wasEnabled = enabled.load(std::memory_order_relaxed);
        {
            std::lock_guard<std::mutex> lock(coeffWriteMutex);
            preampDb.store(newPreampDb, std::memory_order_relaxed);
            int n = std::min(count, kNumPeqBands);
            for (int i = 0; i < n; ++i) {
                bandParams[i].freqHz = static_cast<double>(freqs[i]);
                bandParams[i].gainDb = static_cast<double>(gains[i]);
                bandParams[i].q = static_cast<double>(qs[i]);
                bandParams[i].filterType = types[i];
                bandParams[i].enabled = true;
            }
            uint32_t sr = (currentSampleRate > 0) ? currentSampleRate : 48000U;
            updateCoefficientsLocked(sr);
        }
        if (isEnabled && !wasEnabled) {
            requestStateReset();
        }
        enabled.store(isEnabled, std::memory_order_release);
    }

    void setSingleBand(
        int bandIndex,
        float freqHz,
        float gainDb,
        float q,
        int filterType,
        bool isBandEnabled,
        uint32_t currentSampleRate
    ) {
        if (bandIndex < 0 || bandIndex >= kNumPeqBands) return;
        std::lock_guard<std::mutex> lock(coeffWriteMutex);
        auto &p = bandParams[bandIndex];
        p.freqHz = static_cast<double>(freqHz);
        p.gainDb = static_cast<double>(gainDb);
        p.q = static_cast<double>(q);
        p.filterType = filterType;
        p.enabled = isBandEnabled;
        if (currentSampleRate > 0) {
            updateCoefficientsLocked(currentSampleRate);
        }
    }

    void setAllBands(
        const float *freqs,
        const float *gains,
        const float *qs,
        const int *types,
        int count,
        uint32_t currentSampleRate
    ) {
        if (!freqs || !gains || !qs || !types) return;
        std::lock_guard<std::mutex> lock(coeffWriteMutex);
        const int n = std::min(count, kNumPeqBands);
        for (int i = 0; i < n; ++i) {
            auto &p = bandParams[i];
            p.freqHz = static_cast<double>(freqs[i]);
            p.gainDb = static_cast<double>(gains[i]);
            p.q = static_cast<double>(qs[i]);
            p.filterType = types[i];
            p.enabled = true;
        }
        if (currentSampleRate > 0) {
            updateCoefficientsLocked(currentSampleRate);
        }
    }

    void updateCoefficients(uint32_t targetSampleRate) {
        if (targetSampleRate == 0) return;
        std::lock_guard<std::mutex> lock(coeffWriteMutex);
        updateCoefficientsLocked(targetSampleRate);
    }

private:
    void updateCoefficientsLocked(uint32_t targetSampleRate) {
        if (targetSampleRate == 0) return;
        const uint32_t nextIdx = (activeBankIndex.load(std::memory_order_relaxed) + 1U) & (kNumCoeffBanks - 1U);
        PeqCoeffBank &bank = banks[nextIdx];

        bank.sampleRate = targetSampleRate;
        const float preDb = preampDb.load(std::memory_order_relaxed);
        bank.preampLinear = std::pow(10.0, preDb / 20.0);
        bool hasFilter = (std::abs(preDb) > 0.01f);

        for (int i = 0; i < kNumPeqBands; ++i) {
            const auto &p = bandParams[i];
            if (p.enabled && std::abs(p.gainDb) >= 0.005) {
                ParametricEqEngine::computeBiquad(
                    p.filterType,
                    p.freqHz,
                    p.gainDb,
                    p.q,
                    static_cast<double>(targetSampleRate),
                    bank.bands[i]
                );
                if (!bank.bands[i].isIdentity) {
                    hasFilter = true;
                }
            } else {
                bank.bands[i].b0 = 1.0;
                bank.bands[i].b1 = 0.0;
                bank.bands[i].b2 = 0.0;
                bank.bands[i].a1 = 0.0;
                bank.bands[i].a2 = 0.0;
                bank.bands[i].isIdentity = true;
            }
        }

        bank.hasActiveFilter = hasFilter;
        activeBankIndex.store(nextIdx, std::memory_order_release);
    }
};

#endif // TSROSSA_PARAMETRIC_EQ_H
