// myCar Games: the JNI bridge for io.github.sirionero.mycar.games.GameNative.
#include "games_core.h"

#include <android/bitmap.h>
#include <android/log.h>
#include <jni.h>
#include <stdlib.h>

#define TAG "myCarGames"
#define AUDIO_FRAMES_MAX 4096

static void _logToLogcat(int level, const char* category, const char* message) {
	__android_log_print(level >= 2 ? ANDROID_LOG_ERROR : ANDROID_LOG_WARN, TAG, "%s: %s", category, message);
}

JNIEXPORT jint JNI_OnLoad(JavaVM* vm, void* reserved) {
	(void) vm;
	(void) reserved;
	gc_set_log(_logToLogcat);
	return JNI_VERSION_1_6;
}

static GameCore* _core(jlong handle) {
	return (GameCore*) (intptr_t) handle;
}

#define JNI(name) Java_io_github_sirionero_mycar_games_GameNative_##name

JNIEXPORT jint JNICALL JNI(kind)(JNIEnv* env, jobject thiz, jstring path) {
	(void) thiz;
	const char* rom = (*env)->GetStringUTFChars(env, path, NULL);
	if (!rom) {
		return 0;
	}
	int kind = gc_kind(rom);
	(*env)->ReleaseStringUTFChars(env, path, rom);
	return kind;
}

JNIEXPORT jlong JNICALL JNI(open)(JNIEnv* env, jobject thiz, jstring romPath, jstring savePath) {
	(void) thiz;
	const char* rom = (*env)->GetStringUTFChars(env, romPath, NULL);
	const char* save = (*env)->GetStringUTFChars(env, savePath, NULL);
	char err[160] = "the game did not open";
	GameCore* gc = NULL;
	if (rom && save) {
		gc = gc_open(rom, save, err, sizeof(err));
	}
	if (rom) {
		(*env)->ReleaseStringUTFChars(env, romPath, rom);
	}
	if (save) {
		(*env)->ReleaseStringUTFChars(env, savePath, save);
	}
	if (!gc) {
		jclass io = (*env)->FindClass(env, "java/io/IOException");
		if (io) {
			(*env)->ThrowNew(env, io, err);
		}
		return 0;
	}
	return (jlong) (intptr_t) gc;
}

JNIEXPORT jint JNICALL JNI(platform)(JNIEnv* env, jobject thiz, jlong handle) {
	(void) env;
	(void) thiz;
	return gc_platform(_core(handle));
}

// Width in the high 16 bits, height in the low ones.
JNIEXPORT jint JNICALL JNI(size)(JNIEnv* env, jobject thiz, jlong handle) {
	(void) env;
	(void) thiz;
	unsigned w;
	unsigned h;
	gc_size(_core(handle), &w, &h);
	return (jint) ((w << 16) | (h & 0xFFFF));
}

JNIEXPORT jdouble JNICALL JNI(fps)(JNIEnv* env, jobject thiz, jlong handle) {
	(void) env;
	(void) thiz;
	return gc_fps(_core(handle));
}

JNIEXPORT void JNICALL JNI(runFrame)(JNIEnv* env, jobject thiz, jlong handle, jint keys) {
	(void) env;
	(void) thiz;
	GameCore* gc = _core(handle);
	gc_set_keys(gc, (uint32_t) keys);
	gc_run_frame(gc);
}

// Copies the last frame into an ARGB_8888 bitmap at least as big as the picture.
JNIEXPORT jboolean JNICALL JNI(drawTo)(JNIEnv* env, jobject thiz, jlong handle, jobject bitmap) {
	(void) thiz;
	GameCore* gc = _core(handle);
	AndroidBitmapInfo info;
	if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) {
		return JNI_FALSE;
	}
	unsigned w;
	unsigned h;
	gc_size(gc, &w, &h);
	if (info.format != ANDROID_BITMAP_FORMAT_RGBA_8888 || info.width < w || info.height < h) {
		return JNI_FALSE;
	}
	void* pixels = NULL;
	if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS || !pixels) {
		return JNI_FALSE;
	}
	gc_copy_frame(gc, pixels, info.stride);
	AndroidBitmap_unlockPixels(env, bitmap);
	return JNI_TRUE;
}

// Interleaved stereo samples at 48 kHz into out; returns the frames (pairs) written.
JNIEXPORT jint JNICALL JNI(readAudio)(JNIEnv* env, jobject thiz, jlong handle, jshortArray out) {
	(void) thiz;
	int16_t samples[AUDIO_FRAMES_MAX * 2];
	jsize room = (*env)->GetArrayLength(env, out) / 2;
	if (room > AUDIO_FRAMES_MAX) {
		room = AUDIO_FRAMES_MAX;
	}
	size_t frames = gc_read_audio(_core(handle), samples, (size_t) room);
	if (frames) {
		(*env)->SetShortArrayRegion(env, out, 0, (jsize) (frames * 2), samples);
	}
	return (jint) frames;
}

JNIEXPORT jbyteArray JNICALL JNI(saveState)(JNIEnv* env, jobject thiz, jlong handle) {
	(void) thiz;
	GameCore* gc = _core(handle);
	size_t size = gc_state_size(gc);
	void* buffer = malloc(size);
	if (!buffer) {
		return NULL;
	}
	jbyteArray state = NULL;
	if (gc_save_state(gc, buffer, size)) {
		state = (*env)->NewByteArray(env, (jsize) size);
		if (state) {
			(*env)->SetByteArrayRegion(env, state, 0, (jsize) size, buffer);
		}
	}
	free(buffer);
	return state;
}

JNIEXPORT jboolean JNICALL JNI(loadState)(JNIEnv* env, jobject thiz, jlong handle, jbyteArray state) {
	(void) thiz;
	jsize size = (*env)->GetArrayLength(env, state);
	jbyte* bytes = (*env)->GetByteArrayElements(env, state, NULL);
	if (!bytes) {
		return JNI_FALSE;
	}
	bool loaded = gc_load_state(_core(handle), bytes, (size_t) size);
	(*env)->ReleaseByteArrayElements(env, state, bytes, JNI_ABORT);
	return loaded ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL JNI(reset)(JNIEnv* env, jobject thiz, jlong handle) {
	(void) env;
	(void) thiz;
	gc_reset(_core(handle));
}

JNIEXPORT void JNICALL JNI(close)(JNIEnv* env, jobject thiz, jlong handle) {
	(void) env;
	(void) thiz;
	gc_close(_core(handle));
}
