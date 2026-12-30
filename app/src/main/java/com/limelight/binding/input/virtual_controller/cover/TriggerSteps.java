package com.limelight.binding.input.virtual_controller.cover;

/**
 * Divides a trigger's travel into steps that can be felt. This class has no Android dependencies so
 * that it can be unit tested on its own.
 */
final class TriggerSteps {
    // 0 is not pressed, 1 is the lightest press and FULL_STEP is all the way in
    static final int FULL_STEP = 5;
    // Has to come back this much before a step counts again, so that a still finger doesn't buzz
    private static final int SLACK = 10;

    private int step;

    /**
     * @param pressure 0-255
     * @return whether that's a different step than before
     */
    boolean update(int pressure) {
        int newStep = stepAt(pressure);
        if (newStep != 0 && newStep < step) {
            newStep = Math.min(step, stepAt(Math.min(CoverTouchTracker.FULL, pressure + SLACK)));
        }
        boolean changed = newStep != step;
        step = newStep;
        return changed;
    }

    private static int stepAt(int pressure) {
        if (pressure <= 0) {
            return 0;
        }
        int travel = CoverTouchTracker.FULL - CoverTouchTracker.LIGHTEST;
        int in = Math.max(0, pressure - CoverTouchTracker.LIGHTEST);
        return 1 + in * (FULL_STEP - 1) / travel;
    }

    int get() {
        return step;
    }

    boolean isPressed() {
        return step > 0;
    }

    boolean isFull() {
        return step == FULL_STEP;
    }
}
