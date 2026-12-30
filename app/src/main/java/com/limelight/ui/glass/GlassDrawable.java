package com.limelight.ui.glass;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;

import com.limelight.LimeLog;

/** A view background made of glass. Use {@link Glass} to put it on a view. */
public class GlassDrawable extends Drawable {
    private static final int FOCUS_COLOR = 0xFFFF5C7A;

    private static boolean shaderFailed;

    private final Context context;
    private final float dp;
    private final float cornerRadius;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private GlassStyle style;
    private GlassBackdrop backdrop = GothicBackdrop.INSTANCE;
    private View source;
    private GlassRenderer renderer;

    private boolean pressed, focused;
    private float touchX, touchY, glow;
    private ValueAnimator glowAnimator;

    GlassDrawable(Context context, GlassStyle style, float cornerRadiusDp) {
        this.context = context;
        this.style = style;
        dp = context.getResources().getDisplayMetrics().density;
        cornerRadius = cornerRadiusDp * dp;
    }

    void setStyle(GlassStyle style) {
        if (this.style != style) {
            this.style = style;
            invalidateSelf();
        }
    }

    public void setBackdrop(GlassBackdrop backdrop) {
        this.backdrop = backdrop;
        invalidateSelf();
    }

    /** The view that the glass floats above. It must not contain the glass itself. */
    void setSource(View source) {
        this.source = source;
        invalidateSelf();
    }

    View getSource() {
        return source;
    }

    private float getRadius() {
        return Math.min(cornerRadius, Math.min(getBounds().width(), getBounds().height()) / 2f);
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        float width = getBounds().width(), height = getBounds().height();
        if (width <= 0 || height <= 0) {
            return;
        }

        boolean drawn = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && canvas.isHardwareAccelerated() &&
                getCallback() instanceof View && prepareRenderer()) {
            View view = (View) getCallback();
            renderer.setShape(width, height, getRadius(), style, dp);
            renderer.setLighting(GlassLight.INSTANCE.getX(), GlassLight.INSTANCE.getY(), touchX, touchY, glow);
            if (source != null) {
                renderer.drawOverView(canvas, view, backdrop, source, width, height, style, dp);
                drawn = true;
            } else {
                drawn = renderer.drawOver(canvas, view, backdrop, width, height);
            }
        }
        if (!drawn) {
            drawPlain(canvas, width, height);
        }

        if (focused) {
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.5f * dp);
            paint.setColor(FOCUS_COLOR);
            rect.set(1.25f * dp, 1.25f * dp, width - 1.25f * dp, height - 1.25f * dp);
            canvas.drawRoundRect(rect, getRadius(), getRadius(), paint);
        }
    }

    /** @return false if this device can't run the shader */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private boolean prepareRenderer() {
        if (renderer == null && !shaderFailed) {
            try {
                renderer = new GlassRenderer();
            } catch (RuntimeException e) {
                shaderFailed = true;
                LimeLog.warning("Glass falls back to its plain look: " + e.getMessage());
            }
        }
        return renderer != null;
    }

    /** Smoked glass without the bending, for Android 12 and older. */
    private void drawPlain(Canvas canvas, float width, float height) {
        float radius = getRadius();
        rect.set(0, 0, width, height);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(0xD9000000 | style.color);
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setColor(0xFF000000);
        paint.setShader(new LinearGradient(0, 0, 0, height,
                pressed ? 0x40FFFFFF : 0x1FFFFFFF, 0x05FFFFFF, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp);
        paint.setShader(new LinearGradient(0, 0, width, height,
                new int[]{0x80FFFFFF, 0x14FFFFFF, 0x4DFFFFFF}, null, Shader.TileMode.CLAMP));
        rect.inset(dp / 2, dp / 2);
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setShader(null);
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(@NonNull int[] states) {
        boolean nowPressed = false, nowFocused = false;
        for (int state : states) {
            nowPressed |= state == android.R.attr.state_pressed;
            nowFocused |= state == android.R.attr.state_focused;
        }

        boolean changed = nowFocused != focused;
        focused = nowFocused;
        if (nowPressed != pressed) {
            pressed = nowPressed;
            changed = true;
            if (glowAnimator != null) {
                glowAnimator.cancel();
            }
            glowAnimator = ValueAnimator.ofFloat(glow, pressed ? 1 : 0);
            glowAnimator.setDuration(pressed ? 120 : 380);
            glowAnimator.setInterpolator(new DecelerateInterpolator());
            glowAnimator.addUpdateListener(animator -> {
                glow = (float) animator.getAnimatedValue();
                invalidateSelf();
            });
            glowAnimator.start();
        }
        if (changed) {
            invalidateSelf();
        }
        return changed;
    }

    @Override
    public void setHotspot(float x, float y) {
        touchX = x;
        touchY = y;
        if (pressed) {
            invalidateSelf();
        }
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        // Follows the view and its window, so the light stops when the app goes to the background
        if (visible) {
            GlassLight.INSTANCE.add(context, this);
        } else {
            GlassLight.INSTANCE.remove(this);
        }
        return super.setVisible(visible, restart);
    }

    @Override
    public void getOutline(@NonNull Outline outline) {
        outline.setRoundRect(getBounds(), getRadius());
        outline.setAlpha(1);
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter colorFilter) {}

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
