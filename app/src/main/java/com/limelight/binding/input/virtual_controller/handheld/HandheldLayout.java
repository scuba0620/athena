package com.limelight.binding.input.virtual_controller.handheld;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Where everything goes in the handheld layout: a framed screen on top and a controller deck
 * below it. It needs a roughly square display, such as the inner screen of a foldable.
 *
 * All values are pixels. This class has no Android dependencies so that it can be unit tested on
 * its own.
 */
public final class HandheldLayout {
    // The same values as VirtualControllerElement.EID_*
    public static final int DPAD = 1, LT = 2, RT = 3, LB = 4, RB = 5, A = 6, B = 7, X = 8, Y = 9;
    public static final int BACK = 10, START = 11, LEFT_STICK = 12, RIGHT_STICK = 13;
    public static final int L3 = 14, R3 = 15, GUIDE = 16, TOUCHPAD = 65;
    /** The button that opens the layout editor. Not a gamepad element. */
    public static final int SETTINGS = -1;
    /** The button that swaps the gamepad for a keyboard. */
    public static final int KEYBOARD = -2;

    public static final int LEFT = 0, TOP = 1, RIGHT = 2, BOTTOM = 3;

    // The deck is designed at this size, then scaled to fit
    private static final float DESIGN_WIDTH = 2184;
    private static final float DESIGN_HEIGHT = 690;
    private static final float SHOULDER_ROW = 100;

    /** {left, top, right, bottom} */
    public final float[] screen;
    public final float[] bezel;
    public final float[] grille;
    public final int width, height;
    public final float scale;

    private final String key;
    private final Map<Integer, float[]> elements = new LinkedHashMap<>();
    private final float designHeight;
    private final float spread;

    private HandheldLayout(int width, int height, double aspectRatio, String size, boolean shoulders) {
        this.width = width;
        this.height = height;
        key = size + (shoulders ? "+" : "") + ":" + width + "x" + height + ":";

        float widthFraction;
        switch (size) {
            case "small":
                widthFraction = 0.8f;
                break;
            case "medium":
                widthFraction = 0.9f;
                break;
            default:
                widthFraction = 1;
                break;
        }

        designHeight = DESIGN_HEIGHT + (shoulders ? SHOULDER_ROW : 0);
        float side = width * 0.011f;
        float lip = width * 0.024f;
        float margin = widthFraction < 1 ? side : 0;
        float minDeck = Math.min(width * designHeight / DESIGN_WIDTH, height * 0.45f);

        // As wide as was asked for, unless that leaves too little room for the deck. That's the
        // case for streams that are close to square themselves.
        float screenWidth = (width - 2 * side) * widthFraction;
        float maxHeight = height - margin - side - lip - minDeck;
        screenWidth = Math.min(screenWidth, (float) (maxHeight * aspectRatio));
        float screenHeight = (float) (screenWidth / aspectRatio);

        float left = Math.round((width - screenWidth) / 2);
        float top = Math.round(margin + side);
        screen = new float[]{left, top, left + Math.round(screenWidth), top + Math.round(screenHeight)};
        bezel = new float[]{screen[LEFT] - side, screen[TOP] - side, screen[RIGHT] + side, screen[BOTTOM] + lip};

        float deckHeight = height - bezel[BOTTOM];
        scale = Math.min(width / DESIGN_WIDTH, deckHeight / designHeight);
        // Use some of the extra room of a taller deck between the controls
        spread = Math.max(1, Math.min(1.2f, deckHeight / (designHeight * scale)));

        float row = shoulders ? SHOULDER_ROW : 0;
        left(LEFT_STICK, 235, 225 + row, 340, 340);
        left(DPAD, 620, 480 + row, 300, 300);
        left(L3, 170, 590 + row, 150, 90);
        right(Y, 250, 90 + row, 150, 150);
        right(X, 400, 240 + row, 150, 150);
        right(B, 100, 240 + row, 150, 150);
        right(A, 250, 390 + row, 150, 150);
        right(RIGHT_STICK, 640, 480 + row, 320, 320);
        right(R3, 170, 590 + row, 150, 90);
        center(TOUCHPAD, 0, 150 + row, 470, 200);
        center(BACK, -150, 335 + row, 140, 80);
        center(START, 150, 335 + row, 140, 80);
        center(GUIDE, 0, 335 + row, 104, 104);
        center(KEYBOARD, -70, 610 + row, 130, 90);
        center(SETTINGS, 75, 610 + row, 80, 80);
        if (shoulders) {
            left(LT, 160, 60, 220, 84);
            left(LB, 400, 60, 220, 84);
            right(RT, 160, 60, 220, 84);
            right(RB, 400, 60, 220, 84);
        }

        float grilleY = y(480 + row);
        grille = new float[]{width / 2f - 100 * scale, grilleY - 40 * scale,
                width / 2f + 100 * scale, grilleY + 40 * scale};
    }

    /** @return null if the display isn't square enough to fit a deck below the screen */
    public static HandheldLayout create(int width, int height, double aspectRatio, String size, boolean shoulders) {
        if (width <= 0 || height < width * 0.72f || height > width * 1.6f || !(aspectRatio > 0)) {
            return null;
        }
        return new HandheldLayout(width, height, aspectRatio, size, shoulders);
    }

    private float y(float design) {
        float middle = (bezel[BOTTOM] + height) / 2;
        return middle + (design - designHeight / 2) * scale * spread;
    }

    private void put(int id, float x, float design, float w, float h) {
        float y = y(design);
        elements.put(id, new float[]{x - w * scale / 2, y - h * scale / 2, x + w * scale / 2, y + h * scale / 2});
    }

    private void left(int id, float x, float y, float w, float h) {
        put(id, x * scale, y, w, h);
    }

    private void right(int id, float x, float y, float w, float h) {
        put(id, width - x * scale, y, w, h);
    }

    private void center(int id, float x, float y, float w, float h) {
        put(id, width / 2f + x * scale, y, w, h);
    }

    /** @return {left, top, right, bottom}, or null if this layout has no place for the element */
    public float[] getElement(int id) {
        return elements.get(id);
    }

    public Iterable<Integer> getElementIds() {
        return elements.keySet();
    }

    /** Edited positions are saved per screen and size, because they only fit there. */
    public String getKey() {
        return key;
    }

    public boolean isSameAs(HandheldLayout other) {
        return other != null && key.equals(other.key) && screen[RIGHT] == other.screen[RIGHT]
                && screen[BOTTOM] == other.screen[BOTTOM];
    }
}
