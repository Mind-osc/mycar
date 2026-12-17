// myCar Games: a thin layer over mGBA's core, without Android, so that it can be built and
// tested on a desktop too. One GameCore per running game; every call on the same thread.
#ifndef MYCAR_GAMES_CORE_H
#define MYCAR_GAMES_CORE_H

#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define GC_SAMPLE_RATE 48000

enum GcPlatform {
	GC_GBA = 0,
	GC_GB = 1,
};

// Keys, as mGBA numbers them.
enum GcKey {
	GC_KEY_A = 1 << 0,
	GC_KEY_B = 1 << 1,
	GC_KEY_SELECT = 1 << 2,
	GC_KEY_START = 1 << 3,
	GC_KEY_RIGHT = 1 << 4,
	GC_KEY_LEFT = 1 << 5,
	GC_KEY_UP = 1 << 6,
	GC_KEY_DOWN = 1 << 7,
	GC_KEY_R = 1 << 8,
	GC_KEY_L = 1 << 9,
};

typedef struct GameCore GameCore;

// Where mGBA's warnings (level 1) and errors (level 2) go; NULL keeps them quiet. Call once,
// before the first game.
typedef void (*GcLog)(int level, const char* category, const char* message);
void gc_set_log(GcLog log);

// 0 if the file is not a Game Boy, Game Boy Color or Game Boy Advance game, 1 for
// Game Boy (Color), 2 for Game Boy Advance. Only the header is read.
int gc_kind(const char* romPath);

// Opens a game. savePath holds the cartridge's battery memory: created if missing, written
// while the game runs. NULL and a reason in err if it fails.
GameCore* gc_open(const char* romPath, const char* savePath, char* err, size_t errLen);
int gc_platform(const GameCore* gc);
void gc_size(const GameCore* gc, unsigned* width, unsigned* height);
// Frames per second of the console (about 59.73).
double gc_fps(const GameCore* gc);
void gc_set_keys(GameCore* gc, uint32_t keys);
void gc_run_frame(GameCore* gc);
// The last frame, rows of width pixels in RGBA bytes with alpha 0xFF. dstStride in bytes.
void gc_copy_frame(const GameCore* gc, uint8_t* dst, size_t dstStride);
// Interleaved stereo 16-bit samples at GC_SAMPLE_RATE produced since the last call, at most
// maxFrames frames. Returns the frames written.
size_t gc_read_audio(GameCore* gc, int16_t* dst, size_t maxFrames);
size_t gc_state_size(const GameCore* gc);
bool gc_save_state(GameCore* gc, void* buffer, size_t size);
bool gc_load_state(GameCore* gc, const void* buffer, size_t size);
void gc_reset(GameCore* gc);
// Writes the battery memory (and a cartridge clock) to the save file and closes the game.
void gc_close(GameCore* gc);

#ifdef __cplusplus
}
#endif

#endif
