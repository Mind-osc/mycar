// myCar Games: see games_core.h.
#include "games_core.h"

// The build's feature switches first: they decide the layout of mGBA's structures.
#include <mgba/flags.h>
#include <mgba/core/blip_buf.h>
#include <mgba/core/config.h>
#include <mgba/core/core.h>
#include <mgba/core/log.h>
#include <mgba-util/vfs.h>

#include <fcntl.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

// mGBA draws into rows of this many pixels (the widest picture, a Super Game Boy border).
#define VIDEO_STRIDE 256
#define VIDEO_HEIGHT_MAX 224
// Samples the core keeps before it stops producing: a few frames, drained after every frame.
#define AUDIO_BUFFER 2048

struct GameCore {
	struct mCore* core;
	// The cores keep pointers into it (overrides): lives as long as the game.
	struct mCoreConfig settings;
	bool settingsReady;
	color_t* video;
	int platform;
};

static GcLog _log;

static void _logLine(struct mLogger* logger, int category, enum mLogLevel level, const char* format, va_list args) {
	(void) logger;
	// Only what goes wrong in the emulator; a game's own mistakes and the chatter stay out.
	if (!_log || !(level & (mLOG_FATAL | mLOG_ERROR | mLOG_WARN))) {
		return;
	}
	char message[256];
	vsnprintf(message, sizeof(message), format, args);
	_log(level & mLOG_WARN ? 1 : 2, mLogCategoryName(category), message);
}

static struct mLogger _logger = { .log = _logLine };

void gc_set_log(GcLog log) {
	_log = log;
	mLogSetDefaultLogger(&_logger);
}

static void _say(char* err, size_t errLen, const char* what) {
	if (err && errLen) {
		snprintf(err, errLen, "%s", what);
	}
}

int gc_kind(const char* romPath) {
	struct VFile* vf = VFileOpen(romPath, O_RDONLY);
	if (!vf) {
		return 0;
	}
	enum mPlatform platform = mCoreIsCompatible(vf);
	vf->close(vf);
	switch (platform) {
	case mPLATFORM_GB:
		return 1;
	case mPLATFORM_GBA:
		return 2;
	default:
		return 0;
	}
}

GameCore* gc_open(const char* romPath, const char* savePath, char* err, size_t errLen) {
	struct VFile* rom = VFileOpen(romPath, O_RDONLY);
	if (!rom) {
		_say(err, errLen, "cannot read the game file");
		return NULL;
	}
	if (mCoreIsCompatible(rom) == mPLATFORM_NONE) {
		rom->close(rom);
		_say(err, errLen, "not a Game Boy or Game Boy Advance game");
		return NULL;
	}
	struct mCore* core = mCoreFindVF(rom);
	if (!core) {
		rom->close(rom);
		_say(err, errLen, "no core for this game");
		return NULL;
	}
	GameCore* gc = calloc(1, sizeof(*gc));
	if (!gc) {
		rom->close(rom);
		_say(err, errLen, "out of memory");
		return NULL;
	}
	gc->core = core;
	mCoreInitConfig(core, NULL);
	if (!core->init(core)) {
		mCoreConfigDeinit(&core->config);
		free(gc);
		rom->close(rom);
		_say(err, errLen, "the core did not start");
		return NULL;
	}
	// Always the console's own picture (no Super Game Boy border): one size per game. A
	// config of its own, never read from or written to a file.
	mCoreConfigInit(&gc->settings, NULL);
	gc->settingsReady = true;
	mCoreConfigSetDefaultIntValue(&gc->settings, "sgb.borders", 0);
	mCoreConfigSetDefaultValue(&gc->settings, "idleOptimization", "detect");
	// Without a volume the mixers stay silent.
	mCoreConfigSetDefaultIntValue(&gc->settings, "volume", 0x100);
	mCoreLoadForeignConfig(core, &gc->settings);

	gc->video = calloc(VIDEO_STRIDE * VIDEO_HEIGHT_MAX, sizeof(color_t));
	if (!gc->video) {
		gc_close(gc);
		rom->close(rom);
		_say(err, errLen, "out of memory");
		return NULL;
	}
	core->setVideoBuffer(core, gc->video, VIDEO_STRIDE);
	core->setAudioBufferSize(core, AUDIO_BUFFER);
	blip_set_rates(core->getAudioChannel(core, 0), core->frequency(core), GC_SAMPLE_RATE);
	blip_set_rates(core->getAudioChannel(core, 1), core->frequency(core), GC_SAMPLE_RATE);

	if (!core->loadROM(core, rom)) {
		rom->close(rom);
		gc_close(gc);
		_say(err, errLen, "the game did not load");
		return NULL;
	}
	// From here the core owns the file.
	if (savePath && *savePath) {
		struct VFile* save = VFileOpen(savePath, O_CREAT | O_RDWR);
		if (save) {
			core->loadSave(core, save);
		}
	}
	core->reset(core);
	gc->platform = core->platform(core) == mPLATFORM_GBA ? GC_GBA : GC_GB;
	return gc;
}

int gc_platform(const GameCore* gc) {
	return gc->platform;
}

void gc_size(const GameCore* gc, unsigned* width, unsigned* height) {
	unsigned w = 0;
	unsigned h = 0;
	gc->core->desiredVideoDimensions(gc->core, &w, &h);
	if (w > VIDEO_STRIDE) {
		w = VIDEO_STRIDE;
	}
	if (h > VIDEO_HEIGHT_MAX) {
		h = VIDEO_HEIGHT_MAX;
	}
	*width = w;
	*height = h;
}

double gc_fps(const GameCore* gc) {
	struct mCore* core = gc->core;
	return (double) core->frequency(core) / (double) core->frameCycles(core);
}

void gc_set_keys(GameCore* gc, uint32_t keys) {
	gc->core->setKeys(gc->core, keys & 0x3FF);
}

void gc_run_frame(GameCore* gc) {
	gc->core->runFrame(gc->core);
}

void gc_copy_frame(const GameCore* gc, uint8_t* dst, size_t dstStride) {
	unsigned w;
	unsigned h;
	gc_size(gc, &w, &h);
	for (unsigned y = 0; y < h; ++y) {
		const color_t* src = gc->video + (size_t) y * VIDEO_STRIDE;
		uint32_t* out = (uint32_t*) (dst + (size_t) y * dstStride);
		for (unsigned x = 0; x < w; ++x) {
#ifdef COLOR_16_BIT
#error "myCar Games expects mGBA's 32-bit colours"
#endif
			// mGBA's 32-bit colour is R, G, B, X in memory: the same bytes as RGBA.
			out[x] = (uint32_t) src[x] | 0xFF000000u;
		}
	}
}

size_t gc_read_audio(GameCore* gc, int16_t* dst, size_t maxFrames) {
	blip_t* left = gc->core->getAudioChannel(gc->core, 0);
	blip_t* right = gc->core->getAudioChannel(gc->core, 1);
	int available = blip_samples_avail(left);
	if (available <= 0) {
		return 0;
	}
	if ((size_t) available > maxFrames) {
		available = (int) maxFrames;
	}
	blip_read_samples(left, dst, available, 1);
	blip_read_samples(right, dst + 1, available, 1);
	return (size_t) available;
}

size_t gc_state_size(const GameCore* gc) {
	return gc->core->stateSize(gc->core);
}

bool gc_save_state(GameCore* gc, void* buffer, size_t size) {
	if (size < gc_state_size(gc)) {
		return false;
	}
	return gc->core->saveState(gc->core, buffer);
}

bool gc_load_state(GameCore* gc, const void* buffer, size_t size) {
	if (size != gc_state_size(gc)) {
		return false;
	}
	return gc->core->loadState(gc->core, buffer);
}

void gc_reset(GameCore* gc) {
	gc->core->reset(gc->core);
}

void gc_close(GameCore* gc) {
	if (!gc) {
		return;
	}
	struct mCore* core = gc->core;
	if (core) {
		// Unloading writes the battery memory and the cartridge clock and closes the files.
		core->unloadROM(core);
		mCoreConfigDeinit(&core->config);
		core->deinit(core);
	}
	if (gc->settingsReady) {
		mCoreConfigDeinit(&gc->settings);
	}
	free(gc->video);
	free(gc);
}
