package com.pmdeveloper.qshield;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;

/**
 * Swiss Minimalist Ceramic Light / Carbon Dark design tokens + single Electric Indigo accent.
 */
public final class LiquidGlass {
    public static final int ACCENT = Color.parseColor("#4F46E5");
    public static final int ACCENT_DARK = Color.parseColor("#6366F1");

    private LiquidGlass() {}

    public static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public static int accent(boolean light) {
        return light ? ACCENT : ACCENT_DARK;
    }

    public static int textPrimary(boolean light) {
        return light ? Color.parseColor("#0F172A") : Color.parseColor("#FAFAFA");
    }

    public static int textMuted(boolean light) {
        return light ? Color.parseColor("#64748B") : Color.parseColor("#A1A1AA");
    }

    public static int hairline(boolean light) {
        return light ? Color.parseColor("#E2E8F0") : Color.parseColor("#27272A");
    }

    public static Drawable canvasBackdrop(boolean light) {
        return new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                light
                        ? new int[]{Color.parseColor("#D8F6FA"), Color.parseColor("#E4E4FE"), Color.parseColor("#C6C5FA")}
                        : new int[]{Color.parseColor("#0A0D1C"), Color.parseColor("#121530"), Color.parseColor("#0B192E")});
    }

    private static Drawable smoothLayered(Context ctx, int radiusDp, GradientDrawable.Orientation orient, int[] fills, int sheenCol) {
        int r = dp(ctx, radiusDp);
        GradientDrawable body = new GradientDrawable(orient, fills);
        body.setCornerRadius(r);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{sheenCol, Color.TRANSPARENT, Color.TRANSPARENT});
        sheen.setCornerRadius(r);
        return new LayerDrawable(new Drawable[]{body, sheen});
    }

    public static Drawable surface(Context ctx, int radiusDp, boolean light, int accentTint, boolean interactive) {
        int r = Math.max(radiusDp, 16);
        int rPx = dp(ctx, r);
        int[] fills;
        if (accentTint != 0) {
            int cr = Color.red(accentTint), cg = Color.green(accentTint), cb = Color.blue(accentTint);
            int top = blendOver(light ? Color.WHITE : Color.parseColor("#1D1B38"), cr, cg, cb, light ? 0.08f : 0.16f);
            int bot = blendOver(light ? Color.parseColor("#EEF0FF") : Color.parseColor("#14132A"), cr, cg, cb, light ? 0.14f : 0.20f);
            fills = new int[]{Color.argb(light ? 236 : 226, Color.red(top), Color.green(top), Color.blue(top)),
                    Color.argb(light ? 214 : 212, Color.red(bot), Color.green(bot), Color.blue(bot))};
        } else {
            fills = light
                    ? new int[]{Color.parseColor("#ECFFFFFF"), Color.parseColor("#CCF3F2FF"), Color.parseColor("#BEE8E6FD")}
                    : new int[]{Color.parseColor("#E224224A"), Color.parseColor("#DA1B193C"), Color.parseColor("#D614122D")};
        }
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TOP_BOTTOM,
                fills, light ? Color.parseColor("#6EFFFFFF") : Color.parseColor("#26FFFFFF"));
        if (!interactive) return body;
        int rippleColor = light ? Color.argb(24, 15, 23, 42) : Color.argb(32, 255, 255, 255);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), body, mask);
    }

    public static Drawable modalSurface(Context ctx, int radiusDp, boolean light) {
        return smoothLayered(ctx, Math.max(radiusDp, 24), GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#FAFFFFFF"), Color.parseColor("#F5F4F2FF"), Color.parseColor("#F2ECEBFF")}
                        : new int[]{Color.parseColor("#FA19173D"), Color.parseColor("#F8141230"), Color.parseColor("#F6100E26")},
                light ? Color.parseColor("#58FFFFFF") : Color.parseColor("#22FFFFFF"));
    }

    public static Drawable solidPill(Context ctx, int radiusDp, int fillColor) {
        int r = Math.max(radiusDp, 22);
        int rPx = dp(ctx, r);
        int[] fills = (fillColor == ACCENT || fillColor == ACCENT_DARK)
                ? new int[]{Color.parseColor("#9EA3F7"), Color.parseColor("#7367F0"), Color.parseColor("#4F46E5")}
                : new int[]{fillColor, fillColor, Color.argb(248,
                        Math.max(0, Color.red(fillColor) - 22),
                        Math.max(0, Color.green(fillColor) - 22),
                        Math.max(0, Color.blue(fillColor) - 16))};
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TL_BR, fills, Color.parseColor("#44FFFFFF"));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        return new RippleDrawable(ColorStateList.valueOf(Color.argb(48, 255, 255, 255)), body, mask);
    }

    public static Drawable mutedPill(Context ctx, int radiusDp, boolean light) {
        int r = Math.max(radiusDp, 22);
        int rPx = dp(ctx, r);
        Drawable body = smoothLayered(ctx, r, GradientDrawable.Orientation.TOP_BOTTOM,
                light
                        ? new int[]{Color.parseColor("#F2FFFFFF"), Color.parseColor("#DCF0EEFF"), Color.parseColor("#CCE6E3FC")}
                        : new int[]{Color.parseColor("#DE2A2858"), Color.parseColor("#D6201D46"), Color.parseColor("#CE181637")},
                light ? Color.parseColor("#64FFFFFF") : Color.parseColor("#24FFFFFF"));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(rPx);
        int ripple = light ? Color.argb(22, 15, 23, 42) : Color.argb(32, 255, 255, 255);
        return new RippleDrawable(ColorStateList.valueOf(ripple), body, mask);
    }

    public static void applyButtonDepth(View v, boolean primary, boolean light) {
        v.setElevation(dp(v.getContext(), primary ? 11 : 8));
        if (Build.VERSION.SDK_INT >= 28) {
            int sc = primary
                    ? Color.parseColor("#664F46E5")
                    : (light ? Color.parseColor("#42B3A9DE") : Color.parseColor("#6600000A"));
            v.setOutlineAmbientShadowColor(sc);
            v.setOutlineSpotShadowColor(sc);
        }
    }

    public static void attachPressScale(View v) {
        v.setOnTouchListener((view, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                view.animate().scaleX(0.975f).scaleY(0.975f).setDuration(100).start();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
            return false;
        });
    }

    public static Drawable iconBadge(Context ctx, int radiusDp, boolean light, int tint) {
        int rPx = dp(ctx, radiusDp);
        GradientDrawable gd = new GradientDrawable();
        int cr = Color.red(tint), cg = Color.green(tint), cb = Color.blue(tint);
        int base = light ? Color.WHITE : Color.parseColor("#18181B");
        gd.setColor(blendOver(base, cr, cg, cb, light ? 0.12f : 0.22f));
        gd.setCornerRadius(rPx);
        return gd;
    }

    public static ImageView vectorIcon(Context ctx, int resId, int sizeDp, int tintColor) {
        ImageView iv = new ImageView(ctx);
        iv.setImageResource(resId);
        iv.setColorFilter(tintColor);
        int px = dp(ctx, sizeDp);
        iv.setLayoutParams(new android.widget.LinearLayout.LayoutParams(px, px));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    private static int blendOver(int base, int r, int g, int b, float a) {
        int br = Color.red(base), bg = Color.green(base), bb = Color.blue(base);
        return Color.rgb(
                Math.round(br * (1f - a) + r * a),
                Math.round(bg * (1f - a) + g * a),
                Math.round(bb * (1f - a) + b * a));
    }
}
