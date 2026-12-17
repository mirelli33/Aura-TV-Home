package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AuraLayoutEngineTest {

    @Test
    public void normalizesAllSupportedLayoutsAndAliases() {
        assertEquals(AuraLayoutEngine.LAYOUT_HERO, AuraLayoutEngine.normalizeLayout(null));
        assertEquals(AuraLayoutEngine.LAYOUT_HERO, AuraLayoutEngine.normalizeLayout("shelf"));
        assertEquals(AuraLayoutEngine.LAYOUT_CAROUSEL, AuraLayoutEngine.normalizeLayout("CAROUSEL"));
        assertEquals(AuraLayoutEngine.LAYOUT_CAROUSEL, AuraLayoutEngine.normalizeLayout("fan"));
        assertEquals(AuraLayoutEngine.LAYOUT_BENTO, AuraLayoutEngine.normalizeLayout("bento"));
        assertEquals(AuraLayoutEngine.LAYOUT_BENTO, AuraLayoutEngine.normalizeLayout("grid"));
        assertEquals(AuraLayoutEngine.LAYOUT_BAUHAUS, AuraLayoutEngine.normalizeLayout("bauhaus"));
        assertEquals(AuraLayoutEngine.LAYOUT_BAUHAUS, AuraLayoutEngine.normalizeLayout("glass"));
        assertEquals(4, AuraLayoutEngine.getAllLayouts().size());
    }

    @Test
    public void trendingFeedRequestsAreSkippedInMinimalLayouts() {
        assertTrue(AuraLayoutEngine.shouldFetchTrendingFeeds("hero", true));
        assertFalse(AuraLayoutEngine.shouldFetchTrendingFeeds("hero", false));
        assertFalse(AuraLayoutEngine.shouldFetchTrendingFeeds("bauhaus", true));
        assertFalse(AuraLayoutEngine.shouldFetchTrendingFeeds("bento", true));
        assertFalse(AuraLayoutEngine.shouldFetchTrendingFeeds("carousel", true));
    }
}
