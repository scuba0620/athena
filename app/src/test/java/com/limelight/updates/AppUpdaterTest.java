package com.limelight.updates;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class AppUpdaterTest {
    @Test
    public void readsBuildNumberFromTag() {
        assertEquals(12, AppUpdater.parseBuild("athena-12"));
        assertEquals(-1, AppUpdater.parseBuild("v20.2.6"));
        assertEquals(-1, AppUpdater.parseBuild("athena-beta"));
        assertEquals(-1, AppUpdater.parseBuild(null));
    }
}
