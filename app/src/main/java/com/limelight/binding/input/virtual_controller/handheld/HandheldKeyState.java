package com.limelight.binding.input.virtual_controller.handheld;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Which keys are down on the host. Shift, Ctrl and Alt can be held together with other keys, or
 * tapped to apply to the next key only, since it's hard to hold one down while typing with thumbs.
 *
 * This class has no Android dependencies so that it can be unit tested on its own.
 */
final class HandheldKeyState {
    interface Output {
        /** @param modifiers KeyboardPacket.MODIFIER_* flags */
        void sendKey(int code, boolean down, int modifiers);
    }

    // Held for longer than this without using it isn't a tap
    private static final long TAP_MS = 400;

    private final Output output;
    private final Set<Integer> down = new LinkedHashSet<>();
    private final Set<Integer> latched = new LinkedHashSet<>();
    // Modifiers that are touched now, and don't stay on when they are let go
    private final Set<Integer> used = new HashSet<>();
    private final Set<Integer> touched = new HashSet<>();
    private long touchedAt;

    HandheldKeyState(Output output) {
        this.output = output;
    }

    private static int getFlag(int code) {
        switch (code) {
            case HandheldKeys.SHIFT:
            case HandheldKeys.RIGHT_SHIFT:
                return 1;
            case HandheldKeys.CTRL:
                return 2;
            case HandheldKeys.ALT:
                return 4;
            case HandheldKeys.WIN:
                return 8;
            default:
                return 0;
        }
    }

    private static boolean canLatch(int code) {
        // Not Win, because a tap on it opens the start menu
        return getFlag(code) != 0 && code != HandheldKeys.WIN;
    }

    private void send(int code, boolean press) {
        if (press) {
            output.sendKey(code, true, getModifiers());
            down.add(code);
        } else if (down.remove(code)) {
            output.sendKey(code, false, getModifiers());
        }
    }

    private int getModifiers() {
        int modifiers = 0;
        for (int code : down) {
            modifiers |= getFlag(code);
        }
        return modifiers;
    }

    void press(int code, long now) {
        if (canLatch(code)) {
            touched.add(code);
            touchedAt = now;
            if (latched.remove(code)) {
                // Tapped again: turns it off when the finger lifts
                used.add(code);
            } else {
                used.remove(code);
                send(code, true);
            }
            return;
        }

        used.addAll(touched);
        send(code, true);
    }

    void release(int code, long now) {
        if (canLatch(code)) {
            touched.remove(code);
            if (!used.remove(code) && now - touchedAt < TAP_MS) {
                latched.add(code);
            } else {
                send(code, false);
            }
            return;
        }

        send(code, false);
        // That was the one key that they were for
        for (int modifier : new ArrayList<>(latched)) {
            send(modifier, false);
        }
        latched.clear();
    }

    void repeat(int code) {
        if (down.contains(code)) {
            output.sendKey(code, true, getModifiers());
        }
    }

    boolean isDown(int code) {
        return down.contains(code);
    }

    /** Lets go of everything, so that no key gets stuck on the host. */
    void releaseAll() {
        List<Integer> codes = new ArrayList<>(down);
        for (int i = codes.size() - 1; i >= 0; i--) {
            send(codes.get(i), false);
        }
        latched.clear();
        touched.clear();
        used.clear();
    }
}
