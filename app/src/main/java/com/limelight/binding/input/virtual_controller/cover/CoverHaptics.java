package com.limelight.binding.input.virtual_controller.cover;

import android.content.Context;
import android.os.Build;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.annotation.RequiresApi;

/** A short pulse for bumpers and a longer one for triggers, to tell them apart by feel. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class CoverHaptics {
    private static final int BUMPER_MS = 15;
    private static final int TRIGGER_MS = 40;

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

    void onPressed(int newlyPressed) {
        if (amplitude == 0 || newlyPressed == CoverTriggerMapper.NONE || !vibrator.hasVibrator()) {
            return;
        }
        boolean trigger = (newlyPressed & (CoverTriggerMapper.LT | CoverTriggerMapper.RT)) != 0;
        vibrator.vibrate(
                VibrationEffect.createOneShot(trigger ? TRIGGER_MS : BUMPER_MS, amplitude),
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA));
    }
}
