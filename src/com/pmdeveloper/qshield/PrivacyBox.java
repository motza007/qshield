package com.pmdeveloper.qshield;

import android.graphics.RectF;

/**
 * Single privacy redaction region inside normalized image coordinates [0..1] or bitmap pixels.
 */
public class PrivacyBox {
    public static final int KIND_FACE = 1;
    public static final int KIND_TEXT = 2;
    public static final int KIND_CUSTOM = 3;

    public static final int STYLE_MOSAIC = 0;
    public static final int STYLE_BLUR = 1;
    public static final int STYLE_BAR = 2;

    public final RectF rect;
    public final int kind;
    public boolean active;

    public PrivacyBox(RectF rect, int kind, boolean active) {
        this.rect = new RectF(rect);
        this.kind = kind;
        this.active = active;
    }
}
