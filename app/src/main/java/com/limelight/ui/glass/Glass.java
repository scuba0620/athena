package com.limelight.ui.glass;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.OvershootInterpolator;
import android.widget.TextView;

import androidx.core.content.res.ResourcesCompat;

import com.limelight.R;

/** Turns ordinary views into glass. */
public final class Glass {
    public static final int TEXT = 0xFFF2F4F8;
    public static final int TEXT_DIM = 0xFFA8ADB8;
    /** On polished glass, which is bright. */
    public static final int TEXT_ON_ACCENT = 0xFF08080A;

    /** A corner radius that always ends up as a capsule. */
    public static final float CAPSULE = 1000;

    private Glass() {}

    public static GlassDrawable apply(View view, GlassStyle style, float cornerRadiusDp) {
        GlassDrawable glass = new GlassDrawable(view.getContext(), style, cornerRadiusDp);
        int left = view.getPaddingLeft(), top = view.getPaddingTop();
        int right = view.getPaddingRight(), bottom = view.getPaddingBottom();
        view.setBackground(glass);
        view.setPadding(left, top, right, bottom);
        follow(view, glass);
        return glass;
    }

    public static void setStyle(GlassDrawable glass, GlassStyle style) {
        glass.setStyle(style);
    }

    /** Glass that floats above another view and bends whatever scrolls beneath it. */
    public static GlassDrawable applyFloating(View view, GlassStyle style, float cornerRadiusDp, View source) {
        GlassDrawable glass = apply(view, style, cornerRadiusDp);
        glass.setSource(source);
        view.setElevation(14 * view.getResources().getDisplayMetrics().density);
        return glass;
    }

    /** What's seen through the glass depends on where it is, so it's drawn again when that changes. */
    private static void follow(View view, GlassDrawable glass) {
        ViewTreeObserver.OnPreDrawListener listener = new ViewTreeObserver.OnPreDrawListener() {
            private final int[] location = new int[2];
            private int lastX, lastY;

            @Override
            public boolean onPreDraw() {
                view.getLocationInWindow(location);
                View source = glass.getSource();
                if (location[0] != lastX || location[1] != lastY || (source != null && source.isDirty())) {
                    lastX = location[0];
                    lastY = location[1];
                    view.invalidate();
                }
                return true;
            }
        };
        View.OnAttachStateChangeListener attach = new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                if (v.getBackground() == glass) {
                    v.getViewTreeObserver().addOnPreDrawListener(listener);
                }
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(listener);
                GlassLight.INSTANCE.remove(glass);
            }
        };
        view.addOnAttachStateChangeListener(attach);
        if (view.isAttachedToWindow()) {
            attach.onViewAttachedToWindow(view);
        }
    }

    /** Glass swells a little under a finger, then settles back. */
    @SuppressLint("ClickableViewAccessibility")
    public static void makeSpringy(View view, float pressedScale) {
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(pressedScale).scaleY(pressedScale).setDuration(120)
                            .setInterpolator(null).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1).scaleY(1).setDuration(420)
                            .setInterpolator(new OvershootInterpolator(2.2f)).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    public static Typeface getDisplayTypeface(Context context) {
        return ResourcesCompat.getFont(context, R.font.grenze_gotisch);
    }

    public static void setDisplayFont(TextView text) {
        text.setTypeface(getDisplayTypeface(text.getContext()));
    }
}
