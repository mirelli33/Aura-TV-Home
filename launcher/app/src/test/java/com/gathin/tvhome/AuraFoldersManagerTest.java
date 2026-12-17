package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AuraFoldersManagerTest {

    @Test
    public void classifiesCommonTvPackagesIntoSmartFolders() {
        assertEquals("streaming", AuraFoldersManager.classifySmartCategory("com.netflix.ninja"));
        assertEquals("streaming", AuraFoldersManager.classifySmartCategory("com.teamsmart.videomanager.tv")); // SmartTube
        assertEquals("streaming", AuraFoldersManager.classifySmartCategory("com.spotify.tv.android"));
        assertEquals("livetv", AuraFoldersManager.classifySmartCategory("es.plus.yomvi"));
        assertEquals("livetv", AuraFoldersManager.classifySmartCategory("com.rtve.androidtv"));
        assertEquals("livetv", AuraFoldersManager.classifySmartCategory("ar.tvplayer.tv")); // TiviMate / IPTV
        assertEquals("games", AuraFoldersManager.classifySmartCategory("com.nvidia.geforcenow"));
        assertEquals("games", AuraFoldersManager.classifySmartCategory("com.retroarch.aarch64"));
        assertEquals("utilities", AuraFoldersManager.classifySmartCategory("com.lonelycatgames.Xplore"));
    }
}
