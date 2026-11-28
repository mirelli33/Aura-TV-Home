package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class OtaUpdaterTest {

    @Test
    public void semverComparisonHandlesVPrefixAndMultiDigitNumbers() {
        assertTrue(OtaUpdater.isNewerVersion("v2.8.0", "2.7.0"));
        assertTrue(OtaUpdater.isNewerVersion("v2.10.0", "2.9.9"));
        assertTrue(OtaUpdater.isNewerVersion("3.0.0", "v2.99.99"));
        assertFalse(OtaUpdater.isNewerVersion("v2.7.0", "2.7.0"));
        assertFalse(OtaUpdater.isNewerVersion("v2.6.9", "2.7.0"));
        assertEquals(0, OtaUpdater.compareSemver("v2.7.0-beta", "2.7.0"));
    }
}
