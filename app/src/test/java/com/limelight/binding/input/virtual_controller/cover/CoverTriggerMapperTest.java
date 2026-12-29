package com.limelight.binding.input.virtual_controller.cover;

import static com.limelight.binding.input.virtual_controller.cover.CoverTriggerMapper.*;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CoverTriggerMapperTest {
    private static final int R0 = 0, R90 = 1, R180 = 2, R270 = 3;

    private static int zone(float x, float y, int cover, int inner) {
        return zoneAt(x, y, cover, inner, false, false);
    }

    @Test
    public void landscapeWithCoverBehindTopHalf() {
        // Upright, the cover's x=0 is at the hinge and x=1 at the outer edge. Turning the device
        // clockwise puts that outer edge at the top and the cover's top end at the right.
        assertEquals(RB, zone(0.9f, 0.1f, R0, R270));
        assertEquals(RT, zone(0.1f, 0.1f, R0, R270));
        assertEquals(LB, zone(0.9f, 0.9f, R0, R270));
        assertEquals(LT, zone(0.1f, 0.9f, R0, R270));
    }

    @Test
    public void landscapeWithCoverBehindBottomHalf() {
        // The hinge side of the cover is now the upper one
        assertEquals(LB, zone(0.1f, 0.1f, R0, R90));
        assertEquals(LT, zone(0.9f, 0.1f, R0, R90));
        assertEquals(RB, zone(0.1f, 0.9f, R0, R90));
        assertEquals(RT, zone(0.9f, 0.9f, R0, R90));
    }

    @Test
    public void samePhysicalSpotForEveryCoverRotation() {
        // One physical spot (0.9, 0.1 upright) as each cover display rotation reports it
        for (int inner = R0; inner <= R270; inner++) {
            int expected = zone(0.9f, 0.1f, R0, inner);
            assertEquals(expected, zone(0.1f, 0.1f, R90, inner));
            assertEquals(expected, zone(0.1f, 0.9f, R180, inner));
            assertEquals(expected, zone(0.9f, 0.9f, R270, inner));
        }
    }

    @Test
    public void everyRotationHasAllFourButtonsAndAnIdleStrip() {
        for (int cover = R0; cover <= R270; cover++) {
            for (int inner = R0; inner <= R270; inner++) {
                int corners = zone(0.1f, 0.1f, cover, inner) | zone(0.9f, 0.1f, cover, inner)
                        | zone(0.1f, 0.9f, cover, inner) | zone(0.9f, 0.9f, cover, inner);
                assertEquals(LB | RB | LT | RT, corners);
                assertEquals(NONE, zone(0.5f, 0.5f, cover, inner));
            }
        }
    }

    @Test
    public void swaps() {
        assertEquals(RT, zoneAt(0.9f, 0.1f, R0, R270, true, false));
        assertEquals(LB, zoneAt(0.9f, 0.1f, R0, R270, false, true));
        assertEquals(LT, zoneAt(0.9f, 0.1f, R0, R270, true, true));
    }

    @Test
    public void turnAroundHint() {
        assertTrue(isCoverBehindBottomHalf(R90));
        assertFalse(isCoverBehindBottomHalf(R270));
    }
}
