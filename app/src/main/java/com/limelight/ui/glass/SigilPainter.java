package com.limelight.ui.glass;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

/** Paints the app's backdrop: a chrome cybersigil on black. */
final class SigilPainter {
    // Every blade follows a curve and tapers to a point at both ends:
    // {start x, y, first control x, y, second control x, y, end x, y, half of the widest part}.
    // The sigil's axis is at x=0.
    private static final float[][] SPINE = {
            {0, -1.420f, 0, -0.700f, 0, -0.500f, 0, 0.100f, 0.020f},
            {0, -0.300f, 0, 0.300f, 0, 0.700f, 0, 1.750f, 0.026f},
            {0, -0.340f, 0, -0.160f, 0, -0.020f, 0, 0.200f, 0.052f}
    };
    // Drawn on both sides of the axis
    private static final float[][] BLADES = {
            {-0.160f, 0.520f, 0.100f, 0.200f, 0.620f, -0.100f, 0.200f, -1.100f, 0.024f},
            {-0.100f, -0.620f, 0.200f, -0.300f, 0.520f, 0.240f, 0.100f, 0.960f, 0.024f},
            {-0.220f, 0.100f, 0.160f, 0.160f, 0.600f, -0.240f, 0.520f, -0.980f, 0.020f},
            {0.020f, -0.060f, 0.520f, 0.100f, 1.020f, -0.060f, 1.520f, -0.860f, 0.030f},
            {0.030f, 0.040f, 0.500f, 0.260f, 1.120f, 0.180f, 1.860f, -0.360f, 0.028f},
            {0.040f, 0.140f, 0.440f, 0.440f, 0.960f, 0.460f, 1.460f, 0.100f, 0.024f},
            {0.300f, 0.020f, 0.660f, -0.100f, 0.920f, -0.360f, 0.980f, -0.920f, 0.018f},
            {0.020f, 0.220f, 0.400f, 0.440f, 0.620f, 0.800f, 0.340f, 1.360f, 0.024f},
            {0.100f, 0.340f, 0.600f, 0.560f, 0.920f, 0.740f, 0.940f, 1.120f, 0.018f},
            {0.020f, 0.460f, 0.200f, 0.720f, 0.240f, 1.020f, 0.120f, 1.440f, 0.016f},
            {0.020f, -0.400f, 0.100f, -0.700f, 0.120f, -0.960f, 0.070f, -1.340f, 0.014f},
            {0.060f, -0.440f, 0.340f, -0.620f, 0.400f, -0.960f, 0.320f, -1.360f, 0.016f},
            {0.340f, -0.300f, 0.100f, -0.360f, -0.020f, -0.100f, 0.220f, 0.060f, 0.014f},
            {0.420f, 0.340f, 0.120f, 0.420f, -0.020f, 0.240f, 0.160f, 0.040f, 0.014f},
            {0.481f, -0.011f, 0.647f, -0.042f, 0.729f, 0.027f, 0.861f, 0.058f, 0.011f},
            {0.756f, -0.092f, 0.912f, -0.173f, 0.941f, -0.279f, 1.034f, -0.388f, 0.011f},
            {1.033f, -0.271f, 1.138f, -0.365f, 1.215f, -0.362f, 1.312f, -0.400f, 0.011f},
            {1.187f, -0.417f, 1.271f, -0.512f, 1.274f, -0.575f, 1.309f, -0.655f, 0.011f},
            {0.443f, 0.150f, 0.598f, 0.157f, 0.660f, 0.087f, 0.772f, 0.043f, 0.011f},
            {0.758f, 0.140f, 0.938f, 0.109f, 1.032f, 0.172f, 1.181f, 0.199f, 0.011f},
            {1.062f, 0.068f, 1.214f, 0.015f, 1.257f, -0.070f, 1.356f, -0.152f, 0.011f},
            {1.386f, -0.067f, 1.505f, -0.129f, 1.573f, -0.114f, 1.667f, -0.130f, 0.011f},
            {0.519f, 0.353f, 0.673f, 0.372f, 0.726f, 0.447f, 0.830f, 0.506f, 0.011f},
            {0.840f, 0.360f, 0.986f, 0.335f, 1.035f, 0.268f, 1.132f, 0.212f, 0.011f},
            {1.052f, 0.312f, 1.164f, 0.271f, 1.218f, 0.295f, 1.298f, 0.295f, 0.011f},
            {0.378f, 0.552f, 0.446f, 0.691f, 0.534f, 0.717f, 0.623f, 0.797f, 0.011f},
            {0.463f, 0.806f, 0.470f, 0.954f, 0.405f, 1.012f, 0.364f, 1.117f, 0.011f},
            {0.661f, 0.638f, 0.770f, 0.728f, 0.774f, 0.807f, 0.824f, 0.899f, 0.011f},
            {0.829f, 0.800f, 0.892f, 0.902f, 0.950f, 0.917f, 1.013f, 0.966f, 0.011f},
            {0.327f, -0.175f, 0.358f, -0.320f, 0.426f, -0.366f, 0.486f, -0.461f, 0.011f},
            {0.355f, -0.529f, 0.339f, -0.662f, 0.288f, -0.709f, 0.247f, -0.796f, 0.011f},
            {0.425f, -0.302f, 0.479f, -0.432f, 0.550f, -0.463f, 0.620f, -0.539f, 0.011f},
            {0.793f, -0.339f, 0.858f, -0.448f, 0.920f, -0.466f, 0.988f, -0.522f, 0.011f},
            {0.341f, -0.886f, 0.354f, -1.005f, 0.399f, -1.043f, 0.435f, -1.115f, 0.011f}
    };

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path path = new Path();
    private final Canvas canvas;
    private final float w, h;

    SigilPainter(Canvas canvas, float width, float height) {
        this.canvas = canvas;
        w = width;
        h = height;
    }

    void paint() {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(0xFF000000);
        canvas.drawRect(0, 0, w, h, paint);

        boolean wide = w > h * 0.9f;
        float x = w * (wide ? 0.70f : 0.56f), y = h * (wide ? 0.47f : 0.42f);
        float size = wide ? h * 0.36f : Math.min(h * 0.26f, w * 0.52f);

        // A cold light behind it, so that black isn't just flat
        paint.setColor(0xFF000000);
        paint.setShader(new RadialGradient(x, y, size * 2.1f, new int[]{0x2E9FB4D0, 0x12708298, 0x00000000},
                new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);

        // An echo of the sigil, far larger and barely there
        sigil(x, y, size * 2.3f, 0x12, 0.55f);
        sigil(x, y, size, 0xC0, 1);

        // Darken the top, so that titles stay readable
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, 0, 0, h * 0.2f, 0xB3000000, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h * 0.2f, paint);
        paint.setShader(null);
    }

    private void sigil(float x, float y, float size, int alpha, float thickness) {
        // Chrome is a bright sky, a dark horizon and a bright ground
        int a = alpha << 24;
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, y - size * 1.45f, 0, y + size * 1.75f,
                new int[]{a | 0x3C414C, a | 0xD9DEE8, a | 0x6D7482, a | 0xF4F7FC, a | 0x2A2D35},
                new float[]{0, 0.30f, 0.45f, 0.58f, 1}, Shader.TileMode.CLAMP));
        for (float[] blade : SPINE) {
            blade(blade, x, y, size, thickness);
        }
        for (float[] blade : BLADES) {
            blade(blade, x, y, size, thickness);
            canvas.save();
            canvas.scale(-1, 1, x, y);
            blade(blade, x, y, size, thickness);
            canvas.restore();
        }
        paint.setShader(null);
    }

    private void blade(float[] b, float x, float y, float size, float thickness) {
        // Pushes the control points apart, at right angles to the curve
        float ax = b[4] - b[0], ay = b[5] - b[1], bx = b[6] - b[2], by = b[7] - b[3];
        float al = Math.max((float) Math.hypot(ax, ay), 0.001f), bl = Math.max((float) Math.hypot(bx, by), 0.001f);
        float half = b[8] * thickness;
        float anx = -ay / al * half, any = ax / al * half, bnx = -by / bl * half, bny = bx / bl * half;

        path.reset();
        path.moveTo(x + b[0] * size, y + b[1] * size);
        path.cubicTo(x + (b[2] + anx) * size, y + (b[3] + any) * size,
                x + (b[4] + bnx) * size, y + (b[5] + bny) * size, x + b[6] * size, y + b[7] * size);
        path.cubicTo(x + (b[4] - bnx) * size, y + (b[5] - bny) * size,
                x + (b[2] - anx) * size, y + (b[3] - any) * size, x + b[0] * size, y + b[1] * size);
        path.close();
        canvas.drawPath(path, paint);
    }
}
