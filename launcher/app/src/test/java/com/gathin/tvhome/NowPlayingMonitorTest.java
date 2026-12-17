package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NowPlayingMonitorTest {

    @Test
    public void proceduralVisualizerBarsStayWithinNormalizedBoundsAndAnimateOverTime() {
        float[] t0 = new float[5];
        float[] t1 = new float[5];
        NowPlayingMonitor.computeProceduralBars(1000L, t0);
        NowPlayingMonitor.computeProceduralBars(1450L, t1);

        boolean changed = false;
        for (int i = 0; i < 5; i++) {
            assertTrue(t0[i] >= 0.15f && t0[i] <= 1.0f);
            assertTrue(t1[i] >= 0.15f && t1[i] <= 1.0f);
            if (Math.abs(t0[i] - t1[i]) > 0.01f) changed = true;
        }
        assertTrue(changed);
    }

    @Test
    public void firmwareHandoverRecognizesStockLaunchersAndRetentionBrands() {
        assertTrue(FirmwareHandoverHelper.isKnownStockLauncher("com.droidlogic.mboxlauncher"));
        assertTrue(FirmwareHandoverHelper.isKnownStockLauncher("com.google.android.apps.tv.launcherx"));
        assertFalse(FirmwareHandoverHelper.isKnownStockLauncher("com.gathin.tvhome"));

        assertTrue(FirmwareHandoverHelper.requiresStockLauncherRetention("Skyworth", "Coocaa"));
        assertFalse(FirmwareHandoverHelper.requiresStockLauncherRetention("Xiaomi", "MiTV"));
    }
}
