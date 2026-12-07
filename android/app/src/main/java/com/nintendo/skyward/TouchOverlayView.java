package com.nintendo.skyward;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Nintendo Switch x The Legend of Zelda: Skyward Sword HD touch overlay.
 * - Joy-Con ergonomic layout (Left Stick high, D-Pad lower-right; ABXY high, Right Sword Stick lower-left)
 * - Hylian Gold / Master Sword Sapphire / Slate translucent vector chrome (zero per-frame allocations)
 */
public class TouchOverlayView extends View {

    // Switch HidNpadButton bits
    public static final long BTN_A      = 1L << 0;
    public static final long BTN_B      = 1L << 1;
    public static final long BTN_X      = 1L << 2;
    public static final long BTN_Y      = 1L << 3;
    public static final long BTN_STICKL = 1L << 4;
    public static final long BTN_STICKR = 1L << 5;
    public static final long BTN_L      = 1L << 6;
    public static final long BTN_R      = 1L << 7;
    public static final long BTN_ZL     = 1L << 8;
    public static final long BTN_ZR     = 1L << 9;
    public static final long BTN_PLUS   = 1L << 10;
    public static final long BTN_MINUS  = 1L << 11;
    public static final long BTN_DLEFT  = 1L << 12;
    public static final long BTN_DUP    = 1L << 13;
    public static final long BTN_DRIGHT = 1L << 14;
    public static final long BTN_DDOWN  = 1L << 15;

    private enum Shape { CIRCLE, PILL_BUMPER, PILL_TRIGGER, SYSTEM_MINUS, SYSTEM_PLUS, DPAD_DIR }

    // Skyward Sword HD x Nintendo Switch translucent palette
    private static final int COL_CAP_FILL       = Color.argb(138, 16, 22, 40);
    private static final int COL_CAP_INNER      = Color.argb(110, 26, 35, 64);
    private static final int COL_PRESSED_FILL   = Color.argb(215, 232, 188, 68);
    private static final int COL_GOLD_RIM       = Color.argb(200, 224, 184, 82);
    private static final int COL_GOLD_SUBTLE    = Color.argb(135, 224, 184, 82);
    private static final int COL_SAPPHIRE_ACC   = Color.argb(190, 74, 144, 245);
    private static final int COL_SAPPHIRE_FILL  = Color.argb(150, 32, 74, 158);
    private static final int COL_CRIMSON_ACC    = Color.argb(190, 212, 84, 84);
    private static final int COL_WELL_FILL      = Color.argb(42, 12, 18, 36);
    private static final int COL_GATE_RING      = Color.argb(155, 224, 184, 82);
    private static final int COL_LABEL          = Color.argb(242, 248, 246, 236);
    private static final int COL_LABEL_PRESSED  = Color.argb(255, 18, 22, 34);

    private static class VButton {
        final long mask;
        final String label;
        final Shape shape;
        final int dirIndex; // 0=up, 1=down, 2=left, 3=right for DPAD_DIR
        int pointerId = -1;
        float cx, cy, hw, hh, r;

        VButton(long mask, String label, Shape shape, int dirIndex) {
            this.mask = mask;
            this.label = label;
            this.shape = shape;
            this.dirIndex = dirIndex;
        }

        void setCircle(float cx, float cy, float r) {
            this.cx = cx;
            this.cy = cy;
            this.r = r;
            this.hw = r;
            this.hh = r;
        }

        void setBox(float cx, float cy, float hw, float hh) {
            this.cx = cx;
            this.cy = cy;
            this.hw = hw;
            this.hh = hh;
            this.r = hh;
        }

        boolean contains(float x, float y) {
            float dx = x - cx;
            float dy = y - cy;
            if (shape == Shape.CIRCLE || shape == Shape.DPAD_DIR || shape == Shape.SYSTEM_PLUS) {
                return (dx * dx + dy * dy) <= (r * r);
            }
            return Math.abs(dx) <= hw && Math.abs(dy) <= hh;
        }
    }

    private final VButton btnL      = new VButton(BTN_L,      "L",  Shape.PILL_BUMPER, -1);
    private final VButton btnZL     = new VButton(BTN_ZL,     "ZL", Shape.PILL_TRIGGER, -1);
    private final VButton btnR      = new VButton(BTN_R,      "R",  Shape.PILL_BUMPER, -1);
    private final VButton btnZR     = new VButton(BTN_ZR,     "ZR", Shape.PILL_TRIGGER, -1);
    private final VButton btnA      = new VButton(BTN_A,      "A",  Shape.CIRCLE, -1);
    private final VButton btnB      = new VButton(BTN_B,      "B",  Shape.CIRCLE, -1);
    private final VButton btnX      = new VButton(BTN_X,      "X",  Shape.CIRCLE, -1);
    private final VButton btnY      = new VButton(BTN_Y,      "Y",  Shape.CIRCLE, -1);
    private final VButton btnMinus  = new VButton(BTN_MINUS,  "-",  Shape.SYSTEM_MINUS, -1);
    private final VButton btnPlus   = new VButton(BTN_PLUS,   "+",  Shape.SYSTEM_PLUS, -1);
    private final VButton btnDUp    = new VButton(BTN_DUP,    "",   Shape.DPAD_DIR, 0);
    private final VButton btnDDown  = new VButton(BTN_DDOWN,  "",   Shape.DPAD_DIR, 1);
    private final VButton btnDLeft  = new VButton(BTN_DLEFT,  "",   Shape.DPAD_DIR, 2);
    private final VButton btnDRight = new VButton(BTN_DRIGHT, "",   Shape.DPAD_DIR, 3);
    private final VButton btnL3     = new VButton(BTN_STICKL, "L3", Shape.CIRCLE, -1);
    private final VButton btnR3     = new VButton(BTN_STICKR, "R3", Shape.CIRCLE, -1);

    private final VButton[] buttons = new VButton[]{
        btnL, btnZL, btnR, btnZR,
        btnA, btnB, btnX, btnY,
        btnMinus, btnPlus,
        btnDUp, btnDDown, btnDLeft, btnDRight,
        btnL3, btnR3
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF scratchRect = new RectF();
    private final Path leftGatePath = new Path();
    private final Path rightGatePath = new Path();
    private final Path leftTriforcePath = new Path();
    private final Path plusCrossPath = new Path();
    private final Path[] dirArrowPaths = new Path[]{ new Path(), new Path(), new Path(), new Path() };

    private boolean overlayVisible = true;
    private float overlayOpacity = 0.85f;
    private float controlScale = 1.0f;
    private boolean showL3R3 = false;
    private long currentButtons = 0;
    private int stickLx = 0, stickLy = 0;
    private int stickRx = 0, stickRy = 0;

    // Left stick state (Movement - upper left like Switch Joy-Con L)
    private int leftPointerId = -1;
    private float leftCenterX = 264, leftCenterY = 562;
    private float leftCurX = 264, leftCurY = 562;
    private float stickRadius = 156f;

    // Right stick state (Sword & Camera - lower right like Switch Joy-Con R)
    private int rightPointerId = -1;
    private float rightCenterX = 1848, rightCenterY = 832;
    private float rightCurX = 1848, rightCurY = 832;

    public TouchOverlayView(Context context) {
        super(context);
        init();
    }

    public TouchOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        setWillNotDraw(false);
    }

    public boolean isOverlayVisible() {
        return overlayVisible;
    }

    public void setOverlayVisible(boolean visible) {
        if (this.overlayVisible == visible) return;
        this.overlayVisible = visible;
        if (!visible) {
            resetInputState();
        } else {
            invalidate();
        }
    }

    public void setOverlayOpacity(float opacity) {
        float clamped = Math.max(0.25f, Math.min(1.0f, opacity));
        if (Math.abs(this.overlayOpacity - clamped) < 0.005f) return;
        this.overlayOpacity = clamped;
        invalidate();
    }

    public void setControlScale(float scale) {
        float clamped = Math.max(0.85f, Math.min(1.15f, scale));
        if (Math.abs(this.controlScale - clamped) < 0.005f) return;
        this.controlScale = clamped;
        if (getWidth() > 0 && getHeight() > 0) {
            layoutControls(getWidth(), getHeight());
            invalidate();
        }
    }

    public void setShowL3R3(boolean show) {
        if (this.showL3R3 == show) return;
        this.showL3R3 = show;
        if (!show) {
            boolean changed = false;
            if (btnL3.pointerId != -1 || (currentButtons & BTN_STICKL) != 0) {
                btnL3.pointerId = -1;
                currentButtons &= ~BTN_STICKL;
                changed = true;
            }
            if (btnR3.pointerId != -1 || (currentButtons & BTN_STICKR) != 0) {
                btnR3.pointerId = -1;
                currentButtons &= ~BTN_STICKR;
                changed = true;
            }
            if (changed) {
                NativeBridge.nativeSendInput(currentButtons, stickLx, stickLy, stickRx, stickRy);
            }
        }
        invalidate();
    }

    private int scaleAlpha(int argb) {
        if (overlayOpacity >= 0.999f) return argb;
        int a = Math.round(((argb >>> 24) & 0xFF) * overlayOpacity);
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public void resetInputState() {
        boolean hadInput = currentButtons != 0 || stickLx != 0 || stickLy != 0 || stickRx != 0 || stickRy != 0;
        for (VButton btn : buttons) {
            btn.pointerId = -1;
        }
        currentButtons = 0;
        leftPointerId = -1;
        leftCurX = leftCenterX;
        leftCurY = leftCenterY;
        stickLx = 0;
        stickLy = 0;
        rightPointerId = -1;
        rightCurX = rightCenterX;
        rightCurY = rightCenterY;
        stickRx = 0;
        stickRy = 0;
        if (hadInput) {
            NativeBridge.nativeSendInput(0, 0, 0, 0, 0);
        }
        invalidate();
    }

    private static void buildOctagonGate(Path dst, float cx, float cy, float r) {
        dst.reset();
        for (int i = 0; i < 8; i++) {
            double ang = (i * Math.PI / 4.0) + (Math.PI / 8.0);
            float px = cx + (float) Math.cos(ang) * r;
            float py = cy + (float) Math.sin(ang) * r;
            if (i == 0) dst.moveTo(px, py);
            else dst.lineTo(px, py);
        }
        dst.close();
    }

    private static void addEquilateralTri(Path dst, float cx, float topY, float side) {
        float h = side * 0.8660254f;
        dst.moveTo(cx, topY);
        dst.lineTo(cx - side * 0.5f, topY + h);
        dst.lineTo(cx + side * 0.5f, topY + h);
        dst.close();
    }

    private static void buildTriforce(Path dst, float cx, float cy, float halfSize) {
        dst.reset();
        float triH = halfSize * 0.8660254f;
        float topY = cy - triH;
        addEquilateralTri(dst, cx, topY, halfSize);
        addEquilateralTri(dst, cx - halfSize * 0.5f, topY + triH, halfSize);
        addEquilateralTri(dst, cx + halfSize * 0.5f, topY + triH, halfSize);
    }

    private static void buildDirectionalArrow(Path dst, float cx, float cy, float size, int dir) {
        dst.reset();
        // dir: 0=up, 1=down, 2=left, 3=right
        float tip = size * 0.56f;
        float wing = size * 0.52f;
        float base = size * 0.36f;
        if (dir == 0) {
            dst.moveTo(cx, cy - tip);
            dst.lineTo(cx - wing, cy + base);
            dst.lineTo(cx + wing, cy + base);
        } else if (dir == 1) {
            dst.moveTo(cx, cy + tip);
            dst.lineTo(cx - wing, cy - base);
            dst.lineTo(cx + wing, cy - base);
        } else if (dir == 2) {
            dst.moveTo(cx - tip, cy);
            dst.lineTo(cx + base, cy - wing);
            dst.lineTo(cx + base, cy + wing);
        } else {
            dst.moveTo(cx + tip, cy);
            dst.lineTo(cx - base, cy - wing);
            dst.lineTo(cx - base, cy + wing);
        }
        dst.close();
    }

    private void rebuildStaticPaths() {
        buildOctagonGate(leftGatePath, leftCenterX, leftCenterY, stickRadius);
        buildOctagonGate(rightGatePath, rightCenterX, rightCenterY, stickRadius);
        buildTriforce(leftTriforcePath, leftCenterX, leftCenterY, stickRadius * 0.28f);

        // Precompute Joy-Con '+' silhouette path
        plusCrossPath.reset();
        float armHalfLen = btnPlus.r * 0.86f;
        float armHalfThick = btnPlus.r * 0.34f;
        float corner = armHalfThick * 0.45f;
        scratchRect.set(btnPlus.cx - armHalfLen, btnPlus.cy - armHalfThick, btnPlus.cx + armHalfLen, btnPlus.cy + armHalfThick);
        plusCrossPath.addRoundRect(scratchRect, corner, corner, Path.Direction.CW);
        scratchRect.set(btnPlus.cx - armHalfThick, btnPlus.cy - armHalfLen, btnPlus.cx + armHalfThick, btnPlus.cy + armHalfLen);
        plusCrossPath.addRoundRect(scratchRect, corner, corner, Path.Direction.CW);

        VButton[] dpad = new VButton[]{ btnDUp, btnDDown, btnDLeft, btnDRight };
        for (int i = 0; i < 4; i++) {
            buildDirectionalArrow(dirArrowPaths[i], dpad[i].cx, dpad[i].cy, dpad[i].r * 0.78f, i);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        layoutControls(w, h);
    }

    private void layoutControls(int w, int h) {
        float s = controlScale;
        stickRadius = h * 0.145f * s;

        // Left Joy-Con zone (stays >= 140px from left edge to clear punch-hole camera, and below top-left hearts)
        leftCenterX = w * 0.11f;
        leftCenterY = h * 0.52f;
        if (leftPointerId == -1) {
            leftCurX = leftCenterX;
            leftCurY = leftCenterY;
        }

        // Right Joy-Con zone (ABXY upper-right, Sword/Camera stick lower-left of ABXY)
        rightCenterX = w * 0.77f;
        rightCenterY = h * 0.77f;
        if (rightPointerId == -1) {
            rightCurX = rightCenterX;
            rightCurY = rightCenterY;
        }

        // Shoulder bumpers & triggers (Switch curved horizontal pills)
        float pillHW = h * 0.082f * s;
        float bumperHH = h * 0.036f * s;
        float triggerHH = h * 0.040f * s;
        btnL.setBox(w * 0.095f, h * 0.168f, pillHW, bumperHH);
        btnZL.setBox(w * 0.095f, h * 0.268f, pillHW, triggerHH);
        btnR.setBox(w * 0.905f, h * 0.168f, pillHW, bumperHH);
        btnZR.setBox(w * 0.905f, h * 0.268f, pillHW, triggerHH);

        // '-' and '+' system buttons (authentic inner-top Joy-Con reach, clearing center HUD bar)
        btnMinus.setBox(w * 0.21f, h * 0.168f, h * 0.056f * s, h * 0.030f * s);
        btnPlus.setCircle(w * 0.79f, h * 0.168f, h * 0.046f * s);

        // ABXY true 1:1 diamond (offsets based on h so 20:9 never stretches the diamond)
        float faceCx = w * 0.89f;
        float faceCy = h * 0.515f;
        float faceSpread = h * 0.104f * s;
        float faceR = h * 0.059f * s;
        btnX.setCircle(faceCx, faceCy - faceSpread, faceR);
        btnB.setCircle(faceCx, faceCy + faceSpread, faceR);
        btnY.setCircle(faceCx - faceSpread, faceCy, faceR);
        btnA.setCircle(faceCx + faceSpread, faceCy, faceR);

        // Joy-Con D-Pad 4 circular buttons in a 1:1 diamond below-right of Left Stick
        float dpadCx = w * 0.19f;
        float dpadCy = h * 0.78f;
        float dpadSpread = h * 0.088f * s;
        float dpadR = h * 0.040f * s;
        btnDUp.setCircle(dpadCx, dpadCy - dpadSpread, dpadR);
        btnDDown.setCircle(dpadCx, dpadCy + dpadSpread, dpadR);
        btnDLeft.setCircle(dpadCx - dpadSpread, dpadCy, dpadR);
        btnDRight.setCircle(dpadCx + dpadSpread, dpadCy, dpadR);

        // Optional L3 / R3 stick-click buttons cleanly clear of sticks & ABXY
        float stickClickR = h * 0.043f * s;
        btnL3.setCircle(w * 0.085f, h * 0.82f, stickClickR);
        btnR3.setCircle(w * 0.915f, h * 0.82f, stickClickR);

        rebuildStaticPaths();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!overlayVisible) return false;
        int action = event.getActionMasked();
        int index = event.getActionIndex();
        int pointerId = event.getPointerId(index);

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                float x = event.getX(index);
                float y = event.getY(index);

                boolean hitButton = false;
                for (VButton btn : buttons) {
                    if ((btn == btnL3 || btn == btnR3) && !showL3R3) continue;
                    if (btn.contains(x, y)) {
                        btn.pointerId = pointerId;
                        currentButtons |= btn.mask;
                        hitButton = true;
                        break;
                    }
                }

                if (!hitButton) {
                    int w = getWidth();
                    if (x < w * 0.45f && leftPointerId == -1) {
                        leftPointerId = pointerId;
                        updateLeftStick(x, y);
                    } else if (x >= w * 0.45f && rightPointerId == -1) {
                        rightPointerId = pointerId;
                        updateRightStick(x, y);
                    }
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < event.getPointerCount(); i++) {
                    int pId = event.getPointerId(i);
                    float x = event.getX(i);
                    float y = event.getY(i);
                    if (pId == leftPointerId) {
                        updateLeftStick(x, y);
                    } else if (pId == rightPointerId) {
                        updateRightStick(x, y);
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL: {
                for (VButton btn : buttons) {
                    if (btn.pointerId == pointerId) {
                        btn.pointerId = -1;
                        currentButtons &= ~btn.mask;
                    }
                }

                if (pointerId == leftPointerId) {
                    leftPointerId = -1;
                    leftCurX = leftCenterX;
                    leftCurY = leftCenterY;
                    stickLx = 0;
                    stickLy = 0;
                } else if (pointerId == rightPointerId) {
                    rightPointerId = -1;
                    rightCurX = rightCenterX;
                    rightCurY = rightCenterY;
                    stickRx = 0;
                    stickRy = 0;
                }
                break;
            }
        }

        NativeBridge.nativeSendInput(currentButtons, stickLx, stickLy, stickRx, stickRy);
        invalidate();
        return true;
    }

    private void updateLeftStick(float x, float y) {
        float dx = x - leftCenterX;
        float dy = y - leftCenterY;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);

        if (dist > stickRadius) {
            dx = (dx / dist) * stickRadius;
            dy = (dy / dist) * stickRadius;
        }

        leftCurX = leftCenterX + dx;
        leftCurY = leftCenterY + dy;

        stickLx = (int) ((dx / stickRadius) * 32767f);
        stickLy = (int) ((-dy / stickRadius) * 32767f);
    }

    private void updateRightStick(float x, float y) {
        float dx = x - rightCenterX;
        float dy = y - rightCenterY;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);

        if (dist > stickRadius) {
            dx = (dx / dist) * stickRadius;
            dy = (dy / dist) * stickRadius;
        }

        rightCurX = rightCenterX + dx;
        rightCurY = rightCenterY + dy;

        stickRx = (int) ((dx / stickRadius) * 32767f);
        stickRy = (int) ((-dy / stickRadius) * 32767f);
    }

    private void drawThumbstick(Canvas canvas, Path gatePath, float cx, float cy,
                                float curX, float curY, boolean active, int rimColor, boolean swordReticle) {
        // Octagonal Switch gate well
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(scaleAlpha(COL_WELL_FILL));
        canvas.drawPath(gatePath, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.2f);
        paint.setColor(scaleAlpha(active ? rimColor : COL_GATE_RING));
        canvas.drawPath(gatePath, paint);

        // Subtle inner motif (Triforce on movement stick; 8-way sword slash ticks on right stick)
        if (swordReticle) {
            paint.setStrokeWidth(2.4f);
            paint.setColor(scaleAlpha(COL_GOLD_SUBTLE));
            float rIn = stickRadius * 0.72f;
            float rOut = stickRadius * 0.90f;
            for (int i = 0; i < 8; i++) {
                double a = i * (Math.PI / 4.0);
                float c = (float) Math.cos(a), s = (float) Math.sin(a);
                canvas.drawLine(cx + c * rIn, cy + s * rIn, cx + c * rOut, cy + s * rOut, paint);
            }
        } else {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.0f);
            paint.setColor(scaleAlpha(COL_GOLD_SUBTLE));
            canvas.drawPath(leftTriforcePath, paint);
        }

        // Joy-Con concave thumbstick cap
        float capR = stickRadius * 0.42f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(scaleAlpha(active ? Color.argb(210, 32, 46, 86) : Color.argb(175, 22, 28, 48)));
        canvas.drawCircle(curX, curY, capR, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(scaleAlpha(swordReticle ? Color.argb(135, 196, 154, 48) : COL_SAPPHIRE_FILL));
        canvas.drawCircle(curX, curY, capR * 0.72f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3.4f);
        paint.setColor(scaleAlpha(active ? Color.argb(245, 248, 220, 120) : rimColor));
        canvas.drawCircle(curX, curY, capR, paint);

        paint.setStrokeWidth(2.0f);
        paint.setColor(scaleAlpha(Color.argb(120, 255, 255, 255)));
        float notch = capR * 0.88f;
        float notchIn = capR * 0.74f;
        canvas.drawLine(curX, curY - notch, curX, curY - notchIn, paint);
        canvas.drawLine(curX, curY + notchIn, curX, curY + notch, paint);
        canvas.drawLine(curX - notch, curY, curX - notchIn, curY, paint);
        canvas.drawLine(curX + notchIn, curY, curX + notch, curY, paint);
    }

    private void drawButton(Canvas canvas, VButton btn) {
        boolean pressed = (btn.pointerId != -1);
        int rimColor = COL_GOLD_RIM;
        if (btn == btnL || btn == btnZL || btn == btnL3) rimColor = COL_SAPPHIRE_ACC;
        else if (btn == btnA) rimColor = COL_CRIMSON_ACC;

        if (btn.shape == Shape.PILL_BUMPER || btn.shape == Shape.PILL_TRIGGER || btn.shape == Shape.SYSTEM_MINUS) {
            float rad = btn.hh * (btn.shape == Shape.PILL_TRIGGER ? 0.65f : 0.92f);
            scratchRect.set(btn.cx - btn.hw, btn.cy - btn.hh, btn.cx + btn.hw, btn.cy + btn.hh);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(scaleAlpha(pressed ? COL_PRESSED_FILL : COL_CAP_FILL));
            canvas.drawRoundRect(scratchRect, rad, rad, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(pressed ? 4.0f : 3.0f);
            paint.setColor(scaleAlpha(pressed ? Color.WHITE : rimColor));
            canvas.drawRoundRect(scratchRect, rad, rad, paint);

            if (btn.shape == Shape.SYSTEM_MINUS) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(5.5f);
                paint.setColor(scaleAlpha(pressed ? COL_LABEL_PRESSED : COL_LABEL));
                float barHW = btn.hw * 0.42f;
                canvas.drawLine(btn.cx - barHW, btn.cy, btn.cx + barHW, btn.cy, paint);
            } else {
                drawCenteredLabel(canvas, btn.label, btn.cx, btn.cy, btn.hh * 1.15f, pressed);
            }
            return;
        }

        if (btn.shape == Shape.SYSTEM_PLUS) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(scaleAlpha(pressed ? COL_PRESSED_FILL : COL_CAP_FILL));
            canvas.drawPath(plusCrossPath, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3.0f);
            paint.setColor(scaleAlpha(pressed ? Color.WHITE : COL_GOLD_RIM));
            canvas.drawPath(plusCrossPath, paint);
            return;
        }

        // CIRCLE (ABXY / L3 / R3) or DPAD_DIR
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(scaleAlpha(pressed ? COL_PRESSED_FILL : COL_CAP_FILL));
        canvas.drawCircle(btn.cx, btn.cy, btn.r, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(scaleAlpha(pressed ? COL_PRESSED_FILL : COL_CAP_INNER));
        canvas.drawCircle(btn.cx, btn.cy, btn.r * 0.80f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(pressed ? 4.2f : 3.2f);
        paint.setColor(scaleAlpha(pressed ? Color.WHITE : rimColor));
        canvas.drawCircle(btn.cx, btn.cy, btn.r, paint);

        if (btn.shape == Shape.DPAD_DIR) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(scaleAlpha(pressed ? COL_LABEL_PRESSED : COL_LABEL));
            canvas.drawPath(dirArrowPaths[btn.dirIndex], paint);
        } else {
            float labelRatio = (btn == btnL3 || btn == btnR3) ? 0.76f : 0.92f;
            drawCenteredLabel(canvas, btn.label, btn.cx, btn.cy, btn.r * labelRatio, pressed);
        }
    }

    private void drawCenteredLabel(Canvas canvas, String label, float cx, float cy, float size, boolean pressed) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(scaleAlpha(pressed ? COL_LABEL_PRESSED : COL_LABEL));
        paint.setTextSize(size);
        float textY = cy - (paint.ascent() + paint.descent()) * 0.5f;
        canvas.drawText(label, cx, textY, paint);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!overlayVisible) {
            // Keep 1px non-zero alpha sample in VRI[MainActivity] so SurfaceFlinger/HWC never culls the overlay layer when hidden at boot
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.argb(1, 0, 0, 0));
            canvas.drawRect(0f, 0f, 1f, 1f, paint);
            return;
        }

        // Switch Joy-Con Analog Sticks (Left = Movement, Right = Sword & Camera)
        drawThumbstick(canvas, leftGatePath, leftCenterX, leftCenterY, leftCurX, leftCurY,
                leftPointerId != -1, COL_SAPPHIRE_ACC, false);
        drawThumbstick(canvas, rightGatePath, rightCenterX, rightCenterY, rightCurX, rightCurY,
                rightPointerId != -1, COL_GOLD_RIM, true);

        // Joy-Con Face, Shoulder, System, D-Pad, and optional L3/R3 Buttons
        for (VButton btn : buttons) {
            if ((btn == btnL3 || btn == btnR3) && !showL3R3) continue;
            drawButton(canvas, btn);
        }
    }
}
