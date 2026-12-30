package com.limelight.binding.input.virtual_controller.handheld;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HandheldLayoutTest {
    private static final String[] SIZES = {"large", "medium", "small"};
    private static final int[][] DISPLAYS = {{2184, 1968}, {1968, 2184}, {2208, 1840}, {2160, 1856}};
    private static final double[] ASPECTS = {16 / 9.0, 16 / 10.0, 21 / 9.0, 2184 / 1968.0, 4 / 3.0};

    @Test
    public void everythingFitsWithoutOverlap() {
        for (int[] display : DISPLAYS) {
            for (double aspect : ASPECTS) {
                for (String size : SIZES) {
                    for (boolean shoulders : new boolean[]{false, true}) {
                        HandheldLayout layout =
                                HandheldLayout.create(display[0], display[1], aspect, size, shoulders);
                        assertNotNull(layout);
                        check(layout, aspect, display[0] + "x" + display[1] + " " + aspect + " " + size + " " + shoulders);
                    }
                }
            }
        }
    }

    private static void check(HandheldLayout layout, double aspect, String name) {
        float[] s = layout.screen;
        assertTrue(name, s[0] >= 0 && s[1] >= 0 && s[2] <= layout.width);
        assertEquals(name, aspect, (s[2] - s[0]) / (s[3] - s[1]), 0.01);

        for (int a : layout.getElementIds()) {
            float[] r = layout.getElement(a);
            assertTrue(name + " bounds " + a, r[0] >= 0 && r[2] <= layout.width
                    && r[1] >= layout.bezel[HandheldLayout.BOTTOM] && r[3] <= layout.height);
            for (int b : layout.getElementIds()) {
                float[] o = layout.getElement(b);
                boolean overlap = r[0] + 1 < o[2] && o[0] + 1 < r[2] && r[1] + 1 < o[3] && o[1] + 1 < r[3];
                assertTrue(name + " overlap " + a + " " + b, a == b || !overlap);
            }
        }
    }

    @Test
    public void onlyOnSquarishDisplays() {
        assertNull(HandheldLayout.create(2520, 1080, 16 / 9.0, "large", false));
        assertNull(HandheldLayout.create(1080, 2520, 16 / 9.0, "large", false));
        assertNull(HandheldLayout.create(0, 0, 16 / 9.0, "large", false));
    }

    @Test
    public void shouldersOnlyWhenAsked() {
        assertNull(HandheldLayout.create(2184, 1968, 16 / 9.0, "large", false).getElement(HandheldLayout.LB));
        assertNotNull(HandheldLayout.create(2184, 1968, 16 / 9.0, "large", true).getElement(HandheldLayout.LB));
    }
}
