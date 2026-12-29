package com.limelight.binding.input.virtual_controller.cover;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.SparseIntArray;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

import com.limelight.LimeLog;

/** The four shoulder button zones shown on the cover screen. */
@SuppressLint("ViewConstructor")
class CoverTriggerView extends View {
    interface Host {
        int getInnerRotation();

        void onCoverButtonsChanged(int buttons);
    }

    private static final float SIDE = CoverTriggerMapper.SIDE_FRACTION;

    // Dim, because the panel faces away from the player and stays on for a long time
    private static final int OUTLINE_COLOR = 0xFF303030;
    private static final int PRESSED_COLOR = 0xFF40407A;

    private final Host host;
    private final boolean swapShoulders;
    private final boolean swapSides;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Pointer ID -> zone. A finger keeps the zone that it landed in until it lifts, so drifting
    // on a surface that the player can't see doesn't let go of a held trigger.
    private final SparseIntArray pointers = new SparseIntArray();
    private int buttons = CoverTriggerMapper.NONE;

    CoverTriggerView(Context context, Host host, boolean swapShoulders, boolean swapSides) {
        super(context);
        this.host = host;
        this.swapShoulders = swapShoulders;
        this.swapSides = swapSides;
        setBackgroundColor(Color.BLACK);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(this::keepFocusOnStream);
    }

    /** Touching the cover must not take key or pointer capture focus from the stream. */
    private void keepFocusOnStream() {
        View root = getRootView();
        ViewGroup.LayoutParams params = root.getLayoutParams();
        if (!isAttachedToWindow() || !(params instanceof WindowManager.LayoutParams)) {
            return;
        }

        ((WindowManager.LayoutParams) params).flags |=
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE |
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        try {
            ((WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE))
                    .updateViewLayout(root, params);
        } catch (RuntimeException e) {
            // The buttons still work without this
            LimeLog.warning("Unable to update cover screen window: " + e);
        }
    }

    private int zoneAt(float x, float y) {
        Display display = getDisplay();
        return CoverTriggerMapper.zoneAt(x, y,
                display != null ? display.getRotation() : Surface.ROTATION_0,
                host.getInnerRotation(), swapShoulders, swapSides);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int index = event.getActionIndex();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pointers.clear();
                requestUnbufferedDispatch(event);
                // fall through
            case MotionEvent.ACTION_POINTER_DOWN:
                if (getWidth() > 0 && getHeight() > 0) {
                    pointers.put(event.getPointerId(index),
                            zoneAt(event.getX(index) / getWidth(), event.getY(index) / getHeight()));
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                pointers.delete(event.getPointerId(index));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pointers.clear();
                break;
            default:
                return true;
        }

        updateButtons();
        return true;
    }

    private void updateButtons() {
        int newButtons = CoverTriggerMapper.NONE;
        for (int i = 0; i < pointers.size(); i++) {
            newButtons |= pointers.valueAt(i);
        }

        if (newButtons != buttons) {
            buttons = newButtons;
            host.onCoverButtonsChanged(buttons);
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // The untouchable strip runs along the axis that separates the player's hands
        boolean sidesAlongX = zoneAt(0.5f, 0.25f) == CoverTriggerMapper.NONE;

        for (int side = 0; side < 2; side++) {
            for (int half = 0; half < 2; half++) {
                float sideStart = side == 0 ? 0 : 1 - SIDE;
                float halfStart = half * 0.5f;
                if (sidesAlongX) {
                    drawZone(canvas, sideStart, halfStart, sideStart + SIDE, halfStart + 0.5f);
                } else {
                    drawZone(canvas, halfStart, sideStart, halfStart + 0.5f, sideStart + SIDE);
                }
            }
        }
    }

    private void drawZone(Canvas canvas, float left, float top, float right, float bottom) {
        int zone = zoneAt((left + right) / 2, (top + bottom) / 2);
        float unit = Math.min(getWidth(), getHeight()) / 100f;
        float x1 = left * getWidth() + unit;
        float y1 = top * getHeight() + unit;
        float x2 = right * getWidth() - unit;
        float y2 = bottom * getHeight() - unit;

        paint.setStrokeWidth(unit / 2);
        paint.setColor((buttons & zone) != 0 ? PRESSED_COLOR : OUTLINE_COLOR);
        paint.setStyle((buttons & zone) != 0 ? Paint.Style.FILL : Paint.Style.STROKE);
        canvas.drawRect(x1, y1, x2, y2, paint);

        paint.setColor(OUTLINE_COLOR);
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(unit * 14);
        canvas.drawText(label(zone), (x1 + x2) / 2, (y1 + y2) / 2 + unit * 5, paint);
    }

    private static String label(int zone) {
        switch (zone) {
            case CoverTriggerMapper.LB: return "LB";
            case CoverTriggerMapper.RB: return "RB";
            case CoverTriggerMapper.LT: return "LT";
            case CoverTriggerMapper.RT: return "RT";
            default: return "";
        }
    }
}
