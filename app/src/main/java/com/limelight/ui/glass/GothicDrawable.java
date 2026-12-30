package com.limelight.ui.glass;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** The window background, used from drawable-v24/gothic_backdrop.xml. */
public class GothicDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

    @Override
    public void draw(Canvas canvas) {
        if (!getBounds().isEmpty()) {
            canvas.drawBitmap(GothicBackdrop.INSTANCE.getSharp(getBounds().width(), getBounds().height()),
                    getBounds().left, getBounds().top, paint);
        }
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter colorFilter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
