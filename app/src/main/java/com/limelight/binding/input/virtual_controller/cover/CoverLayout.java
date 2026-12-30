package com.limelight.binding.input.virtual_controller.cover;

import java.util.Locale;

/**
 * Where the four buttons are on the cover screen, as the player sees them through the device.
 *
 * Coordinates are fractions (0-1) of the cover screen. This class has no Android dependencies so
 * that it can be unit tested on its own.
 */
public final class CoverLayout {
    public static final int ZONE_COUNT = 4;
    public static final int LEFT = 0, TOP = 1, RIGHT = 2, BOTTOM = 3;

    // The smallest zone that still fits a fingertip on a 2.5 inch by 6 inch cover screen
    private static final float MIN_WIDTH = 0.08f;
    private static final float MIN_HEIGHT = 0.16f;

    private static final float SIDE = 0.35f;
    // Fingers rest on the strip between the upper and lower buttons and slide either way
    private static final float UPPER_END = 0.34f;
    private static final float LOWER_START = 0.66f;
    private static final float[][] DEFAULT = {
            {0, 0, SIDE, UPPER_END},                // Upper left
            {1 - SIDE, 0, 1, UPPER_END},            // Upper right
            {0, LOWER_START, SIDE, 1},              // Lower left
            {1 - SIDE, LOWER_START, 1, 1},          // Lower right
    };
    private static final int[] BUTTONS = {
            CoverTriggerMapper.LB, CoverTriggerMapper.RB, CoverTriggerMapper.LT, CoverTriggerMapper.RT
    };

    private final float[][] zones = new float[ZONE_COUNT][];
    private final boolean swapShoulders;
    private final boolean swapSides;

    public CoverLayout(boolean swapShoulders, boolean swapSides) {
        this.swapShoulders = swapShoulders;
        this.swapSides = swapSides;
        reset();
    }

    public void reset() {
        for (int i = 0; i < ZONE_COUNT; i++) {
            zones[i] = DEFAULT[i].clone();
        }
    }

    public CoverLayout copy() {
        CoverLayout copy = new CoverLayout(swapShoulders, swapSides);
        for (int i = 0; i < ZONE_COUNT; i++) {
            copy.zones[i] = zones[i].clone();
        }
        return copy;
    }

    /** @return {left, top, right, bottom} */
    public float[] getZone(int index) {
        return zones[index].clone();
    }

    /** The button that a zone presses, once the swap settings are applied. */
    public int getButton(int index) {
        return BUTTONS[index ^ (swapSides ? 1 : 0) ^ (swapShoulders ? 2 : 0)];
    }

    /** The zone above or below this one. */
    static int otherOnSameSide(int index) {
        return index ^ 2;
    }

    /** @return the zone at this spot, or -1. Where zones overlap, the one with the nearest center. */
    public int zoneAt(float x, float y) {
        int best = -1;
        float bestDistance = Float.MAX_VALUE;
        for (int i = 0; i < ZONE_COUNT; i++) {
            float[] zone = zones[i];
            if (x < zone[LEFT] || x > zone[RIGHT] || y < zone[TOP] || y > zone[BOTTOM]) {
                continue;
            }
            float dx = x - (zone[LEFT] + zone[RIGHT]) / 2;
            float dy = y - (zone[TOP] + zone[BOTTOM]) / 2;
            float distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return best;
    }

    /** Moves a zone from where it was when the drag started, keeping its size. */
    public void move(int index, float[] start, float dx, float dy) {
        float width = start[RIGHT] - start[LEFT];
        float height = start[BOTTOM] - start[TOP];
        float left = clamp(start[LEFT] + dx, 0, 1 - width);
        float top = clamp(start[TOP] + dy, 0, 1 - height);
        zones[index] = new float[]{left, top, left + width, top + height};
    }

    /** Drags one corner of a zone. The opposite corner stays where it is. */
    public void resize(int index, float[] start, boolean rightEdge, boolean bottomEdge, float dx, float dy) {
        float[] zone = start.clone();
        if (rightEdge) {
            zone[RIGHT] = clamp(start[RIGHT] + dx, start[LEFT] + MIN_WIDTH, 1);
        } else {
            zone[LEFT] = clamp(start[LEFT] + dx, 0, start[RIGHT] - MIN_WIDTH);
        }
        if (bottomEdge) {
            zone[BOTTOM] = clamp(start[BOTTOM] + dy, start[TOP] + MIN_HEIGHT, 1);
        } else {
            zone[TOP] = clamp(start[TOP] + dy, 0, start[BOTTOM] - MIN_HEIGHT);
        }
        zones[index] = zone;
    }

    public String serialize() {
        StringBuilder out = new StringBuilder();
        for (float[] zone : zones) {
            for (float edge : zone) {
                if (out.length() > 0) {
                    out.append(',');
                }
                out.append(String.format(Locale.ROOT, "%.4f", edge));
            }
        }
        return out.toString();
    }

    /** Loads a saved layout. Anything invalid leaves the current one as it is. */
    public boolean load(String saved) {
        if (saved == null) {
            return false;
        }
        String[] parts = saved.split(",");
        if (parts.length != ZONE_COUNT * 4) {
            return false;
        }

        float[][] loaded = new float[ZONE_COUNT][4];
        try {
            for (int i = 0; i < parts.length; i++) {
                loaded[i / 4][i % 4] = Float.parseFloat(parts[i]);
            }
        } catch (NumberFormatException e) {
            return false;
        }
        for (float[] zone : loaded) {
            // Written so that NaN is rejected too
            if (!(zone[LEFT] >= 0 && zone[TOP] >= 0 && zone[RIGHT] <= 1 && zone[BOTTOM] <= 1 &&
                    zone[LEFT] < zone[RIGHT] && zone[TOP] < zone[BOTTOM])) {
                return false;
            }
        }
        System.arraycopy(loaded, 0, zones, 0, ZONE_COUNT);
        return true;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
