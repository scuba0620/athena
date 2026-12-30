package com.limelight.binding.input.virtual_controller.cover;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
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

        /**
         * @param leftTrigger how hard LT is pressed, 0-255
         * @param rightTrigger how hard RT is pressed, 0-255
         */
        void onCoverButtonsChanged(int buttons, int leftTrigger, int rightTrigger);

        /** @param fingers x and y of each finger, as the player sees them */
        void onCoverFingersMoved(float[] fingers);
    }

    // Dim, because the panel faces away from the player and stays on for a long time
    private static final int OUTLINE_COLOR = 0xFF303030;
    private static final int PRESSED_COLOR = 0xFF40407A;

    private final Host host;
    private CoverLayout layout;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final CoverTouchTracker tracker = new CoverTouchTracker();
    private int buttons = CoverTriggerMapper.NONE;
    private int leftTrigger, rightTrigger;

    CoverTriggerView(Context context, Host host, CoverLayout layout, boolean slideTriggers,
                     boolean gradualTriggers) {
        super(context);
        this.host = host;
        this.layout = layout;
        tracker.setSlideTriggers(slideTriggers);
        tracker.setGradualTriggers(gradualTriggers);
        setBackgroundColor(Color.BLACK);
    }

    void setSlideTriggers(boolean slideTriggers) {
        tracker.setSlideTriggers(slideTriggers);
    }

    void setGradualTriggers(boolean gradualTriggers) {
        tracker.setGradualTriggers(gradualTriggers);
    }

    void setLayout(CoverLayout layout) {
        this.layout = layout;
        invalidate();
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

    private int getCoverRotation() {
        Display display = getDisplay();
        return display != null ? display.getRotation() : Surface.ROTATION_0;
    }

    private float[] toPlayer(MotionEvent event, int index) {
        return CoverTriggerMapper.toPlayer(
                event.getX(index) / Math.max(getWidth(), 1), event.getY(index) / Math.max(getHeight(), 1),
                getCoverRotation(), host.getInnerRotation());
    }

    private float[] toCover(float x, float y) {
        return CoverTriggerMapper.toCover(x, y, getCoverRotation(), host.getInnerRotation());
    }

    private void reportFingers(MotionEvent event) {
        int action = event.getActionMasked();
        boolean allUp = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
        int lifted = action == MotionEvent.ACTION_POINTER_UP ? event.getActionIndex() : -1;

        float[] fingers = new float[allUp ? 0 : (event.getPointerCount() - (lifted == -1 ? 0 : 1)) * 2];
        for (int i = 0, out = 0; out < fingers.length; i++) {
            if (i != lifted) {
                float[] point = toPlayer(event, i);
                fingers[out++] = point[0];
                fingers[out++] = point[1];
            }
        }
        host.onCoverFingersMoved(fingers);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int index = event.getActionIndex();
        reportFingers(event);

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tracker.clear();
                requestUnbufferedDispatch(event);
                // fall through
            case MotionEvent.ACTION_POINTER_DOWN:
                float[] point = toPlayer(event, index);
                tracker.down(event.getPointerId(index), point[0], point[1], layout);
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < event.getPointerCount(); i++) {
                    float[] moved = toPlayer(event, i);
                    tracker.move(event.getPointerId(i), moved[0], moved[1], layout);
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                tracker.up(event.getPointerId(index));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                tracker.clear();
                break;
            default:
                return true;
        }

        updateButtons();
        return true;
    }

    /** Forgets every finger without reporting it. Each has to lift and touch again to press. */
    void releaseAll() {
        tracker.clear();
        buttons = CoverTriggerMapper.NONE;
        leftTrigger = rightTrigger = 0;
        invalidate();
    }

    private void updateButtons() {
        int newButtons = tracker.getButtons(layout);
        int newLeft = tracker.getPressure(CoverTriggerMapper.LT, layout);
        int newRight = tracker.getPressure(CoverTriggerMapper.RT, layout);
        if (newButtons != buttons || newLeft != leftTrigger || newRight != rightTrigger) {
            buttons = newButtons;
            leftTrigger = newLeft;
            rightTrigger = newRight;
            host.onCoverButtonsChanged(buttons, leftTrigger, rightTrigger);
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float unit = Math.min(getWidth(), getHeight()) / 100f;
        for (int i = 0; i < CoverLayout.ZONE_COUNT; i++) {
            float[] zone = layout.getZone(i);
            float[] a = toCover(zone[CoverLayout.LEFT], zone[CoverLayout.TOP]);
            float[] b = toCover(zone[CoverLayout.RIGHT], zone[CoverLayout.BOTTOM]);
            float left = Math.min(a[0], b[0]) * getWidth() + unit;
            float top = Math.min(a[1], b[1]) * getHeight() + unit;
            float right = Math.max(a[0], b[0]) * getWidth() - unit;
            float bottom = Math.max(a[1], b[1]) * getHeight() - unit;
            int button = layout.getButton(i);
            boolean pressed = (buttons & button) != 0;

            paint.setStrokeWidth(unit / 2);
            paint.setColor(pressed ? PRESSED_COLOR : OUTLINE_COLOR);
            paint.setStyle(pressed ? Paint.Style.FILL : Paint.Style.STROKE);
            canvas.drawRect(left, top, right, bottom, paint);

            paint.setColor(OUTLINE_COLOR);
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(unit * 14);
            canvas.drawText(CoverTriggerMapper.label(button),
                    (left + right) / 2, (top + bottom) / 2 + unit * 5, paint);
        }
    }
}
