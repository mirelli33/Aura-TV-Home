package com.gathin.tvhome;

import org.junit.Test;

import io.nayuki.qrcodegen.QrCode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Pure JVM unit tests for v2.5.0 Smart TV features (Native QR encoding, Multi-Screensaver Gallery,
 * and Material Theme palettes).
 */
public class SmartTvFeaturesTest {

    @Test
    public void qrCodeEncodesCompanionUrlWithFinderPatterns() {
        QrCode qr = QrCode.encodeText("http://192.168.68.71:8765", QrCode.Ecc.MEDIUM);
        assertNotNull(qr);
        assertTrue("QR version should be >= 2", qr.version >= 2);
        assertTrue("QR size should be >= 25", qr.size >= 25);
        // Top-left finder pattern center (3,3) is always dark
        assertTrue(qr.getModule(3, 3));
        // Top-right finder pattern center (size-4, 3) is always dark
        assertTrue(qr.getModule(qr.size - 4, 3));
        // Bottom-left finder pattern center (3, size-4) is always dark
        assertTrue(qr.getModule(3, qr.size - 4));
    }

    @Test
    public void screensaverGalleryHasSixLabeledModes() {
        assertEquals(6, ScreensaverCanvasView.MODE_COUNT);
        assertEquals(ScreensaverCanvasView.MODE_COUNT, ScreensaverCanvasView.MODE_LABELS.length);
        for (String label : ScreensaverCanvasView.MODE_LABELS) {
            assertNotNull(label);
            assertTrue(label.trim().length() > 4);
        }
    }

    @Test
    public void materialPalettesAreValidForAllPresets() {
        String[] presets = {
                MaterialThemeHelper.PRESET_INDIGO,
                MaterialThemeHelper.PRESET_AURORA,
                MaterialThemeHelper.PRESET_OCEAN,
                MaterialThemeHelper.PRESET_SUNSET,
                MaterialThemeHelper.PRESET_FOREST,
                MaterialThemeHelper.PRESET_AMOLED,
                MaterialThemeHelper.PRESET_SOLAR
        };
        for (String preset : presets) {
            MaterialThemeHelper.Palette p = MaterialThemeHelper.getPaletteForPreset(preset);
            assertNotNull(p);
            assertTrue((p.primaryAccent & 0xFF000000) == 0xFF000000);
        }
    }

    @Test
    public void themeGalleryContainsAll36ThemesWithUniqueIds() {
        java.util.List<ThemeGallery.ThemeSpec> catalog = ThemeGallery.getCatalog();
        assertEquals(36, catalog.size());
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (ThemeGallery.ThemeSpec t : catalog) {
            assertTrue("Duplicate theme id: " + t.id, seen.add(t.id));
            assertTrue(t.columns >= 4 && t.columns <= 7);
            assertNotNull(ThemeGallery.findById(t.id));
        }
        assertNotNull(ThemeGallery.findById("halloween"));
        assertNotNull(ThemeGallery.findById("dock-glass"));
        assertNotNull(ThemeGallery.findById("m3_solar"));
    }
}
