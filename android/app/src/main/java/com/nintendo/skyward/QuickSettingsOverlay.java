package com.nintendo.skyward;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Pre-game Switch x Zelda Skyward Sword launcher & configuration screen.
 * Shown before starting native execution so the user can import their own
 * RomFS / ExeFS files and tune graphics, gyro, and touch settings without
 * leaving any floating icon over gameplay.
 */
public class QuickSettingsOverlay extends FrameLayout {

    public interface Listener {
        void onResModeChanged(int resMode);
        void onUi2dFixChanged(boolean enabled);
        void onGyroEnabledChanged(boolean enabled);
        void onGyroSensitivityChanged(int percent);
        void onGyroCalibrateRequested();
        void onOverlayOpacityChanged(int percent);
        void onControlScaleChanged(int percent);
        void onShowL3R3Changed(boolean show);
        void onPtbrEnabledChanged(boolean enabled);
        void onPickGameFolderRequested();
        void onPickRomfsRequested();
        void onPickExefsRequested();
        void onPlayRequested();
    }

    private static final int COL_GOLD = 0xFFD9B663;
    private static final int COL_GOLD_BRIGHT = 0xFFF3D98B;
    private static final int COL_GOLD_DIM = 0xFF6B5B35;
    private static final int COL_BG_BACKDROP = 0xFA0B0F17;
    private static final int COL_BG_CARD = 0xF5131823;
    private static final int COL_BG_SECTION = 0xFF1A2130;
    private static final int COL_BG_SEGMENT = 0xFF10151F;
    private static final int COL_TEXT_PRIMARY = 0xFFF0F4FA;
    private static final int COL_TEXT_MUTED = 0xFFA4B0C3;
    private static final int COL_DARK_INK = 0xFF12161F;
    private static final int COL_OK = 0xFF4ADE80;
    private static final int COL_MISSING = 0xFFF87171;

    private final TextView btnPlay;
    private final TextView statusRomfs;
    private final TextView statusExefs;
    private final TextView importProgressLabel;
    private final TextView btnPickAuto;
    private final TextView btnPickRomfs;
    private final TextView btnPickExefs;

    private final TextView[] resButtons = new TextView[4];
    private final TextView[] langButtons = new TextView[2];
    private final TogglePill switchUi2d;
    private final TogglePill switchGyro;
    private final SeekBar seekGyroSens;
    private final TextView labelGyroSens;
    private final TextView btnCalibrate;
    private final SeekBar seekOpacity;
    private final TextView labelOpacity;
    private final SeekBar seekScale;
    private final TextView labelScale;
    private final TogglePill switchL3R3;

    private Listener listener;
    private boolean updatingUi = false;
    private int currentResMode = 3;
    private boolean currentPtbrEnabled = false;
    private boolean filesReady = false;
    private boolean importing = false;

    public QuickSettingsOverlay(Context context) {
        super(context);
        setBackgroundColor(COL_BG_BACKDROP);
        setClickable(true);
        setFocusable(true);

        DisplayMetrics dm = context.getResources().getDisplayMetrics();
        int maxCardWidth = Math.min(dp(680), Math.max(dp(380), (int) (dm.widthPixels * 0.86f)));
        int maxCardHeight = Math.max(dp(260), (int) (dm.heightPixels * 0.92f));

        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(makeRoundedRect(COL_BG_CARD, dp(14), dp(1), COL_GOLD_DIM));
        card.setPadding(dp(16), dp(11), dp(16), dp(11));
        card.setClickable(true);
        card.setLayoutParams(new LayoutParams(maxCardWidth, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        // Header bar with Title + Primary "JOGAR" button
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = dp(8);
        header.setLayoutParams(headerLp);

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(context);
        title.setText("ZELDA: SKYWARD SWORD HD");
        title.setTextColor(COL_GOLD_BRIGHT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Configure seus gráficos, controles e arquivos do jogo antes de iniciar");
        subtitle.setTextColor(COL_TEXT_MUTED);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        titleCol.addView(subtitle);
        header.addView(titleCol);

        btnPlay = makePillButton("JOGAR", true);
        btnPlay.setPadding(dp(22), dp(8), dp(22), dp(8));
        btnPlay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        btnPlay.setOnClickListener(v -> {
            if (filesReady && !importing && listener != null) {
                listener.onPlayRequested();
            }
        });
        header.addView(btnPlay);
        card.addView(header);

        // Scrollable body
        ScrollView scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(true);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(scrollView);

        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scrollView.addView(body);

        card.addOnLayoutChangeListener((v, left, top, right, bottom, oL, oT, oR, oB) -> {
            int maxAllowed = maxCardHeight - dp(62);
            if (scrollView.getHeight() > maxAllowed && maxAllowed > dp(140)) {
                ViewGroup.LayoutParams lp = scrollView.getLayoutParams();
                if (lp.height != maxAllowed) {
                    lp.height = maxAllowed;
                    scrollView.setLayoutParams(lp);
                }
            }
        });

        // --- Section 1: Game Files (RomFS & ExeFS) ---
        LinearLayout secFiles = makeSectionContainer(dp(7));
        secFiles.addView(makeSectionTitle("Arquivos do Jogo (Sua cópia RomFS & ExeFS)"));

        LinearLayout statusRow = new LinearLayout(context);
        statusRow.setOrientation(LinearLayout.HORIZONTAL);
        statusRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        statusRomfs = new TextView(context);
        statusRomfs.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        statusRomfs.setTypeface(Typeface.DEFAULT_BOLD);
        statusRomfs.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusRow.addView(statusRomfs);

        statusExefs = new TextView(context);
        statusExefs.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        statusExefs.setTypeface(Typeface.DEFAULT_BOLD);
        statusExefs.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusRow.addView(statusExefs);
        secFiles.addView(statusRow);

        importProgressLabel = new TextView(context);
        importProgressLabel.setText("Selecione a pasta com romfs + exefs (ou importe cada uma separadamente).");
        importProgressLabel.setTextColor(COL_TEXT_MUTED);
        importProgressLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progLp.topMargin = dp(3);
        progLp.bottomMargin = dp(6);
        importProgressLabel.setLayoutParams(progLp);
        secFiles.addView(importProgressLabel);

        LinearLayout pickRow = new LinearLayout(context);
        pickRow.setOrientation(LinearLayout.HORIZONTAL);
        pickRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        btnPickAuto = makePillButton("Selecionar Pasta do Jogo", true);
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b1Lp.rightMargin = dp(6);
        btnPickAuto.setLayoutParams(b1Lp);
        btnPickAuto.setOnClickListener(v -> {
            if (!importing && listener != null) listener.onPickGameFolderRequested();
        });
        pickRow.addView(btnPickAuto);

        btnPickRomfs = makePillButton("Importar RomFS", false);
        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        b2Lp.rightMargin = dp(6);
        btnPickRomfs.setLayoutParams(b2Lp);
        btnPickRomfs.setOnClickListener(v -> {
            if (!importing && listener != null) listener.onPickRomfsRequested();
        });
        pickRow.addView(btnPickRomfs);

        btnPickExefs = makePillButton("Importar ExeFS", false);
        btnPickExefs.setOnClickListener(v -> {
            if (!importing && listener != null) listener.onPickExefsRequested();
        });
        pickRow.addView(btnPickExefs);

        secFiles.addView(pickRow);
        body.addView(secFiles);

        // --- Section 2: Resolution & 2D Aspect ---
        LinearLayout secGraphics = makeSectionContainer(dp(7));
        secGraphics.addView(makeSectionTitle("Resolução & Proporção 20:9"));

        LinearLayout segRow = new LinearLayout(context);
        segRow.setOrientation(LinearLayout.HORIZONTAL);
        segRow.setBackground(makeRoundedRect(COL_BG_SEGMENT, dp(8), dp(1), 0xFF2D3648));
        segRow.setPadding(dp(3), dp(3), dp(3), dp(3));
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        segLp.bottomMargin = dp(6);
        segRow.setLayoutParams(segLp);

        String[] resLabels = { "Auto", "720p FSR", "900p FSR", "1080p Nativo" };
        for (int i = 0; i < 4; i++) {
            final int mode = i;
            TextView seg = new TextView(context);
            seg.setText(resLabels[i]);
            seg.setGravity(Gravity.CENTER);
            seg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            seg.setTypeface(Typeface.DEFAULT_BOLD);
            seg.setPadding(dp(4), dp(6), dp(4), dp(6));
            seg.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            seg.setOnClickListener(v -> {
                if (currentResMode != mode) {
                    updateResButtons(mode);
                    if (!updatingUi && listener != null) {
                        listener.onResModeChanged(mode);
                    }
                }
            });
            resButtons[i] = seg;
            segRow.addView(seg);
        }
        secGraphics.addView(segRow);

        switchUi2d = new TogglePill(context);
        switchUi2d.setOnCheckedChangeListener(checked -> {
            if (!updatingUi && listener != null) {
                listener.onUi2dFixChanged(checked);
            }
        });
        secGraphics.addView(makeSwitchRow("Corrigir proporção HUD / Menus 2D (1:1 em 20:9)", switchUi2d));

        LinearLayout langRow = new LinearLayout(context);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams langRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        langRowLp.topMargin = dp(6);
        langRow.setLayoutParams(langRowLp);

        TextView langLabel = new TextView(context);
        langLabel.setText("Idioma do Texto:");
        langLabel.setTextColor(COL_TEXT_PRIMARY);
        langLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        langLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        langRow.addView(langLabel);

        LinearLayout langSeg = new LinearLayout(context);
        langSeg.setOrientation(LinearLayout.HORIZONTAL);
        langSeg.setBackground(makeRoundedRect(COL_BG_SEGMENT, dp(8), dp(1), 0xFF2D3648));
        langSeg.setPadding(dp(3), dp(3), dp(3), dp(3));
        langSeg.setLayoutParams(new LinearLayout.LayoutParams(dp(200), ViewGroup.LayoutParams.WRAP_CONTENT));

        String[] langLabels = { "Original", "PT-BR" };
        for (int i = 0; i < 2; i++) {
            final boolean isPtbr = (i == 1);
            TextView seg = new TextView(context);
            seg.setText(langLabels[i]);
            seg.setGravity(Gravity.CENTER);
            seg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            seg.setTypeface(Typeface.DEFAULT_BOLD);
            seg.setPadding(dp(6), dp(5), dp(6), dp(5));
            seg.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            seg.setOnClickListener(v -> {
                if (currentPtbrEnabled != isPtbr) {
                    updateLangButtons(isPtbr);
                    if (!updatingUi && listener != null) {
                        listener.onPtbrEnabledChanged(isPtbr);
                    }
                }
            });
            langButtons[i] = seg;
            langSeg.addView(seg);
        }
        langRow.addView(langSeg);
        secGraphics.addView(langRow);
        body.addView(secGraphics);

        // --- Section 3: Two Columns (Gyro + On-Screen Controls) ---
        LinearLayout columnsRow = new LinearLayout(context);
        columnsRow.setOrientation(LinearLayout.HORIZONTAL);
        columnsRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout secGyro = makeSectionContainer(0);
        LinearLayout.LayoutParams leftColLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        leftColLp.rightMargin = dp(7);
        secGyro.setLayoutParams(leftColLp);
        secGyro.addView(makeSectionTitle("Giroscópio (Mira & Espada)"));

        switchGyro = new TogglePill(context);
        switchGyro.setOnCheckedChangeListener(checked -> {
            updateGyroControlsEnabled(checked);
            if (!updatingUi && listener != null) {
                listener.onGyroEnabledChanged(checked);
            }
        });
        secGyro.addView(makeSwitchRow("Ativar Giroscópio", switchGyro));

        labelGyroSens = makeValueLabel("100%");
        seekGyroSens = makeStyledSeekBar(150);
        seekGyroSens.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int pct = 50 + progress;
                labelGyroSens.setText(pct + "%");
                if (fromUser && !updatingUi && listener != null) {
                    listener.onGyroSensitivityChanged(pct);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        secGyro.addView(makeCompactSliderBlock("Sensibilidade", labelGyroSens, seekGyroSens));

        LinearLayout calRow = new LinearLayout(context);
        calRow.setOrientation(LinearLayout.HORIZONTAL);
        calRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams calRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        calRowLp.topMargin = dp(5);
        calRow.setLayoutParams(calRowLp);

        TextView calHint = new TextView(context);
        calHint.setText("Deixe imóvel:");
        calHint.setTextColor(COL_TEXT_MUTED);
        calHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        calHint.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        calRow.addView(calHint);

        btnCalibrate = makePillButton("Calibrar Zero", true);
        btnCalibrate.setOnClickListener(v -> {
            if (listener != null) {
                listener.onGyroCalibrateRequested();
            }
        });
        calRow.addView(btnCalibrate);
        secGyro.addView(calRow);
        columnsRow.addView(secGyro);

        LinearLayout secTouch = makeSectionContainer(0);
        LinearLayout.LayoutParams rightColLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        secTouch.setLayoutParams(rightColLp);
        secTouch.addView(makeSectionTitle("Controles na Tela"));

        labelOpacity = makeValueLabel("85%");
        seekOpacity = makeStyledSeekBar(75);
        seekOpacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int pct = 25 + progress;
                labelOpacity.setText(pct + "%");
                if (fromUser && !updatingUi && listener != null) {
                    listener.onOverlayOpacityChanged(pct);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        secTouch.addView(makeCompactSliderBlock("Opacidade", labelOpacity, seekOpacity));

        labelScale = makeValueLabel("100%");
        seekScale = makeStyledSeekBar(30);
        seekScale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int pct = 85 + progress;
                labelScale.setText(pct + "%");
                if (fromUser && !updatingUi && listener != null) {
                    listener.onControlScaleChanged(pct);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        secTouch.addView(makeCompactSliderBlock("Tamanho dos Botões", labelScale, seekScale));

        switchL3R3 = new TogglePill(context);
        switchL3R3.setOnCheckedChangeListener(checked -> {
            if (!updatingUi && listener != null) {
                listener.onShowL3R3Changed(checked);
            }
        });
        secTouch.addView(makeSwitchRow("Botões L3 / R3", switchL3R3));
        columnsRow.addView(secTouch);

        body.addView(columnsRow);
        addView(card);

        updateResButtons(currentResMode);
        updateLangButtons(currentPtbrEnabled);
        updatePlayButtonState();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setState(
            int resMode,
            boolean ui2dFix,
            boolean gyroEnabled,
            int gyroSensPct,
            int overlayOpacityPct,
            int controlScalePct,
            boolean showL3R3,
            boolean ptbrEnabled) {
        updatingUi = true;
        try {
            int clampedRes = Math.max(0, Math.min(3, resMode));
            updateResButtons(clampedRes);
            updateLangButtons(ptbrEnabled);
            switchUi2d.setChecked(ui2dFix);

            switchGyro.setChecked(gyroEnabled);
            int clampedSens = Math.max(50, Math.min(200, gyroSensPct));
            seekGyroSens.setProgress(clampedSens - 50);
            labelGyroSens.setText(clampedSens + "%");
            updateGyroControlsEnabled(gyroEnabled);

            int clampedOpacity = Math.max(25, Math.min(100, overlayOpacityPct));
            seekOpacity.setProgress(clampedOpacity - 25);
            labelOpacity.setText(clampedOpacity + "%");

            int clampedScale = Math.max(85, Math.min(115, controlScalePct));
            seekScale.setProgress(clampedScale - 85);
            labelScale.setText(clampedScale + "%");

            switchL3R3.setChecked(showL3R3);
        } finally {
            updatingUi = false;
        }
    }

    public void setGameFilesStatus(boolean romfsOk, String romfsMsg, boolean exefsOk, String exefsMsg) {
        statusRomfs.setText("RomFS: " + romfsMsg);
        statusRomfs.setTextColor(romfsOk ? COL_OK : COL_MISSING);
        statusExefs.setText("ExeFS: " + exefsMsg);
        statusExefs.setTextColor(exefsOk ? COL_OK : COL_MISSING);
        filesReady = romfsOk && exefsOk;
        updatePlayButtonState();
    }

    public void setImporting(boolean active, String message) {
        importing = active;
        if (message != null) {
            importProgressLabel.setText(message);
            importProgressLabel.setTextColor(active ? COL_GOLD_BRIGHT : COL_TEXT_MUTED);
        }
        float alpha = active ? 0.45f : 1.0f;
        btnPickAuto.setEnabled(!active);
        btnPickAuto.setAlpha(alpha);
        btnPickRomfs.setEnabled(!active);
        btnPickRomfs.setAlpha(alpha);
        btnPickExefs.setEnabled(!active);
        btnPickExefs.setAlpha(alpha);
        updatePlayButtonState();
    }

    public void setCalibrationStatus(String status) {
        btnCalibrate.setText(status);
    }

    private void updatePlayButtonState() {
        boolean ready = filesReady && !importing;
        btnPlay.setEnabled(ready);
        btnPlay.setAlpha(ready ? 1.0f : 0.40f);
        btnPlay.setText(importing ? "Importando..." : (filesReady ? "JOGAR" : "Faltam Arquivos"));
    }

    private void updateResButtons(int activeMode) {
        currentResMode = activeMode;
        for (int i = 0; i < resButtons.length; i++) {
            boolean active = (i == activeMode);
            resButtons[i].setBackground(makeRoundedRect(
                    active ? COL_GOLD : Color.TRANSPARENT, dp(6), 0, 0));
            resButtons[i].setTextColor(active ? COL_DARK_INK : COL_TEXT_MUTED);
        }
    }

    private void updateLangButtons(boolean ptbr) {
        currentPtbrEnabled = ptbr;
        for (int i = 0; i < langButtons.length; i++) {
            boolean active = ((i == 1) == ptbr);
            langButtons[i].setBackground(makeRoundedRect(
                    active ? COL_GOLD : Color.TRANSPARENT, dp(6), 0, 0));
            langButtons[i].setTextColor(active ? COL_DARK_INK : COL_TEXT_MUTED);
        }
    }

    private void updateGyroControlsEnabled(boolean enabled) {
        seekGyroSens.setEnabled(enabled);
        seekGyroSens.setAlpha(enabled ? 1.0f : 0.45f);
        btnCalibrate.setEnabled(enabled);
        btnCalibrate.setAlpha(enabled ? 1.0f : 0.45f);
    }

    private LinearLayout makeSectionContainer(int bottomMarginPx) {
        LinearLayout sec = new LinearLayout(getContext());
        sec.setOrientation(LinearLayout.VERTICAL);
        sec.setBackground(makeRoundedRect(COL_BG_SECTION, dp(10), dp(1), 0xFF283244));
        sec.setPadding(dp(11), dp(8), dp(11), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = bottomMarginPx;
        sec.setLayoutParams(lp);
        return sec;
    }

    private TextView makeSectionTitle(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(COL_GOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(5);
        tv.setLayoutParams(lp);
        return tv;
    }

    private LinearLayout makeSwitchRow(String label, TogglePill pill) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(3), 0, dp(3));

        TextView tv = new TextView(getContext());
        tv.setText(label);
        tv.setTextColor(COL_TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(tv);

        LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(dp(42), dp(22));
        pillLp.leftMargin = dp(8);
        pill.setLayoutParams(pillLp);
        row.addView(pill);

        row.setOnClickListener(v -> pill.toggle());
        return row;
    }

    private LinearLayout makeCompactSliderBlock(String label, TextView valueView, SeekBar seekBar) {
        LinearLayout block = new LinearLayout(getContext());
        block.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        block.setLayoutParams(lp);

        LinearLayout topRow = new LinearLayout(getContext());
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView lbl = new TextView(getContext());
        lbl.setText(label);
        lbl.setTextColor(COL_TEXT_PRIMARY);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topRow.addView(lbl);
        topRow.addView(valueView);
        block.addView(topRow);

        seekBar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        block.addView(seekBar);
        return block;
    }

    private TextView makeValueLabel(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(COL_GOLD_BRIGHT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private SeekBar makeStyledSeekBar(int max) {
        SeekBar sb = new SeekBar(getContext());
        sb.setMax(max);
        sb.setSplitTrack(false);

        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setColor(0xFF2B3548);
        trackBg.setCornerRadius(dp(3));
        trackBg.setSize(-1, dp(5));

        GradientDrawable trackFg = new GradientDrawable();
        trackFg.setColor(COL_GOLD);
        trackFg.setCornerRadius(dp(3));
        trackFg.setSize(-1, dp(5));

        ClipDrawable progressClip = new ClipDrawable(trackFg, Gravity.START, ClipDrawable.HORIZONTAL);
        LayerDrawable layers = new LayerDrawable(new Drawable[] { trackBg, progressClip });
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        sb.setProgressDrawable(layers);

        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(COL_GOLD_BRIGHT);
        thumb.setStroke(dp(1), 0xFF1A2130);
        thumb.setSize(dp(15), dp(15));
        sb.setThumb(thumb);
        sb.setThumbOffset(dp(2));
        sb.setPadding(dp(8), dp(2), dp(8), dp(2));
        return sb;
    }

    private TextView makePillButton(String label, boolean goldAccent) {
        TextView btn = new TextView(getContext());
        btn.setText(label);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(goldAccent ? COL_GOLD_BRIGHT : COL_TEXT_PRIMARY);
        btn.setPadding(dp(11), dp(5), dp(11), dp(5));
        btn.setBackground(makeRoundedRect(
                goldAccent ? 0xFF282214 : 0xFF232C3F,
                dp(8),
                dp(1),
                goldAccent ? COL_GOLD : 0xFF475569));
        return btn;
    }

    private GradientDrawable makeRoundedRect(int fillColor, float radiusPx, int strokePx, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            gd.setStroke(strokePx, strokeColor);
        }
        return gd;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class TogglePill extends View {
        interface OnCheckedListener {
            void onCheckedChanged(boolean checked);
        }

        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();
        private boolean checked = false;
        private OnCheckedListener listener;

        TogglePill(Context context) {
            super(context);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(Math.max(1.2f, context.getResources().getDisplayMetrics().density));
        }

        void setOnCheckedChangeListener(OnCheckedListener listener) {
            this.listener = listener;
        }

        void setChecked(boolean value) {
            if (this.checked != value) {
                this.checked = value;
                invalidate();
            }
        }

        void toggle() {
            checked = !checked;
            invalidate();
            if (listener != null) {
                listener.onCheckedChanged(checked);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;

            float pad = Math.max(1.5f, h * 0.08f);
            float r = h * 0.5f;
            trackRect.set(pad, pad, w - pad, h - pad);

            trackPaint.setColor(checked ? 0xFF7B622C : 0xFF242D3E);
            borderPaint.setColor(checked ? COL_GOLD : 0xFF475569);
            canvas.drawRoundRect(trackRect, r, r, trackPaint);
            canvas.drawRoundRect(trackRect, r, r, borderPaint);

            float thumbR = (h - pad * 2f) * 0.37f;
            float thumbX = checked ? (w - pad - h * 0.5f + pad * 0.5f) : (pad + h * 0.5f - pad * 0.5f);
            thumbPaint.setColor(checked ? COL_GOLD_BRIGHT : 0xFFCBD5E1);
            canvas.drawCircle(thumbX, h * 0.5f, thumbR, thumbPaint);
        }
    }
}
