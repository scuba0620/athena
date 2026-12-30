package com.limelight.ui.glass;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import com.limelight.R;

/** A glass surface for layouts, with app:glassStyle and app:glassRadius. */
public class GlassLayout extends FrameLayout {
    public GlassLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        TypedArray values = context.obtainStyledAttributes(attrs, R.styleable.GlassLayout);
        GlassStyle style = GlassStyle.values()[values.getInt(R.styleable.GlassLayout_glassStyle, 0)];
        float radius = values.getDimension(R.styleable.GlassLayout_glassRadius, 0) /
                getResources().getDisplayMetrics().density;
        values.recycle();
        Glass.apply(this, style, radius);
        // Lists inside must not stick out of the rounded corners
        setClipToOutline(true);
        if (isClickable()) {
            Glass.makeSpringy(this, 1.03f);
        }
    }
}
