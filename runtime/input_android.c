// Android input bridge (touch overlay + Android Gamepad API)
#include <stdint.h>
#include <string.h>
#include "host.h"
#include "input.h"
#include "input_wsys.h"
#include "platform/platform.h"

static PlatMutex g_input_lock = PLAT_MUTEX_INIT;
static uint64_t g_touch_buttons = 0;
static uint64_t g_touch_buttons_latched = 0;
static int32_t g_touch_lx = 0;
static int32_t g_touch_ly = 0;
static int32_t g_touch_rx = 0;
static int32_t g_touch_ry = 0;

void android_set_touch_input(uint64_t buttons, int32_t lx, int32_t ly, int32_t rx, int32_t ry) {
    plat_mutex_lock(&g_input_lock);
    static uint64_t last_buttons = 0;
    if (buttons != last_buttons) {
        last_buttons = buttons;
        if (buttons) {
            rt_log("input_android: touch buttons down: %#llx (lx=%d, ly=%d, rx=%d, ry=%d)\n",
                   (unsigned long long)buttons, lx, ly, rx, ry);
        }
    }
    g_touch_buttons = buttons;
    g_touch_buttons_latched |= buttons;
    g_touch_lx = lx;
    g_touch_ly = ly;
    g_touch_rx = rx;
    g_touch_ry = ry;
    plat_mutex_unlock(&g_input_lock);
}

void android_get_touch_input(uint64_t *buttons, int32_t *lx, int32_t *ly, int32_t *rx, int32_t *ry) {
    plat_mutex_lock(&g_input_lock);
    *buttons |= (g_touch_buttons | g_touch_buttons_latched);
    g_touch_buttons_latched = 0;
    if (g_touch_lx != 0 || g_touch_ly != 0) {
        *lx = g_touch_lx;
        *ly = g_touch_ly;
    }
    if (g_touch_rx != 0 || g_touch_ry != 0) {
        *rx = g_touch_rx;
        *ry = g_touch_ry;
    }
    plat_mutex_unlock(&g_input_lock);
}

void android_set_motion_input(double ax, double ay, double az, double gx, double gy, double gz) {
    double acc[3] = {ax, ay, az};
    double gyro[3] = {gx, gy, gz};
    motion_feed(motion_global(), acc, gyro, kern_now_ns());
}

// ikb_* stubs for Android (no physical desktop mouse/keyboard capture required)
int ikb_foreground(void) { return 1; }
int ikb_down(int key) { (void)key; return 0; }
int ikb_escape(void) { return 0; }
int ikb_captured(void) { return 0; }
void ikb_mouse_take(int32_t *dx, int32_t *dy) { *dx = 0; *dy = 0; }
void ikb_cursor_update(void) {}
void ikb_menu_closed(void) {}
