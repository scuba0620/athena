package com.limelight.binding.input.virtual_controller.cover;

import static com.limelight.binding.input.virtual_controller.cover.CoverTriggerMapper.*;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CoverTriggerMapperTest {
    private static final int R0 = 0, R90 = 1, R180 = 2, R270 = 3;

    private static int button(float x, float y, int cover, int inner) {
        CoverLayout layout = new CoverLayout(false, false);
        float[] point = toPlayer(x, y, cover, inner);
        int zone = layout.zoneAt(point[0], point[1]);
        return zone == -1 ? NONE : layout.getButton(zone);
    }

    @Test
    public void landscapeWithCoverBehindTopHalf() {
        // Upright, the cover's x=0 is at the hinge and x=1 at the outer edge. Turning the device
        // clockwise puts that outer edge at the top and the cover's top end at the right.
        assertEquals(RB, button(0.9f, 0.1f, R0, R270));
        assertEquals(RT, button(0.1f, 0.1f, R0, R270));
        assertEquals(LB, button(0.9f, 0.9f, R0, R270));
        assertEquals(LT, button(0.1f, 0.9f, R0, R270));
    }

    @Test
    public void landscapeWithCoverBehindBottomHalf() {
        assertEquals(LB, button(0.1f, 0.1f, R0, R90));
        assertEquals(LT, button(0.9f, 0.1f, R0, R90));
        assertEquals(RB, button(0.1f, 0.9f, R0, R90));
        assertEquals(RT, button(0.9f, 0.9f, R0, R90));
    }

    @Test
    public void samePhysicalSpotForEveryCoverRotation() {
        for (int inner = R0; inner <= R270; inner++) {
            int expected = button(0.9f, 0.1f, R0, inner);
            assertEquals(expected, button(0.1f, 0.1f, R90, inner));
            assertEquals(expected, button(0.1f, 0.9f, R180, inner));
            assertEquals(expected, button(0.9f, 0.9f, R270, inner));
        }
    }

    @Test
    public void toCoverUndoesToPlayer() {
        for (int cover = R0; cover <= R270; cover++) {
            for (int inner = R0; inner <= R270; inner++) {
                float[] player = toPlayer(0.2f, 0.7f, cover, inner);
                assertArrayEquals(new float[]{0.2f, 0.7f},
                        toCover(player[0], player[1], cover, inner), 0.0001f);
            }
        }
    }
}
