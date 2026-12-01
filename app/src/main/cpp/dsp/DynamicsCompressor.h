#ifndef TSROSSA_DYNAMICS_COMPRESSOR_H
#define TSROSSA_DYNAMICS_COMPRESSOR_H

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstring>

#include "DspTypes.h"
#include "DynamicsCompressorState.h"

/**
 * Pure C++17 Stereo-Linked Upward/Downward Dynamics Compressor (zero OS or USB driver dependencies).
 * Zero heap allocations, zero locks, and guaranteed 0.000000 dB ILD shift on real-time audio thread.
 */
class DynamicsCompressor {
public:
    static constexpr double kFullScalePcm32 = 2147483648.0;
    static constexpr double kMinFloorLin = 6.30957344480193e-8;
    static constexpr double kLn10Over20 = 0.1151292546497022842;
    static constexpr double kBypassRampDurationSec = 0.009;
    static constexpr double kBypassSilenceEpsDb = 0.01;

    DynamicsCompressor() {
        reset(48000);
    }

    void reset(uint32_t /*sampleRate*/) {
        std::memset(scZ1, 0, sizeof(scZ1));
        std::memset(scZ2, 0, sizeof(scZ2));
        rmsPower = 0.0;
        peakEnv = 0.0;
        peakHoldRemaining = 0;
        smoothedGainDb = 0.0;
        smoothedMakeupDb = 0.0;
        lastAppliedGainDb = 0.0f;
        bypassRamping = false;
        bypassFramesRemaining = 0;
        bypassGainStepDb = 0.0;
        bypassMakeupStepDb = 0.0;
    }

    static inline double computeStaticGainDb(double inDb, const CompressorCoeffBank &bank) {
        double downGainDb = 0.0;
        if (bank.downRatio > 1.001) {
            const double td = bank.downThresholdDb;
            const double w = bank.kneeDb;
            const double halfW = 0.5 * w;
            const double sd = 1.0 - (1.0 / bank.downRatio);
            if (inDb <= td - halfW) {
                downGainDb = 0.0;
            } else if (inDb >= td + halfW || w <= 0.01) {
                downGainDb = -(inDb - td) * sd;
            } else {
                const double u = inDb - td + halfW;
                downGainDb = -(sd * u * u) / (2.0 * w);
            }
        }

        double upGainDb = 0.0;
        if (bank.upRatio > 1.001 && bank.maxUpwardBoostDb > 0.01) {
            const double tu = bank.upThresholdDb;
            const double w = bank.kneeDb;
            const double halfW = 0.5 * w;
            const double su = 1.0 - (1.0 / bank.upRatio);

            double upRawDb = 0.0;
            if (inDb >= tu + halfW) {
                upRawDb = 0.0;
            } else if (inDb <= tu - halfW || w <= 0.01) {
                upRawDb = (tu - inDb) * su;
            } else {
                const double v = tu + halfW - inDb;
                upRawDb = (su * v * v) / (2.0 * w);
            }

            const double upCapped = std::min(upRawDb, bank.maxUpwardBoostDb);
            const double tf = bank.floorThresholdDb;
            const double wg = std::max(1.0, bank.gateTransitionDb);
            double gateFactor = 0.0;
            if (inDb <= tf) {
                gateFactor = 0.0;
            } else if (inDb >= tf + wg) {
                gateFactor = 1.0;
            } else {
                const double t = (inDb - tf) / wg;
                gateFactor = t * t * (3.0 - 2.0 * t);
            }
            upGainDb = upCapped * gateFactor;
        }

        return downGainDb + upGainDb;
    }

    inline void processFrame(double *samples, uint32_t chCount, const CompressorCoeffBank &bank) {
        const uint32_t safeCh = (chCount > static_cast<uint32_t>(kMaxCompChannels))
                                    ? static_cast<uint32_t>(kMaxCompChannels)
                                    : chCount;
        if (safeCh == 0U) return;

        double rawPeakLin = 0.0;
        double scPeakLin = 0.0;
        double sumSq = 0.0;
        const bool useHpf = bank.scHpfEnabled;

        for (uint32_t c = 0; c < safeCh; ++c) {
            const double x = samples[c];
            const double absRaw = std::abs(x);
            if (absRaw > rawPeakLin) rawPeakLin = absRaw;

            double sc = x;
            if (useHpf) {
                const double y = bank.scHpfB0 * x + scZ1[c];
                scZ1[c] = bank.scHpfB1 * x - bank.scHpfA1 * y + scZ2[c];
                scZ2[c] = bank.scHpfB2 * x - bank.scHpfA2 * y;
                sc = y;
            }
            if (bank.useRmsDetector) {
                sumSq += sc * sc;
            } else {
                const double a = std::abs(sc);
                if (a > scPeakLin) scPeakLin = a;
            }
        }

        double detLin = 0.0;
        if (bank.useRmsDetector) {
            const double instPow = sumSq / static_cast<double>(safeCh);
            rmsPower = bank.rmsCoeff * rmsPower + (1.0 - bank.rmsCoeff) * instPow;
            detLin = (rmsPower > 0.0) ? std::sqrt(rmsPower) : 0.0;
        } else {
            if (scPeakLin >= peakEnv) {
                peakEnv = scPeakLin;
                peakHoldRemaining = bank.peakHoldFrames;
            } else if (peakHoldRemaining > 0) {
                peakHoldRemaining--;
            } else {
                peakEnv = bank.peakReleaseCoeff * peakEnv + (1.0 - bank.peakReleaseCoeff) * scPeakLin;
            }
            detLin = peakEnv;
        }

        const double normLin = std::max(detLin / kFullScalePcm32, kMinFloorLin);
        const double inDb = 20.0 * std::log10(normLin);
        const double targetDb = computeStaticGainDb(inDb, bank);

        if (smoothedGainDb > 0.0) {
            const double rawPeakDb = 20.0 * std::log10(std::max(rawPeakLin / kFullScalePcm32, kMinFloorLin));
            if (targetDb < 0.0 || (rawPeakDb + smoothedGainDb) > -1.5) {
                const double safeTarget = std::min(targetDb, std::min(0.0, -1.5 - rawPeakDb));
                smoothedGainDb = safeTarget + (smoothedGainDb - safeTarget) * bank.fastUpwardRetractCoeff;
            } else {
                const double balCoeff = (targetDb < smoothedGainDb) ? bank.attackCoeff : bank.releaseCoeff;
                smoothedGainDb = targetDb + (smoothedGainDb - targetDb) * balCoeff;
            }
        } else {
            const double balCoeff = (targetDb < smoothedGainDb) ? bank.attackCoeff : bank.releaseCoeff;
            smoothedGainDb = targetDb + (smoothedGainDb - targetDb) * balCoeff;
        }
        smoothedMakeupDb = bank.makeupGainDb + (smoothedMakeupDb - bank.makeupGainDb) * bank.makeupSmoothCoeff;

        const double totalGainDb = smoothedGainDb + smoothedMakeupDb;
        const double totalGainLin = std::exp(totalGainDb * kLn10Over20);
        for (uint32_t c = 0; c < safeCh; ++c) {
            samples[c] *= totalGainLin;
        }

        lastAppliedGainDb = static_cast<float>(smoothedGainDb);
    }

    inline float getLastAppliedGainDb() const { return lastAppliedGainDb; }
    inline bool isBypassRamping() const { return bypassRamping; }

    inline void cancelBypassRamp() {
        bypassRamping = false;
        bypassFramesRemaining = 0;
        bypassGainStepDb = 0.0;
        bypassMakeupStepDb = 0.0;
    }

    inline void beginBypassRamp(uint32_t sampleRate) {
        if (std::abs(smoothedGainDb) < kBypassSilenceEpsDb &&
            std::abs(smoothedMakeupDb) < kBypassSilenceEpsDb) {
            reset(sampleRate);
            return;
        }
        const double sr = static_cast<double>(sampleRate > 0U ? sampleRate : 48000U);
        const int rampFrames = std::max(64, static_cast<int>(std::llround(sr * kBypassRampDurationSec)));
        bypassFramesRemaining = rampFrames;
        bypassGainStepDb = -smoothedGainDb / static_cast<double>(rampFrames);
        bypassMakeupStepDb = -smoothedMakeupDb / static_cast<double>(rampFrames);
        bypassRamping = true;
    }

    inline void processBypassRampFrame(double *samples, uint32_t chCount) {
        if (!bypassRamping) return;
        const uint32_t safeCh = (chCount > static_cast<uint32_t>(kMaxCompChannels))
                                    ? static_cast<uint32_t>(kMaxCompChannels)
                                    : chCount;

        smoothedGainDb += bypassGainStepDb;
        smoothedMakeupDb += bypassMakeupStepDb;
        bypassFramesRemaining--;

        const double totalGainDb = smoothedGainDb + smoothedMakeupDb;
        if (bypassFramesRemaining <= 0 ||
            (std::abs(smoothedGainDb) < kBypassSilenceEpsDb &&
             std::abs(smoothedMakeupDb) < kBypassSilenceEpsDb &&
             std::abs(totalGainDb) < kBypassSilenceEpsDb)) {
            reset(0U);
            return;
        }

        const double totalGainLin = std::exp(totalGainDb * kLn10Over20);
        for (uint32_t c = 0; c < safeCh; ++c) {
            samples[c] *= totalGainLin;
        }
        lastAppliedGainDb = static_cast<float>(smoothedGainDb);
    }

private:
    double scZ1[kMaxCompChannels]{};
    double scZ2[kMaxCompChannels]{};
    double rmsPower = 0.0;
    double peakEnv = 0.0;
    int peakHoldRemaining = 0;
    double smoothedGainDb = 0.0;
    double smoothedMakeupDb = 0.0;
    float lastAppliedGainDb = 0.0f;
    bool bypassRamping = false;
    int bypassFramesRemaining = 0;
    double bypassGainStepDb = 0.0;
    double bypassMakeupStepDb = 0.0;
};

#endif // TSROSSA_DYNAMICS_COMPRESSOR_H
