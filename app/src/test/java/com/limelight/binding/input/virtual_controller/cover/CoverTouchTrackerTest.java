package com.limelight.binding.input.virtual_controller.cover;

import static com.limelight.binding.input.virtual_controller.cover.CoverTriggerMapper.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CoverTouchTrackerTest {
    private static final float X = 0.15f, BUMPER = 0.15f, REST = 0.5f, TRIGGER = 0.85f;

    private final CoverLayout layout = new CoverLayout(false, false);
    private final CoverTouchTracker tracker = new CoverTouchTracker();

    private void down(float y) {
        tracker.down(0, X, y, layout);
    }

    private void move(float y) {
        tracker.move(0, X, y, layout);
    }

    private void expect(int buttons) {
        assertEquals(buttons, tracker.getButtons(layout));
    }

    @Test
    public void slidesFromRestInBothDirections() {
        for (boolean slideTriggers : new boolean[]{false, true}) {
            tracker.setSlideTriggers(slideTriggers);
            down(REST);
            expect(NONE);
            move(TRIGGER);
            expect(LT);
            move(REST);
            expect(NONE);
            move(BUMPER);
            expect(LB);
            tracker.up(0);
            expect(NONE);
        }
    }

    @Test
    public void tapsUnlessOnlySlidesCount() {
        down(TRIGGER);
        expect(LT);
        tracker.up(0);

        tracker.setSlideTriggers(true);
        down(TRIGGER);
        expect(NONE);
        move(TRIGGER + 0.05f);
        expect(NONE);
        move(REST);
        move(TRIGGER);
        expect(LT);
    }

    @Test
    public void bumpersAlwaysTakeTaps() {
        tracker.setSlideTriggers(true);
        down(BUMPER);
        expect(LB);
        tracker.up(0);
        expect(NONE);

        // Whichever buttons the player has at the top
        CoverLayout swapped = new CoverLayout(true, false);
        tracker.down(0, X, TRIGGER, swapped);
        assertEquals(LB, tracker.getButtons(swapped));
        tracker.down(0, X, BUMPER, swapped);
        assertEquals(NONE, tracker.getButtons(swapped));
    }

    @Test
    public void slidingStraightToAnotherButtonSwitches() {
        tracker.setSlideTriggers(true);
        down(BUMPER);
        move(TRIGGER);
        expect(LT);
    }

    @Test
    public void restingOnAnEdgeDoesNotFlicker() {
        float edge = layout.getZone(2)[CoverLayout.TOP];
        down(REST);
        move(edge + 0.01f);
        expect(LT);
        move(edge - 0.02f);
        expect(LT);
        move(edge - 0.06f);
        expect(NONE);
        move(edge - 0.02f);
        expect(NONE);
    }

    @Test
    public void fingersAreIndependent() {
        tracker.down(0, X, REST, layout);
        tracker.down(1, 1 - X, REST, layout);
        tracker.move(0, X, TRIGGER, layout);
        tracker.move(1, 1 - X, BUMPER, layout);
        expect(LT | RB);
        tracker.up(0);
        expect(RB);
        tracker.clear();
        tracker.move(1, 1 - X, TRIGGER, layout);
        expect(NONE);
    }

    private void expectPressure(int min, int max) {
        int pressure = tracker.getPressure(LT, layout);
        assertTrue("" + pressure, pressure >= min && pressure <= max);
    }

    @Test
    public void triggersAreAllOrNothingUnlessGradual() {
        down(0.67f);
        expectPressure(255, 255);
        tracker.up(0);
        expectPressure(0, 0);
    }

    @Test
    public void gradualTriggerFollowsTheFinger() {
        tracker.setGradualTriggers(true);
        down(REST);
        expectPressure(0, 0);
        move(0.665f);
        expectPressure(33, 45);
        move(0.77f);
        expectPressure(130, 160);
        move(0.90f);
        expectPressure(255, 255);
        move(0.77f);
        expectPressure(130, 160);
        // Still held in the margin, as lightly as it gets
        move(0.64f);
        expectPressure(33, 33);
        move(REST);
        expectPressure(0, 0);

        // A tap at the near edge isn't full throttle either
        down(0.68f);
        expectPressure(33, 70);
    }

    @Test
    public void gradualTriggerAboveTheBumperWorksTheOtherWayUp() {
        CoverLayout swapped = new CoverLayout(true, false);
        tracker.setGradualTriggers(true);
        tracker.down(0, X, 0.33f, swapped);
        int light = tracker.getPressure(LT, swapped);
        tracker.move(0, X, 0.05f, swapped);
        assertEquals(255, tracker.getPressure(LT, swapped));
        assertTrue("" + light, light < 60);
    }

    @Test
    public void stepsTickOnceEach() {
        TriggerSteps steps = new TriggerSteps();
        int ticks = 0;
        for (int pressure = 33; pressure <= 255; pressure++) {
            ticks += steps.update(pressure) ? 1 : 0;
        }
        assertEquals(TriggerSteps.FULL_STEP, ticks);
        assertTrue(steps.isFull());
        // A shaky finger
        for (int i = 0; i < 10; i++) {
            assertFalse(steps.update(250 + i % 2 * 5));
        }
        assertTrue(steps.update(200));
        assertFalse(steps.isFull());
        assertTrue(steps.update(0));
        assertFalse(steps.isPressed());
    }
}
