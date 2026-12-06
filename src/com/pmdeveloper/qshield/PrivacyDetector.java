package com.pmdeveloper.qshield;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PointF;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.FaceDetector;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetectorOptions;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 100% On-device detector for faces, phone/bank/card digits, license plates, and emails.
 * Combines GMS Play Services ML Kit (zero APK native bloat, 16KB safe) with built-in FaceDetector fallback.
 */
public final class PrivacyDetector {
    private static final Pattern DIGITS_SENSITIVE = Pattern.compile(".*(\\d[\\s\\-./]?){4,}.*");
    private static final Pattern EMAIL_OR_URL = Pattern.compile(".*(@|www\\.|http).*", Pattern.CASE_INSENSITIVE);
    private static final Pattern PLATE_LIKE = Pattern.compile("^[A-Z0-9]{2,4}[\\s\\-]?\\d{2,5}[A-Z]{0,3}$");

    private PrivacyDetector() {}

    public static List<PrivacyBox> detect(Context ctx, Bitmap bmp, boolean detectFaces, boolean detectSensitiveText) {
        List<PrivacyBox> results = new ArrayList<>();
        if (bmp == null || bmp.getWidth() <= 0 || bmp.getHeight() <= 0) return results;

        InputImage input = InputImage.fromBitmap(bmp, 0);
        int w = bmp.getWidth();
        int h = bmp.getHeight();

        if (detectFaces) {
            boolean mlKitFoundOrRan = false;
            try {
                FaceDetectorOptions opts = new FaceDetectorOptions.Builder()
                        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                        .setMinFaceSize(0.05f)
                        .build();
                com.google.mlkit.vision.face.FaceDetector detector = FaceDetection.getClient(opts);
                List<Face> faces = Tasks.await(detector.process(input), 5, TimeUnit.SECONDS);
                detector.close();
                mlKitFoundOrRan = true;
                if (faces != null) {
                    for (Face f : faces) {
                        RectF r = padBox(f.getBoundingBox(), 0.14f, w, h);
                        results.add(new PrivacyBox(r, PrivacyBox.KIND_FACE, true));
                    }
                }
            } catch (Throwable ignored) {
            }
            if (!mlKitFoundOrRan) {
                detectLegacyFaces(bmp, results);
            }
        }

        if (detectSensitiveText) {
            try {
                com.google.mlkit.vision.text.TextRecognizer recognizer =
                        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                Text visionText = Tasks.await(recognizer.process(input), 5, TimeUnit.SECONDS);
                recognizer.close();
                if (visionText != null) {
                    for (Text.TextBlock block : visionText.getTextBlocks()) {
                        for (Text.Line line : block.getLines()) {
                            String txt = line.getText() != null ? line.getText().trim() : "";
                            Rect box = line.getBoundingBox();
                            if (box != null && isSensitiveText(txt)) {
                                RectF r = padBox(box, 0.08f, w, h);
                                results.add(new PrivacyBox(r, PrivacyBox.KIND_TEXT, true));
                            }
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        return results;
    }

    static boolean isSensitiveText(String raw) {
        if (raw == null) return false;
        String t = raw.trim();
        if (t.length() < 4) return false;
        if (DIGITS_SENSITIVE.matcher(t).matches()) return true;
        if (EMAIL_OR_URL.matcher(t).matches()) return true;
        String upper = t.toUpperCase(Locale.US).replaceAll("\\s+", "");
        return upper.length() >= 5 && upper.length() <= 10 && PLATE_LIKE.matcher(upper).matches();
    }

    private static RectF padBox(Rect b, float padRatio, int maxW, int maxH) {
        float pw = b.width() * padRatio;
        float ph = b.height() * padRatio;
        return new RectF(
                Math.max(0f, b.left - pw),
                Math.max(0f, b.top - ph),
                Math.min(maxW, b.right + pw),
                Math.min(maxH, b.bottom + ph));
    }

    private static void detectLegacyFaces(Bitmap src, List<PrivacyBox> out) {
        try {
            int maxDim = 1024;
            float scale = Math.min(1f, (float) maxDim / Math.max(src.getWidth(), src.getHeight()));
            int sw = Math.max(2, (Math.round(src.getWidth() * scale)) & ~1);
            int sh = Math.max(2, Math.round(src.getHeight() * scale));
            Bitmap scaled = Bitmap.createScaledBitmap(src, sw, sh, true);
            Bitmap rgb565 = scaled.copy(Bitmap.Config.RGB_565, false);
            if (scaled != src) scaled.recycle();
            if (rgb565 == null) return;

            FaceDetector fd = new FaceDetector(sw, sh, 12);
            FaceDetector.Face[] faces = new FaceDetector.Face[12];
            int count = fd.findFaces(rgb565, faces);
            rgb565.recycle();
            float invX = src.getWidth() / (float) sw;
            float invY = src.getHeight() / (float) sh;
            PointF mid = new PointF();
            for (int i = 0; i < count; i++) {
                if (faces[i] == null) continue;
                faces[i].getMidPoint(mid);
                float eye = faces[i].eyesDistance();
                float halfW = eye * 1.45f * invX;
                float halfH = eye * 1.75f * invY;
                float cx = mid.x * invX;
                float cy = mid.y * invY;
                out.add(new PrivacyBox(new RectF(
                        Math.max(0f, cx - halfW),
                        Math.max(0f, cy - halfH * 0.85f),
                        Math.min(src.getWidth(), cx + halfW),
                        Math.min(src.getHeight(), cy + halfH * 1.15f)),
                        PrivacyBox.KIND_FACE, true));
            }
        } catch (Throwable ignored) {
        }
    }
}
