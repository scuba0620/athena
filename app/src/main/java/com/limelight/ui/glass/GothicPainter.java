package com.limelight.ui.glass;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** Paints the app's backdrop: a dark nave with a rose window lit from behind. */
final class GothicPainter {
    private static final int BONE = 0xE9E2D6;
    private static final int CRIMSON = 0xE0274A;
    private static final int VIOLET = 0x6B4DE0;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path path = new Path();
    private final Canvas canvas;
    private final float w, h, unit;

    GothicPainter(Canvas canvas, float width, float height) {
        this.canvas = canvas;
        w = width;
        h = height;
        unit = Math.min(width, height) / 1000f;
    }

    private static int argb(int rgb, float alpha) {
        return Math.round(alpha * 255) << 24 | rgb;
    }

    private void glow(float x, float y, float radius, int rgb, float alpha) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        paint.setShader(new RadialGradient(x, y, radius,
                new int[]{argb(rgb, alpha), argb(rgb, alpha * 0.35f), argb(rgb, 0)},
                new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
    }

    private void line(int rgb, float alpha, float width) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1, width * unit));
        paint.setColor(argb(rgb, alpha));
    }

    void paint() {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, 0, 0, h, 0xFF100D17, 0xFF050508, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        float roseX = w * 0.76f, roseY = h * 0.27f, rose = 390 * unit;
        glow(roseX, roseY, rose * 2.1f, CRIMSON, 0.42f);
        glow(w * 0.06f, h * 0.86f, 820 * unit, VIOLET, 0.34f);
        glow(w * 0.55f, h * 1.02f, 520 * unit, CRIMSON, 0.16f);

        arcade();
        rose(roseX, roseY, rose);

        // Darken towards the edges, so that text at the top and bottom stays readable
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, 0, 0, h * 0.22f, 0x99060509, 0x00060509, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h * 0.22f, paint);
        paint.setShader(null);
    }

    /** A pointed arch: two arcs that meet above the middle. */
    private void lancet(float cx, float base, float half, float spring, float point) {
        path.reset();
        path.moveTo(cx - half, base);
        path.lineTo(cx - half, spring);
        path.quadTo(cx - half, spring - (spring - point) * 0.62f, cx, point);
        path.quadTo(cx + half, spring - (spring - point) * 0.62f, cx + half, spring);
        path.lineTo(cx + half, base);
        canvas.drawPath(path, paint);
    }

    private void arcade() {
        int bays = Math.max(3, Math.round(w / (300 * unit)));
        float bay = w / bays;
        for (int i = 0; i < bays; i++) {
            float cx = bay * (i + 0.5f);
            float half = bay * 0.44f;
            float point = h * 0.40f, spring = h * 0.62f;
            for (int ring = 0; ring < 3; ring++) {
                line(BONE, 0.13f - ring * 0.03f, 2.2f - ring * 0.6f);
                float inset = ring * 14 * unit;
                lancet(cx, h, half - inset, spring, point + inset * 1.6f);
            }
            // Two lights and an oculus inside every arch
            line(BONE, 0.08f, 1.4f);
            float inner = half * 0.42f;
            lancet(cx - inner, h, inner * 0.86f, h * 0.74f, h * 0.62f);
            lancet(cx + inner, h, inner * 0.86f, h * 0.74f, h * 0.62f);
            canvas.drawCircle(cx, h * 0.565f, inner * 0.55f, paint);
        }
    }

    private void rose(float cx, float cy, float radius) {
        for (float ring : new float[]{1, 0.965f, 0.70f, 0.67f, 0.30f, 0.27f}) {
            line(BONE, 0.20f, ring > 0.9f ? 2.6f : 1.8f);
            canvas.drawCircle(cx, cy, radius * ring, paint);
        }

        int petals = 12;
        for (int i = 0; i < petals; i++) {
            canvas.save();
            canvas.rotate(360f * i / petals, cx, cy);

            // Panes of stained glass
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF000000);
            int pane = i % 2 == 0 ? CRIMSON : VIOLET;
            paint.setShader(new LinearGradient(cx, cy - radius * 0.32f, cx, cy - radius * 0.66f,
                    argb(pane, 0.30f), argb(pane, 0.06f), Shader.TileMode.CLAMP));
            petal(cx, cy, radius * 0.31f, radius * 0.66f, radius * 0.115f);
            canvas.drawPath(path, paint);

            line(BONE, 0.24f, 1.8f);
            canvas.drawPath(path, paint);

            line(BONE, 0.16f, 1.5f);
            canvas.drawLine(cx, cy - radius * 0.70f, cx, cy - radius * 0.965f, paint);
            canvas.rotate(180f / petals, cx, cy);
            float oculus = cy - radius * 0.83f;
            canvas.drawCircle(cx, oculus, radius * 0.115f, paint);
            for (int leaf = 0; leaf < 4; leaf++) {
                double angle = Math.PI / 2 * leaf;
                canvas.drawCircle(cx + (float) Math.cos(angle) * radius * 0.045f,
                        oculus + (float) Math.sin(angle) * radius * 0.045f, radius * 0.045f, paint);
            }
            canvas.restore();
        }

        // An astrolabe ring around it, for the machine in the cathedral
        for (int i = 0; i < 180; i++) {
            double angle = Math.PI * 2 * i / 180;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            float to = i % 15 == 0 ? 1.085f : i % 5 == 0 ? 1.06f : 1.045f;
            line(i % 15 == 0 ? CRIMSON : BONE, i % 15 == 0 ? 0.75f : 0.20f, i % 15 == 0 ? 2.6f : 1.3f);
            canvas.drawLine(cx + cos * radius * 1.03f, cy + sin * radius * 1.03f,
                    cx + cos * radius * to, cy + sin * radius * to, paint);
        }
        glow(cx, cy, radius * 0.34f, 0xFF8FA0, 0.50f);
        line(BONE, 0.45f, 2);
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI / 3 * i;
            canvas.drawCircle(cx + (float) Math.cos(angle) * radius * 0.12f,
                    cy + (float) Math.sin(angle) * radius * 0.12f, radius * 0.12f, paint);
        }
    }

    private void petal(float cx, float cy, float from, float to, float half) {
        path.reset();
        path.moveTo(cx, cy - from);
        path.quadTo(cx - half * 1.1f, cy - (from + (to - from) * 0.45f), cx - half, cy - (from + (to - from) * 0.66f));
        path.quadTo(cx - half * 0.85f, cy - (from + (to - from) * 0.88f), cx, cy - to);
        path.quadTo(cx + half * 0.85f, cy - (from + (to - from) * 0.88f), cx + half, cy - (from + (to - from) * 0.66f));
        path.quadTo(cx + half * 1.1f, cy - (from + (to - from) * 0.45f), cx, cy - from);
        path.close();
    }
}
