package com.limelight.binding.input.virtual_controller.handheld;

import java.util.ArrayList;
import java.util.List;

/**
 * The keys of the handheld layout's keyboard and where they are: a US layout, as on a laptop.
 *
 * Coordinates are fractions (0-1) of the keyboard. This class has no Android dependencies so that
 * it can be unit tested on its own.
 */
public final class HandheldKeys {
    /** The key that brings the gamepad back. Not sent to the host. */
    public static final int GAMEPAD = -1;

    public static final int SHIFT = 160, RIGHT_SHIFT = 161, CTRL = 162, ALT = 164, WIN = 91;

    public static final class Key {
        public final String label;
        /** What it types with Shift, or null for keys where that's no different */
        public final String shifted;
        /** A Windows virtual key code */
        public final int code;
        /** Keys that don't type anything look a little darker */
        public final boolean types;
        float weight;
        public float left, top, right, bottom;

        private Key(String label, String shifted, int code, float weight, boolean types) {
            this.label = label;
            this.shifted = shifted;
            this.code = code;
            this.weight = weight;
            this.types = types;
        }
    }

    private static final float FUNCTION_ROW = 0.74f;

    private final List<Key> keys = new ArrayList<>();
    private final List<Key> row = new ArrayList<>();
    private float top;

    public HandheldKeys() {
        add("", GAMEPAD, 1.6f);
        add("Esc", 27, 1.1f);
        for (int i = 1; i <= 12; i++) {
            add("F" + i, 111 + i, 1);
        }
        add("Del", 46, 1.1f);
        endRow(FUNCTION_ROW);

        type("`", "~", 192);
        String symbols = ")!@#$%^&*(";
        for (int i = 1; i <= 10; i++) {
            int digit = i % 10;
            type(String.valueOf(digit), String.valueOf(symbols.charAt(digit)), '0' + digit);
        }
        type("-", "_", 189);
        type("=", "+", 187);
        add("Bksp", 8, 2);
        endRow(1);

        add("Tab", 9, 1.5f);
        letters("QWERTYUIOP");
        type("[", "{", 219);
        type("]", "}", 221);
        row.add(new Key("\\", "|", 220, 1.5f, true));
        endRow(1);

        add("Caps", 20, 1.75f);
        letters("ASDFGHJKL");
        type(";", ":", 186);
        type("'", "\"", 222);
        add("Enter", 13, 2.25f);
        endRow(1);

        add("Shift", SHIFT, 2);
        letters("ZXCVBNM");
        type(",", "<", 188);
        type(".", ">", 190);
        type("/", "?", 191);
        add("Shift", RIGHT_SHIFT, 1);
        add("\u2191", 38, 1);
        add("PgUp", 33, 1);
        endRow(1);

        add("Ctrl", CTRL, 1.25f);
        add("Win", WIN, 1.25f);
        add("Alt", ALT, 1.25f);
        row.add(new Key("", null, 32, 5.25f, true));
        add("Home", 36, 1);
        add("End", 35, 1);
        add("PgDn", 34, 1);
        add("\u2190", 37, 1);
        add("\u2193", 40, 1);
        add("\u2192", 39, 1);
        endRow(1);

        for (Key key : keys) {
            key.top /= top;
            key.bottom /= top;
        }
    }

    private void add(String label, int code, float weight) {
        row.add(new Key(label, null, code, weight, false));
    }

    private void type(String label, String shifted, int code) {
        row.add(new Key(label, shifted, code, 1, true));
    }

    private void letters(String letters) {
        for (char letter : letters.toCharArray()) {
            type(String.valueOf(letter), null, letter);
        }
    }

    private void endRow(float height) {
        float total = 0;
        for (Key key : row) {
            total += key.weight;
        }
        float x = 0;
        for (Key key : row) {
            key.left = x / total;
            x += key.weight;
            key.right = x / total;
            key.top = top;
            key.bottom = top + height;
        }
        top += height;
        keys.addAll(row);
        row.clear();
    }

    public List<Key> getKeys() {
        return keys;
    }

    /** There are no gaps: a touch between two keys belongs to the nearer one. */
    public Key keyAt(float x, float y) {
        x = Math.max(0, Math.min(0.9999f, x));
        y = Math.max(0, Math.min(0.9999f, y));
        for (Key key : keys) {
            if (x >= key.left && x < key.right && y >= key.top && y < key.bottom) {
                return key;
            }
        }
        // Only for rounding at the seams
        return keys.get(keys.size() - 1);
    }
}
