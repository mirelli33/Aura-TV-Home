package com.gathin.tvhome;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Pure JVM unit tests for TvPrivacyAudit (NetCheck classification, Package Audit status codes,
 * and ADB Security Traffic Light levels).
 */
public class TvPrivacyAuditTest {

    @Test
    public void netCheckNeverReportsBlockedWhenControlOffline() {
        assertEquals("nocontrol", TvPrivacyAudit.classifyNetCheckResult(false, false, false));
        assertEquals("nocontrol", TvPrivacyAudit.classifyNetCheckResult(false, true, false));
        assertEquals("blocked", TvPrivacyAudit.classifyNetCheckResult(true, false, false));
        assertEquals("reachable", TvPrivacyAudit.classifyNetCheckResult(true, true, false));
        assertEquals("unclear", TvPrivacyAudit.classifyNetCheckResult(true, false, true));
    }

    @Test
    public void categoryAuditReportsAccurateStatuses() {
        TvPrivacyAudit.CategoryAudit clean = new TvPrivacyAudit.CategoryAudit(
                "Adverts", 4, 0, Collections.emptyList(), false);
        assertEquals("off", clean.statusCode());

        TvPrivacyAudit.CategoryAudit partial = new TvPrivacyAudit.CategoryAudit(
                "Tracking", 2, 1, Collections.singletonList("com.xiaomi.statistic"), false);
        assertEquals("partial", partial.statusCode());

        TvPrivacyAudit.CategoryAudit user = new TvPrivacyAudit.CategoryAudit(
                "Tus Apps", 0, 14, Collections.emptyList(), true);
        assertEquals("stay", user.statusCode());

        TvPrivacyAudit.FullAudit full = new TvPrivacyAudit.FullAudit(
                Arrays.asList(clean, partial, user),
                Collections.singletonList("com.xiaomi.statistic"),
                14);
        assertTrue(full.hasPostOtaAlert());
    }

    @Test
    public void adbSecurityClassifiesExposureLevels() {
        assertEquals("high_risk", new TvPrivacyAudit.AdbSecurityStatus(true, true, false).level());
        assertEquals("open", new TvPrivacyAudit.AdbSecurityStatus(true, true, true).level());
        assertEquals("usb_only", new TvPrivacyAudit.AdbSecurityStatus(true, false, true).level());
        assertEquals("safe", new TvPrivacyAudit.AdbSecurityStatus(false, false, true).level());
        assertFalse(new TvPrivacyAudit.AdbSecurityStatus(false, false, true).describeSpanish().isEmpty());
    }
}
