package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test

class SecurityCodeTest {

    @Test
    fun `the digest is md5 of the code then the random, as lowercase hex`() {
        // Accepted by the real Visionmaster Max on 2026-09-25 (code "1234", greeting "PJLINK 1 9c3d2438").
        assertEquals("f1baa6e67bda0fb729c59f7c3eaeb866", securityCodeDigest("1234", "9c3d2438"))
        assertEquals("6ffbe2fbf4b8c4d1a07db709d80a29c4", securityCodeDigest("test123@", "6a27d5c3"))
    }

    @Test
    fun `no code greeting is Open`() {
        assertEquals(Greeting.Open, parseGreeting("PJLINK 0"))
        assertEquals(Greeting.Open, parseGreeting("PJLINK 0 "))
    }

    @Test
    fun `a code greeting carries its random`() {
        assertEquals(Greeting.Challenge("9c3d2438"), parseGreeting("PJLINK 1 9c3d2438"))
    }

    @Test
    fun `a code greeting without a random is unexpected`() {
        assertEquals(Greeting.Unexpected("PJLINK 1"), parseGreeting("PJLINK 1"))
    }

    @Test
    fun `an ERRA greeting is Refused`() {
        assertEquals(Greeting.Refused, parseGreeting("PJLINK ERRA"))
    }

    @Test
    fun `anything else is unexpected`() {
        assertEquals(Greeting.Unexpected("HELLO"), parseGreeting("HELLO"))
    }

    @Test
    fun `a code keeps printable ASCII and at most 32 characters`() {
        assertEquals("test123@ !~", sanitizeSecurityCode("test123@ !~"))
        assertEquals("abcd", sanitizeSecurityCode("ab€c\nd"))
        assertEquals("a".repeat(SECURITY_CODE_MAX_LENGTH), sanitizeSecurityCode("a".repeat(40)))
    }
}
