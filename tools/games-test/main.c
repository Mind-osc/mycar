// Games: the native core (app/src/main/cpp/games_core.c + mGBA) on a desktop, with the test
// ROMs of tools/test-roms. Run by the Build workflow; by hand: run.sh [clang-bin-dir].
#include "games_core.h"

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

static int failures = 0;
#define CHECK(c, ...) do { if (!(c)) { printf("FAIL %s:%d: ", __FILE__, __LINE__); printf(__VA_ARGS__); printf("\n"); failures++; } } while (0)

static unsigned long long frameHash(GameCore* gc, unsigned* distinct) {
	unsigned w, h;
	gc_size(gc, &w, &h);
	uint8_t* buf = malloc((size_t) w * h * 4);
	gc_copy_frame(gc, buf, (size_t) w * 4);
	unsigned long long hash = 1469598103934665603ULL;
	uint32_t first = ((uint32_t*) buf)[0];
	unsigned d = 0;
	for (size_t i = 0; i < (size_t) w * h; ++i) {
		uint32_t p = ((uint32_t*) buf)[i];
		if ((p >> 24) != 0xFF) {
			printf("alpha not opaque at %zu\n", i);
			failures++;
			break;
		}
		if (p != first) {
			d++;
		}
		hash = (hash ^ p) * 1099511628211ULL;
	}
	if (distinct) *distinct = d;
	free(buf);
	return hash;
}

static void writePpm(GameCore* gc, const char* path) {
	unsigned w, h;
	gc_size(gc, &w, &h);
	uint8_t* buf = malloc((size_t) w * h * 4);
	gc_copy_frame(gc, buf, (size_t) w * 4);
	FILE* f = fopen(path, "wb");
	fprintf(f, "P6\n%u %u\n255\n", w, h);
	for (size_t i = 0; i < (size_t) w * h; ++i) {
		fwrite(buf + i * 4, 1, 3, f);
	}
	fclose(f);
	free(buf);
}

static int16_t audio[4096 * 2];

static size_t runFrames(GameCore* gc, int n, uint32_t keys, long* loud) {
	size_t total = 0;
	gc_set_keys(gc, keys);
	for (int i = 0; i < n; ++i) {
		gc_run_frame(gc);
		size_t got = gc_read_audio(gc, audio, 4096);
		total += got;
		for (size_t s = 0; s < got * 2; ++s) {
			if (loud && (audio[s] > 1000 || audio[s] < -1000)) (*loud)++;
		}
	}
	return total;
}

static int saveByte(const char* path) {
	FILE* f = fopen(path, "rb");
	if (!f) return -1;
	int c = fgetc(f);
	fclose(f);
	return c;
}

static void testRom(const char* rom, const char* save, int platform, unsigned ew, unsigned eh, const char* ppm) {
	printf("== %s\n", rom);
	unlink(save);
	char err[128] = "";
	GameCore* gc = gc_open(rom, save, err, sizeof(err));
	CHECK(gc, "open failed: %s", err);
	if (!gc) return;
	CHECK(gc_platform(gc) == platform, "platform %d", gc_platform(gc));
	unsigned w, h;
	gc_size(gc, &w, &h);
	CHECK(w == ew && h == eh, "size %ux%u", w, h);
	printf("fps %.4f\n", gc_fps(gc));
	long loud = 0;
	size_t samples = runFrames(gc, 120, 0, &loud);
	double expected = 120.0 / gc_fps(gc) * GC_SAMPLE_RATE;
	printf("samples %zu (expected %.0f), loud %ld\n", samples, expected, loud);
	CHECK(samples > expected * 0.97 && samples < expected * 1.03, "sample count");
	CHECK(loud > samples / 4, "tone not heard");
	unsigned distinct;
	unsigned long long still = frameHash(gc, &distinct);
	CHECK(distinct > 100, "frame looks uniform (%u)", distinct);
	runFrames(gc, 10, 0, NULL);
	CHECK(frameHash(gc, NULL) == still, "frame changes without keys");
	runFrames(gc, 20, GC_KEY_RIGHT, NULL);
	unsigned long long moved = frameHash(gc, NULL);
	CHECK(moved != still, "RIGHT did not change the picture");
	writePpm(gc, ppm);

	size_t size = gc_state_size(gc);
	printf("state %zu bytes\n", size);
	void* state = malloc(size);
	CHECK(gc_save_state(gc, state, size), "save state");
	runFrames(gc, 15, GC_KEY_RIGHT, NULL);
	unsigned long long a = frameHash(gc, NULL);
	CHECK(gc_load_state(gc, state, size), "load state");
	runFrames(gc, 15, GC_KEY_RIGHT, NULL);
	unsigned long long b = frameHash(gc, NULL);
	CHECK(a == b, "state round trip differs");
	CHECK(!gc_load_state(gc, state, size - 1), "load state with a wrong size");
	free(state);
	gc_close(gc);

	int first = saveByte(save);
	printf("save byte after first start: %d\n", first);
	CHECK(first >= 0, "no save file");
	gc = gc_open(rom, save, err, sizeof(err));
	CHECK(gc, "reopen failed: %s", err);
	runFrames(gc, 5, 0, NULL);
	gc_close(gc);
	int second = saveByte(save);
	printf("save byte after second start: %d\n", second);
	CHECK(second == ((first + 1) & 0xFF), "battery memory not kept");
}

static void logged(int level, const char* category, const char* message) {
	printf("[log %d] %s: %s\n", level, category, message);
}

int main(int argc, char** argv) {
	gc_set_log(logged);
	const char* dir = argc > 1 ? argv[1] : ".";
	char gb[512], gba[512], gbs[512], gbas[512], junk[512], ppm1[512], ppm2[512];
	snprintf(gb, sizeof gb, "%s/test.gb", dir);
	snprintf(gba, sizeof gba, "%s/test.gba", dir);
	snprintf(gbs, sizeof gbs, "%s/test-gb.sav", dir);
	snprintf(gbas, sizeof gbas, "%s/test-gba.sav", dir);
	snprintf(junk, sizeof junk, "%s/main.c", dir);
	snprintf(ppm1, sizeof ppm1, "%s/gb.ppm", dir);
	snprintf(ppm2, sizeof ppm2, "%s/gba.ppm", dir);
	CHECK(gc_kind(gb) == 1, "kind gb %d", gc_kind(gb));
	CHECK(gc_kind(gba) == 2, "kind gba %d", gc_kind(gba));
	CHECK(gc_kind(junk) == 0, "kind junk");
	CHECK(gc_kind("/nonexistent") == 0, "kind missing");
	char err[128] = "";
	CHECK(gc_open(junk, gbs, err, sizeof err) == NULL, "junk opened");
	printf("junk: %s\n", err);
	testRom(gb, gbs, GC_GB, 160, 144, ppm1);
	testRom(gba, gbas, GC_GBA, 240, 160, ppm2);
	printf(failures ? "%d FAILURES\n" : "ALL OK\n", failures);
	return failures != 0;
}
