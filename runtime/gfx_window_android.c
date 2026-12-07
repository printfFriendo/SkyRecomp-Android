// Android window system backend for Vulkan rendering (gfx_wsys.h)
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <android/native_window.h>
#include <vulkan/vulkan.h>
#include <vulkan/vulkan_android.h>

#include "gfx.h"
#include "gfx_wsys.h"
#include "host.h"
#include "vk.h"
#include "platform/platform.h"

static ANativeWindow *g_native_window = NULL;
static int g_surface_token = 0;
static int g_window_width = 1920;
static int g_window_height = 1080;
static PlatMutex g_window_lock = PLAT_MUTEX_INIT;

void gfx_window_set_native_window(ANativeWindow *win, int width, int height, int token) {
    ANativeWindow *to_release = NULL;
    int need_teardown = 0;
    int surface_changed = 0;
    int size_changed = 0;

    plat_mutex_lock(&g_window_lock);
    if (!win) {
        // Ignore a stale surfaceDestroyed from a superseded Activity/SurfaceHolder.
        if (token != 0 && g_surface_token != 0 && token != g_surface_token) {
            plat_mutex_unlock(&g_window_lock);
            return;
        }
        to_release = g_native_window;
        g_native_window = NULL;
        g_surface_token = 0;
        need_teardown = 1;
    } else if (g_native_window == win) {
        // surfaceChanged on the same ANativeWindow: release the extra ref acquired by ANativeWindow_fromSurface.
        to_release = win;
        if (token) g_surface_token = token;
        int nw = width > 0 ? width : 1920;
        int nh = height > 0 ? height : 1080;
        if (nw != g_window_width || nh != g_window_height) {
            g_window_width = nw;
            g_window_height = nh;
            size_changed = 1;
        }
    } else {
        to_release = g_native_window;
        g_native_window = win;
        g_surface_token = token;
        g_window_width = width > 0 ? width : 1920;
        g_window_height = height > 0 ? height : 1080;
        need_teardown = (to_release != NULL);
        surface_changed = 1;
    }
    plat_mutex_unlock(&g_window_lock);

    if (need_teardown) {
        gfx_window_invalidate_surface();
    }
    if (to_release) {
        ANativeWindow_release(to_release);
    }
    if (surface_changed) {
        gfx_window_mark_surface_dirty();
        gfx_window_mark_dirty();
    } else if (size_changed) {
        gfx_window_mark_dirty();
    }
}

int gfx_window_vk_extensions(const char **out, int max) {
    int n = 0;
    if (n < max) out[n++] = VK_KHR_SURFACE_EXTENSION_NAME;
    if (n < max) out[n++] = VK_KHR_ANDROID_SURFACE_EXTENSION_NAME;
    return n;
}

int wsys_open(void) {
    return 1;
}

static VkSurfaceKHR create_android_surface(VkInstance inst, int wait_ready) {
    ANativeWindow *win = NULL;
    int w = 0, h = 0;
    int retries = wait_ready ? 2000 : 1;
    for (int retry = 0; retry < retries; retry++) {
        plat_mutex_lock(&g_window_lock);
        if (g_native_window) {
            win = g_native_window;
            ANativeWindow_acquire(win);
            w = ANativeWindow_getWidth(win);
            h = ANativeWindow_getHeight(win);
            if (w <= 0 || h <= 0) {
                w = g_window_width;
                h = g_window_height;
            }
        }
        plat_mutex_unlock(&g_window_lock);
        if (win || !wait_ready) break;
        if (retry > 0 && retry % 200 == 0) {
            rt_log("wsys_surface: waiting for ANativeWindow... (%d s)", retry / 100);
        }
        usleep(10000); // 10ms
    }

    if (!win) {
        if (wait_ready) {
            rt_log("wsys_surface: ANativeWindow is NULL after waiting 20s");
        }
        return VK_NULL_HANDLE;
    }

    VkAndroidSurfaceCreateInfoKHR sci = {
        .sType = VK_STRUCTURE_TYPE_ANDROID_SURFACE_CREATE_INFO_KHR,
        .pNext = NULL,
        .flags = 0,
        .window = win,
    };

    VkSurfaceKHR surface = VK_NULL_HANDLE;
    VkResult res = vkCreateAndroidSurfaceKHR(inst, &sci, NULL, &surface);
    ANativeWindow_release(win);
    if (res != VK_SUCCESS) {
        rt_log("wsys_surface: vkCreateAndroidSurfaceKHR failed with error %d", (int)res);
        return VK_NULL_HANDLE;
    }

    rt_log("wsys_surface: Android Vulkan surface created successfully (%dx%d)", w, h);
    return surface;
}

VkSurfaceKHR wsys_surface(VkInstance inst) {
    return create_android_surface(inst, 1);
}

VkSurfaceKHR wsys_surface_nowait(VkInstance inst) {
    return create_android_surface(inst, 0);
}

void wsys_client_size(int *w, int *h) {
    plat_mutex_lock(&g_window_lock);
    if (g_native_window) {
        *w = ANativeWindow_getWidth(g_native_window);
        *h = ANativeWindow_getHeight(g_native_window);
        if (*w <= 0 || *h <= 0) {
            *w = g_window_width;
            *h = g_window_height;
        }
    } else {
        *w = g_window_width;
        *h = g_window_height;
    }
    plat_mutex_unlock(&g_window_lock);
}

int wsys_minimized(void) {
    plat_mutex_lock(&g_window_lock);
    int min = (g_native_window == NULL);
    plat_mutex_unlock(&g_window_lock);
    return min;
}

void wsys_resize(int w, int h) {
    plat_mutex_lock(&g_window_lock);
    g_window_width = w;
    g_window_height = h;
    plat_mutex_unlock(&g_window_lock);
    gfx_window_mark_dirty();
}

void wsys_probe_focus(int in) { (void)in; }
void wsys_probe_escape(void) {}
int wsys_probe_click(int where) { (void)where; return 0; }
int gfx_cfg_fullscreen(void) { return 1; }
void gfx_cfg_window_size(int *w, int *h) { wsys_client_size(w, h); }

int gfx_window_vk_presentable(VkInstance inst, VkPhysicalDevice pd, uint32_t family) {
    (void)inst; (void)pd; (void)family;
    return 1;
}

unsigned gfx_window_dpi(void) {
    return 160;
}

void gfx_window_apply_settings(void) {}
