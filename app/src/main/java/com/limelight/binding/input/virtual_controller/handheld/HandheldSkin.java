package com.limelight.binding.input.virtual_controller.handheld;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Draws the handheld layout: the body, the screen frame and every control. */
public final class HandheldSkin {
    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;

    private final int bodyTop, bodyBottom;
    private final int control, onControl;
    private final int accent;
    // A, B, X, Y
    private final int[] faceLabels;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final Typeface typeface = Typeface.create("sans-serif-medium", Typeface.BOLD);

    private HandheldSkin(int bodyTop, int bodyBottom, int control, int onControl, int accent, int... faceLabels) {
        this.bodyTop = bodyTop;
        this.bodyBottom = bodyBottom;
        this.control = control;
        this.onControl = onControl;
        this.accent = accent;
        this.faceLabels = faceLabels;
    }

    public static HandheldSkin create(String name) {
        switch (name) {
            case "obsidian":
                return new HandheldSkin(0xFF101012, 0xFF000000, 0xFF131316, 0xFFE4E8EF, 0xFFDDE2EA,
                        0xFFE4E8EF, 0xFFE4E8EF, 0xFFE4E8EF, 0xFFE4E8EF);
            case "pearl":
                return new HandheldSkin(0xFFF1F1EE, 0xFFD3D4D3, 0xFF34363B, 0xFFE9EAEC, 0xFF2F7DE1,
                        0xFFE9EAEC, 0xFFE9EAEC, 0xFFE9EAEC, 0xFFE9EAEC);
            case "ocean":
                return new HandheldSkin(0xFF2C6E8F, 0xFF174A66, 0xFF10212C, 0xFFD6E9F2, 0xFFFFB454,
                        0xFFD6E9F2, 0xFFD6E9F2, 0xFFD6E9F2, 0xFFD6E9F2);
            case "coral":
                return new HandheldSkin(0xFFE8705F, 0xFFC24E44, 0xFF2B2024, 0xFFF9E4DD, 0xFFFFD166,
                        0xFFF9E4DD, 0xFFF9E4DD, 0xFFF9E4DD, 0xFFF9E4DD);
            default:
                return new HandheldSkin(0xFF34373F, 0xFF1E2026, 0xFF14151A, 0xFFC9CCD6, 0xFF8C8CFF,
                        0xFF79C98A, 0xFFE8807C, 0xFF7FAAF0, 0xFFE9C46A);
        }
    }

    private static int mix(int from, int to, float amount) {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = (from >>> shift) & 0xFF;
            int b = (to >>> shift) & 0xFF;
            out |= Math.round(a + (b - a) * amount) << shift;
        }
        return out;
    }

    private static int alpha(int color, float alpha) {
        return (Math.round(alpha * 255) << 24) | (color & 0xFFFFFF);
    }

    private Paint fill(int color) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        return paint;
    }

    private Paint vertical(float top, float bottom, int from, int to) {
        fill(BLACK).setShader(new LinearGradient(0, top, 0, bottom, from, to, Shader.TileMode.CLAMP));
        return paint;
    }

    private Paint radial(float x, float y, float radius, int[] colors, float[] stops) {
        fill(BLACK).setShader(new RadialGradient(x, y, radius, colors, stops, Shader.TileMode.CLAMP));
        return paint;
    }

    private Paint stroke(int color, float width) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setColor(color);
        return paint;
    }

    private void text(Canvas canvas, String text, float x, float y, float size, int color) {
        fill(color);
        paint.setTypeface(typeface);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size);
        canvas.drawText(text, x, y - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private RectF rect(float left, float top, float right, float bottom) {
        rect.set(left, top, right, bottom);
        return rect;
    }

    /** The body and screen frame, with a hole where the stream shows through. */
    void drawShell(Canvas canvas, HandheldLayout layout, boolean speaker) {
        float[] screen = layout.screen;
        float[] bezel = layout.bezel;
        float unit = layout.width / 2184f;
        float screenRadius = 18 * unit;
        float bezelRadius = 40 * unit;

        // Body, all around the frame
        path.reset();
        path.setFillType(Path.FillType.EVEN_ODD);
        path.addRect(0, 0, layout.width, layout.height, Path.Direction.CW);
        path.addRoundRect(rect(screen[0], screen[1], screen[2], screen[3]), screenRadius, screenRadius, Path.Direction.CW);
        canvas.drawPath(path, vertical(0, layout.height, bodyTop, bodyBottom));

        // The frame catches light on its lower edge, like glass set into the body
        path.reset();
        path.setFillType(Path.FillType.EVEN_ODD);
        path.addRoundRect(rect(bezel[0], bezel[1], bezel[2], bezel[3]), bezelRadius, bezelRadius, Path.Direction.CW);
        path.addRoundRect(rect(screen[0], screen[1], screen[2], screen[3]), screenRadius, screenRadius, Path.Direction.CW);
        canvas.drawPath(path, vertical(bezel[1], bezel[3], 0xFF050506, 0xFF15161A));
        rect(bezel[0], bezel[1], bezel[2], bezel[3]).inset(unit, unit);
        paint.setShader(null);
        stroke(BLACK, 2 * unit).setShader(new LinearGradient(0, bezel[1], 0, bezel[3],
                alpha(BLACK, 0.5f), alpha(WHITE, 0.35f), Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, bezelRadius, bezelRadius, paint);

        paint.setLetterSpacing(0.35f);
        text(canvas, "ATHENA", (bezel[0] + bezel[2]) / 2, (screen[3] + bezel[3]) / 2, 21 * unit, 0xFF7E818C);
        paint.setLetterSpacing(0);

        // Shadow that the frame casts on the deck
        canvas.drawRect(0, bezel[3], layout.width, bezel[3] + 26 * unit,
                vertical(bezel[3], bezel[3] + 26 * unit, alpha(BLACK, 0.22f), alpha(BLACK, 0)));

        if (!speaker) {
            return;
        }

        // Speaker
        float[] grille = layout.grille;
        int slots = 7;
        float slotWidth = 9 * layout.scale;
        for (int i = 0; i < slots; i++) {
            float x = grille[0] + (grille[2] - grille[0]) * i / (slots - 1);
            float shorter = Math.abs(i - (slots - 1) / 2f) * 7 * layout.scale;
            rect(x - slotWidth / 2, grille[1] + shorter, x + slotWidth / 2, grille[3] - shorter);
            canvas.drawRoundRect(rect, slotWidth / 2, slotWidth / 2, fill(alpha(BLACK, 0.5f)));
            rect.offset(0, 2 * layout.scale);
            canvas.drawRoundRect(rect, slotWidth / 2, slotWidth / 2, stroke(alpha(WHITE, 0.10f), layout.scale));
        }
    }

    /** A raised key with its shadow, sunk in a little while it's pressed. */
    private void key(Canvas canvas, float left, float top, float right, float bottom, float radius,
                     boolean pressed, float unit) {
        // The gap around the key
        rect(left - 5 * unit, top - 5 * unit, right + 5 * unit, bottom + 5 * unit);
        canvas.drawRoundRect(rect, radius + 5 * unit, radius + 5 * unit,
                vertical(rect.top, rect.bottom, alpha(BLACK, 0.55f), alpha(BLACK, 0.25f)));
        canvas.drawRoundRect(rect, radius + 5 * unit, radius + 5 * unit, stroke(alpha(WHITE, 0.07f), 1.5f * unit));

        rect(left, top, right, bottom);
        if (pressed) {
            canvas.drawRoundRect(rect, radius, radius, vertical(top, bottom,
                    mix(control, BLACK, 0.35f), mix(control, accent, 0.35f)));
            canvas.drawRoundRect(rect, radius, radius, stroke(accent, 4 * unit));
        } else {
            canvas.drawRoundRect(rect, radius, radius, vertical(top, bottom,
                    mix(control, WHITE, 0.20f), mix(control, BLACK, 0.12f)));
            rect.inset(1.5f * unit, 1.5f * unit);
            stroke(BLACK, 2.5f * unit).setShader(new LinearGradient(0, top, 0, bottom,
                    alpha(WHITE, 0.30f), alpha(WHITE, 0.02f), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
    }

    public void drawButton(Canvas canvas, int id, String label, boolean pressed, float w, float h) {
        int labelColor = pressed ? WHITE : onControl;
        switch (id) {
            case HandheldLayout.A:
            case HandheldLayout.B:
            case HandheldLayout.X:
            case HandheldLayout.Y: {
                float size = Math.min(w, h);
                float unit = size / 150;
                float radius = 65 * unit;
                key(canvas, w / 2 - radius, h / 2 - radius, w / 2 + radius, h / 2 + radius, radius, pressed, unit);
                if (!pressed) {
                    // Slightly domed
                    canvas.drawCircle(w / 2, h / 2, radius * 0.86f, radial(w / 2, h / 2 - radius * 0.5f, radius * 1.3f,
                            new int[]{alpha(WHITE, 0.10f), alpha(WHITE, 0)}, new float[]{0, 1}));
                }
                int face = "ABXY".indexOf(label);
                text(canvas, label, w / 2, h / 2, 64 * unit,
                        pressed || face < 0 ? labelColor : faceLabels[face]);
                break;
            }
            case HandheldLayout.GUIDE: {
                float unit = Math.min(w, h) / 104;
                float radius = 40 * unit;
                key(canvas, w / 2 - radius, h / 2 - radius, w / 2 + radius, h / 2 + radius, radius, pressed, unit);
                canvas.drawCircle(w / 2, h / 2, 17 * unit, stroke(pressed ? WHITE : accent, 5 * unit));
                canvas.drawCircle(w / 2, h / 2, 5 * unit, fill(pressed ? WHITE : accent));
                break;
            }
            case HandheldLayout.BACK:
            case HandheldLayout.START: {
                float unit = Math.min(w / 140, h / 80);
                float halfWidth = w / 2 - 14 * unit, halfHeight = Math.min(h / 2 - 14 * unit, 27 * unit);
                key(canvas, w / 2 - halfWidth, h / 2 - halfHeight, w / 2 + halfWidth, h / 2 + halfHeight,
                        halfHeight, pressed, unit);
                paint.setStrokeCap(Paint.Cap.ROUND);
                if (id == HandheldLayout.START) {
                    stroke(labelColor, 4 * unit);
                    for (int line = -1; line <= 1; line++) {
                        canvas.drawLine(w / 2 - 14 * unit, h / 2 + line * 10 * unit,
                                w / 2 + 14 * unit, h / 2 + line * 10 * unit, paint);
                    }
                } else {
                    rect(w / 2 - 14 * unit, h / 2 - 12 * unit, w / 2 + 5 * unit, h / 2 + 4 * unit);
                    canvas.drawRoundRect(rect, 3 * unit, 3 * unit, stroke(labelColor, 4 * unit));
                    rect(w / 2 - 5 * unit, h / 2 - 4 * unit, w / 2 + 14 * unit, h / 2 + 12 * unit);
                    canvas.drawRoundRect(rect, 3 * unit, 3 * unit, fill(labelColor));
                }
                paint.setStrokeCap(Paint.Cap.BUTT);
                break;
            }
            case HandheldLayout.KEYBOARD: {
                float unit = Math.min(w / 130, h / 90);
                key(canvas, w / 2 - 55 * unit, h / 2 - 34 * unit, w / 2 + 55 * unit, h / 2 + 34 * unit,
                        34 * unit, pressed, unit);
                keyboardGlyph(canvas, w / 2, h / 2, unit, labelColor);
                break;
            }
            case HandheldLayout.TOUCHPAD: {
                float unit = Math.min(w / 470, h / 200);
                key(canvas, 8 * unit, 8 * unit, w - 8 * unit, h - 8 * unit, 26 * unit, pressed, unit);
                break;
            }
            default: {
                // Shoulder and stick buttons
                float unit = Math.min(w / 150, h / 90);
                float radius = Math.min(26 * unit, h / 2 - 8 * unit);
                key(canvas, 8 * unit, 8 * unit, w - 8 * unit, h - 8 * unit, radius, pressed, unit);
                text(canvas, label, w / 2, h / 2, 34 * unit, labelColor);
                break;
            }
        }
    }

    private void keyboardGlyph(Canvas canvas, float x, float y, float unit, int color) {
        rect(x - 25 * unit, y - 16 * unit, x + 25 * unit, y + 16 * unit);
        canvas.drawRoundRect(rect, 5 * unit, 5 * unit, stroke(color, 3.5f * unit));
        fill(color);
        for (int i = 0; i < 8; i++) {
            canvas.drawCircle(x + (i % 4 - 1.5f) * 10 * unit, y + (i / 4 * 8 - 7) * unit, 2.2f * unit, paint);
        }
        rect(x - 10 * unit, y + 7 * unit, x + 10 * unit, y + 10.5f * unit);
        canvas.drawRoundRect(rect, 1.7f * unit, 1.7f * unit, paint);
    }

    private void gamepadGlyph(Canvas canvas, float x, float y, float unit, int color) {
        rect(x - 27 * unit, y - 16 * unit, x + 27 * unit, y + 16 * unit);
        canvas.drawRoundRect(rect, 16 * unit, 16 * unit, stroke(color, 3.5f * unit));
        canvas.drawLine(x - 19 * unit, y, x - 7 * unit, y, stroke(color, 3.5f * unit));
        canvas.drawLine(x - 13 * unit, y - 6 * unit, x - 13 * unit, y + 6 * unit, paint);
        fill(color);
        canvas.drawCircle(x + 9 * unit, y + 4 * unit, 3 * unit, paint);
        canvas.drawCircle(x + 17 * unit, y - 4 * unit, 3 * unit, paint);
    }

    /** A key of the keyboard that takes the place of the gamepad's controls. */
    void drawKey(Canvas canvas, HandheldKeys.Key key, float left, float top, float right, float bottom,
                 boolean pressed, float unit) {
        float gap = 7 * unit;
        left += gap;
        top += gap;
        right -= gap;
        bottom -= gap;
        float radius = 15 * unit;
        key(canvas, left, top, right, bottom, radius, pressed, unit * 0.6f);
        if (!key.types && !pressed) {
            canvas.drawRoundRect(rect(left, top, right, bottom), radius, radius, fill(alpha(BLACK, 0.28f)));
        }

        float x = (left + right) / 2, y = (top + bottom) / 2;
        int color = pressed ? WHITE : key.types ? onControl : alpha(onControl, 0.82f);
        if (key.code == HandheldKeys.GAMEPAD) {
            gamepadGlyph(canvas, x, y, unit, pressed ? WHITE : accent);
        } else if (key.shifted != null) {
            // As on a real keycap, with the Shift character above
            text(canvas, key.shifted, x, y - 19 * unit, 27 * unit, alpha(color, 0.6f));
            text(canvas, key.label, x, y + 17 * unit, 36 * unit, color);
        } else {
            text(canvas, key.label, x, y, (key.label.length() == 1 ? 42 : key.label.length() > 3 ? 25 : 28) * unit, color);
        }
    }

    /** @param x and y are how far the stick is pushed, from -1 to 1 */
    public void drawStick(Canvas canvas, float w, float h, float x, float y, boolean touched, boolean clicked) {
        float cx = w / 2, cy = h / 2;
        float unit = Math.min(w, h) / 340;

        // The socket
        float socket = 158 * unit;
        canvas.drawCircle(cx, cy, socket, vertical(cy - socket, cy + socket, alpha(BLACK, 0.45f), alpha(BLACK, 0.18f)));
        canvas.drawCircle(cx, cy, socket, stroke(alpha(WHITE, 0.08f), 2 * unit));
        float bowl = 146 * unit;
        canvas.drawCircle(cx, cy, bowl, radial(cx, cy, bowl, new int[]{mix(control, BLACK, 0.7f),
                mix(control, BLACK, 0.55f), mix(control, BLACK, 0.2f)}, new float[]{0, 0.7f, 1}));
        if (touched) {
            canvas.drawCircle(cx, cy, bowl, stroke(clicked ? WHITE : accent, 4 * unit));
        }

        // The cap, with a shadow that shifts as it tilts
        float px = cx + x * 58 * unit, py = cy + y * 58 * unit;
        float cap = 98 * unit;
        float shadow = cap * 1.28f;
        float shadowX = px - x * 10 * unit, shadowY = py + (14 - y * 10) * unit;
        canvas.drawCircle(shadowX, shadowY, shadow, radial(shadowX, shadowY, shadow,
                new int[]{alpha(BLACK, 0.7f), alpha(BLACK, 0.6f), alpha(BLACK, 0)}, new float[]{0, 0.7f, 1}));
        canvas.drawCircle(px, py, cap, vertical(py - cap, py + cap, mix(control, WHITE, 0.30f), mix(control, BLACK, 0.25f)));

        // Grip marks around the rim
        stroke(alpha(BLACK, 0.45f), 3.5f * unit);
        for (int i = 0; i < 48; i++) {
            double angle = Math.PI * 2 * i / 48;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
            canvas.drawLine(px + cos * cap * 0.86f, py + sin * cap * 0.86f, px + cos * cap * 0.97f, py + sin * cap * 0.97f, paint);
        }

        // Concave top: dark at the top, light at the bottom
        float dish = cap * 0.80f;
        canvas.drawCircle(px, py, dish, vertical(py - dish, py + dish, mix(control, BLACK, 0.30f), mix(control, WHITE, 0.20f)));
        canvas.drawCircle(px, py, dish, stroke(alpha(WHITE, 0.08f), 2 * unit));
    }

    private void cross(float cx, float cy, float arm, float half, float radius) {
        path.reset();
        path.setFillType(Path.FillType.WINDING);
        path.addRoundRect(rect(cx - half, cy - arm, cx + half, cy + arm), radius, radius, Path.Direction.CW);
        path.addRoundRect(rect(cx - arm, cy - half, cx + arm, cy + half), radius, radius, Path.Direction.CW);
    }

    /** @param direction DigitalPad.DIGITAL_PAD_DIRECTION_* flags */
    public void drawDpad(Canvas canvas, float w, float h, int direction) {
        float cx = w / 2, cy = h / 2;
        float unit = Math.min(w, h) / 300;
        float arm = 134 * unit, half = 47 * unit;

        canvas.drawCircle(cx, cy, 147 * unit, vertical(0, h, alpha(BLACK, 0.28f), alpha(BLACK, 0.10f)));
        canvas.drawCircle(cx, cy, 147 * unit, stroke(alpha(WHITE, 0.07f), 2 * unit));

        cross(cx, cy + 5 * unit, arm + 4 * unit, half + 4 * unit, 18 * unit);
        canvas.drawPath(path, fill(alpha(BLACK, 0.55f)));
        cross(cx, cy, arm, half, 14 * unit);
        canvas.drawPath(path, vertical(cy - arm, cy + arm, mix(control, WHITE, 0.24f), mix(control, BLACK, 0.10f)));

        // The dip in the middle
        canvas.drawCircle(cx, cy, 30 * unit, vertical(cy - 30 * unit, cy + 30 * unit,
                mix(control, BLACK, 0.35f), mix(control, WHITE, 0.16f)));

        // Left, up, right, down
        for (int i = 0; i < 4; i++) {
            boolean pressed = (direction & (1 << i)) != 0;
            canvas.save();
            canvas.rotate(90 * (i - 1), cx, cy);
            if (pressed) {
                rect(cx - half, cy - arm, cx + half, cy - half);
                canvas.drawRoundRect(rect, 14 * unit, 14 * unit, fill(alpha(accent, 0.45f)));
            }
            path.reset();
            path.moveTo(cx, cy - 112 * unit);
            path.lineTo(cx + 17 * unit, cy - 86 * unit);
            path.lineTo(cx - 17 * unit, cy - 86 * unit);
            path.close();
            canvas.drawPath(path, fill(pressed ? WHITE : alpha(onControl, 0.75f)));
            canvas.restore();
        }
    }
}
