package com.nintendo.skyward;

import android.view.Surface;

public class NativeBridge {
    static {
        System.loadLibrary("game");
    }

    public static native void nativeInit(String romfsPath, String exefsPath, String profilePath);
    public static native void nativeSetSurface(Surface surface, int surfaceToken);
    public static native void nativeSurfaceDestroyed(int surfaceToken);
    public static native void nativeSendInput(long buttons, int lx, int ly, int rx, int ry);
    public static native void nativeSendMotion(double ax, double ay, double az, double gx, double gy, double gz);
    public static native void nativeApplySettings(int resMode, boolean ui2dFix, boolean gyroEnabled);
    public static native void nativeSetRomfsMods(String modsDir);
    public static native boolean nativeStartGame();
}
