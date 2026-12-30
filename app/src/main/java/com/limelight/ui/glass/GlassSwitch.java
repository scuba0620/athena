package com.limelight.ui.glass;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** An on/off indicator. The row around it takes the touches. */
public class GlassSwitch extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp = getResources().getDisplayMetrics().density;
    private float position;
    private boolean on;

    public GlassSwitch(Context context, boolean on) {
        super(context);
        this.on = on;
        position = on ? 1 : 0;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setOn(boolean on) {
        if (this.on == on) {
            return;
        }
        this.on = on;
        ValueAnimator animator = ValueAnimator.ofFloat(position, on ? 1 : 0);
        animator.setDuration(220);
        animator.addUpdateListener(a -> {
            position = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension((int) (50 * dp), (int) (30 * dp));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), r = h / 2;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x4D000000);
        canvas.drawRoundRect(0, 0, w, h, r, r, paint);
        paint.setColor(Math.round(position * 255) << 24 | 0xDDE2EA);
        canvas.drawRoundRect(0, 0, w, h, r, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp);
        paint.setColor(0x59FFFFFF);
        canvas.drawRoundRect(dp / 2, dp / 2, w - dp / 2, h - dp / 2, r, r, paint);
        paint.setStyle(Paint.Style.FILL);
        // A black knob once the track is chrome
        int shade = Math.round(0xE6 + (0x08 - 0xE6) * position);
        paint.setColor(0xFF000000 | shade << 16 | shade << 8 | shade);
        canvas.drawCircle(r + (w - h) * position, r, r - 4 * dp, paint);
    }
}
