package com.mkonieczki.valerionremote.net

import kotlin.time.TimeSource

// Plain-Kotlin stand-ins for Java calls this shared code can't use, since it also runs on iPhone.

private val start = TimeSource.Monotonic.markNow()

/** Like System.nanoTime() / 1_000_000: only differences between two readings mean anything. */
fun monotonicMillis(): Long = start.elapsedNow().inWholeMilliseconds

/** java.net.URLEncoder.encode(s, "UTF-8"): same output, so saved data stays compatible. */
fun urlEncode(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        when {
            c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code ||
                c == '.'.code || c == '-'.code || c == '*'.code || c == '_'.code -> append(c.toChar())
            c == ' '.code -> append('+')
            else -> append('%').append(HEX[c shr 4]).append(HEX[c and 15])
        }
    }
}

/** java.net.URLDecoder.decode(s, "UTF-8"); throws IllegalArgumentException on a bad escape, like it. */
fun urlDecode(s: String): String {
    val out = ArrayList<Byte>(s.length)
    var i = 0
    while (i < s.length) {
        when (val ch = s[i]) {
            '+' -> { out.add(' '.code.toByte()); i++ }
            '%' -> {
                require(i + 2 < s.length) { "Incomplete escape" }
                out.add(s.substring(i + 1, i + 3).toInt(16).toByte()); i += 3
            }
            else -> { out.addAll(ch.toString().encodeToByteArray().toList()); i++ }
        }
    }
    return out.toByteArray().decodeToString()
}

private const val HEX = "0123456789ABCDEF"

/** Lower-case hex MD5 of [input]'s UTF-8 bytes (RFC 1321). */
fun md5Hex(input: String): String {
    val msg = input.encodeToByteArray()
    val bitLen = msg.size.toLong() * 8
    val padLen = ((56 - (msg.size + 1) % 64) + 64) % 64
    val data = ByteArray(msg.size + 1 + padLen + 8)
    msg.copyInto(data)
    data[msg.size] = 0x80.toByte()
    for (k in 0 until 8) data[data.size - 8 + k] = (bitLen ushr (8 * k)).toByte()
    val s = intArrayOf(7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22, 7, 12, 17, 22,
        5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20, 5, 9, 14, 20,
        4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23, 4, 11, 16, 23,
        6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21, 6, 10, 15, 21)
    val t = IntArray(64) { (kotlin.math.abs(kotlin.math.sin((it + 1).toDouble())) * 4294967296.0).toLong().toInt() }
    var a0 = 0x67452301; var b0 = 0xefcdab89.toInt(); var c0 = 0x98badcfe.toInt(); var d0 = 0x10325476
    for (chunk in data.indices step 64) {
        val m = IntArray(16) { w ->
            (0 until 4).fold(0) { acc, k -> acc or ((data[chunk + w * 4 + k].toInt() and 0xFF) shl (8 * k)) }
        }
        var a = a0; var b = b0; var c = c0; var d = d0
        for (i in 0 until 64) {
            val (f, g) = when (i / 16) {
                0 -> ((b and c) or (b.inv() and d)) to i
                1 -> ((d and b) or (d.inv() and c)) to (5 * i + 1) % 16
                2 -> (b xor c xor d) to (3 * i + 5) % 16
                else -> (c xor (b or d.inv())) to (7 * i) % 16
            }
            val temp = d; d = c; c = b
            b += (a + f + t[i] + m[g]).rotateLeft(s[i])
            a = temp
        }
        a0 += a; b0 += b; c0 += c; d0 += d
    }
    return intArrayOf(a0, b0, c0, d0).joinToString("") { v ->
        (0 until 4).joinToString("") { k -> ((v ushr (8 * k)) and 0xFF).toString(16).padStart(2, '0') }
    }
}
