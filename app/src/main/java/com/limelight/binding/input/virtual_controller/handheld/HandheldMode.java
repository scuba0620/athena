package com.limelight.binding.input.virtual_controller.handheld;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import com.limelight.ui.StreamContainer;

/** Puts the stream into the frame of the handheld layout, and back to where it was afterwards. */
public class HandheldMode {
    private final FrameLayout root;
    private final StreamContainer stream;
    private final HandheldSkin skin;
    private final String size;
    private final KeyboardListener keyboardListener;

    public interface KeyboardListener {
        /** @param modifiers KeyboardPacket.MODIFIER_* flags */
        void onKey(int code, boolean down, int modifiers);

        void onGamepadWanted();
    }

    private FrameLayout.LayoutParams normalParams;
    private ShellView shell;
    private HandheldKeyboardView keyboard;
    private HandheldLayout layout;

    public HandheldMode(FrameLayout root, StreamContainer stream, String skin, String size,
                        KeyboardListener keyboardListener) {
        this.root = root;
        this.stream = stream;
        this.skin = HandheldSkin.create(skin);
        this.size = size;
        this.keyboardListener = keyboardListener;
    }

    /**
     * @param shoulders whether the deck needs its own bumpers and triggers
     * @return whether the layout changed, so that the controls have to be placed again
     */
    public boolean update(boolean wanted, int width, int height, double aspectRatio, boolean shoulders) {
        HandheldLayout newLayout = wanted ?
                HandheldLayout.create(width, height, aspectRatio, size, shoulders) : null;
        if (newLayout == null ? layout == null : newLayout.isSameAs(layout)) {
            return false;
        }

        if (layout == null) {
            normalParams = (FrameLayout.LayoutParams) stream.getLayoutParams();
        }
        layout = newLayout;
        boolean hadKeyboard = keyboard != null;
        setKeyboard(false);
        if (shell != null) {
            root.removeView(shell);
            shell = null;
        }

        if (layout == null) {
            stream.setFramed(false);
            stream.setLayoutParams(normalParams);
        } else {
            float[] screen = layout.screen;
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    (int) (screen[HandheldLayout.RIGHT] - screen[HandheldLayout.LEFT]),
                    (int) (screen[HandheldLayout.BOTTOM] - screen[HandheldLayout.TOP]),
                    Gravity.TOP | Gravity.LEFT);
            params.leftMargin = (int) screen[HandheldLayout.LEFT];
            params.topMargin = (int) screen[HandheldLayout.TOP];
            stream.setFramed(true);
            stream.setLayoutParams(params);

            // Above the stream, but below the controls and the other overlays
            shell = new ShellView(root.getContext(), layout, skin);
            root.addView(shell, root.indexOfChild(stream) + 1, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            setKeyboard(hadKeyboard);
        }
        return true;
    }

    /** Puts a keyboard on the deck, or takes it away again. Its place is free without a layout. */
    public void setKeyboard(boolean shown) {
        if (shown == (keyboard != null) || (shown && layout == null)) {
            return;
        }

        if (!shown) {
            root.removeView(keyboard);
            keyboard = null;
        } else {
            int top = Math.round(layout.bezel[HandheldLayout.BOTTOM]);
            keyboard = new HandheldKeyboardView(root.getContext(), skin, layout.scale,
                    keyboardListener::onKey, keyboardListener::onGamepadWanted);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, layout.height - top, Gravity.TOP);
            params.topMargin = top;
            root.addView(keyboard, root.indexOfChild(shell) + 1, params);
            keyboard.setAlpha(0);
            keyboard.animate().alpha(1).setDuration(160).start();
        }
        if (shell != null) {
            shell.setSpeaker(!shown);
        }
    }

    public boolean isKeyboardShown() {
        return keyboard != null;
    }

    /** @return null while the normal layout is in use */
    public HandheldLayout getLayout() {
        return layout;
    }

    public HandheldSkin getSkin() {
        return skin;
    }

    @SuppressLint("ViewConstructor")
    private static class ShellView extends View {
        private final HandheldLayout layout;
        private final HandheldSkin skin;
        private boolean speaker = true;

        void setSpeaker(boolean speaker) {
            this.speaker = speaker;
            invalidate();
        }

        ShellView(Context context, HandheldLayout layout, HandheldSkin skin) {
            super(context);
            this.layout = layout;
            this.skin = skin;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            skin.drawShell(canvas, layout, speaker);
        }

        @SuppressLint("ClickableViewAccessibility")
        @Override
        public boolean onTouchEvent(MotionEvent event) {
            // Thumbs that miss a button must not click on the PC. The screen itself still works.
            float[] screen = layout.screen;
            return event.getX() < screen[HandheldLayout.LEFT] || event.getX() > screen[HandheldLayout.RIGHT] ||
                    event.getY() < screen[HandheldLayout.TOP] || event.getY() > screen[HandheldLayout.BOTTOM];
        }
    }
}
