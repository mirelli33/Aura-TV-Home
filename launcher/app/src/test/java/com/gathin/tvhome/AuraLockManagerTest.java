package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class AuraLockManagerTest {

    @Test
    public void validatesFourToSixDigitPinsStrictly() {
        assertTrue(AuraLockManager.isValidPinFormat("1234"));
        assertTrue(AuraLockManager.isValidPinFormat("000000"));
        assertTrue(AuraLockManager.isValidPinFormat(" 9393 "));
        assertFalse(AuraLockManager.isValidPinFormat(null));
        assertFalse(AuraLockManager.isValidPinFormat("123"));
        assertFalse(AuraLockManager.isValidPinFormat("1234567"));
        assertFalse(AuraLockManager.isValidPinFormat("12a4"));
    }

    @Test
    public void saltedSha256HashingIsDeterministicAndUniquePerSalt() {
        String s1 = AuraLockManager.generateSalt();
        String s2 = AuraLockManager.generateSalt();
        assertNotEquals(s1, s2);

        String h1 = AuraLockManager.hashPin("2580", s1);
        String h1Again = AuraLockManager.hashPin("2580", s1);
        String h2 = AuraLockManager.hashPin("2580", s2);

        assertEquals(64, h1.length());
        assertTrue(AuraLockManager.constantTimeEquals(h1, h1Again));
        assertFalse(AuraLockManager.constantTimeEquals(h1, h2));
        assertFalse(AuraLockManager.constantTimeEquals(h1, AuraLockManager.hashPin("2581", s1)));
    }
}
