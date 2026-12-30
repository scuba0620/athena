package com.limelight.binding.input.virtual_controller.handheld;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** A full keyboard in place of the gamepad's controls. */
@SuppressLint("ViewConstructor")
class HandheldKeyboardView extends View {
    private static final long REPEAT_DELAY_MS = 420;
    private static final long REPEAT_INTERVAL_MS = 40;

    private final HandheldSkin skin;
    private final float scale;
    private final Runnable onGamepad;
    private final HandheldKeys keys = new HandheldKeys();
    private final HandheldKeyState state;
    private final SparseArray<HandheldKeys.Key> pointers = new SparseArray<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private HandheldKeys.Key repeating;

    private final Runnable repeat = new Runnable() {
        @Override
        public void run() {
            if (repeating != null) {
                state.repeat(repeating.code);
                handler.postDelayed(this, REPEAT_INTERVAL_MS);
            }
        }
    };

    HandheldKeyboardView(Context context, HandheldSkin skin, float scale,
                         HandheldKeyState.Output output, Runnable onGamepad) {
        super(context);
        this.skin = skin;
        this.scale = scale;
        this.onGamepad = onGamepad;
        state = new HandheldKeyState(output);
    }

    private float getMargin() {
        return 14 * scale;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float margin = getMargin();
        float width = getWidth() - 2 * margin, height = getHeight() - 2 * margin;
        for (HandheldKeys.Key key : keys.getKeys()) {
            boolean pressed = state.isDown(key.code) || pointers.indexOfValue(key) >= 0;
            skin.drawKey(canvas, key, margin + key.left * width, margin + key.top * height,
                    margin + key.right * width, margin + key.bottom * height, pressed, scale);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int index = event.getActionIndex();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestUnbufferedDispatch(event);
                // fall through
            case MotionEvent.ACTION_POINTER_DOWN: {
                float margin = getMargin();
                HandheldKeys.Key key = keys.keyAt((event.getX(index) - margin) / (getWidth() - 2 * margin),
                        (event.getY(index) - margin) / (getHeight() - 2 * margin));
                pointers.put(event.getPointerId(index), key);
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (key.code != HandheldKeys.GAMEPAD) {
                    state.press(key.code, event.getEventTime());
                    startRepeating(key);
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_UP: {
                HandheldKeys.Key key = pointers.get(event.getPointerId(index));
                pointers.remove(event.getPointerId(index));
                if (key == null) {
                    break;
                }
                if (key == repeating) {
                    stopRepeating();
                }
                if (key.code == HandheldKeys.GAMEPAD) {
                    // Not while handling a touch, because this view goes away
                    post(onGamepad);
                } else if (pointers.indexOfValue(key) < 0) {
                    state.release(key.code, event.getEventTime());
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                releaseAll();
                break;
            default:
                return true;
        }
        invalidate();
        return true;
    }

    private void startRepeating(HandheldKeys.Key key) {
        stopRepeating();
        boolean modifier = key.code == HandheldKeys.SHIFT || key.code == HandheldKeys.RIGHT_SHIFT ||
                key.code == HandheldKeys.CTRL || key.code == HandheldKeys.ALT || key.code == HandheldKeys.WIN;
        if (!modifier) {
            repeating = key;
            handler.postDelayed(repeat, REPEAT_DELAY_MS);
        }
    }

    private void stopRepeating() {
        repeating = null;
        handler.removeCallbacks(repeat);
    }

    private void releaseAll() {
        stopRepeating();
        pointers.clear();
        state.releaseAll();
        invalidate();
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) {
            releaseAll();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        releaseAll();
        super.onDetachedFromWindow();
    }
}
