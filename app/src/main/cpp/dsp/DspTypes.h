#ifndef TSROSSA_DSP_TYPES_H
#define TSROSSA_DSP_TYPES_H

#include <cstddef>
#include <cstdint>

static constexpr int kNumPeqBands = 10;
static constexpr int kMaxPeqChannels = 8;
static constexpr int kMaxCompChannels = 8;
static constexpr double kPi = 3.14159265358979323846;

enum PeqFilterType : int {
    PEQ_FILTER_PEAKING = 0,
    PEQ_FILTER_LOW_SHELF = 1,
    PEQ_FILTER_HIGH_SHELF = 2
};

struct PeqBandParams {
    double freqHz = 1000.0;
    double gainDb = 0.0;
    double q = 0.75;
    int filterType = PEQ_FILTER_PEAKING;
    bool enabled = true;
};

struct BiquadCoeffs {
    double b0 = 1.0;
    double b1 = 0.0;
    double b2 = 0.0;
    double a1 = 0.0;
    double a2 = 0.0;
    bool isIdentity = true;
};

struct BiquadState {
    double z1 = 0.0;
    double z2 = 0.0;

    void reset() {
        z1 = 0.0;
        z2 = 0.0;
    }
};

struct PeqCoeffBank {
    BiquadCoeffs bands[kNumPeqBands];
    double preampLinear = 1.0;
    uint32_t sampleRate = 0;
    bool hasActiveFilter = false;
};

struct DynamicsCompressorConfig {
    double downThresholdDb = -16.0;  // [-40.0 .. 0.0] dBFS
    double downRatio = 2.2;          // [1.0 .. 20.0] (1.0 = downward OFF)
    double upThresholdDb = -34.0;    // [-54.0 .. -6.0] dBFS (invariant <= downThresholdDb)
    double upRatio = 1.8;            // [1.0 .. 10.0] (1.0 = upward OFF)
    double maxUpwardBoostDb = 5.0;   // [0.0 .. 12.0] dB
    double floorThresholdDb = -60.0; // [-80.0 .. -30.0] dBFS (invariant <= upThresholdDb - 6.0)
    double kneeDb = 6.0;             // [0.0 .. 12.0] dB
    double attackMs = 8.0;           // [0.5 .. 100.0] ms
    double releaseMs = 160.0;        // [20.0 .. 1000.0] ms
    double makeupGainDb = 1.0;       // [-6.0 .. +12.0] dB
    double sidechainHpfHz = 90.0;    // [0.0 (OFF) or 20.0 .. 250.0] Hz
    bool useRmsDetector = true;      // false = Stereo-Linked Peak, true = 10ms RMS
};

struct CompressorCoeffBank {
    double downThresholdDb = -16.0;
    double downRatio = 1.0;
    double upThresholdDb = -34.0;
    double upRatio = 1.0;
    double maxUpwardBoostDb = 5.0;
    double floorThresholdDb = -60.0;
    double gateTransitionDb = 6.0;
    double kneeDb = 6.0;
    double attackCoeff = 0.997;
    double releaseCoeff = 0.9998;
    double fastUpwardRetractCoeff = 0.982; // ~1.2 ms fast retract when upward boost hits loud transient
    double rmsCoeff = 0.9993;              // 30 ms RMS window (eliminates 50-100 Hz 2x-f ripple)
    int peakHoldFrames = 576;              // ~12 ms peak-hold for clean Peak-mode envelope
    double peakReleaseCoeff = 0.99958;     // ~50 ms smooth Peak-mode pre-envelope decay
    // 2nd-Order Butterworth Biquad Sidechain HPF (-12 dB/oct, Q = 0.70710678)
    double scHpfB0 = 1.0;
    double scHpfB1 = 0.0;
    double scHpfB2 = 0.0;
    double scHpfA1 = 0.0;
    double scHpfA2 = 0.0;
    bool scHpfEnabled = false;
    double makeupGainDb = 0.0;
    double makeupSmoothCoeff = 0.9986;
    uint32_t sampleRate = 48000;
    bool useRmsDetector = true;
    bool hasActiveProcessing = false;
};

struct DspProcessParams {
    const int32_t *src = nullptr;
    uint8_t *dstBytes = nullptr;
    size_t frames = 0;
    uint32_t channels = 2;
    uint32_t sampleRate = 48000;
    int subframeSize = 4;       // 2, 3, or 4 bytes
    int bitResolution = 32;     // 16, 24, or 32 bits (bBitResolution)
    int sourceBitDepth = 24;
    double currentVolume = 1.0;
    double targetVolume = 1.0;
    bool peqEnabled = false;
    bool compEnabled = false;
    bool forceStateReset = false;     // Hard track-boundary reset
    bool peqForceStateReset = false;  // Per-module live PEQ reset (preserves Compressor & 8ms crossfade)
    bool compForceStateReset = false;
};

struct DspProcessResult {
    double finalVolume = 1.0;
    bool bitPerfectDirectPass = false;
    float compressorGainDb = 0.0f;
    float limiterGainReductionDb = 0.0f;
    bool peqEffective = false;
    bool compEffective = false;
};

#endif // TSROSSA_DSP_TYPES_H
