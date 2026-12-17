package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CompanionSecurityTest {

    @Test
    public void mutatingEndpointsAlwaysRequireAuthenticationExceptOnTvPairing() {
        assertFalse(PhoneCompanionServer.isMutatingRequest("POST", "/api/pair"));
        assertFalse(PhoneCompanionServer.isMutatingRequest("GET", "/api/status"));
        assertFalse(PhoneCompanionServer.isMutatingRequest("GET", "/api/themes"));

        assertTrue(PhoneCompanionServer.isMutatingRequest("GET", "/api/action"));
        assertTrue(PhoneCompanionServer.isMutatingRequest("POST", "/api/action"));
        assertTrue(PhoneCompanionServer.isMutatingRequest("POST", "/api/install-apk"));
        assertTrue(PhoneCompanionServer.isMutatingRequest("POST", "/api/config"));
        assertTrue(PhoneCompanionServer.isMutatingRequest("POST", "/api/folders"));
        assertTrue(PhoneCompanionServer.isMutatingRequest("POST", "/api/debloat"));
    }

    @Test
    public void corsPolicyAllowsPrivateLanAndBlocksExternalWebsites() {
        assertTrue(PhoneCompanionServer.isAllowedCorsOrigin(null));
        assertTrue(PhoneCompanionServer.isAllowedCorsOrigin(""));
        assertTrue(PhoneCompanionServer.isAllowedCorsOrigin("http://192.168.1.55:8765"));
        assertTrue(PhoneCompanionServer.isAllowedCorsOrigin("http://10.0.0.12:8765"));
        assertTrue(PhoneCompanionServer.isAllowedCorsOrigin("http://172.20.10.4:8765"));
        assertTrue(PhoneCompanionServer.isAllowedCorsOrigin("http://localhost:8765"));

        assertFalse(PhoneCompanionServer.isAllowedCorsOrigin("https://evil.example.com"));
        assertFalse(PhoneCompanionServer.isAllowedCorsOrigin("http://172.32.0.1"));
        assertFalse(PhoneCompanionServer.isAllowedCorsOrigin("http://8.8.8.8:8765"));
    }

    @Test
    public void apkMagicHeaderValidatorRejectsNonZipPayloads() {
        assertTrue(UpdateFileProvider.hasValidApkMagic(new byte[]{0x50, 0x4B, 0x03, 0x04, 0x14}, 5));
        assertFalse(UpdateFileProvider.hasValidApkMagic(new byte[]{0x3C, 0x68, 0x74, 0x6D}, 4));
        assertFalse(UpdateFileProvider.hasValidApkMagic(new byte[]{0x50, 0x4B}, 2));
    }
}
