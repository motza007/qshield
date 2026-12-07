package com.pmdeveloper.qshield;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QShield MainActivity — Swiss Minimalist Ceramic Light / Carbon Dark + Electric Indigo (#4F46E5).
 * Enforces KAIZEN-008 (Fit Overview default + 3-line Menu), KAIZEN-009 (1 curated theme),
 * KAIZEN-010 (1-tap EN/TH), and zero cloud uploads.
 */
public class MainActivity extends Activity implements ProEntitlementManager.Listener {
    private static final String PREFS = "qshield_ui_prefs";
    private static final String KEY_LIGHT = "theme_light";
    private static final String KEY_DETECT_FACES = "rule_faces";
    private static final String KEY_DETECT_TEXT = "rule_text";
    private static final String KEY_DEFAULT_STYLE = "default_style";

    private static final int REQ_PICK_IMAGE = 101;
    private static final int REQ_CAMERA = 102;
    private static final int REQ_CAMERA_PERM = 103;

    private static final int TAB_SHIELD = 0;
    private static final int TAB_RULES = 1;
    private static final int TAB_HISTORY = 2;

    private boolean lightTheme = true;
    private boolean ruleFaces = true;
    private boolean ruleText = true;
    private int currentStyle = PrivacyBox.STYLE_MOSAIC;
    private int currentTab = TAB_SHIELD;
    private boolean busyDetecting = false;
    private int lastDetectedCount = -1;

    private Bitmap currentBitmap;
    private final List<PrivacyBox> currentBoxes = new ArrayList<>();
    private Uri pendingCameraUri;

    private ProEntitlementManager proManager;
    private AdMobRewardedManager adMobManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private LinearLayout rootLayout;
    private RedactionCanvasView canvasView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        lightTheme = sp.getBoolean(KEY_LIGHT, true);
        ruleFaces = sp.getBoolean(KEY_DETECT_FACES, true);
        ruleText = sp.getBoolean(KEY_DETECT_TEXT, true);
        currentStyle = sp.getInt(KEY_DEFAULT_STYLE, PrivacyBox.STYLE_MOSAIC);

        proManager = new ProEntitlementManager(this, this);
        if (!ProEntitlementManager.isPro(this)) {
            adMobManager = new AdMobRewardedManager(this);
        }
        applySystemBars();
        rebuildUi();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) loadPhotoUri(uri);
        }
    }

    private void applySystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(lightTheme ? Color.parseColor("#F5F5F7") : Color.parseColor("#09090B"));
        w.setNavigationBarColor(lightTheme ? Color.parseColor("#F5F5F7") : Color.parseColor("#09090B"));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            View dec = w.getDecorView();
            int flags = dec.getSystemUiVisibility();
            if (lightTheme) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            dec.setSystemUiVisibility(flags);
        }
    }

    private String t(String key) {
        return AppLang.t(this, key);
    }

    private String tf(String key, Object... args) {
        return AppLang.tf(this, key, args);
    }

    private int dp(int v) {
        return LiquidGlass.dp(this, v);
    }

    private void rebuildUi() {
        applySystemBars();
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackground(LiquidGlass.canvasBackdrop(lightTheme));
        rootLayout.setPadding(dp(16), dp(12), dp(16), dp(14));
        rootLayout.setFitsSystemWindows(true);

        rootLayout.addView(buildHeader());
        rootLayout.addView(spaceV(10));
        rootLayout.addView(buildTabs());
        rootLayout.addView(spaceV(10));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        content.setLayoutParams(clp);

        if (currentTab == TAB_SHIELD) buildShieldTab(content);
        else if (currentTab == TAB_RULES) buildRulesTab(content);
        else buildHistoryTab(content);

        rootLayout.addView(content);
        setContentView(rootLayout);
    }

    private View buildHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(LiquidGlass.iconBadge(this, 12, lightTheme, LiquidGlass.accent(lightTheme)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(42), dp(42));
        badge.setLayoutParams(blp);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_shield);
        icon.setColorFilter(LiquidGlass.accent(lightTheme));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER);
        badge.addView(icon, ilp);
        row.addView(badge);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(12);
        titles.setLayoutParams(tlp);

        TextView appTitle = new TextView(this);
        appTitle.setText("QShield");
        appTitle.setTextSize(19f);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        appTitle.setTextColor(LiquidGlass.textPrimary(lightTheme));
        titles.addView(appTitle);

        boolean pro = ProEntitlementManager.isPro(this);
        TextView sub = new TextView(this);
        sub.setText(pro ? t("Pro Active · 100% Offline")
                : tf("Free today %d/3 · 100%% Offline", DailyQuotaManager.getRemaining(this, false)));
        sub.setTextSize(12.5f);
        sub.setTextColor(LiquidGlass.textMuted(lightTheme));
        titles.addView(sub);
        row.addView(titles);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
        menuBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        menuBtn.setClickable(true);
        menuBtn.setFocusable(true);
        ImageView menuIv = new ImageView(this);
        menuIv.setImageResource(R.drawable.ic_menu);
        menuIv.setColorFilter(LiquidGlass.textPrimary(lightTheme));
        menuBtn.addView(menuIv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
        menuBtn.setOnClickListener(v -> showMenuSheet());
        row.addView(menuBtn);

        return row;
    }

    private View buildTabs() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(LiquidGlass.mutedPill(this, 14, lightTheme));
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));

        int hCount = ShieldHistoryStore.list(this).size();
        bar.addView(buildTabBtn(TAB_SHIELD, R.drawable.ic_shield, t("Shield")));
        bar.addView(buildTabBtn(TAB_RULES, R.drawable.ic_mosaic, t("Rules")));
        bar.addView(buildTabBtn(TAB_HISTORY, R.drawable.ic_history,
                hCount > 0 ? tf("History (%d)", hCount) : t("History")));
        return bar;
    }

    private View buildTabBtn(int idx, int iconRes, String label) {
        boolean sel = (currentTab == idx);
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setGravity(Gravity.CENTER);
        tab.setLayoutParams(new LinearLayout.LayoutParams(0, dp(42), 1f));
        tab.setClickable(true);
        tab.setFocusable(true);
        if (sel) {
            tab.setBackground(LiquidGlass.surface(this, 10, lightTheme, 0, true));
        }
        int col = sel ? LiquidGlass.accent(lightTheme) : LiquidGlass.textMuted(lightTheme);
        ImageView iv = LiquidGlass.vectorIcon(this, iconRes, 17, col);
        tab.addView(iv);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setSingleLine(true);
        tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(sel ? LiquidGlass.textPrimary(lightTheme) : LiquidGlass.textMuted(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        tab.addView(tv, lp);
        tab.setOnClickListener(v -> {
            if (currentTab != idx) {
                currentTab = idx;
                rebuildUi();
            }
        });
        return tab;
    }

    private void buildShieldTab(LinearLayout parent) {
        if (currentBitmap == null) {
            LinearLayout hero = new LinearLayout(this);
            hero.setOrientation(LinearLayout.VERTICAL);
            hero.setBackground(LiquidGlass.surface(this, 18, lightTheme, 0, false));
            hero.setPadding(dp(18), dp(20), dp(18), dp(18));

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            FrameLayout badge = new FrameLayout(this);
            badge.setBackground(LiquidGlass.iconBadge(this, 12, lightTheme, LiquidGlass.accent(lightTheme)));
            badge.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
            ImageView iv = new ImageView(this);
            iv.setImageResource(R.drawable.ic_shield);
            iv.setColorFilter(LiquidGlass.accent(lightTheme));
            badge.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            topRow.addView(badge);

            TextView title = new TextView(this);
            title.setText(t("Offline AI Privacy Blur"));
            title.setTextSize(17.5f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            title.setTextColor(LiquidGlass.textPrimary(lightTheme));
            LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            ttlp.leftMargin = dp(12);
            topRow.addView(title, ttlp);
            hero.addView(topRow);

            hero.addView(spaceV(10));
            TextView desc = new TextView(this);
            desc.setText(t("Auto-hide faces, license plates, phones & bank numbers cleanly on-device. Strips all EXIF GPS tags."));
            desc.setTextSize(13.5f);
            desc.setLineSpacing(dp(3), 1.0f);
            desc.setTextColor(LiquidGlass.textMuted(lightTheme));
            hero.addView(desc);

            hero.addView(spaceV(16));
            hero.addView(actionButton(R.drawable.ic_photo, t("Select Photo"), true, v -> openGalleryPicker()));
            hero.addView(spaceV(10));
            hero.addView(actionButton(R.drawable.ic_camera, t("Take Photo"), false, v -> openCameraCapture()));
            parent.addView(hero);

            List<ShieldHistoryStore.Entry> recent = ShieldHistoryStore.list(this);
            if (!recent.isEmpty()) {
                parent.addView(spaceV(12));
                ShieldHistoryStore.Entry top = recent.get(0);
                LinearLayout rec = new LinearLayout(this);
                rec.setOrientation(LinearLayout.HORIZONTAL);
                rec.setGravity(Gravity.CENTER_VERTICAL);
                rec.setBackground(LiquidGlass.surface(this, 16, lightTheme, 0, true));
                rec.setPadding(dp(14), dp(14), dp(14), dp(14));
                rec.setMinimumHeight(dp(56));
                FrameLayout rBadge = new FrameLayout(this);
                rBadge.setBackground(LiquidGlass.iconBadge(this, 10, lightTheme, LiquidGlass.accent(lightTheme)));
                rBadge.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
                ImageView riv = new ImageView(this);
                riv.setImageResource(R.drawable.ic_history);
                riv.setColorFilter(LiquidGlass.accent(lightTheme));
                rBadge.addView(riv, new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));
                rec.addView(rBadge);

                LinearLayout rText = new LinearLayout(this);
                rText.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                rlp.leftMargin = dp(12);
                TextView rTitle = new TextView(this);
                rTitle.setText(tf("Recent: %s", top.name));
                rTitle.setTextSize(14f);
                rTitle.setTypeface(Typeface.DEFAULT_BOLD);
                rTitle.setTextColor(LiquidGlass.textPrimary(lightTheme));
                rText.addView(rTitle);
                TextView rSub = new TextView(this);
                rSub.setText(tf("%d protected · Tap to open", top.boxesCount));
                rSub.setTextSize(12.5f);
                rSub.setTextColor(LiquidGlass.textMuted(lightTheme));
                rText.addView(rSub);
                rec.addView(rText, rlp);
                rec.setOnClickListener(v -> {
                    currentTab = TAB_HISTORY;
                    rebuildUi();
                });
                parent.addView(rec);
            }
            return;
        }

        // Photo Editing / Zoomed-Out Overview Card
        LinearLayout editorCard = new LinearLayout(this);
        editorCard.setOrientation(LinearLayout.VERTICAL);
        editorCard.setBackground(LiquidGlass.surface(this, 18, lightTheme, 0, false));
        editorCard.setPadding(dp(12), dp(12), dp(12), dp(12));
        editorCard.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout topTools = new LinearLayout(this);
        topTools.setOrientation(LinearLayout.HORIZONTAL);
        topTools.setGravity(Gravity.CENTER_VERTICAL);

        TextView countLabel = new TextView(this);
        int activeN = countActiveBoxes();
        countLabel.setText(busyDetecting ? t("Scanning faces & sensitive text offline...")
                : tf("%d active boxes · EXIF stripped", activeN));
        countLabel.setTextSize(12.5f);
        countLabel.setTypeface(Typeface.DEFAULT_BOLD);
        countLabel.setTextColor(LiquidGlass.textPrimary(lightTheme));
        topTools.addView(countLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        topTools.addView(compactIconBtn(R.drawable.ic_undo, v -> {
            if (canvasView != null && canvasView.undoLastCustom()) {
                rebuildCountHint(countLabel);
            }
        }));
        topTools.addView(spaceH(6));
        topTools.addView(compactTextIconBtn(R.drawable.ic_zoom_fit,
                (canvasView == null || canvasView.isFitOverview()) ? t("Fit Overview") : t("Zoom 100%"),
                v -> {
                    if (canvasView != null) {
                        canvasView.setFitOverview(!canvasView.isFitOverview());
                        rebuildUi();
                    }
                }));
        editorCard.addView(topTools);
        editorCard.addView(spaceV(8));

        canvasView = new RedactionCanvasView(this);
        canvasView.setStyle(currentStyle);
        canvasView.setData(currentBitmap, currentBoxes);
        canvasView.setListener(activeCount -> {
            currentBoxes.clear();
            currentBoxes.addAll(canvasView.getBoxes());
            rebuildCountHint(countLabel);
        });
        LinearLayout.LayoutParams cvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        canvasView.setLayoutParams(cvLp);
        editorCard.addView(canvasView);

        TextView hint = new TextView(this);
        hint.setText(t("Tap box to toggle · Drag photo to add custom box"));
        hint.setTextSize(11.5f);
        hint.setGravity(Gravity.CENTER);
        hint.setTextColor(LiquidGlass.textMuted(lightTheme));
        hint.setPadding(0, dp(6), 0, dp(8));
        editorCard.addView(hint);

        // Style selector row
        LinearLayout stylesRow = new LinearLayout(this);
        stylesRow.setOrientation(LinearLayout.HORIZONTAL);
        stylesRow.addView(styleChip(PrivacyBox.STYLE_MOSAIC, R.drawable.ic_mosaic, t("Mosaic")));
        stylesRow.addView(spaceH(8));
        stylesRow.addView(styleChip(PrivacyBox.STYLE_BLUR, R.drawable.ic_blur, t("Blur")));
        stylesRow.addView(spaceH(8));
        stylesRow.addView(styleChip(PrivacyBox.STYLE_BAR, R.drawable.ic_bar, t("Bar")));
        editorCard.addView(stylesRow);
        editorCard.addView(spaceV(10));

        // Bottom Save + Share + New Row
        LinearLayout exportRow = new LinearLayout(this);
        exportRow.setOrientation(LinearLayout.HORIZONTAL);
        View saveBtn = compactActionBtn(R.drawable.ic_save, t("Save Clean Photo"), true, v -> exportClean(false));
        exportRow.addView(saveBtn, new LinearLayout.LayoutParams(0, dp(48), 1.6f));
        exportRow.addView(spaceH(8));
        View shareBtn = compactActionBtn(R.drawable.ic_share, t("Share"), false, v -> exportClean(true));
        exportRow.addView(shareBtn, new LinearLayout.LayoutParams(0, dp(48), 1f));
        exportRow.addView(spaceH(8));
        View newBtn = compactActionBtn(R.drawable.ic_photo, t("New Photo"), false, v -> {
            currentBitmap = null;
            currentBoxes.clear();
            rebuildUi();
        });
        exportRow.addView(newBtn, new LinearLayout.LayoutParams(0, dp(48), 1f));
        editorCard.addView(exportRow);

        parent.addView(editorCard);
    }

    private void rebuildCountHint(TextView tv) {
        if (tv != null) {
            tv.setText(tf("%d active boxes · EXIF stripped", countActiveBoxes()));
        }
    }

    private int countActiveBoxes() {
        int n = 0;
        for (PrivacyBox b : currentBoxes) if (b.active) n++;
        return n;
    }

    private View styleChip(int st, int iconRes, String label) {
        boolean sel = (currentStyle == st);
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER);
        chip.setLayoutParams(new LinearLayout.LayoutParams(0, dp(40), 1f));
        chip.setBackground(sel ? LiquidGlass.surface(this, 10, lightTheme, LiquidGlass.accent(lightTheme), true)
                : LiquidGlass.mutedPill(this, 10, lightTheme));
        chip.setClickable(true);
        chip.setFocusable(true);
        int col = sel ? LiquidGlass.accent(lightTheme) : LiquidGlass.textMuted(lightTheme);
        chip.addView(LiquidGlass.vectorIcon(this, iconRes, 16, col));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(sel ? LiquidGlass.textPrimary(lightTheme) : LiquidGlass.textMuted(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(6);
        chip.addView(tv, lp);
        chip.setOnClickListener(v -> {
            currentStyle = st;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt(KEY_DEFAULT_STYLE, st).apply();
            if (canvasView != null) canvasView.setStyle(st);
            rebuildUi();
        });
        return chip;
    }

    private void buildRulesTab(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LiquidGlass.surface(this, 18, lightTheme, 0, false));
        card.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView head = new TextView(this);
        head.setText(t("Auto-Detection Rules"));
        head.setTextSize(16.5f);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        head.setTextColor(LiquidGlass.textPrimary(lightTheme));
        card.addView(head);
        card.addView(spaceV(12));

        card.addView(ruleRow(R.drawable.ic_face, t("Auto-Detect Faces"),
                t("On-device face detection (ML Kit + local fallback)"), ruleFaces, v -> {
                    ruleFaces = !ruleFaces;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_DETECT_FACES, ruleFaces).apply();
                    rebuildUi();
                }));
        card.addView(spaceV(10));
        card.addView(ruleRow(R.drawable.ic_text, t("Auto-Detect Plates & Digits"),
                t("Masks phone numbers, bank/card digits, license plates & emails"), ruleText, v -> {
                    ruleText = !ruleText;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_DETECT_TEXT, ruleText).apply();
                    rebuildUi();
                }));
        card.addView(spaceV(10));
        card.addView(ruleRow(R.drawable.ic_shield, t("Strip EXIF & GPS Metadata"),
                t("Always enabled on export for complete privacy"), true, v -> {}));
        card.addView(spaceV(14));

        TextView stHead = new TextView(this);
        stHead.setText(t("Default Privacy Style"));
        stHead.setTextSize(13.5f);
        stHead.setTypeface(Typeface.DEFAULT_BOLD);
        stHead.setTextColor(LiquidGlass.textPrimary(lightTheme));
        card.addView(stHead);
        card.addView(spaceV(8));
        LinearLayout stylesRow = new LinearLayout(this);
        stylesRow.setOrientation(LinearLayout.HORIZONTAL);
        stylesRow.addView(styleChip(PrivacyBox.STYLE_MOSAIC, R.drawable.ic_mosaic, t("Mosaic")));
        stylesRow.addView(spaceH(8));
        stylesRow.addView(styleChip(PrivacyBox.STYLE_BLUR, R.drawable.ic_blur, t("Blur")));
        stylesRow.addView(spaceH(8));
        stylesRow.addView(styleChip(PrivacyBox.STYLE_BAR, R.drawable.ic_bar, t("Bar")));
        card.addView(stylesRow);

        parent.addView(card);
    }

    private View ruleRow(int iconRes, String title, String sub, boolean enabled, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(58));
        row.setBackground(LiquidGlass.surface(this, 14, lightTheme,
                enabled ? LiquidGlass.accent(lightTheme) : 0, true));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setOnClickListener(click);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(LiquidGlass.iconBadge(this, 10, lightTheme,
                enabled ? LiquidGlass.accent(lightTheme) : LiquidGlass.textMuted(lightTheme)));
        badge.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(enabled ? LiquidGlass.accent(lightTheme) : LiquidGlass.textMuted(lightTheme));
        badge.addView(iv, new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));
        row.addView(badge);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(12);
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(LiquidGlass.textPrimary(lightTheme));
        textCol.addView(tv);
        TextView stv = new TextView(this);
        stv.setText(sub);
        stv.setTextSize(12f);
        stv.setTextColor(LiquidGlass.textMuted(lightTheme));
        textCol.addView(stv);
        row.addView(textCol, lp);

        TextView pill = new TextView(this);
        pill.setText(enabled ? "ON" : "OFF");
        pill.setTextSize(11.5f);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setPadding(dp(10), dp(4), dp(10), dp(4));
        pill.setBackground(enabled ? LiquidGlass.solidPill(this, 10, LiquidGlass.accent(lightTheme))
                : LiquidGlass.mutedPill(this, 10, lightTheme));
        pill.setTextColor(enabled ? Color.WHITE : LiquidGlass.textMuted(lightTheme));
        row.addView(pill);

        return row;
    }

    private void buildHistoryTab(LinearLayout parent) {
        List<ShieldHistoryStore.Entry> items = ShieldHistoryStore.list(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LiquidGlass.surface(this, 18, lightTheme, 0, false));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout hBadge = new FrameLayout(this);
        hBadge.setBackground(LiquidGlass.iconBadge(this, 10, lightTheme, LiquidGlass.accent(lightTheme)));
        hBadge.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        ImageView hiv = new ImageView(this);
        hiv.setImageResource(R.drawable.ic_history);
        hiv.setColorFilter(LiquidGlass.accent(lightTheme));
        hBadge.addView(hiv, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        headerRow.addView(hBadge);

        TextView hTitle = new TextView(this);
        hTitle.setText(tf("Saved Exports (%d)", items.size()));
        hTitle.setTextSize(15.5f);
        hTitle.setTypeface(Typeface.DEFAULT_BOLD);
        hTitle.setTextColor(LiquidGlass.textPrimary(lightTheme));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlp.leftMargin = dp(10);
        headerRow.addView(hTitle, hlp);

        if (!items.isEmpty()) {
            TextView clr = new TextView(this);
            clr.setText(t("Clear All"));
            clr.setTextSize(12.5f);
            clr.setTextColor(LiquidGlass.accent(lightTheme));
            clr.setPadding(dp(10), dp(8), dp(10), dp(8));
            clr.setOnClickListener(v -> {
                ShieldHistoryStore.clear(this);
                rebuildUi();
            });
            headerRow.addView(clr);
        }
        card.addView(headerRow);
        card.addView(spaceV(10));

        if (items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(t("No exports yet — pick a photo in Shield tab"));
            empty.setTextSize(13.5f);
            empty.setTextColor(LiquidGlass.textMuted(lightTheme));
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(32), dp(16), dp(32));
            card.addView(empty);
        } else {
            ScrollView sv = new ScrollView(this);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            for (ShieldHistoryStore.Entry e : items) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dp(56));
                row.setBackground(LiquidGlass.mutedPill(this, 12, lightTheme));
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                row.setClickable(true);

                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView nm = new TextView(this);
                nm.setText(e.name);
                nm.setTextSize(13.5f);
                nm.setTypeface(Typeface.DEFAULT_BOLD);
                nm.setTextColor(LiquidGlass.textPrimary(lightTheme));
                col.addView(nm);

                String stName = e.style == PrivacyBox.STYLE_BLUR ? t("Blur")
                        : (e.style == PrivacyBox.STYLE_BAR ? t("Bar") : t("Mosaic"));
                TextView sub = new TextView(this);
                sub.setText(e.boxesCount + " boxes · " + stName + " · " + e.timeLabel);
                sub.setTextSize(12f);
                sub.setTextColor(LiquidGlass.textMuted(lightTheme));
                col.addView(sub);
                row.addView(col);

                row.setOnClickListener(v -> {
                    if (e.uriString != null && !e.uriString.isEmpty()) {
                        try {
                            Intent viewIntent = new Intent(Intent.ACTION_VIEW);
                            viewIntent.setDataAndType(Uri.parse(e.uriString), "image/jpeg");
                            viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(viewIntent);
                        } catch (Exception ignored) {}
                    }
                });
                list.addView(row);
                list.addView(spaceV(8));
            }
            sv.addView(list);
            card.addView(sv);
        }
        parent.addView(card);
    }

    private void showMenuSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(LiquidGlass.surface(this, 20, lightTheme, 0, false));
        sheet.setPadding(dp(18), dp(16), dp(18), dp(18));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout b = new FrameLayout(this);
        b.setBackground(LiquidGlass.iconBadge(this, 10, lightTheme, LiquidGlass.accent(lightTheme)));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        ImageView hiv = new ImageView(this);
        hiv.setImageResource(R.drawable.ic_menu);
        hiv.setColorFilter(LiquidGlass.accent(lightTheme));
        b.addView(hiv, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        hdr.addView(b);
        TextView title = new TextView(this);
        title.setText(t("More & Settings"));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(LiquidGlass.textPrimary(lightTheme));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = dp(10);
        hdr.addView(title, tlp);
        sheet.addView(hdr);
        sheet.addView(spaceV(12));

        // Theme toggle
        sheet.addView(actionButton(R.drawable.ic_theme_moon,
                lightTheme ? t("Switch to Carbon Dark") : t("Switch to Ceramic Light"), false, v -> {
                    lightTheme = !lightTheme;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_LIGHT, lightTheme).apply();
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        // 1-tap EN/TH switcher
        sheet.addView(actionButton(R.drawable.ic_language,
                AppLang.isThai(this) ? t("ภาษา: ไทย -> English") : t("Language: English -> ไทย"), false, v -> {
                    AppLang.toggle(this);
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        boolean isPro = ProEntitlementManager.isPro(this);
        String price = ProEntitlementManager.getDisplayPrice(this);
        if (!isPro) {
            sheet.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
                dlg.dismiss();
                if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
                adMobManager.showRewardedAd(this, () -> {
                    DailyQuotaManager.grantBonus(this, 2);
                    rebuildUi();
                    Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
                }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
            }));
            sheet.addView(spaceV(8));
        }
        sheet.addView(actionButton(R.drawable.ic_crown,
                isPro ? t("QShield Pro Active (Unlimited)") : tf("Unlock QShield Pro (%s Lifetime)", price),
                !isPro, v -> {
                    dlg.dismiss();
                    if (!isPro) showProPaywallDialog();
                }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_crown, t("Restore Purchase"), false, v -> {
            dlg.dismiss();
            proManager.restorePurchases();
        }));
        sheet.addView(spaceV(12));

        LinearLayout engineCard = new LinearLayout(this);
        engineCard.setOrientation(LinearLayout.VERTICAL);
        engineCard.setBackground(LiquidGlass.mutedPill(this, 14, lightTheme));
        engineCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView eh = new TextView(this);
        eh.setText(t("Offline Privacy Engine"));
        eh.setTextSize(13f);
        eh.setTypeface(Typeface.DEFAULT_BOLD);
        eh.setTextColor(LiquidGlass.textPrimary(lightTheme));
        engineCard.addView(eh);
        TextView eb = new TextView(this);
        eb.setText((lastDetectedCount >= 0
                ? tf("Engine Ready (%d boxes found)", lastDetectedCount)
                : t("On-Device ML Kit Face & Text + Zero-EXIF Ready 100%"))
                + "\n" + t("All photos are processed strictly on-device. Zero cloud uploads."));
        eb.setTextSize(12f);
        eb.setTextColor(LiquidGlass.textMuted(lightTheme));
        engineCard.addView(eb);
        sheet.addView(engineCard);

        dlg.setContentView(sheet);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(
                    Math.min(dp(380), getResources().getDisplayMetrics().widthPixels - dp(28)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void showProPaywallDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(LiquidGlass.modalSurface(this, 24, lightTheme));
        box.setElevation(dp(18));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        String price = ProEntitlementManager.getDisplayPrice(this);
        TextView title = new TextView(this);
        title.setText(tf("Unlock QShield Pro (%s · One-Time)", price));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(LiquidGlass.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(6));

        TextView sub = new TextView(this);
        sub.setText(t("Pay once, own forever — unlimited 4K EXIF-free privacy exports on this device."));
        sub.setTextSize(13f);
        sub.setTextColor(LiquidGlass.textMuted(lightTheme));
        box.addView(sub);
        box.addView(spaceV(12));

        String[] perks = {
                t("Unlimited daily privacy exports & batch clean saves"),
                t("All redaction styles: Mosaic, Smooth Blur & Solid Bar"),
                t("100% Offline ML Kit AI with zero cloud uploads")
        };
        for (String pk : perks) {
            TextView pv = new TextView(this);
            pv.setText("• " + pk);
            pv.setTextSize(13f);
            pv.setTextColor(LiquidGlass.textPrimary(lightTheme));
            pv.setPadding(0, dp(3), 0, dp(3));
            box.addView(pv);
        }
        box.addView(spaceV(14));

        box.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
            dlg.dismiss();
            if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
            adMobManager.showRewardedAd(this, () -> {
                DailyQuotaManager.grantBonus(this, 2);
                rebuildUi();
                Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
            }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_crown, tf("Unlock Forever (%s)", price), true, v -> {
            dlg.dismiss();
            proManager.launchPurchase();
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dlg.getWindow().setLayout(
                    Math.min(dp(380), getResources().getDisplayMetrics().widthPixels - dp(28)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    private void openGalleryPicker() {
        Intent i;
        if (Build.VERSION.SDK_INT >= 33) {
            i = new Intent(MediaStore.ACTION_PICK_IMAGES);
            i.setType("image/*");
        } else {
            i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
        }
        startActivityForResult(i, REQ_PICK_IMAGE);
    }

    private void openCameraCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERM);
            return;
        }
        try {
            File f = new File(ShieldShareProvider.getSharedDir(this), "cam_" + System.currentTimeMillis() + ".jpg");
            pendingCameraUri = ShieldShareProvider.getUriForFile(f);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri);
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i, REQ_CAMERA);
        } catch (Exception e) {
            Toast.makeText(this, t("Could not open photo"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQ_CAMERA_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openCameraCapture();
            } else {
                Toast.makeText(this, t("Camera permission is required to capture a photo"), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (resultCode != RESULT_OK) return;
        if (requestCode == REQ_PICK_IMAGE && data != null && data.getData() != null) {
            loadPhotoUri(data.getData());
        } else if (requestCode == REQ_CAMERA && pendingCameraUri != null) {
            loadPhotoUri(pendingCameraUri);
        }
    }

    private void loadPhotoUri(Uri uri) {
        busyDetecting = true;
        currentBoxes.clear();
        currentTab = TAB_SHIELD;
        rebuildUi();
        executor.execute(() -> {
            try {
                Bitmap bmp = PrivacyRedactor.loadOrientedBitmap(this, uri, 2048);
                List<PrivacyBox> detected = PrivacyDetector.detect(this, bmp, ruleFaces, ruleText);
                runOnUiThread(() -> {
                    currentBitmap = bmp;
                    currentBoxes.clear();
                    currentBoxes.addAll(detected);
                    lastDetectedCount = detected.size();
                    busyDetecting = false;
                    rebuildUi();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    busyDetecting = false;
                    Toast.makeText(this, t("Could not open photo"), Toast.LENGTH_SHORT).show();
                    rebuildUi();
                });
            }
        });
    }

    private void exportClean(boolean shareAfter) {
        if (currentBitmap == null) return;
        boolean pro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canExport(this, pro)) {
            Toast.makeText(this, t("Daily free limit (3/3) reached — Unlock Pro for unlimited exports"),
                    Toast.LENGTH_LONG).show();
            showProPaywallDialog();
            return;
        }
        int activeCount = countActiveBoxes();
        int styleSnapshot = currentStyle;
        List<PrivacyBox> snapshot = new ArrayList<>(currentBoxes);
        Bitmap srcSnapshot = currentBitmap;

        executor.execute(() -> {
            try {
                Bitmap out = PrivacyRedactor.renderRedacted(srcSnapshot, snapshot, styleSnapshot);
                if (shareAfter) {
                    Uri shareUri = PrivacyRedactor.writeShareCache(this, out);
                    out.recycle();
                    DailyQuotaManager.consumeOne(this, pro);
                    ShieldHistoryStore.add(this, "QShield_share.jpg", activeCount, styleSnapshot, shareUri.toString());
                    runOnUiThread(() -> {
                        Intent s = new Intent(Intent.ACTION_SEND);
                        s.setType("image/jpeg");
                        s.putExtra(Intent.EXTRA_STREAM, shareUri);
                        s.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(s, t("Share")));
                        rebuildUi();
                    });
                } else {
                    PrivacyRedactor.SaveResult res = PrivacyRedactor.saveCleanToGallery(this, out);
                    out.recycle();
                    DailyQuotaManager.consumeOne(this, pro);
                    ShieldHistoryStore.add(this, res.fileName, activeCount, styleSnapshot, res.mediaUri.toString());
                    runOnUiThread(() -> {
                        Toast.makeText(this,
                                tf("Saved cleanly to Pictures/QShield (%d boxes, EXIF removed)", activeCount),
                                Toast.LENGTH_LONG).show();
                        rebuildUi();
                    });
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this,
                        tf(shareAfter ? "Share failed: %s" : "Save failed: %s", e.getMessage()),
                        Toast.LENGTH_LONG).show());
            }
        });
    }

    private View actionButton(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(48));
        btn.setPadding(dp(14), dp(12), dp(14), dp(12));
        btn.setBackground(primary ? LiquidGlass.solidPill(this, 22, LiquidGlass.accent(lightTheme))
                : LiquidGlass.mutedPill(this, 22, lightTheme));
        LiquidGlass.applyButtonDepth(btn, primary, lightTheme);
        LiquidGlass.attachPressScale(btn);
        btn.setClickable(true);
        btn.setFocusable(true);
        int fg = primary ? Color.WHITE : LiquidGlass.textPrimary(lightTheme);
        btn.addView(LiquidGlass.vectorIcon(this, iconRes, 18, fg));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(14f);
        tv.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(fg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        btn.addView(tv, lp);
        btn.setOnClickListener(click);
        return btn;
    }

    private View compactActionBtn(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setMinimumHeight(dp(44));
        btn.setPadding(dp(10), dp(8), dp(10), dp(8));
        btn.setBackground(primary ? LiquidGlass.solidPill(this, 18, LiquidGlass.accent(lightTheme))
                : LiquidGlass.mutedPill(this, 18, lightTheme));
        LiquidGlass.applyButtonDepth(btn, primary, lightTheme);
        LiquidGlass.attachPressScale(btn);
        btn.setClickable(true);
        btn.setFocusable(true);
        int fg = primary ? Color.WHITE : LiquidGlass.textPrimary(lightTheme);
        btn.addView(LiquidGlass.vectorIcon(this, iconRes, 17, fg));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setSingleLine(true);
        tv.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(fg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(5);
        btn.addView(tv, lp);
        btn.setOnClickListener(click);
        return btn;
    }

    private View compactIconBtn(int iconRes, View.OnClickListener click) {
        FrameLayout btn = new FrameLayout(this);
        btn.setBackground(LiquidGlass.mutedPill(this, 10, lightTheme));
        btn.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        btn.setClickable(true);
        ImageView iv = new ImageView(this);
        iv.setImageResource(iconRes);
        iv.setColorFilter(LiquidGlass.textPrimary(lightTheme));
        btn.addView(iv, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        btn.setOnClickListener(click);
        return btn;
    }

    private View compactTextIconBtn(int iconRes, String label, View.OnClickListener click) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(LiquidGlass.mutedPill(this, 10, lightTheme));
        btn.setPadding(dp(10), dp(6), dp(10), dp(6));
        btn.setMinimumHeight(dp(36));
        btn.setClickable(true);
        btn.addView(LiquidGlass.vectorIcon(this, iconRes, 16, LiquidGlass.textPrimary(lightTheme)));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12f);
        tv.setTextColor(LiquidGlass.textPrimary(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(5);
        btn.addView(tv, lp);
        btn.setOnClickListener(click);
        return btn;
    }

    private View spaceV(int heightDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(heightDp)));
        return v;
    }

    private View spaceH(int widthDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), 1));
        return v;
    }

    @Override
    public void onProStateChanged(boolean isPro) {
        rebuildUi();
    }

    @Override
    public void onBillingMessage(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (proManager != null) proManager.destroy();
        executor.shutdownNow();
    }
}
