package com.limelight.binding.input.virtual_controller.cover;

import java.util.HashMap;
import java.util.Map;

/**
 * Works out which buttons the fingers on the cover screen are pressing.
 *
 * Fingers can rest on the empty parts and slide onto a button to press it. Sliding off again lets
 * go. A finger that lands on a button presses it too, unless the triggers only count slides.
 * Bumpers always take taps, like the clicky buttons that they are.
 *
 * Triggers can be gradual: the further in a finger is, coming from the bumper's side, the harder the
 * press. It only depends on where the finger is, so easing off works by sliding back.
 *
 * Coordinates are fractions (0-1), as the player sees them. This class has no Android dependencies
 * so that it can be unit tested on its own.
 */
final class CoverTouchTracker {
    // About 2.5 mm. A pressed button reaches this much further, so that a finger resting on its
    // edge doesn't press and release it over and over.
    private static final float MARGIN_X = 0.017f;
    private static final float MARGIN_Y = 0.04f;

    static final int FULL = 255;
    // Just past the dead zone that games commonly give triggers (30), so that the edge does something
    static final int LIGHTEST = 33;
    // How far in is a full press. The rest of the way is hard to reach, near the phone's edge.
    private static final float FULL_DEPTH = 0.65f;

    private static final class Finger {
        int zone;
        float y;
        // False for a finger that landed on a trigger while those only count slides
        boolean pressing;
    }

    private final Map<Integer, Finger> fingers = new HashMap<>();
    private boolean slideTriggers;
    private boolean gradualTriggers;

    void setSlideTriggers(boolean slideTriggers) {
        this.slideTriggers = slideTriggers;
    }

    void setGradualTriggers(boolean gradualTriggers) {
        this.gradualTriggers = gradualTriggers;
    }

    void down(int id, float x, float y, CoverLayout layout) {
        Finger finger = new Finger();
        finger.y = y;
        finger.zone = layout.zoneAt(x, y);
        finger.pressing = finger.zone != -1 &&
                (!slideTriggers || isBumper(layout.getButton(finger.zone)));
        fingers.put(id, finger);
    }

    void move(int id, float x, float y, CoverLayout layout) {
        Finger finger = fingers.get(id);
        if (finger == null) {
            return;
        }
        finger.y = y;
        if (finger.zone != -1 && isWithinMargin(layout.getZone(finger.zone), x, y)) {
            return;
        }

        // Off the last button, so arriving at another one counts as sliding onto it
        finger.zone = layout.zoneAt(x, y);
        finger.pressing = finger.zone != -1;
    }

    private static boolean isBumper(int button) {
        return button == CoverTriggerMapper.LB || button == CoverTriggerMapper.RB;
    }

    private static boolean isWithinMargin(float[] zone, float x, float y) {
        return x >= zone[CoverLayout.LEFT] - MARGIN_X && x <= zone[CoverLayout.RIGHT] + MARGIN_X &&
                y >= zone[CoverLayout.TOP] - MARGIN_Y && y <= zone[CoverLayout.BOTTOM] + MARGIN_Y;
    }

    void up(int id) {
        fingers.remove(id);
    }

    /** Forgets every finger. Each has to lift and touch again before it counts. */
    void clear() {
        fingers.clear();
    }

    /** @return CoverTriggerMapper flags */
    int getButtons(CoverLayout layout) {
        int buttons = CoverTriggerMapper.NONE;
        for (Finger finger : fingers.values()) {
            if (finger.pressing) {
                buttons |= layout.getButton(finger.zone);
            }
        }
        return buttons;
    }

    /**
     * @param button CoverTriggerMapper.LT or RT
     * @return how hard it's pressed, 0 to FULL
     */
    int getPressure(int button, CoverLayout layout) {
        int pressure = 0;
        for (Finger finger : fingers.values()) {
            if (finger.pressing && layout.getButton(finger.zone) == button) {
                pressure = Math.max(pressure, gradualTriggers ? pressureAt(finger.zone, finger.y, layout) : FULL);
            }
        }
        return pressure;
    }

    private static int pressureAt(int index, float y, CoverLayout layout) {
        float[] zone = layout.getZone(index);
        float[] other = layout.getZone(CoverLayout.otherOnSameSide(index));
        boolean below = zone[CoverLayout.TOP] + zone[CoverLayout.BOTTOM] >=
                other[CoverLayout.TOP] + other[CoverLayout.BOTTOM];
        float in = below ? y - zone[CoverLayout.TOP] : zone[CoverLayout.BOTTOM] - y;
        float depth = in / ((zone[CoverLayout.BOTTOM] - zone[CoverLayout.TOP]) * FULL_DEPTH);
        depth = Math.max(0, Math.min(1, depth));
        return Math.round(LIGHTEST + depth * (FULL - LIGHTEST));
    }
}
