package com.nintendo.skyward;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.database.Cursor;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.input.InputManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.util.Log;
import android.view.Display;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity implements SurfaceHolder.Callback, SensorEventListener {

    private static final String TAG = "SkywardAndroid";
    private static final String PREFS_NAME = "skyward_prefs";
    private static final String KEY_RES_MODE = "res_mode";
    private static final String KEY_UI2D_FIX = "ui2d_fix";
    private static final String KEY_GYRO_ENABLED = "gyro_enabled";
    private static final String KEY_GYRO_SENS = "gyro_sens";
    private static final String KEY_OVERLAY_OPACITY = "overlay_opacity";
    private static final String KEY_CONTROL_SCALE = "control_scale";
    private static final String KEY_SHOW_L3_R3 = "show_l3_r3";
    private static final String KEY_PTBR_ENABLED = "ptbr_enabled";
    private static final String KEY_BIAS_X = "gyro_bias_x";
    private static final String KEY_BIAS_Y = "gyro_bias_y";
    private static final String KEY_BIAS_Z = "gyro_bias_z";
    private static final String KEY_BUNDLED_CACHE_VER = "bundled_cache_version";
    private static final int BUNDLED_CACHE_VERSION = 2;
    private static final int PIPELINE_KEY_HEADER_BYTES = 16;
    private static final int PIPELINE_KEY_REC_BYTES = 472;
    private static final int REQUEST_PICK_GAME_FOLDER = 1001;
    private static final int REQUEST_PICK_ROMFS = 1002;
    private static final int REQUEST_PICK_EXEFS = 1003;
    private static final float STANDARD_GRAVITY = 9.80665f;
    private static final int CALIBRATION_SAMPLES = 20;
    private static final AtomicInteger NEXT_SURFACE_TOKEN = new AtomicInteger(1);

    private String basePath;
    private String romfsPath;
    private String exefsPath;
    private String profilePath;
    private boolean gameLaunched = false;

    private SurfaceView surfaceView;
    private TouchOverlayView touchOverlayView;
    private QuickSettingsOverlay quickSettingsOverlay;
    private InputManager inputManager;
    private SensorManager sensorManager;
    private Sensor accelSensor;
    private Sensor gyroSensor;
    private SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Boolean lastOverlayHidden = null;
    private int currentSurfaceToken = 0;
    private long keyButtons = 0;
    private long hatButtons = 0;
    private int physLx = 0, physLy = 0, physRx = 0, physRy = 0;

    // Live user-tunable settings (persisted in SharedPreferences)
    private int resMode = 3; // 0=Auto, 1=720p FSR, 2=900p FSR, 3=1080p Nativo
    private boolean ui2dFix = true;
    private boolean gyroEnabled = true;
    private int gyroSensPct = 100;
    private int overlayOpacityPct = 85;
    private int controlScalePct = 100;
    private boolean showL3R3 = false;
    private boolean ptbrEnabled = false;

    // Sensor state & zero-bias calibration
    private boolean activityResumed = false;
    private boolean sensorsRegistered = false;
    private final float[] rawAcc = new float[] { 0f, 0f, STANDARD_GRAVITY };
    private final float[] rawGyro = new float[] { 0f, 0f, 0f };
    private final float[] gyroBias = new float[] { 0f, 0f, 0f };
    private boolean calibratingGyro = false;
    private int calibrationCount = 0;
    private final double[] calibrationAccum = new double[3];

    private final InputManager.InputDeviceListener inputDeviceListener = new InputManager.InputDeviceListener() {
        @Override
        public void onInputDeviceAdded(int deviceId) {
            updateTouchOverlayVisibility();
        }

        @Override
        public void onInputDeviceRemoved(int deviceId) {
            updateTouchOverlayVisibility();
        }

        @Override
        public void onInputDeviceChanged(int deviceId) {
            updateTouchOverlayVisibility();
        }
    };

    private static boolean isPhysicalController(InputDevice dev) {
        if (dev == null || dev.isVirtual() || !dev.isEnabled()) return false;
        int src = dev.getSources();
        boolean hasGamepad = (src & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD;
        boolean hasJoystick = (src & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
        if (!hasGamepad && !hasJoystick) return false;
        // Filter out internal vendor virtual/sensor nodes (e.g. POCO F5 uinput-goodix reports SOURCE_GAMEPAD)
        if (!dev.isExternal() && dev.getControllerNumber() <= 0) return false;
        if (hasJoystick && (dev.getMotionRange(MotionEvent.AXIS_X, InputDevice.SOURCE_JOYSTICK) != null
                || dev.getMotionRange(MotionEvent.AXIS_Y, InputDevice.SOURCE_JOYSTICK) != null)) {
            return true;
        }
        boolean[] keys = dev.hasKeys(
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B,
                KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y);
        for (boolean k : keys) {
            if (k) return true;
        }
        return false;
    }

    private void updateTouchOverlayVisibility() {
        if (inputManager == null || touchOverlayView == null) return;
        if (!gameLaunched) {
            touchOverlayView.setVisibility(View.GONE);
            return;
        }
        if (touchOverlayView.getVisibility() != View.VISIBLE) {
            touchOverlayView.setVisibility(View.VISIBLE);
        }
        String controllerName = null;
        for (int id : inputManager.getInputDeviceIds()) {
            InputDevice dev = InputDevice.getDevice(id);
            if (isPhysicalController(dev)) {
                controllerName = dev.getName();
                break;
            }
        }
        boolean hide = (controllerName != null);
        if (hide) {
            if (touchOverlayView.isOverlayVisible()) {
                touchOverlayView.setOverlayVisible(false);
                sendPhysicalInput();
            }
        } else {
            if (!touchOverlayView.isOverlayVisible()) {
                keyButtons = 0;
                hatButtons = 0;
                physLx = physLy = physRx = physRy = 0;
                sendPhysicalInput();
                touchOverlayView.resetInputState();
                touchOverlayView.setOverlayVisible(true);
            }
        }
        if (lastOverlayHidden == null || lastOverlayHidden != hide) {
            lastOverlayHidden = hide;
            Log.i(TAG, hide
                    ? "External controller connected (" + controllerName + ") -> hiding TouchOverlayView"
                    : "No external controller detected -> showing TouchOverlayView");
        }
    }

    private void sendPhysicalInput() {
        NativeBridge.nativeSendInput(keyButtons | hatButtons, physLx, physLy, physRx, physRy);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Keep screen on and configure translucent edge-to-edge window (including display cutout)
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            getWindow().setAttributes(lp);
        } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        getWindow().setFormat(android.graphics.PixelFormat.TRANSLUCENT);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        loadSavedSettings();

        FrameLayout layout = new FrameLayout(this);
        layout.setFitsSystemWindows(false);
        layout.setBackground(null);

        surfaceView = new SurfaceView(this);
        surfaceView.getHolder().setFormat(android.graphics.PixelFormat.RGBA_8888);
        surfaceView.getHolder().addCallback(this);
        surfaceView.setVisibility(View.GONE);
        layout.addView(surfaceView);

        touchOverlayView = new TouchOverlayView(this);
        touchOverlayView.setBackground(null);
        touchOverlayView.setVisibility(View.GONE);
        applyTouchOverlaySettings();
        layout.addView(touchOverlayView);

        quickSettingsOverlay = new QuickSettingsOverlay(this);
        quickSettingsOverlay.setState(
                resMode, ui2dFix, gyroEnabled, gyroSensPct,
                overlayOpacityPct, controlScalePct, showL3R3, ptbrEnabled);
        quickSettingsOverlay.setListener(settingsListener);
        layout.addView(quickSettingsOverlay);

        setContentView(layout);
        hideSystemUI();

        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        }

        inputManager = (InputManager) getSystemService(Context.INPUT_SERVICE);
        if (inputManager != null) {
            inputManager.registerInputDeviceListener(inputDeviceListener, mainHandler);
            updateTouchOverlayVisibility();
        }

        // Setup paths (prepared on launch screen before game starts)
        File externalDir = getExternalFilesDir(null);
        basePath = externalDir != null ? externalDir.getAbsolutePath() : getFilesDir().getAbsolutePath();
        romfsPath = basePath + "/romfs";
        exefsPath = basePath + "/exefs";
        profilePath = basePath + "/profile";

        new File(romfsPath).mkdirs();
        new File(exefsPath).mkdirs();
        new File(profilePath).mkdirs();

        File idxDst = new File(basePath, "romfs-index.bin");
        if (!idxDst.exists()) {
            try (InputStream in = getAssets().open("romfs-index.bin")) {
                copyStreamAtomic(in, idxDst);
            } catch (Exception ignored) {}
        }

        prepareBundledShaderCache(basePath);
        refreshGameFilesStatus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        hideSystemUI();
        updateTouchOverlayVisibility();
        updateGyroRegistration();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        unregisterSensors();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        activityResumed = false;
        unregisterSensors();
        mainHandler.removeCallbacksAndMessages(null);
        if (inputManager != null) {
            inputManager.unregisterInputDeviceListener(inputDeviceListener);
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
    }

    private void loadSavedSettings() {
        resMode = Math.max(0, Math.min(3, prefs.getInt(KEY_RES_MODE, 3)));
        ui2dFix = prefs.getBoolean(KEY_UI2D_FIX, true);
        gyroEnabled = prefs.getBoolean(KEY_GYRO_ENABLED, true);
        gyroSensPct = Math.max(50, Math.min(200, prefs.getInt(KEY_GYRO_SENS, 100)));
        overlayOpacityPct = Math.max(25, Math.min(100, prefs.getInt(KEY_OVERLAY_OPACITY, 85)));
        controlScalePct = Math.max(85, Math.min(115, prefs.getInt(KEY_CONTROL_SCALE, 100)));
        showL3R3 = prefs.getBoolean(KEY_SHOW_L3_R3, false);
        ptbrEnabled = prefs.getBoolean(KEY_PTBR_ENABLED, false);
        gyroBias[0] = prefs.getFloat(KEY_BIAS_X, 0f);
        gyroBias[1] = prefs.getFloat(KEY_BIAS_Y, 0f);
        gyroBias[2] = prefs.getFloat(KEY_BIAS_Z, 0f);
    }

    private void applyTouchOverlaySettings() {
        if (touchOverlayView == null) return;
        touchOverlayView.setOverlayOpacity(overlayOpacityPct / 100f);
        touchOverlayView.setControlScale(controlScalePct / 100f);
        touchOverlayView.setShowL3R3(showL3R3);
    }

    private final QuickSettingsOverlay.Listener settingsListener = new QuickSettingsOverlay.Listener() {
        @Override
        public void onResModeChanged(int newResMode) {
            resMode = newResMode;
            prefs.edit().putInt(KEY_RES_MODE, resMode).apply();
            if (gameLaunched) {
                NativeBridge.nativeApplySettings(resMode, ui2dFix, gyroEnabled);
            }
        }

        @Override
        public void onUi2dFixChanged(boolean enabled) {
            ui2dFix = enabled;
            prefs.edit().putBoolean(KEY_UI2D_FIX, ui2dFix).apply();
            if (gameLaunched) {
                NativeBridge.nativeApplySettings(resMode, ui2dFix, gyroEnabled);
            }
        }

        @Override
        public void onGyroEnabledChanged(boolean enabled) {
            gyroEnabled = enabled;
            prefs.edit().putBoolean(KEY_GYRO_ENABLED, gyroEnabled).apply();
            if (gameLaunched) {
                NativeBridge.nativeApplySettings(resMode, ui2dFix, gyroEnabled);
            }
            updateGyroRegistration();
        }

        @Override
        public void onGyroSensitivityChanged(int percent) {
            gyroSensPct = percent;
            prefs.edit().putInt(KEY_GYRO_SENS, gyroSensPct).apply();
        }

        @Override
        public void onGyroCalibrateRequested() {
            if (!gyroEnabled || gyroSensor == null) {
                quickSettingsOverlay.setCalibrationStatus("Sem sensor");
                return;
            }
            calibrationAccum[0] = 0.0;
            calibrationAccum[1] = 0.0;
            calibrationAccum[2] = 0.0;
            calibrationCount = 0;
            calibratingGyro = true;
            quickSettingsOverlay.setCalibrationStatus("Calibrando...");
        }

        @Override
        public void onOverlayOpacityChanged(int percent) {
            overlayOpacityPct = percent;
            prefs.edit().putInt(KEY_OVERLAY_OPACITY, overlayOpacityPct).apply();
            touchOverlayView.setOverlayOpacity(overlayOpacityPct / 100f);
        }

        @Override
        public void onControlScaleChanged(int percent) {
            controlScalePct = percent;
            prefs.edit().putInt(KEY_CONTROL_SCALE, controlScalePct).apply();
            touchOverlayView.setControlScale(controlScalePct / 100f);
        }

        @Override
        public void onShowL3R3Changed(boolean show) {
            showL3R3 = show;
            prefs.edit().putBoolean(KEY_SHOW_L3_R3, showL3R3).apply();
            touchOverlayView.setShowL3R3(showL3R3);
        }

        @Override
        public void onPtbrEnabledChanged(boolean enabled) {
            ptbrEnabled = enabled;
            prefs.edit().putBoolean(KEY_PTBR_ENABLED, ptbrEnabled).apply();
        }

        @Override
        public void onPickGameFolderRequested() {
            openFolderPicker(REQUEST_PICK_GAME_FOLDER);
        }

        @Override
        public void onPickRomfsRequested() {
            openFolderPicker(REQUEST_PICK_ROMFS);
        }

        @Override
        public void onPickExefsRequested() {
            openFolderPicker(REQUEST_PICK_EXEFS);
        }

        @Override
        public void onPlayRequested() {
            launchGame();
        }
    };

    private void launchGame() {
        if (gameLaunched) return;
        gameLaunched = true;
        if (ptbrEnabled) {
            File ptbrDir = new File(basePath, "mods/ptbr");
            if (ensurePtbrModExtracted(ptbrDir)) {
                NativeBridge.nativeSetRomfsMods(ptbrDir.getAbsolutePath());
            } else {
                NativeBridge.nativeSetRomfsMods("0");
            }
        } else {
            NativeBridge.nativeSetRomfsMods("0");
        }
        NativeBridge.nativeInit(romfsPath, exefsPath, profilePath);
        NativeBridge.nativeApplySettings(resMode, ui2dFix, gyroEnabled);
        applyTouchOverlaySettings();
        quickSettingsOverlay.setVisibility(View.GONE);
        surfaceView.setVisibility(View.VISIBLE);
        updateTouchOverlayVisibility();
        hideSystemUI();
    }

    private void openFolderPicker(int requestCode) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, requestCode);
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir o seletor de pastas.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (requestCode != REQUEST_PICK_GAME_FOLDER
                && requestCode != REQUEST_PICK_ROMFS
                && requestCode != REQUEST_PICK_EXEFS) {
            return;
        }
        Uri treeUri = data.getData();
        quickSettingsOverlay.setImporting(true, "Analisando pasta selecionada...");
        new Thread(() -> importFromTreeUri(treeUri, requestCode), "SafImportThread").start();
    }

    private void importFromTreeUri(Uri treeUri, int requestCode) {
        int[] copied = new int[] { 0 };
        String statusMsg;
        try {
            String rootDocId = DocumentsContract.getTreeDocumentId(treeUri);
            List<DocEntry> rootChildren = listDocumentChildren(treeUri, rootDocId);

            if (requestCode == REQUEST_PICK_GAME_FOLDER) {
                DocEntry romfsDir = findChildByName(rootChildren, "romfs", true);
                DocEntry exefsDir = findChildByName(rootChildren, "exefs", true);
                if (romfsDir != null || exefsDir != null) {
                    if (romfsDir != null) {
                        copyDocumentTree(treeUri, romfsDir.docId, new File(romfsPath), copied, "RomFS");
                    }
                    if (exefsDir != null) {
                        copyDocumentTree(treeUri, exefsDir.docId, new File(exefsPath), copied, "ExeFS");
                    }
                    statusMsg = "Importação concluída (" + copied[0] + " arquivos copiados).";
                } else if (findChildByName(rootChildren, "main", false) != null) {
                    copyDocumentTree(treeUri, rootDocId, new File(exefsPath), copied, "ExeFS");
                    statusMsg = "ExeFS importado (" + copied[0] + " arquivos).";
                } else if (findChildByName(rootChildren, "Stage", true) != null
                        || findChildByName(rootChildren, "romfs.bin", false) != null) {
                    copyDocumentTree(treeUri, rootDocId, new File(romfsPath), copied, "RomFS");
                    statusMsg = "RomFS importado (" + copied[0] + " arquivos).";
                } else {
                    statusMsg = "Pastas 'romfs' ou 'exefs' não encontradas nessa pasta.";
                }
            } else if (requestCode == REQUEST_PICK_ROMFS) {
                DocEntry sub = findChildByName(rootChildren, "romfs", true);
                String srcId = sub != null ? sub.docId : rootDocId;
                copyDocumentTree(treeUri, srcId, new File(romfsPath), copied, "RomFS");
                statusMsg = "RomFS importado (" + copied[0] + " arquivos).";
            } else {
                DocEntry sub = findChildByName(rootChildren, "exefs", true);
                String srcId = sub != null ? sub.docId : rootDocId;
                copyDocumentTree(treeUri, srcId, new File(exefsPath), copied, "ExeFS");
                statusMsg = "ExeFS importado (" + copied[0] + " arquivos).";
            }
        } catch (Exception e) {
            Log.e(TAG, "SAF import error", e);
            statusMsg = "Erro ao importar: " + e.getMessage();
        }

        final String finalMsg = statusMsg;
        mainHandler.post(() -> {
            quickSettingsOverlay.setImporting(false, finalMsg);
            refreshGameFilesStatus();
        });
    }

    private static final class DocEntry {
        final String docId;
        final String name;
        final boolean isDir;

        DocEntry(String docId, String name, boolean isDir) {
            this.docId = docId;
            this.name = name;
            this.isDir = isDir;
        }
    }

    private List<DocEntry> listDocumentChildren(Uri treeUri, String parentDocId) {
        List<DocEntry> list = new ArrayList<>();
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);
        String[] projection = {
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };
        try (Cursor c = getContentResolver().query(childrenUri, projection, null, null, null)) {
            if (c != null) {
                while (c.moveToNext()) {
                    String docId = c.getString(0);
                    String name = c.getString(1);
                    String mime = c.getString(2);
                    boolean isDir = DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);
                    if (docId != null && name != null) {
                        list.add(new DocEntry(docId, name, isDir));
                    }
                }
            }
        }
        return list;
    }

    private static DocEntry findChildByName(List<DocEntry> entries, String name, boolean wantDir) {
        for (DocEntry e : entries) {
            if (e.isDir == wantDir && e.name.equalsIgnoreCase(name)) {
                return e;
            }
        }
        return null;
    }

    private void copyDocumentTree(Uri treeUri, String docId, File dstDir, int[] copied, String label) throws IOException {
        if (!dstDir.exists() && !dstDir.mkdirs()) {
            throw new IOException("Cannot create dir " + dstDir);
        }
        for (DocEntry entry : listDocumentChildren(treeUri, docId)) {
            File target = new File(dstDir, entry.name);
            if (entry.isDir) {
                copyDocumentTree(treeUri, entry.docId, target, copied, label);
            } else {
                Uri fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, entry.docId);
                try (InputStream in = getContentResolver().openInputStream(fileUri)) {
                    if (in != null) {
                        copyStreamAtomic(in, target);
                        copied[0]++;
                        if (copied[0] == 1 || copied[0] % 25 == 0) {
                            final int n = copied[0];
                            final String fname = entry.name;
                            mainHandler.post(() -> quickSettingsOverlay.setImporting(
                                    true, "Copiando " + label + " (" + n + "): " + fname));
                        }
                    }
                }
            }
        }
    }

    private void refreshGameFilesStatus() {
        File exefsDir = new File(exefsPath);
        boolean hasMain = new File(exefsDir, "main").isFile();
        boolean hasNpdm = new File(exefsDir, "main.npdm").isFile();
        boolean hasSdk = new File(exefsDir, "sdk").isFile();
        boolean exefsOk = hasMain && hasNpdm && hasSdk;
        String exefsMsg = exefsOk ? "✓ Pronto (main, npdm, sdk)" : "✗ Faltando main/sdk";

        File romfsDir = new File(romfsPath);
        boolean hasRomfsBin = new File(romfsDir, "romfs.bin").isFile();
        int romfsCount = hasRomfsBin ? 1 : countFilesUpTo(romfsDir, 500);
        boolean romfsOk = hasRomfsBin || romfsCount > 0;
        String romfsMsg = hasRomfsBin
                ? "✓ Pronto (romfs.bin)"
                : (romfsCount >= 500 ? "✓ Pronto (500+ arquivos)" : (romfsCount > 0 ? "✓ Pronto (" + romfsCount + " arquivos)" : "✗ Vazio"));

        quickSettingsOverlay.setGameFilesStatus(romfsOk, romfsMsg, exefsOk, exefsMsg);
    }

    private static int countFilesUpTo(File dir, int limit) {
        if (dir == null || !dir.isDirectory()) return 0;
        File[] children = dir.listFiles();
        if (children == null) return 0;
        int total = 0;
        for (File f : children) {
            if (f.isFile()) {
                total++;
            } else if (f.isDirectory()) {
                total += countFilesUpTo(f, limit - total);
            }
            if (total >= limit) return limit;
        }
        return total;
    }

    private static final class PipelineKeyRecord {
        final byte[] bytes;
        final int hash;

        PipelineKeyRecord(byte[] src, int offset) {
            this.bytes = Arrays.copyOfRange(src, offset, offset + PIPELINE_KEY_REC_BYTES);
            this.hash = Arrays.hashCode(this.bytes);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof PipelineKeyRecord)) return false;
            return Arrays.equals(this.bytes, ((PipelineKeyRecord) obj).bytes);
        }
    }

    private void prepareBundledShaderCache(String basePath) {
        File cacheDir = new File(basePath, "shader-cache");
        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
            Log.e(TAG, "Failed to create shader-cache dir: " + cacheDir);
            return;
        }

        int installedVer = prefs.getInt(KEY_BUNDLED_CACHE_VER, 0);
        boolean upgrade = installedVer < BUNDLED_CACHE_VERSION;

        File packDst = new File(cacheDir, "shader-cache.pack");
        boolean packOk = true;
        if (upgrade || !packDst.exists() || packDst.length() < 1024L) {
            packOk = extractBundledAssetAtomic("shader-cache.pack", packDst);
        }

        File keysDst = new File(cacheDir, "pipeline-keys.bin");
        boolean keysOk = true;
        if (upgrade || !keysDst.exists() || keysDst.length() < PIPELINE_KEY_HEADER_BYTES) {
            keysOk = mergeBundledPipelineKeys("pipeline-keys.bin", keysDst);
        }

        if (upgrade && packOk && keysOk) {
            prefs.edit().putInt(KEY_BUNDLED_CACHE_VER, BUNDLED_CACHE_VERSION).apply();
        }
    }

    private static final String PTBR_MOD_VERSION = "ptbr-v4";

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) {
                deleteRecursive(c);
            }
        }
        f.delete();
    }

    private boolean ensurePtbrModExtracted(File dstDir) {
        File manifest = new File(dstDir, "manifest.tsv");
        File versionFile = new File(dstDir, ".ptbr_version");
        if (manifest.isFile() && manifest.length() > 100 && versionFile.isFile()) {
            try (FileInputStream fis = new FileInputStream(versionFile)) {
                String currentVer = new String(readAllBytesCompat(fis), java.nio.charset.StandardCharsets.UTF_8).trim();
                if (PTBR_MOD_VERSION.equals(currentVer)) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        try {
            deleteRecursive(dstDir);
            copyAssetFolderRecursive("ptbr-mod", dstDir);
            if (manifest.isFile()) {
                byte[] verBytes = PTBR_MOD_VERSION.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                writeBytesAtomic(versionFile, verBytes, 0, verBytes.length,
                        "Stamped PT-BR mod version " + PTBR_MOD_VERSION);
            }
            Log.i(TAG, "Extracted PT-BR RomFS mod to " + dstDir);
            return manifest.isFile();
        } catch (Exception e) {
            Log.e(TAG, "Failed extracting PT-BR RomFS mod", e);
            return false;
        }
    }

    private void copyAssetFolderRecursive(String assetPath, File dstDir) throws IOException {
        String[] children = getAssets().list(assetPath);
        if (children == null || children.length == 0) {
            try (InputStream in = getAssets().open(assetPath)) {
                File parent = dstDir.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                copyStreamAtomic(in, dstDir);
            }
            return;
        }
        if (!dstDir.exists() && !dstDir.mkdirs()) {
            throw new IOException("Cannot create dir " + dstDir);
        }
        for (String child : children) {
            copyAssetFolderRecursive(assetPath + "/" + child, new File(dstDir, child));
        }
    }

    private boolean extractBundledAssetAtomic(String assetName, File dst) {
        try (InputStream in = getAssets().open(assetName)) {
            copyStreamAtomic(in, dst);
            Log.i(TAG, "Extracted bundled " + assetName + " (" + dst.length() + " bytes)");
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Failed to extract bundled " + assetName, e);
            return false;
        }
    }

    private boolean mergeBundledPipelineKeys(String assetName, File dst) {
        byte[] bundled;
        try (InputStream in = getAssets().open(assetName)) {
            bundled = readAllBytesCompat(in);
        } catch (Exception e) {
            Log.e(TAG, "Failed to read bundled " + assetName, e);
            return false;
        }

        if (!isValidPipelineKeyHeader(bundled)) {
            Log.e(TAG, "Bundled " + assetName + " has invalid TOTKPKEY v4 header");
            return false;
        }
        int bundledCount = (bundled.length - PIPELINE_KEY_HEADER_BYTES) / PIPELINE_KEY_REC_BYTES;

        if (!dst.exists() || dst.length() < PIPELINE_KEY_HEADER_BYTES) {
            return writeBytesAtomic(dst, bundled, 0, bundled.length,
                    "Installed bundled pipeline-keys.bin (" + bundledCount + " keys)");
        }

        byte[] existing;
        try (FileInputStream fis = new FileInputStream(dst)) {
            existing = readAllBytesCompat(fis);
        } catch (Exception e) {
            Log.e(TAG, "Failed reading existing pipeline-keys.bin, replacing cleanly", e);
            return writeBytesAtomic(dst, bundled, 0, bundled.length,
                    "Replaced unreadable pipeline-keys.bin (" + bundledCount + " keys)");
        }

        if (!isValidPipelineKeyHeader(existing)) {
            Log.w(TAG, "Existing pipeline-keys.bin invalid header, replacing with bundled keys");
            return writeBytesAtomic(dst, bundled, 0, bundled.length,
                    "Replaced invalid pipeline-keys.bin (" + bundledCount + " keys)");
        }

        int existingCount = (existing.length - PIPELINE_KEY_HEADER_BYTES) / PIPELINE_KEY_REC_BYTES;
        Set<PipelineKeyRecord> seen = new HashSet<>(existingCount + bundledCount);
        for (int i = 0; i < existingCount; i++) {
            seen.add(new PipelineKeyRecord(existing, PIPELINE_KEY_HEADER_BYTES + i * PIPELINE_KEY_REC_BYTES));
        }

        List<byte[]> toAppend = new ArrayList<>();
        for (int i = 0; i < bundledCount; i++) {
            PipelineKeyRecord rec = new PipelineKeyRecord(
                    bundled, PIPELINE_KEY_HEADER_BYTES + i * PIPELINE_KEY_REC_BYTES);
            if (seen.add(rec)) {
                toAppend.add(rec.bytes);
            }
        }

        if (toAppend.isEmpty()) {
            Log.i(TAG, "Merged pipeline-keys.bin: 0 new keys added (" + existingCount + " already present)");
            return true;
        }

        File tmp = new File(dst.getParentFile(), dst.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp, false)) {
            out.write(existing, 0, PIPELINE_KEY_HEADER_BYTES + existingCount * PIPELINE_KEY_REC_BYTES);
            for (byte[] chunk : toAppend) {
                out.write(chunk);
            }
            out.flush();
        } catch (IOException e) {
            Log.e(TAG, "Failed writing merged pipeline-keys.bin", e);
            if (tmp.exists()) tmp.delete();
            return false;
        }

        if (!replaceFileAtomically(tmp, dst)) {
            return false;
        }
        Log.i(TAG, "Merged pipeline-keys.bin: +" + toAppend.size() + " bundled keys ("
                + existingCount + " -> " + (existingCount + toAppend.size()) + ")");
        return true;
    }

    private static boolean isValidPipelineKeyHeader(byte[] data) {
        if (data == null || data.length < PIPELINE_KEY_HEADER_BYTES) return false;
        byte[] magic = { 'T', 'O', 'T', 'K', 'P', 'K', 'E', 'Y' };
        for (int i = 0; i < magic.length; i++) {
            if (data[i] != magic[i]) return false;
        }
        int version = readLe32(data, 8);
        int recSize = readLe32(data, 12);
        return version == 4 && recSize == PIPELINE_KEY_REC_BYTES;
    }

    private static int readLe32(byte[] data, int off) {
        return (data[off] & 0xFF)
                | ((data[off + 1] & 0xFF) << 8)
                | ((data[off + 2] & 0xFF) << 16)
                | ((data[off + 3] & 0xFF) << 24);
    }

    private static byte[] readAllBytesCompat(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) {
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private static void copyStreamAtomic(InputStream in, File dst) throws IOException {
        File tmp = new File(dst.getParentFile(), dst.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp, false)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        } catch (IOException e) {
            if (tmp.exists()) tmp.delete();
            throw e;
        }
        if (!replaceFileAtomically(tmp, dst)) {
            throw new IOException("Failed to rename " + tmp + " -> " + dst);
        }
    }

    private boolean writeBytesAtomic(File dst, byte[] data, int off, int len, String logMsg) {
        File tmp = new File(dst.getParentFile(), dst.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp, false)) {
            out.write(data, off, len);
            out.flush();
        } catch (IOException e) {
            Log.e(TAG, "Failed writing " + dst, e);
            if (tmp.exists()) tmp.delete();
            return false;
        }
        if (!replaceFileAtomically(tmp, dst)) {
            return false;
        }
        Log.i(TAG, logMsg);
        return true;
    }

    private static boolean replaceFileAtomically(File tmp, File dst) {
        if (dst.exists() && !dst.delete()) {
            Log.e(TAG, "Could not replace destination file: " + dst);
            tmp.delete();
            return false;
        }
        if (!tmp.renameTo(dst)) {
            Log.e(TAG, "Failed rename " + tmp + " -> " + dst);
            tmp.delete();
            return false;
        }
        return true;
    }

    private void updateGyroRegistration() {
        if (activityResumed && gyroEnabled && sensorManager != null) {
            if (!sensorsRegistered) {
                if (accelSensor != null) {
                    sensorManager.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME);
                }
                if (gyroSensor != null) {
                    sensorManager.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME);
                }
                sensorsRegistered = true;
            }
        } else {
            unregisterSensors();
        }
    }

    private void unregisterSensors() {
        calibratingGyro = false;
        if (sensorsRegistered && sensorManager != null) {
            sensorManager.unregisterListener(this);
            sensorsRegistered = false;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!gyroEnabled) return;
        int type = event.sensor.getType();
        if (type == Sensor.TYPE_ACCELEROMETER) {
            rawAcc[0] = event.values[0];
            rawAcc[1] = event.values[1];
            rawAcc[2] = event.values[2];
            if (gyroSensor == null) {
                pushMotionSample();
            }
        } else if (type == Sensor.TYPE_GYROSCOPE) {
            if (calibratingGyro) {
                calibrationAccum[0] += event.values[0];
                calibrationAccum[1] += event.values[1];
                calibrationAccum[2] += event.values[2];
                calibrationCount++;
                if (calibrationCount >= CALIBRATION_SAMPLES) {
                    gyroBias[0] = (float) (calibrationAccum[0] / calibrationCount);
                    gyroBias[1] = (float) (calibrationAccum[1] / calibrationCount);
                    gyroBias[2] = (float) (calibrationAccum[2] / calibrationCount);
                    calibratingGyro = false;
                    prefs.edit()
                            .putFloat(KEY_BIAS_X, gyroBias[0])
                            .putFloat(KEY_BIAS_Y, gyroBias[1])
                            .putFloat(KEY_BIAS_Z, gyroBias[2])
                            .apply();
                    Log.i(TAG, String.format(java.util.Locale.US,
                            "Gyro zero-bias calibrated (%d samples): bias=(%.5f, %.5f, %.5f)",
                            calibrationCount, gyroBias[0], gyroBias[1], gyroBias[2]));
                    if (quickSettingsOverlay != null) {
                        quickSettingsOverlay.setCalibrationStatus("Calibrado!");
                        mainHandler.postDelayed(() -> {
                            if (quickSettingsOverlay != null) {
                                quickSettingsOverlay.setCalibrationStatus("Calibrar Zero");
                            }
                        }, 1500);
                    }
                }
            }
            rawGyro[0] = event.values[0] - gyroBias[0];
            rawGyro[1] = event.values[1] - gyroBias[1];
            rawGyro[2] = event.values[2] - gyroBias[2];
            pushMotionSample();
        }
    }

    private int getDisplayRotation() {
        try {
            Display disp;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                disp = getDisplay();
            } else {
                WindowManager wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
                disp = wm != null ? wm.getDefaultDisplay() : null;
            }
            if (disp != null) {
                return disp.getRotation();
            }
        } catch (Exception ignored) {}
        return Surface.ROTATION_90;
    }

    private void pushMotionSample() {
        float sens = gyroSensPct / 100f;
        float axDev = -rawAcc[0] / STANDARD_GRAVITY;
        float ayDev = -rawAcc[1] / STANDARD_GRAVITY;
        float azDev = -rawAcc[2] / STANDARD_GRAVITY;
        float gxDev = rawGyro[0] * sens;
        float gyDev = rawGyro[1] * sens;
        float gzDev = rawGyro[2] * sens;

        double swAx, swAy, swAz;
        double swGx, swGy, swGz;
        switch (getDisplayRotation()) {
            case Surface.ROTATION_0:
                swAx = axDev; swAy = ayDev; swAz = azDev;
                swGx = gxDev; swGy = gyDev; swGz = gzDev;
                break;
            case Surface.ROTATION_180:
                swAx = -axDev; swAy = -ayDev; swAz = azDev;
                swGx = -gxDev; swGy = -gyDev; swGz = gzDev;
                break;
            case Surface.ROTATION_270:
                swAx = ayDev; swAy = -axDev; swAz = azDev;
                swGx = gyDev; swGy = -gxDev; swGz = gzDev;
                break;
            case Surface.ROTATION_90:
            default:
                swAx = -ayDev; swAy = axDev; swAz = azDev;
                swGx = -gyDev; swGy = gxDev; swGz = gzDev;
                break;
        }
        NativeBridge.nativeSendMotion(swAx, swAy, swAz, swGx, swGy, swGz);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUI();
            updateTouchOverlayVisibility();
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        hideSystemUI();
        updateTouchOverlayVisibility();
    }

    private void hideSystemUI() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                View decor = getWindow().peekDecorView();
                if (decor != null) {
                    WindowInsetsController controller = decor.getWindowInsetsController();
                    if (controller != null) {
                        controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                        controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    }
                }
            } else {
                View decor = getWindow().peekDecorView();
                if (decor != null) {
                    decor.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                    );
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        currentSurfaceToken = NEXT_SURFACE_TOKEN.getAndIncrement();
        NativeBridge.nativeSetSurface(holder.getSurface(), currentSurfaceToken);
        NativeBridge.nativeStartGame();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (currentSurfaceToken == 0) {
            currentSurfaceToken = NEXT_SURFACE_TOKEN.getAndIncrement();
        }
        NativeBridge.nativeSetSurface(holder.getSurface(), currentSurfaceToken);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        // Always notify native: surface can be destroyed (e.g. app switch) without
        // the Activity finishing. Tear down swapchain & surface synchronously before
        // Android destroys the BufferQueue.
        int token = currentSurfaceToken;
        currentSurfaceToken = 0;
        NativeBridge.nativeSurfaceDestroyed(token);
    }

    // Hardware Controller & Keyboard Support (Bluetooth, USB, ADB)

    // Physical gamepad analogue sticks & D-Pad hat come via GenericMotionEvent (AXIS_X/Y/Z/RZ/HAT_X/HAT_Y).
    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) != 0
                && event.getAction() == MotionEvent.ACTION_MOVE) {
            physLx = (int) (event.getAxisValue(MotionEvent.AXIS_X) * 32767f);
            physLy = (int) (-event.getAxisValue(MotionEvent.AXIS_Y) * 32767f);
            physRx = (int) (event.getAxisValue(MotionEvent.AXIS_Z) * 32767f);
            physRy = (int) (-event.getAxisValue(MotionEvent.AXIS_RZ) * 32767f);
            float hx = event.getAxisValue(MotionEvent.AXIS_HAT_X);
            float hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
            hatButtons = (hx < -0.5f ? TouchOverlayView.BTN_DLEFT : 0)
                       | (hx > 0.5f ? TouchOverlayView.BTN_DRIGHT : 0)
                       | (hy < -0.5f ? TouchOverlayView.BTN_DUP : 0)
                       | (hy > 0.5f ? TouchOverlayView.BTN_DDOWN : 0);
            sendPhysicalInput();
            return true;
        }
        return super.onGenericMotionEvent(event);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        long btn = mapKeyCode(keyCode);
        if (btn != 0) {
            if ((keyButtons & btn) == 0) {
                keyButtons |= btn;
                sendPhysicalInput();
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        long btn = mapKeyCode(keyCode);
        if (btn != 0) {
            keyButtons &= ~btn;
            sendPhysicalInput();
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    private long mapKeyCode(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                return TouchOverlayView.BTN_DUP;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return TouchOverlayView.BTN_DDOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return TouchOverlayView.BTN_DLEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return TouchOverlayView.BTN_DRIGHT;
            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_A:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
                return TouchOverlayView.BTN_A;
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_B:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
                return TouchOverlayView.BTN_B;
            case KeyEvent.KEYCODE_BUTTON_X:
            case KeyEvent.KEYCODE_X:
                return TouchOverlayView.BTN_X;
            case KeyEvent.KEYCODE_BUTTON_Y:
            case KeyEvent.KEYCODE_Y:
                return TouchOverlayView.BTN_Y;
            case KeyEvent.KEYCODE_BUTTON_L1:
            case KeyEvent.KEYCODE_L:
                return TouchOverlayView.BTN_L;
            case KeyEvent.KEYCODE_BUTTON_R1:
            case KeyEvent.KEYCODE_R:
                return TouchOverlayView.BTN_R;
            case KeyEvent.KEYCODE_BUTTON_L2:
            case KeyEvent.KEYCODE_Q:
                return TouchOverlayView.BTN_ZL;
            case KeyEvent.KEYCODE_BUTTON_R2:
            case KeyEvent.KEYCODE_E:
                return TouchOverlayView.BTN_ZR;
            case KeyEvent.KEYCODE_BUTTON_THUMBL:
                return TouchOverlayView.BTN_STICKL;
            case KeyEvent.KEYCODE_BUTTON_THUMBR:
                return TouchOverlayView.BTN_STICKR;
            case KeyEvent.KEYCODE_BUTTON_START:
            case KeyEvent.KEYCODE_SPACE:
            case KeyEvent.KEYCODE_P:
                return TouchOverlayView.BTN_PLUS;
            case KeyEvent.KEYCODE_BUTTON_SELECT:
            case KeyEvent.KEYCODE_M:
                return TouchOverlayView.BTN_MINUS;
            default:
                return 0;
        }
    }
}
