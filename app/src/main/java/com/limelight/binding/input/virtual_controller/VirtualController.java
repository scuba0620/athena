/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller;

import android.content.Context;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.DisplayMetrics;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.binding.input.virtual_controller.cover.CoverTriggerMapper;
import com.limelight.binding.input.virtual_controller.handheld.HandheldLayout;
import com.limelight.binding.input.virtual_controller.handheld.HandheldSkin;
import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.ArrayList;
import java.util.List;

public class VirtualController {
    public static class ControllerInputContext {
//        public short inputMap = 0x0000;
        public int inputMap = 0;
        public byte leftTrigger = 0x00;
        public byte rightTrigger = 0x00;
        public short rightStickX = 0x0000;
        public short rightStickY = 0x0000;
        public short leftStickX = 0x0000;
        public short leftStickY = 0x0000;
    }

    public enum ControllerMode {
        Active,
        MoveButtons,
        ResizeButtons,
        DisableEnableButtons
    }

    private static final boolean _PRINT_DEBUG_INFORMATION = false;

    private final ControllerHandler controllerHandler;
    private final Context context;
    private final Handler handler;

    private final Runnable delayedRetransmitRunnable = new Runnable() {
        @Override
        public void run() {
            sendControllerInputContextInternal();
        }
    };

    private FrameLayout frame_layout = null;

    ControllerMode currentMode = ControllerMode.Active;
    ControllerInputContext inputContext = new ControllerInputContext();

    // Held on the cover screen. Kept apart from inputContext so that releasing an on-screen button
    // doesn't release the same button on the cover, and vice versa.
    private int coverButtons = CoverTriggerMapper.NONE;
    // 0-255
    private int coverLeftTrigger, coverRightTrigger;

    private HandheldLayout handheldLayout;
    private HandheldSkin handheldSkin;

    // The keyboard has taken the place of the controls. They still count as shown.
    private boolean keyboardShown;
    private View buttonKeyboard;
    private Runnable keyboardListener;

    private Button buttonConfigure = null;

    private List<VirtualControllerElement> elements = new ArrayList<>();

    private Vibrator vibrator;

    private final VibrationEffect defaultVibrationEffect;

    public VirtualController(final ControllerHandler controllerHandler, FrameLayout layout, final Context context) {
        this.controllerHandler = controllerHandler;
        this.frame_layout = layout;
        this.context = context;
        this.handler = new Handler(Looper.getMainLooper());

        this.vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            defaultVibrationEffect = VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE);
        } else {
            defaultVibrationEffect = null;
        }

        buttonConfigure = new Button(context);
        buttonConfigure.setAlpha(0.25f);
        buttonConfigure.setFocusable(false);
        buttonConfigure.setBackgroundResource(R.drawable.ic_settings);
        buttonConfigure.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String message;

                if (currentMode == ControllerMode.Active) {
                    currentMode = ControllerMode.DisableEnableButtons;
                    showElements();
                    message = context.getString(R.string.configuration_mode_disable_enable_buttons);
                } else if (currentMode == ControllerMode.DisableEnableButtons){
                    currentMode = ControllerMode.MoveButtons;
                    showEnabledElements();
                    message = context.getString(R.string.configuration_mode_move_buttons);
                } else if (currentMode == ControllerMode.MoveButtons) {
                    currentMode = ControllerMode.ResizeButtons;
                    message = context.getString(R.string.configuration_mode_resize_buttons);
                } else {
                    currentMode = ControllerMode.Active;
                    VirtualControllerConfigurationLoader.saveProfile(VirtualController.this, context);
                    message = context.getString(R.string.configuration_mode_exiting);
                }

                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();

                buttonConfigure.invalidate();

                for (VirtualControllerElement element : elements) {
                    element.invalidate();
                }
            }
        });

    }

    Handler getHandler() {
        return handler;
    }

    public void hide() {
        for (VirtualControllerElement element : elements) {
            element.setVisibility(View.GONE);
        }

        buttonConfigure.setVisibility(View.GONE);
        if (buttonKeyboard != null) {
            buttonKeyboard.setVisibility(View.GONE);
        }
    }

    public void show() {
        showEnabledElements();

        buttonConfigure.setVisibility(keyboardShown ? View.INVISIBLE : View.VISIBLE);
        if (buttonKeyboard != null) {
            buttonKeyboard.setVisibility(keyboardShown ? View.INVISIBLE : View.VISIBLE);
        }
    }

    public boolean isShown() {
        return buttonConfigure.getVisibility() != View.GONE;
    }

    /** @param listener called when the player wants the keyboard instead of the controls */
    public void setKeyboardListener(Runnable listener) {
        keyboardListener = listener;
    }

    /** Makes room for the keyboard, or brings the controls back. */
    public void setKeyboardShown(boolean keyboardShown) {
        if (this.keyboardShown == keyboardShown) {
            return;
        }
        this.keyboardShown = keyboardShown;

        // Whatever is held can't be let go of anymore once it's hidden
        inputContext = new ControllerInputContext();
        coverButtons = CoverTriggerMapper.NONE;
        coverLeftTrigger = coverRightTrigger = 0;
        sendAndRetransmit();
        if (isShown()) {
            show();
        }
    }

    /** @param buttons CoverTriggerMapper flags for everything held on the cover screen */
    /** @param leftTrigger and rightTrigger are how hard they are pressed, 0-255 */
    public void setCoverButtons(int buttons, int leftTrigger, int rightTrigger) {
        if (coverButtons != buttons || coverLeftTrigger != leftTrigger || coverRightTrigger != rightTrigger) {
            coverButtons = buttons;
            coverLeftTrigger = leftTrigger;
            coverRightTrigger = rightTrigger;
            // The cover screen does its own vibration
            sendAndRetransmit();
        }
    }

    public int switchShowHide() {
        if (isShown()) {
            hide();
            return 0;
        } else {
            show();
            return 1;
        }
    }

    public void showElements(){
        for(VirtualControllerElement element : elements){
            element.setVisibility(View.VISIBLE);
        }
    }

    public void showEnabledElements(){
        for(VirtualControllerElement element: elements){
            element.setVisibility(element.enabled && !keyboardShown ? View.VISIBLE : View.GONE);
        }
    }

    public void removeElements() {
        for (VirtualControllerElement element : elements) {
            frame_layout.removeView(element);
        }
        elements.clear();

        frame_layout.removeView(buttonConfigure);
        if (buttonKeyboard != null) {
            frame_layout.removeView(buttonKeyboard);
            buttonKeyboard = null;
        }
    }

    /** Only the handheld layout has a place for the keyboard, and so for this button. */
    private void addKeyboardButton() {
        HandheldSkin skin = handheldSkin;
        buttonKeyboard = new View(context) {
            @Override
            protected void onDraw(Canvas canvas) {
                skin.drawButton(canvas, HandheldLayout.KEYBOARD, "", isPressed(), getWidth(), getHeight());
            }

            @Override
            protected void drawableStateChanged() {
                super.drawableStateChanged();
                invalidate();
            }
        };
        buttonKeyboard.setContentDescription(context.getString(R.string.menu_handheld_keyboard));
        buttonKeyboard.setOnClickListener(v -> {
            if (currentMode == ControllerMode.Active && keyboardListener != null) {
                keyboardListener.run();
            }
        });

        float[] rect = handheldLayout.getElement(HandheldLayout.KEYBOARD);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                (int) (rect[HandheldLayout.RIGHT] - rect[HandheldLayout.LEFT]),
                (int) (rect[HandheldLayout.BOTTOM] - rect[HandheldLayout.TOP]));
        params.leftMargin = (int) rect[HandheldLayout.LEFT];
        params.topMargin = (int) rect[HandheldLayout.TOP];
        frame_layout.addView(buttonKeyboard, params);
    }

    public void setOpacity(int opacity) {
        for (VirtualControllerElement element : elements) {
            element.setOpacity(opacity);
        }
    }


    public void addElement(VirtualControllerElement element, int x, int y, int width, int height) {
        elements.add(element);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(width, height);
        layoutParams.setMargins(x, y, 0, 0);

        frame_layout.addView(element, layoutParams);
    }

    public List<VirtualControllerElement> getElements() {
        return elements;
    }

    private static final void _DBG(String text) {
        if (_PRINT_DEBUG_INFORMATION) {
            LimeLog.info("VirtualController: " + text);
        }
    }

    public void refreshLayout() {
        removeElements();

        DisplayMetrics screen = context.getResources().getDisplayMetrics();

        int buttonSize = (int)(screen.heightPixels*0.06f);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(buttonSize, buttonSize);
        params.leftMargin = 15;
        params.topMargin = 15;
        buttonConfigure.setAlpha(0.25f);
        if (handheldLayout != null) {
            float[] rect = handheldLayout.getElement(HandheldLayout.SETTINGS);
            params.leftMargin = (int) rect[HandheldLayout.LEFT];
            params.topMargin = (int) rect[HandheldLayout.TOP];
            params.width = (int) (rect[HandheldLayout.RIGHT] - rect[HandheldLayout.LEFT]);
            params.height = (int) (rect[HandheldLayout.BOTTOM] - rect[HandheldLayout.TOP]);
            buttonConfigure.setAlpha(0.5f);
        }
        frame_layout.addView(buttonConfigure, params);
        if (handheldLayout != null) {
            addKeyboardButton();
        }

        // Start with the default layout
        VirtualControllerConfigurationLoader.createDefaultLayout(this, context);

        // Apply user preferences onto the default layout
        VirtualControllerConfigurationLoader.loadFromPreferences(this, context);
    }

    /** Switches to the handheld layout, or back to the normal one with null. */
    public void setHandheld(HandheldLayout layout, HandheldSkin skin) {
        handheldLayout = layout;
        handheldSkin = layout != null ? skin : null;
    }

    /** Places every control again, without changing whether they are shown. */
    public void relayout() {
        boolean shown = isShown();

        // Unsaved edits belong to the old layout, and whatever was held can't be let go of anymore
        currentMode = ControllerMode.Active;
        inputContext = new ControllerInputContext();
        sendAndRetransmit();

        refreshLayout();
        if (shown) {
            show();
        } else {
            hide();
        }
    }

    HandheldLayout getHandheldLayout() {
        return handheldLayout;
    }

    /** @return null if the normal look is in use */
    HandheldSkin getHandheldSkin() {
        return handheldSkin;
    }

    public ControllerMode getControllerMode() {
        return currentMode;
    }

    public ControllerInputContext getControllerInputContext() {
        return inputContext;
    }

    private void sendControllerInputContextInternal() {
        _DBG("INPUT_MAP + " + inputContext.inputMap);
        _DBG("LEFT_TRIGGER " + inputContext.leftTrigger);
        _DBG("RIGHT_TRIGGER " + inputContext.rightTrigger);
        _DBG("LEFT STICK X: " + inputContext.leftStickX + " Y: " + inputContext.leftStickY);
        _DBG("RIGHT STICK X: " + inputContext.rightStickX + " Y: " + inputContext.rightStickY);

        if (controllerHandler != null) {
            int inputMap = inputContext.inputMap;
            if ((coverButtons & CoverTriggerMapper.LB) != 0) {
                inputMap |= ControllerPacket.LB_FLAG;
            }
            if ((coverButtons & CoverTriggerMapper.RB) != 0) {
                inputMap |= ControllerPacket.RB_FLAG;
            }

            controllerHandler.reportOscState(
                    inputMap,
                    inputContext.leftStickX,
                    inputContext.leftStickY,
                    inputContext.rightStickX,
                    inputContext.rightStickY,
                    (byte) Math.max(coverLeftTrigger, inputContext.leftTrigger & 0xFF),
                    (byte) Math.max(coverRightTrigger, inputContext.rightTrigger & 0xFF)
            );
        }
    }

    public void sendControllerInputContext(long vibrationDuration, int vibrationAmplitude) {
        sendAndRetransmit();
        if (frame_layout != null && PreferenceConfiguration.readPreferences(context).enableKeyboardVibrate) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                VibrationEffect effect;
                if (vibrationDuration == 0) {
                    effect = defaultVibrationEffect;
                } else {
                    effect = VibrationEffect.createOneShot(vibrationDuration, vibrationAmplitude);
                }
                vibrator.vibrate(effect);
            } else {
                if (vibrationDuration == 0) {
                    vibrationDuration = 10;
                }
                vibrator.vibrate(vibrationDuration);
            }
        }
    }

    private void sendAndRetransmit() {
        // Cancel retransmissions of prior gamepad inputs
        handler.removeCallbacks(delayedRetransmitRunnable);

        sendControllerInputContextInternal();
        // HACK: GFE sometimes discards gamepad packets when they are received
        // very shortly after another. This can be critical if an axis zeroing packet
        // is lost and causes an analog stick to get stuck. To avoid this, we retransmit
        // the gamepad state a few times unless another input event happens before then.
        handler.postDelayed(delayedRetransmitRunnable, 25);
        handler.postDelayed(delayedRetransmitRunnable, 50);
        handler.postDelayed(delayedRetransmitRunnable, 75);
    }

    public void sendControllerInputContext() {
        sendControllerInputContext(0, 0);
    }
}
