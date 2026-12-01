#include "UsbDacController.h"

#include <algorithm>

int get_subframe_size(const struct libusb_interface_descriptor *alt) {
    auto parse_extra = [](const unsigned char *extra, int extra_length) -> int {
        int pos = 0;
        while (pos + 2 < extra_length) {
            int len = extra[pos];
            if (len < 3 || pos + len > extra_length) break;
            int type = extra[pos + 1];
            int subtype = extra[pos + 2];
            if (type == 0x24 && subtype == 0x02) { // FORMAT_TYPE
                if (pos + 3 < extra_length && extra[pos + 3] == 1) { // Type I
                    if (len == 6 && pos + 4 < extra_length) return extra[pos + 4];
                    if (len >= 8 && pos + 5 < extra_length) return extra[pos + 5];
                }
            }
            pos += len;
        }
        return -1;
    };

    int sf = parse_extra(alt->extra, alt->extra_length);
    if (sf != -1) return sf;

    for (int k = 0; k < alt->bNumEndpoints; k++) {
        sf = parse_extra(alt->endpoint[k].extra, alt->endpoint[k].extra_length);
        if (sf != -1) return sf;
    }

    return 2; // default to 16-bit
}

AltAudioFormatInfo parse_alt_audio_format(
    const struct libusb_interface_descriptor *alt,
    int uac_version
) {
    AltAudioFormatInfo info;
    bool found_format_type = false;
    bool found_as_general = false;

    auto scan_extra = [&](const unsigned char *extra, int extra_length) {
        int pos = 0;
        while (pos + 2 < extra_length) {
            int len = extra[pos];
            if (len < 3 || pos + len > extra_length) break;
            int type = extra[pos + 1];
            int subtype = extra[pos + 2];
            if (type == 0x24 && subtype == 0x01) { // AS_GENERAL
                found_as_general = true;
                if (uac_version == 2 && len >= 16) {
                    uint8_t fmt_type = extra[pos + 5];
                    uint32_t bm_formats = static_cast<uint32_t>(extra[pos + 6]) |
                                          (static_cast<uint32_t>(extra[pos + 7]) << 8) |
                                          (static_cast<uint32_t>(extra[pos + 8]) << 16) |
                                          (static_cast<uint32_t>(extra[pos + 9]) << 24);
                    info.is_pcm = (fmt_type == 1) && ((bm_formats & 0x00000001U) != 0);
                    if (extra[pos + 10] > 0) info.num_channels = extra[pos + 10];
                } else if (uac_version == 1 && len >= 7) {
                    uint16_t w_format_tag = static_cast<uint16_t>(extra[pos + 5]) |
                                            (static_cast<uint16_t>(extra[pos + 6]) << 8);
                    info.is_pcm = (w_format_tag == 0x0001);
                }
            } else if (type == 0x24 && subtype == 0x02) { // FORMAT_TYPE
                if (pos + 3 < extra_length && extra[pos + 3] == 1) { // FORMAT_TYPE_I
                    if (len == 6 && pos + 5 < extra_length) {
                        info.subframe_size = extra[pos + 4];
                        info.bit_resolution = extra[pos + 5];
                        found_format_type = true;
                    } else if (len >= 8 && pos + 6 < extra_length) {
                        if (extra[pos + 4] > 0) info.num_channels = extra[pos + 4];
                        info.subframe_size = extra[pos + 5];
                        info.bit_resolution = extra[pos + 6];
                        found_format_type = true;
                    }
                } else if (pos + 3 < extra_length && extra[pos + 3] != 1) {
                    info.is_pcm = false;
                }
            }
            pos += len;
        }
    };

    scan_extra(alt->extra, alt->extra_length);
    for (int k = 0; k < alt->bNumEndpoints; k++) {
        scan_extra(alt->endpoint[k].extra, alt->endpoint[k].extra_length);
    }

    if (!found_format_type) {
        info.subframe_size = get_subframe_size(alt);
        info.bit_resolution = info.subframe_size * 8;
    }
    if (info.subframe_size < 2 || info.subframe_size > 4) {
        info.subframe_size = std::max(2, std::min(4, info.subframe_size));
    }
    if (info.bit_resolution <= 0 || info.bit_resolution > info.subframe_size * 8) {
        info.bit_resolution = info.subframe_size * 8;
    }
    if (!found_as_general) {
        info.is_pcm = true; // Preserve compatibility with quirky legacy DACs
    }
    return info;
}

std::vector<uint32_t> get_uac1_sample_rates(const struct libusb_interface_descriptor *alt) {
    std::vector<uint32_t> rates;
    auto parse_extra = [&rates](const unsigned char *extra, int extra_length) {
        int pos = 0;
        while (pos + 2 < extra_length) {
            int len = extra[pos];
            if (len < 3 || pos + len > extra_length) break;
            int type = extra[pos + 1];
            int subtype = extra[pos + 2];
            if (type == 0x24 && subtype == 0x02) { // FORMAT_TYPE
                if (pos + 3 < extra_length && extra[pos + 3] == 1) {
                    int sam_freq_type_offset = pos + 7;
                    if (sam_freq_type_offset < pos + len) {
                        int bSamFreqType = extra[sam_freq_type_offset];
                        int freq_data_offset = pos + 8;
                        if (bSamFreqType > 0) {
                            for (int f = 0; f < bSamFreqType; f++) {
                                int foff = freq_data_offset + f * 3;
                                if (foff + 2 < pos + len) {
                                    uint32_t freq = extra[foff] | (extra[foff + 1] << 8) | (extra[foff + 2] << 16);
                                    if (freq > 0) rates.push_back(freq);
                                }
                            }
                        } else if (freq_data_offset + 5 < pos + len) {
                            uint32_t min_freq = extra[freq_data_offset] |
                                                (extra[freq_data_offset + 1] << 8) |
                                                (extra[freq_data_offset + 2] << 16);
                            uint32_t max_freq = extra[freq_data_offset + 3] |
                                                (extra[freq_data_offset + 4] << 8) |
                                                (extra[freq_data_offset + 5] << 16);
                            static const uint32_t common_rates[] = {
                                8000, 11025, 16000, 22050, 32000, 44100, 48000,
                                88200, 96000, 176400, 192000, 352800, 384000
                            };
                            for (uint32_t cr : common_rates) {
                                if (cr >= min_freq && cr <= max_freq) rates.push_back(cr);
                            }
                        }
                    }
                }
            }
            pos += len;
        }
    };

    parse_extra(alt->extra, alt->extra_length);
    for (int k = 0; k < alt->bNumEndpoints; k++) {
        parse_extra(alt->endpoint[k].extra, alt->endpoint[k].extra_length);
    }
    return rates;
}

int resolve_effective_usb_speed(
    libusb_device *dev,
    libusb_device_handle *handle,
    int uac_version,
    const std::set<uint32_t> &sample_rates
) {
    if (dev == nullptr) {
        return (uac_version == 2) ? LIBUSB_SPEED_HIGH : LIBUSB_SPEED_FULL;
    }

    int dev_speed = libusb_get_device_speed(dev);
    if (dev_speed == LIBUSB_SPEED_HIGH || dev_speed == LIBUSB_SPEED_SUPER || dev_speed == 5 /* SUPER_PLUS */) {
        return dev_speed;
    }
    if (dev_speed == LIBUSB_SPEED_LOW) {
        return LIBUSB_SPEED_LOW;
    }

    if (uac_version == 2) {
        return LIBUSB_SPEED_HIGH;
    }

    for (uint32_t sr : sample_rates) {
        if (sr > 96000) {
            return LIBUSB_SPEED_HIGH;
        }
    }

    struct libusb_device_descriptor desc;
    if (libusb_get_device_descriptor(dev, &desc) == 0) {
        if (desc.bcdUSB < 0x0200) {
            return (dev_speed == LIBUSB_SPEED_LOW) ? LIBUSB_SPEED_LOW : LIBUSB_SPEED_FULL;
        }
        if (handle != nullptr) {
            uint8_t qbuf[10];
            constexpr uint8_t USB_DT_DEVICE_QUALIFIER = 0x06;
            if (libusb_get_descriptor(handle, USB_DT_DEVICE_QUALIFIER, 0, qbuf, sizeof(qbuf)) >= 0) {
                return LIBUSB_SPEED_HIGH;
            }
        }
        if (dev_speed == LIBUSB_SPEED_FULL) {
            return LIBUSB_SPEED_FULL;
        }
        return LIBUSB_SPEED_HIGH;
    }

    if (dev_speed == LIBUSB_SPEED_FULL) {
        return LIBUSB_SPEED_FULL;
    }

    return LIBUSB_SPEED_HIGH;
}
