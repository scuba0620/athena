package com.limelight.binding.input.virtual_controller.cover;

import android.content.Context;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.annotation.RequiresApi;

/**
 * A short pulse for bumpers and a longer one for triggers, to tell them apart by feel. A gradual
 * trigger ticks as it's pulled further in, and has the long pulse at the end.
 */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class CoverHaptics {
    private static final int BUMPER_MS = 15;
    private static final int TRIGGER_MS = 40;

    private static final int TICK_MS = 12;

    private final TriggerSteps leftSteps = new TriggerSteps(), rightSteps = new TriggerSteps();
    private final Vibrator vibrator;
    private final int amplitude;

    CoverHaptics(Context context, String strength) {
        vibrator = context.getSystemService(Vibrator.class);
        switch (strength) {
            case "off":
                amplitude = 0;
                break;
            case "light":
                amplitude = 80;
                break;
            case "strong":
                amplitude = 255;
                break;
            default:
                amplitude = 160;
                break;
        }
    }

    /** @param leftTrigger and rightTrigger are how hard they are pressed now, 0-255 */
    void onChanged(int newlyPressed, int leftTrigger, int rightTrigger) {
        boolean leftMoved = leftSteps.update(leftTrigger), rightMoved = rightSteps.update(rightTrigger);
        if ((leftMoved && leftSteps.isFull()) || (rightMoved && rightSteps.isFull())) {
            vibrate(TRIGGER_MS, amplitude);
        } else if ((newlyPressed & (CoverTriggerMapper.LB | CoverTriggerMapper.RB)) != 0) {
            vibrate(BUMPER_MS, amplitude);
        } else if ((leftMoved && leftSteps.isPressed()) || (rightMoved && rightSteps.isPressed())) {
            // Stronger the further in, but always lighter than the end
            int step = Math.max(leftMoved ? leftSteps.get() : 0, rightMoved ? rightSteps.get() : 0);
            vibrate(TICK_MS, amplitude * (step + 3) / 8);
        }
    }

    /** Everything was let go of without a touch. */
    void reset() {
        leftSteps.update(0);
        rightSteps.update(0);
    }

    private void vibrate(int duration, int amplitude) {
        if (amplitude == 0 || !vibrator.hasVibrator()) {
            return;
        }
        vibrator.vibrate(
                VibrationEffect.createOneShot(duration, amplitude),
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA));
    }
}
