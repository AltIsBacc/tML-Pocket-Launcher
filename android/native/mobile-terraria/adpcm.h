#pragma once

#include "converter.h"
#include <istream>
#include <ostream>

namespace terraria {
// Terraria's PC streaming wave bank uses 70 bytes per channel per block.
constexpr int adpcmBytesPerChannel = 70;
constexpr int adpcmFramesPerBlock = (adpcmBytesPerChannel - 6) * 2;
struct AdpcmStreamResult {
    uint64_t encodedBytes = 0;
    uint32_t frames = 0;
};
Bytes encodeMsAdpcm(View pcm, int channels);
AdpcmStreamResult encodeMsAdpcmStream(std::istream &pcmInput, uint64_t pcmSize, int channels, std::ostream &output);
}
