package com.gathin.tvhome;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MultiBrandDebloaterTest {

    @Test
    public void detectsManufacturerProfilesAccurately() {
        assertEquals(MultiBrandDebloater.PROFILE_XIAOMI,
                MultiBrandDebloater.detectBrandProfile("Xiaomi", "Xiaomi", "MiTV-MSSP3"));
        assertEquals(MultiBrandDebloater.PROFILE_TCL,
                MultiBrandDebloater.detectBrandProfile("TCL", "TCL", "75C63B"));
        assertEquals(MultiBrandDebloater.PROFILE_SONY,
                MultiBrandDebloater.detectBrandProfile("Sony", "Sony", "BRAVIA 4K UR2"));
        assertEquals(MultiBrandDebloater.PROFILE_PHILIPS_HISENSE,
                MultiBrandDebloater.detectBrandProfile("TPVision", "Philips", "55OLED707"));
        assertEquals(MultiBrandDebloater.PROFILE_GOOGLE_TV,
                MultiBrandDebloater.detectBrandProfile("Google", "google", "Chromecast"));
    }

    @Test
    public void generatesStrictlyReversibleDisableUserCommandsAndBlocksInjection() {
        String script = MultiBrandDebloater.generateReversibleAdbCommands(
                Arrays.asList("com.xiaomi.statistic", "com.gathin.tvhome", "bad;rm -rf /"), false);
        assertEquals("pm disable-user --user 0 com.xiaomi.statistic", script);
        assertFalse(script.contains("uninstall"));
        assertFalse(script.contains("com.gathin.tvhome"));

        String restore = MultiBrandDebloater.generateReversibleAdbCommands(
                Arrays.asList("com.xiaomi.statistic"), true);
        assertEquals("pm enable --user 0 com.xiaomi.statistic", restore);
        assertTrue(MultiBrandDebloater.getCatalog().size() >= 20);
    }
}
