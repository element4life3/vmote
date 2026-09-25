package com.mkonieczki.valerionremote.net

import java.security.MessageDigest

// Valerion's AWOL Link security code (All Settings → Inputs → External Inputs → AWOL Link),
// verified on a Visionmaster Max on 2026-09-25. It is NOT standard PJLink class-1 authentication
// (md5(random + password) prefixed to the first command — the projector rejects that even with
// the right code). What it accepts, also what the open-source Unfolded Circle integration does:
//   projector: "PJLINK 1 <random>"   (instead of "PJLINK 0" when a code is set)
//   app:       md5(<code> + <random>) as 32 lowercase hex characters, on its own CR-terminated line
//   projector: "PJLINK 1 OK", or "PJLINK ERRA" and it hangs up
// after which commands work as in a session with no code. The code itself never crosses the network.

/** The most characters AWOL Link's security code setting accepts. */
const val SECURITY_CODE_MAX_LENGTH = 32

/** The projector's reply to the digest line when the code is right. */
internal const val SIGN_IN_ACCEPTED = "PJLINK 1 OK"

/** The projector's reply when the code is wrong or missing (it then closes the session). */
internal const val SIGN_IN_REJECTED = "PJLINK ERRA"

/** What the first line of a new session asks of the app. */
sealed class Greeting {
    /** No security code set: commands can be sent straight away. */
    data object Open : Greeting()

    /** A security code is set: answer with [securityCodeDigest] of this random first. */
    data class Challenge(val random: String) : Greeting()

    /** The projector refused the session outright. */
    data object Refused : Greeting()

    data class Unexpected(val line: String) : Greeting()
}

fun parseGreeting(line: String): Greeting {
    val parts = line.trim().split(" ")
    return when {
        line.startsWith("PJLINK 0") -> Greeting.Open
        line.startsWith(SIGN_IN_REJECTED) -> Greeting.Refused
        line.startsWith("PJLINK 1") && parts.size >= 3 && parts[2].isNotEmpty() -> Greeting.Challenge(parts[2])
        else -> Greeting.Unexpected(line)
    }
}

/** The line that signs in with [code] against the greeting's [random]. */
fun securityCodeDigest(code: String, random: String): String =
    MessageDigest.getInstance("MD5")
        .digest((code + random).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/** [input] reduced to what AWOL Link accepts: printable ASCII, at most [SECURITY_CODE_MAX_LENGTH]. */
fun sanitizeSecurityCode(input: String): String =
    input.filter { it.code in 0x20..0x7E }.take(SECURITY_CODE_MAX_LENGTH)
