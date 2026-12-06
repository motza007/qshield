package com.pmdeveloper.qshield;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Interactive privacy canvas opening zoomed-out to fit the entire image (KAIZEN-008)
 * with 1-tap toggle per detected region and touch-drag custom box creation.
 */
public class RedactionCanvasView extends View {
    public interface Listener {
        void onBoxesChanged(int activeCount);
    }

    private Bitmap sourceBitmap;
    private final List<PrivacyBox> boxes = new ArrayList<>();
    private int style = PrivacyBox.STYLE_MOSAIC;
    private boolean fitOverview = true;
    private Listener listener;

    private final Paint imgPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint activeStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inactiveStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint draftStroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float drawLeft, drawTop, drawScale = 1f;
    private float downX, downY, curX, curY;
    private boolean draggingNewBox = false;
    private int hitBoxIdx = -1;

    public RedactionCanvasView(Context context) {
        super(context);
        activeStroke.setStyle(Paint.Style.STROKE);
        activeStroke.setStrokeWidth(LiquidGlass.dp(context, 2));
        activeStroke.setColor(Color.parseColor("#4F46E5"));

        inactiveStroke.setStyle(Paint.Style.STROKE);
        inactiveStroke.setStrokeWidth(LiquidGlass.dp(context, 1));
        inactiveStroke.setColor(Color.parseColor("#94A3B8"));
        inactiveStroke.setPathEffect(new DashPathEffect(new float[]{12f, 8f}, 0f));

        draftStroke.setStyle(Paint.Style.STROKE);
        draftStroke.setStrokeWidth(LiquidGlass.dp(context, 2));
        draftStroke.setColor(Color.parseColor("#6366F1"));
        draftStroke.setPathEffect(new DashPathEffect(new float[]{10f, 6f}, 0f));
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public void setData(Bitmap bmp, List<PrivacyBox> initialBoxes) {
        this.sourceBitmap = bmp;
        this.boxes.clear();
        if (initialBoxes != null) this.boxes.addAll(initialBoxes);
        invalidate();
        notifyCount();
    }

    public void setStyle(int style) {
        this.style = style;
        invalidate();
    }

    public void setFitOverview(boolean fitOverview) {
        this.fitOverview = fitOverview;
        requestLayout();
        invalidate();
    }

    public boolean isFitOverview() {
        return fitOverview;
    }

    public List<PrivacyBox> getBoxes() {
        return boxes;
    }

    public int getActiveCount() {
        int n = 0;
        for (PrivacyBox b : boxes) if (b.active) n++;
        return n;
    }

    public boolean undoLastCustom() {
        for (int i = boxes.size() - 1; i >= 0; i--) {
            if (boxes.get(i).kind == PrivacyBox.KIND_CUSTOM) {
                boxes.remove(i);
                invalidate();
                notifyCount();
                return true;
            }
        }
        return false;
    }

    public void addCenteredBox() {
        if (sourceBitmap == null) return;
        float w = sourceBitmap.getWidth();
        float h = sourceBitmap.getHeight();
        float bw = w * 0.28f;
        float bh = h * 0.14f;
        boxes.add(new PrivacyBox(new RectF((w - bw) / 2f, (h - bh) / 2f, (w + bw) / 2f, (h + bh) / 2f),
                PrivacyBox.KIND_CUSTOM, true));
        invalidate();
        notifyCount();
    }

    private void notifyCount() {
        if (listener != null) listener.onBoxesChanged(getActiveCount());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (sourceBitmap == null || sourceBitmap.isRecycled()) return;

        int vw = getWidth();
        int vh = getHeight();
        int bw = sourceBitmap.getWidth();
        int bh = sourceBitmap.getHeight();
        if (vw <= 0 || vh <= 0 || bw <= 0 || bh <= 0) return;

        float fitScale = Math.min((float) vw / bw, (float) vh / bh);
        drawScale = fitOverview ? fitScale : Math.max(fitScale * 1.45f, 1.0f);
        float dw = bw * drawScale;
        float dh = bh * drawScale;
        drawLeft = (vw - dw) / 2f;
        drawTop = (vh - dh) / 2f;

        canvas.save();
        canvas.translate(drawLeft, drawTop);
        canvas.scale(drawScale, drawScale);

        canvas.drawBitmap(sourceBitmap, 0f, 0f, imgPaint);
        for (PrivacyBox b : boxes) {
            if (b.active) {
                PrivacyRedactor.applyBox(canvas, sourceBitmap, b.rect, style, imgPaint);
                canvas.drawRoundRect(b.rect, 8f / drawScale, 8f / drawScale, activeStroke);
            } else {
                canvas.drawRoundRect(b.rect, 8f / drawScale, 8f / drawScale, inactiveStroke);
            }
        }
        canvas.restore();

        if (draggingNewBox) {
            RectF preview = new RectF(
                    Math.min(downX, curX), Math.min(downY, curY),
                    Math.max(downX, curX), Math.max(downY, curY));
            canvas.drawRect(preview, draftStroke);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (sourceBitmap == null) return false;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);

        float x = event.getX();
        float y = event.getY();
        float imgX = (x - drawLeft) / drawScale;
        float imgY = (y - drawTop) / drawScale;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = curX = x;
                downY = curY = y;
                hitBoxIdx = findBoxAt(imgX, imgY);
                draggingNewBox = false;
                return true;

            case MotionEvent.ACTION_MOVE:
                curX = x;
                curY = y;
                if (Math.hypot(curX - downX, curY - downY) > LiquidGlass.dp(getContext(), 12)) {
                    draggingNewBox = true;
                    invalidate();
                }
                return true;

            case MotionEvent.ACTION_UP:
                curX = x;
                curY = y;
                if (draggingNewBox) {
                    draggingNewBox = false;
                    float left = Math.max(0f, (Math.min(downX, curX) - drawLeft) / drawScale);
                    float top = Math.max(0f, (Math.min(downY, curY) - drawTop) / drawScale);
                    float right = Math.min(sourceBitmap.getWidth(), (Math.max(downX, curX) - drawLeft) / drawScale);
                    float bottom = Math.min(sourceBitmap.getHeight(), (Math.max(downY, curY) - drawTop) / drawScale);
                    if (right - left > 12f && bottom - top > 12f) {
                        boxes.add(new PrivacyBox(new RectF(left, top, right, bottom), PrivacyBox.KIND_CUSTOM, true));
                        notifyCount();
                    }
                    invalidate();
                } else if (hitBoxIdx >= 0 && hitBoxIdx < boxes.size()) {
                    PrivacyBox b = boxes.get(hitBoxIdx);
                    b.active = !b.active;
                    invalidate();
                    notifyCount();
                }
                return true;
        }
        return super.onTouchEvent(event);
    }

    private int findBoxAt(float imgX, float imgY) {
        float pad = 16f / Math.max(0.25f, drawScale);
        for (int i = boxes.size() - 1; i >= 0; i--) {
            RectF r = boxes.get(i).rect;
            if (imgX >= r.left - pad && imgX <= r.right + pad
                    && imgY >= r.top - pad && imgY <= r.bottom + pad) {
                return i;
            }
        }
        return -1;
    }
}
