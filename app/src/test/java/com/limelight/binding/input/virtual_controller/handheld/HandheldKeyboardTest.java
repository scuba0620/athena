package com.limelight.binding.input.virtual_controller.handheld;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class HandheldKeyboardTest {
    private static final int A = 'A';

    private final StringBuilder log = new StringBuilder();
    private final HandheldKeyState state = new HandheldKeyState((code, down, modifiers) ->
            log.append(down ? '+' : '-').append(code).append('/').append(modifiers).append(' '));

    private void expect(String expected) {
        assertEquals(expected, log.toString().trim());
        log.setLength(0);
    }

    @Test
    public void everyKeyCanBeTouchedAndHasItsOwnCode() {
        HandheldKeys keys = new HandheldKeys();
        Set<Integer> codes = new HashSet<>();
        for (HandheldKeys.Key key : keys.getKeys()) {
            assertSame(key.label, key, keys.keyAt((key.left + key.right) / 2, (key.top + key.bottom) / 2));
            assertTrue(key.label, codes.add(key.code));
        }
        for (int code : new int[]{'A', 'Z', '0', '9', 13, 27, 32, 112, 123, 37, 38, 39, 40}) {
            assertTrue("" + code, codes.contains(code));
        }
        // Up sits right above Down
        assertEquals(keys.keyAt(0.9f, 0.99f).left, keys.keyAt(0.9f, 0.75f).left, 0.001f);
        keys.keyAt(-5, 5);
    }

    @Test
    public void plainKey() {
        state.press(A, 0);
        state.release(A, 50);
        expect("+65/0 -65/0");
    }

    @Test
    public void tappedShiftAppliesToOneKey() {
        state.press(HandheldKeys.SHIFT, 0);
        state.release(HandheldKeys.SHIFT, 80);
        assertTrue(state.isDown(HandheldKeys.SHIFT));
        state.press(A, 300);
        state.release(A, 350);
        expect("+160/0 +65/1 -65/1 -160/0");
        state.press(A, 500);
        state.release(A, 550);
        expect("+65/0 -65/0");
    }

    @Test
    public void heldShiftAppliesUntilLetGo() {
        state.press(HandheldKeys.SHIFT, 0);
        state.press(A, 50);
        state.release(A, 90);
        state.press(A, 120);
        state.release(A, 160);
        state.release(HandheldKeys.SHIFT, 200);
        expect("+160/0 +65/1 -65/1 +65/1 -65/1 -160/0");
    }

    @Test
    public void secondTapTurnsModifierOff() {
        state.press(HandheldKeys.CTRL, 0);
        state.release(HandheldKeys.CTRL, 50);
        state.press(HandheldKeys.CTRL, 200);
        state.release(HandheldKeys.CTRL, 250);
        expect("+162/0 -162/0");
    }

    @Test
    public void longHoldDoesNotStayOn() {
        state.press(HandheldKeys.SHIFT, 0);
        state.release(HandheldKeys.SHIFT, 900);
        expect("+160/0 -160/0");
    }

    @Test
    public void combinesModifiers() {
        state.press(HandheldKeys.CTRL, 0);
        state.release(HandheldKeys.CTRL, 50);
        state.press(HandheldKeys.SHIFT, 100);
        state.release(HandheldKeys.SHIFT, 150);
        state.press(27, 200);
        state.release(27, 250);
        expect("+162/0 +160/2 +27/3 -27/3 -162/1 -160/0");
    }

    @Test
    public void winOpensStartMenuOrCombines() {
        state.press(HandheldKeys.WIN, 0);
        state.release(HandheldKeys.WIN, 50);
        expect("+91/0 -91/0");
        state.press(HandheldKeys.WIN, 100);
        state.press('D', 150);
        state.release('D', 200);
        state.release(HandheldKeys.WIN, 250);
        expect("+91/0 +68/8 -68/8 -91/0");
    }

    @Test
    public void nothingGetsStuck() {
        state.press(HandheldKeys.SHIFT, 0);
        state.release(HandheldKeys.SHIFT, 50);
        state.press(A, 100);
        state.releaseAll();
        expect("+160/0 +65/1 -65/1 -160/0");
        state.release(A, 150);
        expect("");
    }
}
