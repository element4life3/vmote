package com.mkonieczki.valerionremote.net

sealed class AwolResponse {
    data class Success(val classPrefix: String, val command: String, val value: String) : AwolResponse()
    data class Error(val classPrefix: String, val command: String, val code: String, val message: String) : AwolResponse()
    data class Unrecognized(val raw: String) : AwolResponse()
}

object AwolResponseParser {
    private val ERROR_MESSAGES = mapOf(
        "ERR1" to "Not installed",
        "ERR2" to "Invalid parameter",
        "ERR3" to "Command not available",
        "ERR4" to "Device malfunction",
    )

    fun parse(raw: String): AwolResponse {
        val trimmed = raw.trim()
        val eqIndex = trimmed.indexOf('=')
        if (!trimmed.startsWith("%") || eqIndex == -1 || eqIndex < 3) {
            return AwolResponse.Unrecognized(raw)
        }
        val classPrefix = trimmed.take(2)
        val command = trimmed.substring(2, eqIndex)
        val value = trimmed.substring(eqIndex + 1)
        return if (value.startsWith("ERR")) {
            AwolResponse.Error(classPrefix, command, value, ERROR_MESSAGES[value] ?: "Unknown error")
        } else {
            AwolResponse.Success(classPrefix, command, value)
        }
    }
}
