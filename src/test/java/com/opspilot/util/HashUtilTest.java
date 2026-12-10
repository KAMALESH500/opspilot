package com.opspilot.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HashUtilTest {

    @Test
    void normalizeIgnoresCaseWordOrderPunctuationAndStopWords() {
        assertEquals(HashUtil.normalize("Payment API is unavailable!"), HashUtil.normalize("unavailable payment api"));
    }

    @Test
    void normalizeHandlesNullAndBlank() {
        assertEquals("", HashUtil.normalize(null));
        assertEquals("", HashUtil.normalize("   "));
    }

    @Test
    void sameProblemGivesSameFingerprint() {
        String a = HashUtil.fingerprint("Payment API", "APPLICATION", "Service is DOWN, 500 errors");
        String b = HashUtil.fingerprint("payment api ", "APPLICATION", "down: service errors");
        assertEquals(a, b);
        assertEquals(64, a.length());
    }

    @Test
    void differentServiceOrCategoryGivesDifferentFingerprint() {
        String base = HashUtil.fingerprint("Payment API", "APPLICATION", "timeout");
        assertNotEquals(base, HashUtil.fingerprint("Auth Service", "APPLICATION", "timeout"));
        assertNotEquals(base, HashUtil.fingerprint("Payment API", "DATABASE", "timeout"));
    }

    @Test
    void sha256MatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", HashUtil.sha256("abc"));
    }
}
