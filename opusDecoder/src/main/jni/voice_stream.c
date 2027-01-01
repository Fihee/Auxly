// Low-latency microphone and voice streams for the phone microphone. AAudio needs Android 8.1 to be reliable, while this
// library loads from Android 7, so its functions are looked up at run time.
#include <aaudio/AAudio.h>
#include <dlfcn.h>
#include <errno.h>
#include <jni.h>
#include <semaphore.h>
#include <stdatomic.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#define RATE 48000
#define PACKET 240
#define CAPACITY (1u << 15)
#define MASK (CAPACITY - 1)

#define AAUDIO_FUNCTIONS(X)                                                                                      \
  X(aaudio_result_t, AAudio_createStreamBuilder, (AAudioStreamBuilder **))                                       \
  X(void, AAudioStreamBuilder_setDirection, (AAudioStreamBuilder *, aaudio_direction_t))                         \
  X(void, AAudioStreamBuilder_setDeviceId, (AAudioStreamBuilder *, int32_t))                                     \
  X(void, AAudioStreamBuilder_setPerformanceMode, (AAudioStreamBuilder *, aaudio_performance_mode_t))            \
  X(void, AAudioStreamBuilder_setSharingMode, (AAudioStreamBuilder *, aaudio_sharing_mode_t))                    \
  X(void, AAudioStreamBuilder_setSampleRate, (AAudioStreamBuilder *, int32_t))                                   \
  X(void, AAudioStreamBuilder_setFormat, (AAudioStreamBuilder *, aaudio_format_t))                               \
  X(void, AAudioStreamBuilder_setChannelCount, (AAudioStreamBuilder *, int32_t))                                 \
  X(void, AAudioStreamBuilder_setDataCallback, (AAudioStreamBuilder *, AAudioStream_dataCallback, void *))       \
  X(void, AAudioStreamBuilder_setErrorCallback, (AAudioStreamBuilder *, AAudioStream_errorCallback, void *))     \
  X(aaudio_result_t, AAudioStreamBuilder_openStream, (AAudioStreamBuilder *, AAudioStream **))                   \
  X(aaudio_result_t, AAudioStreamBuilder_delete, (AAudioStreamBuilder *))                                        \
  X(aaudio_result_t, AAudioStream_requestStart, (AAudioStream *))                                                \
  X(aaudio_result_t, AAudioStream_requestStop, (AAudioStream *))                                                 \
  X(aaudio_result_t, AAudioStream_close, (AAudioStream *))                                                       \
  X(int32_t, AAudioStream_getXRunCount, (AAudioStream *))                                                        \
  X(int32_t, AAudioStream_getFramesPerBurst, (AAudioStream *))                                                   \
  X(int32_t, AAudioStream_getBufferSizeInFrames, (AAudioStream *))                                               \
  X(aaudio_result_t, AAudioStream_setBufferSizeInFrames, (AAudioStream *, int32_t))

#define DECLARE(result, name, arguments) static result(*p_##name) arguments;
AAUDIO_FUNCTIONS(DECLARE)
// Android 10 and later.
static void (*p_setInputPreset)(AAudioStreamBuilder *, aaudio_input_preset_t);

typedef struct {
  AAudioStream *stream;
  int input;
  int16_t samples[CAPACITY];
  _Atomic uint32_t written, read;
  _Atomic int cushion, gaps, failed;
  sem_t ready;
  // Used by the audio callback alone.
  int started, watched, last_xruns;
  uint32_t lowest;
} voice_stream;

static int load_aaudio(void) {
  static int state;  // 0 unknown, 1 loaded, -1 missing. Loading twice at once is harmless.
  if (state) return state > 0;
  void *library = dlopen("libaaudio.so", RTLD_NOW);
  int complete = library != NULL;
#define LOOK_UP(result, name, arguments)                                   \
  if (complete) {                                                          \
    p_##name = (result(*) arguments)dlsym(library, #name);                 \
    complete = p_##name != NULL;                                           \
  }
  AAUDIO_FUNCTIONS(LOOK_UP)
  if (complete) {
    p_setInputPreset =
        (void (*)(AAudioStreamBuilder *, aaudio_input_preset_t))dlsym(library, "AAudioStreamBuilder_setInputPreset");
  }
  state = complete ? 1 : -1;
  return complete;
}

static void push(voice_stream *voice, const int16_t *samples, uint32_t frames) {
  uint32_t end = atomic_load(&voice->written);
  if (end - atomic_load(&voice->read) + frames > CAPACITY) return;
  for (uint32_t i = 0; i < frames; i++) voice->samples[(end + i) & MASK] = samples[i];
  atomic_store(&voice->written, end + frames);
}

// Starts once the cushion is full, and drops what piles up beyond it, because the two devices' clocks drift apart.
// VoiceBuffer.kt does the same on the other platforms. Writes every sample to both channels.
static void pull(voice_stream *voice, int16_t *out, uint32_t frames) {
  uint32_t start = atomic_load(&voice->read);
  uint32_t waiting = atomic_load(&voice->written) - start;
  uint32_t wanted = (uint32_t)atomic_load(&voice->cushion) + frames;
  if (!voice->started) {
    if (waiting < wanted) {
      memset(out, 0, frames * 2 * sizeof(*out));
      return;
    }
    start += waiting - wanted;
    waiting = wanted;
    voice->started = 1;
    voice->lowest = UINT32_MAX;
    voice->watched = 0;
  }
  if (waiting < voice->lowest) voice->lowest = waiting;
  voice->watched += (int)frames;
  if (voice->watched >= RATE) {
    if (voice->lowest > wanted + PACKET) {
      start += voice->lowest - wanted;
      waiting -= voice->lowest - wanted;
    }
    voice->lowest = UINT32_MAX;
    voice->watched = 0;
  }
  uint32_t ready = waiting < frames ? waiting : frames;
  for (uint32_t i = 0; i < ready; i++) out[2 * i] = out[2 * i + 1] = voice->samples[(start + i) & MASK];
  if (ready < frames) {
    memset(out + 2 * ready, 0, (frames - ready) * 2 * sizeof(*out));
    voice->started = 0;
    atomic_fetch_add(&voice->gaps, 1);
  }
  atomic_store(&voice->read, start + ready);
}

static aaudio_data_callback_result_t on_data(AAudioStream *stream, void *user, void *audio, int32_t frames) {
  voice_stream *voice = user;
  if (voice->input) {
    push(voice, audio, (uint32_t)frames);
    sem_post(&voice->ready);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
  }
  // Start with the shortest buffer and lengthen it only when the device cannot keep up.
  int32_t xruns = p_AAudioStream_getXRunCount(stream);
  if (xruns > voice->last_xruns) {
    voice->last_xruns = xruns;
    p_AAudioStream_setBufferSizeInFrames(
        stream, p_AAudioStream_getBufferSizeInFrames(stream) + p_AAudioStream_getFramesPerBurst(stream));
  }
  pull(voice, audio, (uint32_t)frames);
  return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

static void on_error(AAudioStream *stream, void *user, aaudio_result_t error) {
  voice_stream *voice = user;
  atomic_store(&voice->failed, 1);
  sem_post(&voice->ready);
}

static void destroy(voice_stream *voice) {
  if (voice->stream) {
    p_AAudioStream_requestStop(voice->stream);
    p_AAudioStream_close(voice->stream);
  }
  sem_destroy(&voice->ready);
  free(voice);
}

#define VOICE(result, name) JNIEXPORT result JNICALL Java_com_metrolist_opus_VoiceStream_##name

VOICE(jboolean, nativeIsSupported)(JNIEnv *env, jclass type) { return load_aaudio() ? JNI_TRUE : JNI_FALSE; }

VOICE(jlong, nativeOpen)(JNIEnv *env, jclass type, jboolean input, jint device) {
  if (!load_aaudio()) return 0;
  voice_stream *voice = calloc(1, sizeof(*voice));
  if (!voice) return 0;
  sem_init(&voice->ready, 0, 0);
  voice->input = input;
  AAudioStreamBuilder *builder = NULL;
  if (p_AAudio_createStreamBuilder(&builder) != AAUDIO_OK) {
    destroy(voice);
    return 0;
  }
  p_AAudioStreamBuilder_setDirection(builder, input ? AAUDIO_DIRECTION_INPUT : AAUDIO_DIRECTION_OUTPUT);
  if (device) p_AAudioStreamBuilder_setDeviceId(builder, device);
  p_AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
  p_AAudioStreamBuilder_setSharingMode(builder, AAUDIO_SHARING_MODE_EXCLUSIVE);
  p_AAudioStreamBuilder_setSampleRate(builder, RATE);
  p_AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
  p_AAudioStreamBuilder_setChannelCount(builder, input ? 1 : 2);
  // Meant for karaoke: no echo cancelling or noise reduction, which add delay and cut singing off.
  if (input && p_setInputPreset) p_setInputPreset(builder, AAUDIO_INPUT_PRESET_VOICE_PERFORMANCE);
  p_AAudioStreamBuilder_setDataCallback(builder, on_data, voice);
  p_AAudioStreamBuilder_setErrorCallback(builder, on_error, voice);
  aaudio_result_t result = p_AAudioStreamBuilder_openStream(builder, &voice->stream);
  p_AAudioStreamBuilder_delete(builder);
  if (result != AAUDIO_OK) voice->stream = NULL;
  if (result == AAUDIO_OK && !input) {
    p_AAudioStream_setBufferSizeInFrames(voice->stream, 2 * p_AAudioStream_getFramesPerBurst(voice->stream));
  }
  if (result == AAUDIO_OK) result = p_AAudioStream_requestStart(voice->stream);
  if (result != AAUDIO_OK) {
    destroy(voice);
    return 0;
  }
  return (jlong)(intptr_t)voice;
}

VOICE(void, nativeClose)(JNIEnv *env, jclass type, jlong handle) { destroy((voice_stream *)(intptr_t)handle); }

VOICE(jboolean, nativeRead)(JNIEnv *env, jclass type, jlong handle, jshortArray target) {
  voice_stream *voice = (voice_stream *)(intptr_t)handle;
  while (atomic_load(&voice->written) - atomic_load(&voice->read) < PACKET) {
    struct timespec limit;
    clock_gettime(CLOCK_REALTIME, &limit);
    limit.tv_sec++;
    if (atomic_load(&voice->failed) || (sem_timedwait(&voice->ready, &limit) && errno == ETIMEDOUT)) return JNI_FALSE;
  }
  jshort packet[PACKET];
  uint32_t start = atomic_load(&voice->read);
  for (uint32_t i = 0; i < PACKET; i++) packet[i] = voice->samples[(start + i) & MASK];
  atomic_store(&voice->read, start + PACKET);
  (*env)->SetShortArrayRegion(env, target, 0, PACKET, packet);
  return JNI_TRUE;
}

VOICE(void, nativePush)(JNIEnv *env, jclass type, jlong handle, jshortArray source) {
  jshort packet[PACKET];
  (*env)->GetShortArrayRegion(env, source, 0, PACKET, packet);
  push((voice_stream *)(intptr_t)handle, packet, PACKET);
}

VOICE(void, nativeSetCushion)(JNIEnv *env, jclass type, jlong handle, jint frames) {
  atomic_store(&((voice_stream *)(intptr_t)handle)->cushion, frames);
}

VOICE(jint, nativeGaps)(JNIEnv *env, jclass type, jlong handle) {
  return atomic_load(&((voice_stream *)(intptr_t)handle)->gaps);
}

VOICE(jboolean, nativeHasFailed)(JNIEnv *env, jclass type, jlong handle) {
  return atomic_load(&((voice_stream *)(intptr_t)handle)->failed) ? JNI_TRUE : JNI_FALSE;
}
