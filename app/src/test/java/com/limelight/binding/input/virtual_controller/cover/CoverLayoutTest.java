package com.limelight.binding.input.virtual_controller.cover;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CoverLayoutTest {
    @Test
    public void swaps() {
        assertEquals(CoverTriggerMapper.LB, new CoverLayout(false, false).getButton(0));
        assertEquals(CoverTriggerMapper.LT, new CoverLayout(true, false).getButton(0));
        assertEquals(CoverTriggerMapper.RB, new CoverLayout(false, true).getButton(0));
        assertEquals(CoverTriggerMapper.RT, new CoverLayout(true, true).getButton(0));
    }

    @Test
    public void movingStaysOnScreenAndKeepsSize() {
        CoverLayout layout = new CoverLayout(false, false);
        layout.move(0, layout.getZone(0), 5, 5);
        assertArrayEquals(new float[]{0.65f, 0.66f, 1, 1}, layout.getZone(0), 0.0001f);
    }

    @Test
    public void resizingHasLimits() {
        CoverLayout layout = new CoverLayout(false, false);
        layout.resize(0, layout.getZone(0), true, true, -5, -5);
        assertArrayEquals(new float[]{0, 0, 0.08f, 0.16f}, layout.getZone(0), 0.0001f);
        layout.resize(3, layout.getZone(3), false, false, -5, -5);
        assertArrayEquals(new float[]{0, 0, 1, 1}, layout.getZone(3), 0.0001f);
    }

    @Test
    public void emptySpaceAndOverlap() {
        CoverLayout layout = new CoverLayout(false, false);
        assertEquals(-1, layout.zoneAt(0.5f, 0.5f));
        layout.move(1, layout.getZone(1), -0.5f, 0);
        assertEquals(0, layout.zoneAt(0.16f, 0.2f));
        assertEquals(1, layout.zoneAt(0.34f, 0.2f));
    }

    @Test
    public void savesAndLoads() {
        CoverLayout layout = new CoverLayout(false, false);
        layout.move(2, layout.getZone(2), 0.1f, -0.2f);
        CoverLayout loaded = new CoverLayout(false, false);
        assertTrue(loaded.load(layout.serialize()));
        for (int i = 0; i < CoverLayout.ZONE_COUNT; i++) {
            assertArrayEquals(layout.getZone(i), loaded.getZone(i), 0.0001f);
        }
    }

    @Test
    public void ignoresBrokenSave() {
        CoverLayout layout = new CoverLayout(false, false);
        String before = layout.serialize();
        assertFalse(layout.load(null));
        assertFalse(layout.load("1,2,3"));
        assertFalse(layout.load(before.replace("0.3500", "NaN")));
        assertFalse(layout.load(before.replace("0.3500", "7")));
        assertEquals(before, layout.serialize());
    }
}
