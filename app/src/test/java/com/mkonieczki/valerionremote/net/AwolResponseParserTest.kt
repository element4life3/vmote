package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test

class AwolResponseParserTest {

    @Test
    fun `parses a status response into Success`() {
        val result = AwolResponseParser.parse("%1POWR=1")
        assertEquals(AwolResponse.Success("%1", "POWR", "1"), result)
    }

    @Test
    fun `parses an OK acknowledgement into Success`() {
        val result = AwolResponseParser.parse("%3PICT=OK")
        assertEquals(AwolResponse.Success("%3", "PICT", "OK"), result)
    }

    @Test
    fun `parses a known error code with its documented message`() {
        val result = AwolResponseParser.parse("%1POWR=ERR3")
        assertEquals(AwolResponse.Error("%1", "POWR", "ERR3", "Command not available"), result)
    }

    @Test
    fun `parses an unmapped error code with a generic fallback message`() {
        val result = AwolResponseParser.parse("%3LASL=ERR9")
        assertEquals(AwolResponse.Error("%3", "LASL", "ERR9", "Unknown error"), result)
    }

    @Test
    fun `handles an empty value such as a discovery acknowledgement`() {
        val result = AwolResponseParser.parse("%2ACKN=")
        assertEquals(AwolResponse.Success("%2", "ACKN", ""), result)
    }

    @Test
    fun `treats a string with no equals sign as unrecognized`() {
        val result = AwolResponseParser.parse("garbage")
        assertEquals(AwolResponse.Unrecognized("garbage"), result)
    }

    @Test
    fun `trims surrounding whitespace before parsing`() {
        val result = AwolResponseParser.parse("  %1POWR=1  ")
        assertEquals(AwolResponse.Success("%1", "POWR", "1"), result)
    }
}
