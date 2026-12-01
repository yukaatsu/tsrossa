#pragma once

#include <cstdint>
#include <string>
#include <libusb.h>
#include <jni.h>

void LIBUSB_CALL iso_callback(struct libusb_transfer *transfer);
bool start_iso_streaming_thread(const char *thread_name);
void stop_and_join_iso_thread(const char *caller_reason);
void stop_and_join_decode_thread();
void decoder_thread_func();
void apply_pending_seek_before_start(uint32_t sr, uint64_t totalFrames, uint64_t capacityFrames);
void playAudio_cleanup_on_negotiation_failure();

// High level streaming controls
int play_audio_internal(const std::string &path, jobject thiz, JNIEnv *env);
void pause_audio_internal();
bool resume_audio_internal();
void stop_audio_internal();
bool prepare_next_track_internal(const std::string &path);
bool clear_next_track_internal();
void clean_garbage_internal();
bool seek_to_internal(double targetSeconds);
double get_position_internal();
bool trigger_warmup_internal(int durationMs);
bool cancel_warmup_internal();
bool is_warming_up_internal();
