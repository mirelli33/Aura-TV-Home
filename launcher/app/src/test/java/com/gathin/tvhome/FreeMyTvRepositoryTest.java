package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class FreeMyTvRepositoryTest {

    @Test
    public void cacheFileNameChangesWhenTitleOrImageUrlChanges() {
        FreeMyTvRepository.Pick pickA = new FreeMyTvRepository.Pick(
                "itunes_m_0", "movie", "Dune: Parte Dos",
                "Película · Ciencia ficción · Movistar Plus+",
                "Sinopsis de Dune", "★ 8.6", "2024", "Ciencia ficción",
                "Movistar Plus+", "com.movistarplus.androidtv",
                "https://example.com/dune2.jpg", "Dune Parte Dos",
                0xFF4A2816, 0xFF1A0E08, 0xFFFFB4A8);

        FreeMyTvRepository.Pick pickB = new FreeMyTvRepository.Pick(
                "itunes_m_0", "movie", "Spider-Man: Brand New Day",
                "Película · Acción · Movistar Plus+",
                "Sinopsis de Spider-Man", "★ 8.4", "2026", "Acción",
                "Movistar Plus+", "com.movistarplus.androidtv",
                "https://example.com/spiderman.jpg", "Spider-Man Brand New Day",
                0xFF4A2816, 0xFF1A0E08, 0xFFFFB4A8);

        String fileA = FreeMyTvRepository.cacheFileName(pickA);
        String fileB = FreeMyTvRepository.cacheFileName(pickB);

        assertNotEquals("Different movies at same slot must never share disk cache file", fileA, fileB);
        assertEquals("Same pick must produce deterministic cache file name", fileA, FreeMyTvRepository.cacheFileName(pickA));
    }

    @Test
    public void upgradeItunesArtworkPreservesPortrait2x3Ratio() {
        String raw = "https://is1-ssl.mzstatic.com/image/thumb/Video211/v4/99/c5/cover.jpg/170x170bb.png";
        String upgraded = FreeMyTvRepository.upgradeItunesArtworkUrl(raw);
        assertTrue(upgraded.contains("/600x900bb."));
        assertFalse(upgraded.contains("/800x450bb."));
    }

    @Test
    public void stripHtmlSummaryRemovesTagsAndKeepsCleanText() {
        String html = "<p><b>The Last of Us</b> sigue a Joel y Ellie &amp; su viaje.</p>";
        assertEquals("The Last of Us sigue a Joel y Ellie & su viaje.", FreeMyTvRepository.stripHtmlSummary(html));
    }

    @Test
    public void curatedCatalogHasUniqueIdsUniqueImagesAndRichMetadata() {
        List<FreeMyTvRepository.Pick> catalog = FreeMyTvRepository.buildStaticCuratedCatalog(
                new String[]{"Max", "com.hbo_android_tv"},
                new String[]{"Movistar Plus+", "com.movistarplus.androidtv"},
                new String[]{"SkyShowtime", "com.skyshowtime.skyshowtime.google"},
                new String[]{"Netflix", "com.netflix.ninja"},
                new String[]{"Prime Video", "com.amazon.amazonvideo.livingroom"},
                new String[]{"Disney+", "com.disney.disneyplus"},
                new String[]{"DAZN", "com.dazn"},
                new String[]{"RTVE Play", "com.rtve.androidtv"},
                new String[]{"TDTChannels", "laquay.com.canalestdt"}
        );

        assertFalse(catalog.isEmpty());
        Set<String> ids = new HashSet<>();
        Set<String> urls = new HashSet<>();
        int movies = 0, shows = 0, live = 0;

        for (FreeMyTvRepository.Pick p : catalog) {
            assertNotNull(p.id);
            assertTrue("Duplicate pick ID: " + p.id, ids.add(p.id));
            assertNotNull(p.imageUrl);
            assertFalse("Empty imageUrl for " + p.id, p.imageUrl.isEmpty());
            assertTrue("Duplicate imageUrl across different picks: " + p.imageUrl + " on " + p.id, urls.add(p.imageUrl));
            assertNotNull(p.synopsis);
            assertFalse("Synopsis must not be empty for " + p.id, p.synopsis.trim().isEmpty());
            assertNotNull(p.rating);
            assertFalse("Rating must not be empty for " + p.id, p.rating.trim().isEmpty());

            if ("movie".equals(p.kind)) movies++;
            else if ("tv".equals(p.kind)) shows++;
            else if ("live".equals(p.kind)) live++;
        }

        assertTrue("Expected at least 4 curated movies", movies >= 4);
        assertTrue("Expected at least 6 curated series", shows >= 6);
        assertTrue("Expected at least 3 live TV picks", live >= 3);
    }
}
