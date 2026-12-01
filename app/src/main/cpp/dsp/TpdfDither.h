#ifndef TSROSSA_TPDF_DITHER_H
#define TSROSSA_TPDF_DITHER_H

#include <cstdint>
#include "DspTypes.h"

/**
 * Pure C++17 Multi-Channel Decorrelated TPDF Dither Generator (zero OS/Android dependencies).
 * Provides 8 independent SplitMix64 Weyl-sequence PRNG streams (IACC = 0.0 across all channels).
 */
class MultiChannelTpdfDither {
public:
    static constexpr uint32_t kMaxCh = static_cast<uint32_t>(kMaxPeqChannels);

    inline double nextTpdf(uint32_t ch) {
        const uint32_t idx = ch % kMaxCh;
        return nextUniform(idx) - nextUniform(idx);
    }

private:
    static constexpr uint64_t kWeyl[kMaxCh] = {
        0x9E3779B97F4A7C15ULL,
        0xD1B54A32D192ED03ULL,
        0x94D049BB133111EBULL,
        0xBF58476D1CE4E5B9ULL,
        0xDB4F0B9175AE2165ULL,
        0xA0761D6478BD642FULL,
        0xE7037ED1A0B428DBULL,
        0x8EBC6AF09C88C6E3ULL
    };

    uint64_t states[kMaxCh] = {
        0x9E3779B97F4A7C15ULL,
        0xBF58476D1CE4E5B9ULL,
        0x243F6A8885A308D3ULL,
        0x13198A2E03707344ULL,
        0xA4093822299F31D0ULL,
        0x082EFA98EC4E6C89ULL,
        0x452821E638D01377ULL,
        0xBE5466CF34E90C6CULL
    };

    inline double nextUniform(uint32_t idx) {
        uint64_t z = (states[idx] += kWeyl[idx]);
        z = (z ^ (z >> 30)) * 0xBF58476D1CE4E5B9ULL;
        z = (z ^ (z >> 27)) * 0x94D049BB133111EBULL;
        z = z ^ (z >> 31);
        return static_cast<double>(z >> 11) * (1.0 / 9007199254740992.0);
    }
};

#endif // TSROSSA_TPDF_DITHER_H
