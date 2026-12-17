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
        assertTrue(OtaUpdater.isNewerVersion("3.1.1", "v3.1.0"));
        assertFalse(OtaUpdater.isNewerVersion("v2.7.0", "2.7.0"));
        assertFalse(OtaUpdater.isNewerVersion("v2.6.9", "2.7.0"));
        assertEquals(0, OtaUpdater.compareSemver("v2.7.0-beta", "2.7.0"));
    }

    @Test
    public void attachesBearerAuthOnlyToGitHubApiAndNeverToRedirectedBlobStorage() {
        String pat = "github_pat_11ABCDEF0123456789_secretXYZ9A2F";
        assertTrue(OtaUpdater.shouldAttachGitHubAuthHeader("api.github.com", pat));
        assertTrue(OtaUpdater.shouldAttachGitHubAuthHeader("raw.githubusercontent.com", pat));
        assertFalse(OtaUpdater.shouldAttachGitHubAuthHeader("objects.githubusercontent.com", pat));
        assertFalse(OtaUpdater.shouldAttachGitHubAuthHeader("evil.example.com", pat));
        assertFalse(OtaUpdater.shouldAttachGitHubAuthHeader("api.github.com", ""));
    }

    @Test
    public void selectsApiOctetStreamUrlWhenPrivateTokenIsPresent() {
        String apiUrl = "https://api.github.com/repos/mirelli33/Aura-TV-Home/releases/assets/998877";
        String browserUrl = "https://github.com/mirelli33/Aura-TV-Home/releases/download/v3.1.1/AuraTVHome-release.apk";

        assertEquals(apiUrl, OtaUpdater.selectReleaseAssetUrl(apiUrl, browserUrl, true));
        assertEquals(browserUrl, OtaUpdater.selectReleaseAssetUrl(apiUrl, browserUrl, false));
    }

    @Test
    public void validatesAndMasksFineGrainedPatWithoutLeakingSecret() {
        String pat = "github_pat_11ABCDEF0123456789_secretXYZ9A2F";
        assertTrue(OtaUpdater.isValidGitHubTokenFormat(pat));
        assertFalse(OtaUpdater.isValidGitHubTokenFormat("short"));
        assertFalse(OtaUpdater.isValidGitHubTokenFormat("bad token with spaces 12345678"));

        String masked = OtaUpdater.maskGitHubToken(pat);
        assertEquals("github_pat_••••9A2F", masked);
        assertFalse(masked.contains("secretXYZ"));
    }
}
