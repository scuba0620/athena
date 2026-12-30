package com.limelight.ui.glass;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.view.View;

/** The backdrop of every screen outside a stream. It never moves, so it's painted once per size. */
public final class GothicBackdrop implements GlassBackdrop {
    public static final GothicBackdrop INSTANCE = new GothicBackdrop();

    private static final int BLUR_SCALE = 6;

    private Bitmap sharp;
    private Bitmap blurred;

    private GothicBackdrop() {}

    private void prepare(int width, int height) {
        if (sharp != null && sharp.getWidth() == width && sharp.getHeight() == height) {
            return;
        }

        sharp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        new GothicPainter(new Canvas(sharp), width, height).paint();

        int w = Math.max(1, width / BLUR_SCALE), h = Math.max(1, height / BLUR_SCALE);
        blurred = Bitmap.createScaledBitmap(sharp, w, h, true).copy(Bitmap.Config.ARGB_8888, true);
        int[] pixels = new int[w * h];
        blurred.getPixels(pixels, 0, w, 0, 0, w, h);
        BoxBlur.blur(pixels, w, h, 1);
        blurred.setPixels(pixels, 0, w, 0, 0, w, h);
    }

    Bitmap getSharp(int width, int height) {
        prepare(Math.max(1, width), Math.max(1, height));
        return sharp;
    }

    @Override
    public Bitmap getBlurred() {
        return blurred;
    }

    @Override
    public void getBlurredToView(View view, Matrix out) {
        View root = view.getRootView();
        prepare(Math.max(1, root.getWidth()), Math.max(1, root.getHeight()));
        int[] location = new int[2];
        view.getLocationInWindow(location);
        out.setScale(sharp.getWidth() / (float) blurred.getWidth(), sharp.getHeight() / (float) blurred.getHeight());
        out.postTranslate(-location[0], -location[1]);
    }

    @Override
    public void drawBehind(View view, Canvas canvas) {
        View root = view.getRootView();
        int[] location = new int[2];
        view.getLocationInWindow(location);
        canvas.drawBitmap(getSharp(root.getWidth(), root.getHeight()), -location[0], -location[1], (Paint) null);
    }
}
