#pragma once

#include <cstdint>
#include <set>
#include <vector>
#include <libusb.h>

struct AltSettingInfo;
struct ControlRequest;

struct AltAudioFormatInfo {
    bool is_pcm = true;        // False ONLY when AS_GENERAL explicitly declares non-PCM (e.g. DSD_RAW / IEEE_FLOAT)
    int subframe_size = 2;     // bSubslotSize / bSubframeSize (bytes: 2, 3, or 4)
    int bit_resolution = 16;   // bBitResolution (bits: 16, 24, or 32)
    int num_channels = 2;      // bNrChannels (default stereo = 2)
};

int get_subframe_size(const struct libusb_interface_descriptor *alt);
AltAudioFormatInfo parse_alt_audio_format(const struct libusb_interface_descriptor *alt, int uac_version);
std::vector<uint32_t> get_uac1_sample_rates(const struct libusb_interface_descriptor *alt);
int resolve_effective_usb_speed(
    libusb_device *dev,
    libusb_device_handle *handle,
    int uac_version,
    const std::set<uint32_t> &sample_rates
);

bool init_usb_dac_internal(int fd);
void close_usb_dac_internal();
void close_usb_dac_if_fd_matches_internal(int expected_fd);
void control_thread_func();
bool dispatch_jni_playback_event(const ControlRequest &req);

void set_volume(float volume);
void set_hardware_volume_enabled(bool enabled);
bool is_hardware_volume_enabled();
void handle_set_volume_request(const ControlRequest &req);
void probe_hardware_volume_range();
bool select_best_altsetting(int source_bytes, AltSettingInfo &out_alt);
std::vector<AltSettingInfo> select_ranked_altsettings(int source_bytes);
int activate_streaming_altsetting_with_retry(
    int iface_num,
    int altsetting,
    int &out_ioctl_res,
    int &out_ioctl_errno
);
bool negotiate_usb_format_and_clock(
    const AltSettingInfo &selected_alt,
    uint32_t newSampleRate,
    bool &out_altsetting_changed,
    bool allow_usb_reset = true
);
bool should_prefer_high_precision_altsetting(
    bool peq_active,
    bool comp_active,
    float raw_vol,
    bool prefer_hw,
    bool hw_supported,
    int16_t min_db,
    int16_t max_db,
    int16_t res_db
);
