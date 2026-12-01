#ifndef TSROSSA_PCM_PACKER_H
#define TSROSSA_PCM_PACKER_H

#include <cmath>
#include <cstdint>
#include <cstring>

#include "DspTypes.h"
#include "TpdfDither.h"

/**
 * Pure C++17 integer direct-pass packer and dithered little-endian USB subframe serializer.
 */
namespace PcmPacker {

inline void packBitPerfectInteger(const DspProcessParams &params, size_t numSamples) {
    const int32_t *src = params.src;
    uint8_t *dstBytes = params.dstBytes;
    const int sfSize = params.subframeSize;
    const int bitRes = params.bitResolution;
    const int srcBits = params.sourceBitDepth;

    if (sfSize == 4) {
        if (bitRes == 24 && srcBits > 24) {
            for (size_t s = 0; s < numSamples; ++s) {
                int64_t val = (static_cast<int64_t>(src[s]) + 0x80LL) >> 8;
                if (val > 8388607LL) val = 8388607LL;
                if (val < -8388608LL) val = -8388608LL;
                const int32_t val32 = static_cast<int32_t>(static_cast<uint32_t>(static_cast<int32_t>(val)) << 8);
                dstBytes[s * 4]     = static_cast<uint8_t>(val32 & 0xFF);
                dstBytes[s * 4 + 1] = static_cast<uint8_t>((val32 >> 8) & 0xFF);
                dstBytes[s * 4 + 2] = static_cast<uint8_t>((val32 >> 16) & 0xFF);
                dstBytes[s * 4 + 3] = static_cast<uint8_t>((val32 >> 24) & 0xFF);
            }
        } else {
            std::memcpy(dstBytes, src, numSamples * sizeof(int32_t));
        }
    } else if (sfSize == 2) {
        if (srcBits > 16) {
            for (size_t s = 0; s < numSamples; ++s) {
                int64_t val = (static_cast<int64_t>(src[s]) + 0x8000LL) >> 16;
                if (val > 32767LL) val = 32767LL;
                if (val < -32768LL) val = -32768LL;
                const int32_t val16 = static_cast<int32_t>(val);
                dstBytes[s * 2]     = static_cast<uint8_t>(val16 & 0xFF);
                dstBytes[s * 2 + 1] = static_cast<uint8_t>((val16 >> 8) & 0xFF);
            }
        } else {
            for (size_t s = 0; s < numSamples; ++s) {
                const int32_t val16 = src[s] >> 16;
                dstBytes[s * 2]     = static_cast<uint8_t>(val16 & 0xFF);
                dstBytes[s * 2 + 1] = static_cast<uint8_t>((val16 >> 8) & 0xFF);
            }
        }
    } else if (sfSize == 3) {
        if (srcBits > 24) {
            for (size_t s = 0; s < numSamples; ++s) {
                int64_t val = (static_cast<int64_t>(src[s]) + 0x80LL) >> 8;
                if (val > 8388607LL) val = 8388607LL;
                if (val < -8388608LL) val = -8388608LL;
                const int32_t val24 = static_cast<int32_t>(val);
                dstBytes[s * 3]     = static_cast<uint8_t>(val24 & 0xFF);
                dstBytes[s * 3 + 1] = static_cast<uint8_t>((val24 >> 8) & 0xFF);
                dstBytes[s * 3 + 2] = static_cast<uint8_t>((val24 >> 16) & 0xFF);
            }
        } else {
            for (size_t s = 0; s < numSamples; ++s) {
                const int32_t val24 = src[s] >> 8;
                dstBytes[s * 3]     = static_cast<uint8_t>(val24 & 0xFF);
                dstBytes[s * 3 + 1] = static_cast<uint8_t>((val24 >> 8) & 0xFF);
                dstBytes[s * 3 + 2] = static_cast<uint8_t>((val24 >> 16) & 0xFF);
            }
        }
    }
}

inline void packDitheredFrame(
    const DspProcessParams &params,
    size_t baseS,
    uint32_t chCount,
    bool need24QuantIn32,
    bool applyDither,
    const double *finalSamples,
    MultiChannelTpdfDither &dither
) {
    uint8_t *dstBytes = params.dstBytes;
    const int sfSize = params.subframeSize;

    for (uint32_t ch = 0; ch < chCount; ++ch) {
        const size_t s = baseS + ch;
        double scaled32 = finalSamples[ch];

        if (sfSize == 4) {
            if (need24QuantIn32) {
                double scaled24 = scaled32 * (1.0 / 256.0);
                if (applyDither) {
                    scaled24 += dither.nextTpdf(ch) * 0.5;
                }
                int64_t q24 = std::llrint(scaled24);
                if (q24 > 8388607LL) q24 = 8388607LL;
                if (q24 < -8388608LL) q24 = -8388608LL;
                const int32_t val32 = static_cast<int32_t>(static_cast<uint32_t>(static_cast<int32_t>(q24)) << 8);
                dstBytes[s * 4]     = static_cast<uint8_t>(val32 & 0xFF);
                dstBytes[s * 4 + 1] = static_cast<uint8_t>((val32 >> 8) & 0xFF);
                dstBytes[s * 4 + 2] = static_cast<uint8_t>((val32 >> 16) & 0xFF);
                dstBytes[s * 4 + 3] = static_cast<uint8_t>((val32 >> 24) & 0xFF);
            } else {
                if (applyDither) {
                    scaled32 += dither.nextTpdf(ch) * 128.0;
                }
                int64_t q32 = std::llrint(scaled32);
                if (q32 > 2147483647LL) q32 = 2147483647LL;
                if (q32 < -2147483648LL) q32 = -2147483648LL;
                const int32_t val32 = static_cast<int32_t>(q32);
                dstBytes[s * 4]     = static_cast<uint8_t>(val32 & 0xFF);
                dstBytes[s * 4 + 1] = static_cast<uint8_t>((val32 >> 8) & 0xFF);
                dstBytes[s * 4 + 2] = static_cast<uint8_t>((val32 >> 16) & 0xFF);
                dstBytes[s * 4 + 3] = static_cast<uint8_t>((val32 >> 24) & 0xFF);
            }
        } else if (sfSize == 3) {
            double scaled24 = scaled32 * (1.0 / 256.0);
            if (applyDither) {
                scaled24 += dither.nextTpdf(ch) * 0.5;
            }
            int64_t q24 = std::llrint(scaled24);
            if (q24 > 8388607LL) q24 = 8388607LL;
            if (q24 < -8388608LL) q24 = -8388608LL;
            const int32_t val24 = static_cast<int32_t>(q24);
            dstBytes[s * 3]     = static_cast<uint8_t>(val24 & 0xFF);
            dstBytes[s * 3 + 1] = static_cast<uint8_t>((val24 >> 8) & 0xFF);
            dstBytes[s * 3 + 2] = static_cast<uint8_t>((val24 >> 16) & 0xFF);
        } else if (sfSize == 2) {
            double scaled16 = scaled32 * (1.0 / 65536.0);
            if (applyDither) {
                scaled16 += dither.nextTpdf(ch) * 0.5;
            }
            int64_t q16 = std::llrint(scaled16);
            if (q16 > 32767LL) q16 = 32767LL;
            if (q16 < -32768LL) q16 = -32768LL;
            const int32_t val16 = static_cast<int32_t>(q16);
            dstBytes[s * 2]     = static_cast<uint8_t>(val16 & 0xFF);
            dstBytes[s * 2 + 1] = static_cast<uint8_t>((val16 >> 8) & 0xFF);
        }
    }
}

} // namespace PcmPacker

#endif // TSROSSA_PCM_PACKER_H
