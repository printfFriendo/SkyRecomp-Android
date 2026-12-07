// Android JNI Entry and lifecycle bridge for Skyward Sword HD
#include <unistd.h>
#include <jni.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <android/log.h>

#include "cfg.h"
#include "host.h"
#include "platform/platform.h"

#define LOG_TAG "SkywardAndroid"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

extern void gfx_window_set_native_window(ANativeWindow *win, int width, int height, int token);
extern void android_set_touch_input(uint64_t buttons, int32_t lx, int32_t ly, int32_t rx, int32_t ry);
extern void android_set_motion_input(double ax, double ay, double az, double gx, double gy, double gz);
extern void rt_set_config(const RtConfig *c);

static char g_romfs_path[1024];
static char g_exefs_path[1024];
static char g_profile_path[1024];
static pthread_t g_game_thread;
static volatile int g_game_running = 0;

static void *game_thread_entry(void *arg) {
    (void)arg;
    LOGI("game_thread_entry: starting Zelda: Skyward Sword HD native execution");

    extern void crash_handler(const PlatCrash *x);
    plat_crash_hook(crash_handler);

    // Initialize guest memory mapping (must be first)
    mem_init();
    rt_parse_trace();
    prof_start();

    // Setup engine configuration
    RtConfig my_cfg = {
        .exefs = g_exefs_path[0] ? g_exefs_path : NULL,
        .romfs = g_romfs_path[0] ? g_romfs_path : NULL,
        .profile = g_profile_path[0] ? g_profile_path : NULL,
        .gpu = "vulkan",
        .boot = 0
    };
    rt_set_config(&my_cfg);

    LOGI("game_thread_entry: calling rt_boot()...");
    rt_boot();
    LOGI("game_thread_entry: rt_boot finished");

    g_game_running = 0;
    return NULL;
}

JNIEXPORT void JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeInit(JNIEnv *env, jclass clazz,
                                                  jstring romfs, jstring exefs, jstring profile) {
    (void)clazz;
    if (romfs) {
        const char *r = (*env)->GetStringUTFChars(env, romfs, NULL);
        strncpy(g_romfs_path, r, sizeof(g_romfs_path) - 1);
        (*env)->ReleaseStringUTFChars(env, romfs, r);

        char base_dir[1024];
        snprintf(base_dir, sizeof(base_dir), "%s", g_romfs_path);
        char *slash = strrchr(base_dir, '/');
        if (slash && strcmp(slash, "/romfs") == 0) *slash = '\0';

        char idx_path[1024];
        snprintf(idx_path, sizeof(idx_path), "%s/romfs-index.bin", base_dir);
        FILE *f = fopen(idx_path, "rb");
        if (f) {
            fclose(f);
        } else {
            snprintf(idx_path, sizeof(idx_path), "%s/romfs-index.bin", g_romfs_path);
        }
        setenv("TOTK_ROMFS_INDEX", idx_path, 1);
        cfg_set("TOTK_ROMFS_INDEX", idx_path);
        LOGI("nativeInit: set TOTK_ROMFS_INDEX=%s", idx_path);

        char cache_path[1024];
        snprintf(cache_path, sizeof(cache_path), "%s/shader-cache", base_dir);
        mkdir(cache_path, 0777);
        char in_path[1024];
        snprintf(in_path, sizeof(in_path), "%s/in", cache_path);
        mkdir(in_path, 0777);
        setenv("TOTK_SHADER_CACHE", cache_path, 1);
        cfg_set("TOTK_SHADER_CACHE", cache_path);
        LOGI("nativeInit: set TOTK_SHADER_CACHE=%s", cache_path);

        char pipe_cache[1024];
        snprintf(pipe_cache, sizeof(pipe_cache), "%s/pipeline-cache.bin", cache_path);
        setenv("TOTK_PIPELINE_CACHE", pipe_cache, 1);
        cfg_set("TOTK_PIPELINE_CACHE", pipe_cache);
        LOGI("nativeInit: set TOTK_PIPELINE_CACHE=%s", pipe_cache);

        char log_path[1024];
        snprintf(log_path, sizeof(log_path), "%s", base_dir);
        setenv("TOTK_LOG_DIR", log_path, 1);
        cfg_set("TOTK_LOG_DIR", log_path);
        LOGI("nativeInit: set TOTK_LOG_DIR=%s", log_path);

        // Android execution knobs
        setenv("TOTK_OPERATION_MODE", "docked", 1);
        cfg_set("TOTK_OPERATION_MODE", "docked");
        setenv("TOTK_OUTPUT_RES", "native", 1);
        cfg_set("TOTK_OUTPUT_RES", "native");
        setenv("TOTK_VK_RECORDER", "0", 1);
        cfg_set("TOTK_VK_RECORDER", "0");
        setenv("TOTK_PIPE_SKIP", "none", 1);
        cfg_set("TOTK_PIPE_SKIP", "none");
        setenv("TOTK_ASTC", "native", 1);
        cfg_set("TOTK_ASTC", "native");
        setenv("TOTK_FPS_LIMIT", "60", 1);
        cfg_set("TOTK_FPS_LIMIT", "60");
        setenv("TOTK_SPLIT_DRAWS", "0", 1);
        cfg_set("TOTK_SPLIT_DRAWS", "0");
        setenv("OOT_SUBMIT_SYNC", "0", 0);
        setenv("TOTK_XLATE_ID", "d9fbd4d76801edff88afdc460bbac85855414055969f5606bac761039308f857", 1);
        cfg_set("TOTK_XLATE_ID", "d9fbd4d76801edff88afdc460bbac85855414055969f5606bac761039308f857");

        char snap_flag[1024];
        snprintf(snap_flag, sizeof(snap_flag), "%s/disable_snap", base_dir);
        if (access(snap_flag, F_OK) == 0) {
            setenv("TOTK_UBO_SNAPSHOT", "0", 1);
            cfg_set("TOTK_UBO_SNAPSHOT", "0");
            LOGI("nativeInit: disable_snap file detected -> set TOTK_UBO_SNAPSHOT=0");
        } else {
            setenv("TOTK_UBO_SNAPSHOT", "1", 1);
            cfg_set("TOTK_UBO_SNAPSHOT", "1");
            LOGI("nativeInit: default -> set TOTK_UBO_SNAPSHOT=1");
        }
        LOGI("nativeInit: configured Android execution knobs (OPERATION_MODE=docked, OUTPUT_RES=native, VK_RECORDER=0, PIPE_SKIP=none, ASTC=native)");
    }
    if (exefs) {
        const char *e = (*env)->GetStringUTFChars(env, exefs, NULL);
        strncpy(g_exefs_path, e, sizeof(g_exefs_path) - 1);
        (*env)->ReleaseStringUTFChars(env, exefs, e);
    }
    if (profile) {
        const char *p = (*env)->GetStringUTFChars(env, profile, NULL);
        strncpy(g_profile_path, p, sizeof(g_profile_path) - 1);
        (*env)->ReleaseStringUTFChars(env, profile, p);
    }
    LOGI("nativeInit: paths set - RomFS: %s, ExeFS: %s", g_romfs_path, g_exefs_path);
}

JNIEXPORT void JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeSetSurface(JNIEnv *env, jclass clazz, jobject surface, jint surfaceToken) {
    (void)clazz;
    if (!surface) {
        LOGE("nativeSetSurface: surface is null");
        return;
    }
    ANativeWindow *win = ANativeWindow_fromSurface(env, surface);
    int width = ANativeWindow_getWidth(win);
    int height = ANativeWindow_getHeight(win);
    LOGI("nativeSetSurface: ANativeWindow created (%dx%d, token=%d)", width, height, (int)surfaceToken);
    gfx_window_set_native_window(win, width, height, (int)surfaceToken);
}

JNIEXPORT void JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeSurfaceDestroyed(JNIEnv *env, jclass clazz, jint surfaceToken) {
    (void)env, (void)clazz;
    LOGI("nativeSurfaceDestroyed: tearing down Vulkan surface and releasing ANativeWindow (token=%d)", (int)surfaceToken);
    gfx_window_set_native_window(NULL, 0, 0, (int)surfaceToken);
}

JNIEXPORT void JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeSendInput(JNIEnv *env, jclass clazz,
                                                      jlong buttons, jint lx, jint ly, jint rx, jint ry) {
    (void)env, (void)clazz;
    android_set_touch_input((uint64_t)buttons, (int32_t)lx, (int32_t)ly, (int32_t)rx, (int32_t)ry);
}

JNIEXPORT void JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeSendMotion(JNIEnv *env, jclass clazz,
                                                       jdouble ax, jdouble ay, jdouble az,
                                                       jdouble gx, jdouble gy, jdouble gz) {
    (void)env, (void)clazz;
    android_set_motion_input((double)ax, (double)ay, (double)az, (double)gx, (double)gy, (double)gz);
}

JNIEXPORT void JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeApplySettings(JNIEnv *env, jclass clazz,
                                                           jint resMode, jboolean ui2dFix, jboolean gyroEnabled) {
    (void)env, (void)clazz;
    cfg_set("TOTK_MOTION", gyroEnabled ? "1" : "0");
    res_apply_android_settings((int)resMode, ui2dFix ? 1 : 0);
}

JNIEXPORT void JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeSetRomfsMods(JNIEnv *env, jclass clazz, jstring modsDir) {
    (void)clazz;
    if (!modsDir) {
        setenv("TOTK_ROMFS_MODS", "0", 1);
        cfg_set("TOTK_ROMFS_MODS", "0");
        LOGI("nativeSetRomfsMods: disabled (0)");
        return;
    }
    const char *m = (*env)->GetStringUTFChars(env, modsDir, NULL);
    const char *val = (m && m[0]) ? m : "0";
    setenv("TOTK_ROMFS_MODS", val, 1);
    cfg_set("TOTK_ROMFS_MODS", val);
    LOGI("nativeSetRomfsMods: set TOTK_ROMFS_MODS=%s", val);
    if (m) (*env)->ReleaseStringUTFChars(env, modsDir, m);
}

JNIEXPORT jboolean JNICALL
Java_com_nintendo_skyward_NativeBridge_nativeStartGame(JNIEnv *env, jclass clazz) {
    (void)env, (void)clazz;
    if (g_game_running) {
        LOGI("nativeStartGame: game already running");
        return JNI_TRUE;
    }
    g_game_running = 1;
    if (pthread_create(&g_game_thread, NULL, game_thread_entry, NULL) != 0) {
        LOGE("nativeStartGame: failed to create game thread");
        g_game_running = 0;
        return JNI_FALSE;
    }
    return JNI_TRUE;
}
