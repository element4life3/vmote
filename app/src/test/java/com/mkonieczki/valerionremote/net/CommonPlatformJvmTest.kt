package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import kotlin.random.Random

// The shared code's stand-ins (shared/.../CommonPlatform.kt) must match the Java calls the app
// used before 1.13: scenes and learned picture lists saved by older versions are decoded with
// them, and the security code sign-in depends on the MD5.
class CommonPlatformJvmTest {
    private val samples = listOf(
        "", "Cinema", "HDR Filmmaker", "a b+c", "50% & more", "Dolby Vision Bright,Dark",
        "ünïcødé ✓ 🎬", "*.-_~!'()", "line\nbreak", "=;/?:@#",
    ) + List(500) { seed ->
        val r = Random(seed)
        String(CharArray(r.nextInt(0, 24)) { (r.nextInt(1, 0x2FF)).toChar() })
    }

    @Test
    fun `urlEncode matches URLEncoder`() {
        for (s in samples) assertEquals(s, URLEncoder.encode(s, "UTF-8"), urlEncode(s))
    }

    @Test
    fun `urlDecode matches URLDecoder`() {
        for (s in samples) {
            val encoded = URLEncoder.encode(s, "UTF-8")
            assertEquals(s, URLDecoder.decode(encoded, "UTF-8"), urlDecode(encoded))
        }
        for (raw in listOf("a+b", "%41%42", "plain", "%e2%9c%93")) {
            assertEquals(raw, URLDecoder.decode(raw, "UTF-8"), urlDecode(raw))
        }
    }

    @Test
    fun `md5Hex matches MessageDigest`() {
        for (s in samples + List(70) { "x".repeat(it) }) {
            val expected = MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            assertEquals(s, expected, md5Hex(s))
        }
    }
}
