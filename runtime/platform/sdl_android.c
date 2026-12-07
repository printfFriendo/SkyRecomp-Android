#include <SDL3/SDL.h>
#include <aaudio/AAudio.h>
#include <stdlib.h>
#include <string.h>

extern void rt_log(const char *fmt, ...);

// Actual sample rate used by the last opened AAudio stream, so SDL_GetAudioDeviceFormat
// reflects the real hardware rate and the game calibrates its mix buffers correctly.
static int g_aaudio_rate = 48000;
static int g_aaudio_channels = 2;

// ---- AAudio implementation of SDL Audio Stream ----
struct SDL_AudioStream {
    AAudioStream *aaudio_stream;
    SDL_AudioStreamCallback callback;
    void *userdata;
    int rate;
    int channels;
    float *current_dst;
    int current_capacity_bytes;
    int current_written_bytes;
};

static aaudio_data_callback_result_t aaudio_data_cb(
    AAudioStream *stream,
    void *userData,
    void *audioData,
    int32_t numFrames)
{
    (void)stream;
    SDL_AudioStream *s = (SDL_AudioStream *)userData;
    if (!s || !s->callback) {
        if (s && s->channels > 0) {
            memset(audioData, 0, (size_t)numFrames * s->channels * sizeof(float));
        }
        return AAUDIO_CALLBACK_RESULT_CONTINUE;
    }
    
    int bytes_needed = (int)(numFrames * s->channels * sizeof(float));
    s->current_dst = (float *)audioData;
    s->current_capacity_bytes = bytes_needed;
    s->current_written_bytes = 0;
    
    // Pull audio frames from the audio mixer
    s->callback(s->userdata, s, bytes_needed, bytes_needed);
    
    // If not enough data was provided, pad the remainder with silence
    if (s->current_written_bytes < bytes_needed) {
        uint8_t *raw = (uint8_t *)audioData;
        memset(raw + s->current_written_bytes, 0, (size_t)(bytes_needed - s->current_written_bytes));
    }
    
    s->current_dst = NULL;
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

bool SDL_InitSubSystem(Uint32 flags) {
    (void)flags;
    return true;
}

void SDL_QuitSubSystem(Uint32 flags) {
    (void)flags;
}

SDL_AudioStream *SDL_OpenAudioDeviceStream(
    SDL_AudioDeviceID devid,
    const SDL_AudioSpec *spec,
    SDL_AudioStreamCallback callback,
    void *userdata)
{
    (void)devid;
    if (!spec) return NULL;
    
    SDL_AudioStream *s = (SDL_AudioStream *)calloc(1, sizeof(SDL_AudioStream));
    if (!s) return NULL;
    
    s->rate = spec->freq > 0 ? spec->freq : 48000;
    s->channels = spec->channels > 0 ? spec->channels : 2;
    s->callback = callback;
    s->userdata = userdata;
    
    AAudioStreamBuilder *builder = NULL;
    aaudio_result_t res = AAudio_createStreamBuilder(&builder);
    if (res != AAUDIO_OK || !builder) {
        rt_log("audio_android: AAudio_createStreamBuilder failed: %d", (int)res);
        free(s);
        return NULL;
    }
    
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_FLOAT);
    AAudioStreamBuilder_setChannelCount(builder, s->channels);
    AAudioStreamBuilder_setSampleRate(builder, s->rate);
    AAudioStreamBuilder_setDirection(builder, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setDataCallback(builder, aaudio_data_cb, s);
    
    res = AAudioStreamBuilder_openStream(builder, &s->aaudio_stream);
    AAudioStreamBuilder_delete(builder);
    
    if (res != AAUDIO_OK || !s->aaudio_stream) {
        rt_log("audio_android: AAudioStreamBuilder_openStream failed: %d", (int)res);
        free(s);
        return NULL;
    }
    
    rt_log("audio_android: AAudio output stream created successfully (%d Hz, %d channels)", s->rate, s->channels);
    g_aaudio_rate = s->rate;
    g_aaudio_channels = s->channels;
    return s;
}

bool SDL_ResumeAudioStreamDevice(SDL_AudioStream *stream) {
    if (!stream || !stream->aaudio_stream) return false;
    aaudio_result_t res = AAudioStream_requestStart(stream->aaudio_stream);
    if (res != AAUDIO_OK) {
        rt_log("audio_android: AAudioStream_requestStart failed: %d", (int)res);
        return false;
    }
    return true;
}

void SDL_DestroyAudioStream(SDL_AudioStream *stream) {
    if (!stream) return;
    if (stream->aaudio_stream) {
        AAudioStream_requestStop(stream->aaudio_stream);
        AAudioStream_close(stream->aaudio_stream);
        stream->aaudio_stream = NULL;
    }
    free(stream);
}

SDL_AudioDeviceID SDL_GetAudioStreamDevice(SDL_AudioStream *stream) {
    (void)stream;
    return (SDL_AudioDeviceID)1;
}

bool SDL_GetAudioDeviceFormat(SDL_AudioDeviceID devid, SDL_AudioSpec *spec, int *sample_frames) {
    (void)devid;
    if (spec) {
        spec->format = SDL_AUDIO_F32;
        spec->channels = g_aaudio_channels;
        spec->freq = g_aaudio_rate;  // reflect actual AAudio stream rate
    }
    if (sample_frames) {
        // Optimal burst size: ~5ms at the actual sample rate
        *sample_frames = g_aaudio_rate / 200;
    }
    return true;
}

const char *SDL_GetAudioDeviceName(SDL_AudioDeviceID devid) {
    (void)devid;
    return "Android AAudio High Performance Sink";
}

bool SDL_PutAudioStreamData(SDL_AudioStream *stream, const void *buf, int len) {
    if (!stream || !stream->current_dst || len <= 0) return false;
    int avail = stream->current_capacity_bytes - stream->current_written_bytes;
    int to_copy = len < avail ? len : avail;
    if (to_copy > 0) {
        uint8_t *dst = (uint8_t *)stream->current_dst + stream->current_written_bytes;
        memcpy(dst, buf, (size_t)to_copy);
        stream->current_written_bytes += to_copy;
    }
    return true;
}

// ---- Gamepad / Input Stubs for Android ----
bool SDL_Init(Uint32 flags) {
    (void)flags;
    return true;
}

const char *SDL_GetError(void) {
    return "OK";
}

SDL_JoystickID SDL_AttachVirtualJoystick(const SDL_VirtualJoystickDesc *desc) {
    (void)desc;
    return 0;
}

SDL_Joystick *SDL_OpenJoystick(SDL_JoystickID instance_id) {
    (void)instance_id;
    return NULL;
}

bool SDL_SetJoystickVirtualAxis(SDL_Joystick *joystick, int axis, Sint16 value) {
    (void)joystick; (void)axis; (void)value;
    return true;
}

Sint16 SDL_GetGamepadAxis(SDL_Gamepad *gamepad, SDL_GamepadAxis axis) {
    (void)gamepad; (void)axis;
    return 0;
}

bool SDL_GetGamepadButton(SDL_Gamepad *gamepad, SDL_GamepadButton button) {
    (void)gamepad; (void)button;
    return false;
}

bool SDL_GamepadConnected(SDL_Gamepad *gamepad) {
    (void)gamepad;
    return false;
}

void SDL_UpdateGamepads(void) {}

// ---- Desktop UI Menu & Flight Stubs ----
int menu_is_open(void) { return 0; }
void menu_toggle(void) {}
void menu_perf_cycle(void) {}
int input_flight_key(void) { return 0; }

// Additional Gamepad & Sensor stubs for Android
bool SDL_RumbleGamepad(SDL_Gamepad *gamepad, Uint16 low_frequency_rumble, Uint16 high_frequency_rumble, Uint32 duration_ms) {
    (void)gamepad; (void)low_frequency_rumble; (void)high_frequency_rumble; (void)duration_ms;
    return true;
}

bool SDL_RumbleGamepadTriggers(SDL_Gamepad *gamepad, Uint16 left_rumble, Uint16 right_rumble, Uint32 duration_ms) {
    (void)gamepad; (void)left_rumble; (void)right_rumble; (void)duration_ms;
    return true;
}

SDL_JoystickID SDL_GetGamepadID(SDL_Gamepad *gamepad) {
    (void)gamepad;
    return 0;
}

void SDL_SetEventEnabled(Uint32 type, bool enabled) {
    (void)type; (void)enabled;
}

bool SDL_GamepadHasSensor(SDL_Gamepad *gamepad, SDL_SensorType type) {
    (void)gamepad; (void)type;
    return false;
}

bool SDL_SetGamepadSensorEnabled(SDL_Gamepad *gamepad, SDL_SensorType type, bool enabled) {
    (void)gamepad; (void)type; (void)enabled;
    return false;
}

float SDL_GetGamepadSensorDataRate(SDL_Gamepad *gamepad, SDL_SensorType type) {
    (void)gamepad; (void)type;
    return 0.0f;
}

const char *SDL_GetGamepadName(SDL_Gamepad *gamepad) {
    (void)gamepad;
    return "Android Virtual Controller";
}

bool SDL_GetGamepadSensorData(SDL_Gamepad *gamepad, SDL_SensorType type, float *data, int num_values) {
    (void)gamepad; (void)type; (void)data; (void)num_values;
    return false;
}

void SDL_CloseGamepad(SDL_Gamepad *gamepad) {
    (void)gamepad;
}

SDL_JoystickID *SDL_GetGamepads(int *count) {
    if (count) *count = 0;
    return NULL;
}

SDL_Gamepad *SDL_OpenGamepad(SDL_JoystickID instance_id) {
    (void)instance_id;
    return NULL;
}

void SDL_free(void *mem) {
    free(mem);
}

SDL_PropertiesID SDL_GetGamepadProperties(SDL_Gamepad *gamepad) {
    (void)gamepad;
    return 0;
}

bool SDL_GetBooleanProperty(SDL_PropertiesID props, const char *name, bool default_value) {
    (void)props; (void)name;
    return default_value;
}

SDL_GamepadButtonLabel SDL_GetGamepadButtonLabel(SDL_Gamepad *gamepad, SDL_GamepadButton button) {
    (void)gamepad; (void)button;
    return SDL_GAMEPAD_BUTTON_LABEL_UNKNOWN;
}

// Additional UI, Census and SWKBD Stubs
#include <vulkan/vulkan.h>
#include "swkbd.h"

int menu_overlay_frame(void *t, const uint8_t *shot) {
    (void)t; (void)shot;
    return 0;
}

void menu_overlay_draw(VkCommandBuffer cb) {
    (void)cb;
}

void menu_vk_release(void) {}

int probe_census_dir(char *dir, size_t n) {
    (void)dir; (void)n;
    return 0;
}

void movie_tick(void *c) {
    (void)c;
}

int text_entry_run(const SwkbdRequest *req, uint16_t *out, size_t cap, size_t *n) {
    (void)req;
    const char *def = "Link";
    size_t i = 0;
    while (def[i] && i + 1 < cap / 2) {
        out[i] = (uint16_t)def[i];
        i++;
    }
    out[i] = 0;
    if (n) *n = i;
    return 1;
}
