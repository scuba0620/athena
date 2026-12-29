package com.limelight.binding.input.virtual_controller.cover;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.limelight.R;

/**
 * Edits the cover screen buttons on the inner screen.
 *
 * The preview is drawn directly in front of the cover screen at its real size, so a button in the
 * preview is right above the finger that presses it. Touching the back shows where that finger is.
 */
@SuppressLint("ViewConstructor")
class CoverLayoutEditor extends FrameLayout {
    interface Listener {
        void onLayoutChanged();

        void onSave();

        void onCancel();
    }

    private static final int BACKGROUND_COLOR = 0xF0101014;
    private static final int COVER_COLOR = 0xFF1C1C24;
    private static final int ZONE_COLOR = 0xFF3A3A4C;
    private static final int PRESSED_COLOR = 0xFF7272ED;
    private static final int SELECTED_COLOR = 0xFFFFFFFF;
    private static final int OUTLINE_COLOR = 0xFF8A8A9C;
    private static final int FINGER_COLOR = 0xFFFFC04D;

    private final CoverLayout layout;
    private final Listener listener;
    private final LinearLayout panel;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF preview = new RectF();
    private final RectF rect = new RectF();
    private final int[] location = new int[2];
    private final float dp;

    private int pressedButtons;
    private float[] fingers = new float[0];

    private int selected = -1;
    private boolean resizing, resizeRight, resizeBottom;
    private float downX, downY;
    private float[] dragStart;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int displayId) {}

        @Override
        public void onDisplayRemoved(int displayId) {}

        @Override
        public void onDisplayChanged(int displayId) {
            // Turning the device upside down doesn't cause a new layout by itself
            requestLayout();
            invalidate();
        }
    };

    CoverLayoutEditor(Context context, CoverLayout layout, Listener listener) {
        super(context);
        this.layout = layout;
        this.listener = listener;
        dp = getResources().getDisplayMetrics().density;

        setBackgroundColor(BACKGROUND_COLOR);
        setWillNotDraw(false);
        setElevation(24 * dp);

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding((int) (24 * dp), 0, (int) (24 * dp), 0);

        TextView help = new TextView(context);
        help.setText(R.string.cover_editor_help);
        help.setTextColor(SELECTED_COLOR);
        help.setTextSize(16);
        panel.addView(help);

        LinearLayout buttons = new LinearLayout(context);
        buttons.addView(button(R.string.cover_editor_save, listener::onSave));
        buttons.addView(button(R.string.cover_editor_cancel, listener::onCancel));
        buttons.addView(button(R.string.cover_editor_reset, () -> {
            layout.reset();
            selected = -1;
            changed();
        }));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        params.topMargin = (int) (16 * dp);
        panel.addView(buttons, params);

        addView(panel, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
    }

    private Button button(int text, Runnable action) {
        Button button = new Button(getContext());
        button.setText(text);
        button.setFocusable(false);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    void setPressedButtons(int buttons) {
        pressedButtons = buttons;
        invalidate();
    }

    /** @param fingers x and y of each finger on the cover screen, as the player sees them */
    void setFingers(float[] fingers) {
        this.fingers = fingers;
        invalidate();
    }

    private void changed() {
        listener.onLayoutChanged();
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getContext().getSystemService(DisplayManager.class)
                .registerDisplayListener(displayListener, new Handler(Looper.getMainLooper()));
    }

    @Override
    protected void onDetachedFromWindow() {
        getContext().getSystemService(DisplayManager.class).unregisterDisplayListener(displayListener);
        super.onDetachedFromWindow();
    }

    private void updatePreview() {
        Display display = getDisplay();
        float[] part = CoverTriggerMapper.coveredPart(
                display != null ? display.getRotation() : Surface.ROTATION_0);

        // Relative to the whole screen, not to this view, to line up with the cover screen
        Point size = new Point(getWidth(), getHeight());
        if (display != null) {
            display.getRealSize(size);
        }
        getLocationOnScreen(location);
        preview.set(part[0] * size.x - location[0], part[1] * size.y - location[1],
                part[2] * size.x - location[0], part[3] * size.y - location[1]);
        preview.intersect(0, 0, getWidth(), getHeight());
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);

        // The panel gets the half of the screen that the preview doesn't use
        Display display = getDisplay();
        float[] part = CoverTriggerMapper.coveredPart(
                display != null ? display.getRotation() : Surface.ROTATION_0);
        int width = (int) (getMeasuredWidth() * (part[2] - part[0] < 1 ? 0.5f : 1));
        int height = (int) (getMeasuredHeight() * (part[3] - part[1] < 1 ? 0.5f : 1));
        panel.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.AT_MOST));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        updatePreview();

        float freeLeft = 0, freeTop = 0, freeRight = getWidth(), freeBottom = getHeight();
        if (preview.width() < getWidth() * 0.75f) {
            if (preview.centerX() < getWidth() / 2f) {
                freeLeft = preview.right;
            } else {
                freeRight = preview.left;
            }
        } else if (preview.centerY() < getHeight() / 2f) {
            freeTop = preview.bottom;
        } else {
            freeBottom = preview.top;
        }

        int x = (int) ((freeLeft + freeRight - panel.getMeasuredWidth()) / 2);
        int y = (int) ((freeTop + freeBottom - panel.getMeasuredHeight()) / 2);
        panel.layout(x, y, x + panel.getMeasuredWidth(), y + panel.getMeasuredHeight());
    }

    private void zoneRect(int index) {
        float[] zone = layout.getZone(index);
        rect.set(preview.left + zone[CoverLayout.LEFT] * preview.width(),
                preview.top + zone[CoverLayout.TOP] * preview.height(),
                preview.left + zone[CoverLayout.RIGHT] * preview.width(),
                preview.top + zone[CoverLayout.BOTTOM] * preview.height());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(COVER_COLOR);
        canvas.drawRect(preview, paint);

        // The selected one last, so that it's on top
        for (int i = 0; i < CoverLayout.ZONE_COUNT; i++) {
            if (i != selected) {
                drawZone(canvas, i);
            }
        }
        if (selected != -1) {
            drawZone(canvas, selected);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3 * dp);
        paint.setColor(FINGER_COLOR);
        for (int i = 0; i + 1 < fingers.length; i += 2) {
            canvas.drawCircle(preview.left + fingers[i] * preview.width(),
                    preview.top + fingers[i + 1] * preview.height(), 26 * dp, paint);
        }
    }

    private void drawZone(Canvas canvas, int index) {
        zoneRect(index);
        rect.inset(2 * dp, 2 * dp);
        int button = layout.getButton(index);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor((pressedButtons & button) != 0 ? PRESSED_COLOR : ZONE_COLOR);
        canvas.drawRoundRect(rect, 8 * dp, 8 * dp, paint);

        paint.setColor(index == selected ? SELECTED_COLOR : OUTLINE_COLOR);
        for (int corner = 0; corner < 4; corner++) {
            canvas.drawCircle((corner & 1) == 0 ? rect.left + 8 * dp : rect.right - 8 * dp,
                    (corner & 2) == 0 ? rect.top + 8 * dp : rect.bottom - 8 * dp, 5 * dp, paint);
        }

        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(22 * dp);
        paint.setColor(SELECTED_COLOR);
        canvas.drawText(CoverTriggerMapper.label(button), rect.centerX(), rect.centerY() + 8 * dp, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * dp);
        paint.setColor(index == selected ? SELECTED_COLOR : OUTLINE_COLOR);
        canvas.drawRoundRect(rect, 8 * dp, 8 * dp, paint);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (preview.isEmpty()) {
            return true;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                downX = event.getX();
                downY = event.getY();
                selected = layout.zoneAt((downX - preview.left) / preview.width(),
                        (downY - preview.top) / preview.height());
                if (selected != -1) {
                    dragStart = layout.getZone(selected);
                    zoneRect(selected);

                    // Corners resize, everything else moves. The corners of a small zone take up
                    // less room, so that there's always a middle to hold on to.
                    float cornerX = Math.min(32 * dp, rect.width() / 3);
                    float cornerY = Math.min(32 * dp, rect.height() / 3);
                    resizeRight = downX > rect.centerX();
                    resizeBottom = downY > rect.centerY();
                    resizing = Math.min(downX - rect.left, rect.right - downX) < cornerX &&
                            Math.min(downY - rect.top, rect.bottom - downY) < cornerY;
                }
                invalidate();
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                if (selected == -1) {
                    break;
                }
                float dx = (event.getX() - downX) / preview.width();
                float dy = (event.getY() - downY) / preview.height();
                if (resizing) {
                    layout.resize(selected, dragStart, resizeRight, resizeBottom, dx, dy);
                } else {
                    layout.move(selected, dragStart, dx, dy);
                }
                changed();
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                selected = -1;
                invalidate();
                break;
            default:
                break;
        }
        return true;
    }
}
