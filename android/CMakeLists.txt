cmake_minimum_required(VERSION 3.22.1)
project(skyward_hd LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 20)

# Paths
set(PROJ_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/..")
set(RUNTIME_DIR "${PROJ_ROOT}/runtime")
set(GEN_DIR "${PROJ_ROOT}/build/generated")

# Compiler flags for AArch64 Android target
add_compile_options(
    -O3
    -fno-stack-protector
    -U_FORTIFY_SOURCE
    -D_FORTIFY_SOURCE=0
    -mtune=cortex-a78
    -fno-strict-aliasing
    -funroll-loops
    -fomit-frame-pointer
    -Wall
    -Wno-unused-function
    -Wno-unused-variable
    -Wno-missing-braces
    -Wno-pointer-to-int-cast
    -Wno-int-to-pointer-cast
    -Wno-incompatible-pointer-types
    -D_GNU_SOURCE
    -D__ANDROID__
)

# Include directories
include_directories(
    ${RUNTIME_DIR}/third_party
    ${RUNTIME_DIR}
    ${RUNTIME_DIR}/platform
    ${GEN_DIR}
)

# Collect all generated C chunks
file(GLOB GEN_MAIN_SRCS "${GEN_DIR}/main/*.c")
file(GLOB GEN_SDK_SRCS "${GEN_DIR}/sdk/*.c")
file(GLOB GEN_SUBSDK0_SRCS "${GEN_DIR}/subsdk0/*.c")
file(GLOB GEN_SUBSDK1_SRCS "${GEN_DIR}/subsdk1/*.c")

# Runtime source files
set(RUNTIME_SRCS
    ${GEN_DIR}/modules.c
    ${RUNTIME_DIR}/main.c
    ${RUNTIME_DIR}/boot.c
    ${RUNTIME_DIR}/kernel.c
    ${RUNTIME_DIR}/svc.c
    ${RUNTIME_DIR}/ipc.c
    ${RUNTIME_DIR}/memory.c
    ${RUNTIME_DIR}/loader.c
    ${RUNTIME_DIR}/cfg.c
    ${RUNTIME_DIR}/dispatch.c
    ${RUNTIME_DIR}/fs_host.c
    ${RUNTIME_DIR}/romfs.c
    ${RUNTIME_DIR}/sha256.c
    ${RUNTIME_DIR}/resolution.c
    ${RUNTIME_DIR}/patches.c
    ${RUNTIME_DIR}/perf.c
    ${RUNTIME_DIR}/perfmon.c
    ${RUNTIME_DIR}/swkbd.c
    ${RUNTIME_DIR}/sysinfo.c
    ${RUNTIME_DIR}/ui_text.c
    ${RUNTIME_DIR}/flight.c
    ${RUNTIME_DIR}/frame_rate.c
    ${RUNTIME_DIR}/hostfn.c
    
    # Platform
    ${RUNTIME_DIR}/platform/common.c
    ${RUNTIME_DIR}/platform/linux.c
    ${RUNTIME_DIR}/platform/sdl_android.c
    ${RUNTIME_DIR}/platform/vk_android_loader.c
    ${RUNTIME_DIR}/gfx_window_android.c
    ${RUNTIME_DIR}/input_android.c
    ${RUNTIME_DIR}/android_main.c
    
    # Graphics (NVN to Vulkan)
    ${RUNTIME_DIR}/gfx_null.c
    ${RUNTIME_DIR}/gfx_present.c
    ${RUNTIME_DIR}/gfx_shader.c
    ${RUNTIME_DIR}/nvn_api_cmd.c
    ${RUNTIME_DIR}/nvn_api_core.c
    ${RUNTIME_DIR}/nvn_api_nvn2.c
    ${RUNTIME_DIR}/nvn_api_obj.c
    ${RUNTIME_DIR}/nvn_ext.c
    ${RUNTIME_DIR}/nvn_mode_trace.c
    ${RUNTIME_DIR}/nvn_procs.c
    ${RUNTIME_DIR}/nvn_tex.c
    ${RUNTIME_DIR}/tex_astc.c
    ${RUNTIME_DIR}/tex_astc_mt.c
    ${RUNTIME_DIR}/tex_deswizzle.c
    ${RUNTIME_DIR}/vk_astc.c
    ${RUNTIME_DIR}/vk_backend.c
    ${RUNTIME_DIR}/vk_caps.c
    ${RUNTIME_DIR}/vk_clear.c
    ${RUNTIME_DIR}/vk_color.c
    ${RUNTIME_DIR}/vk_crumbs.c
    ${RUNTIME_DIR}/vk_device.c
    ${RUNTIME_DIR}/vk_dump.c
    ${RUNTIME_DIR}/vk_exec.c
    ${RUNTIME_DIR}/vk_exec_draw.c
    ${RUNTIME_DIR}/vk_exec_xfer.c
    ${RUNTIME_DIR}/vk_formats.c
    ${RUNTIME_DIR}/vk_fsr.c
    ${RUNTIME_DIR}/vk_headroom.c
    ${RUNTIME_DIR}/vk_memory.c
    ${RUNTIME_DIR}/vk_pipeline.c
    ${RUNTIME_DIR}/vk_rec.c
    ${RUNTIME_DIR}/vk_sync.c
    ${RUNTIME_DIR}/vk_texture.c
    ${RUNTIME_DIR}/vk_usnap.c
    ${RUNTIME_DIR}/vk_vma.cpp
    ${RUNTIME_DIR}/nvn2_stub.c
    ${RUNTIME_DIR}/rdoc.c
    
    # Audio
    ${RUNTIME_DIR}/audren.c
    ${RUNTIME_DIR}/audio_effects.c
    ${RUNTIME_DIR}/audio_mixer.c
    ${RUNTIME_DIR}/audio_reverb.c
    
    # Input
    ${RUNTIME_DIR}/input.c
    ${RUNTIME_DIR}/input_map.c
    ${RUNTIME_DIR}/motion_fusion.c
    
    # Overrides (HLE)
    ${RUNTIME_DIR}/ov_gfx.c
    ${RUNTIME_DIR}/ov_input.c
    ${RUNTIME_DIR}/ov_system.c
)

# Main Native Shared Library
add_library(game SHARED
    ${RUNTIME_SRCS}
    ${GEN_MAIN_SRCS}
    ${GEN_SDK_SRCS}
    ${GEN_SUBSDK0_SRCS}
    ${GEN_SUBSDK1_SRCS}
)

# Android System Libraries
find_library(log-lib log)
find_library(android-lib android)
find_library(vulkan-lib vulkan)
find_library(aaudio-lib aaudio)

target_link_libraries(game
    ${log-lib}
    ${android-lib}
    ${vulkan-lib}
    ${aaudio-lib}
    m
    z
)
