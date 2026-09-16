package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket

class ProjectorConnectionTest {

    @Test
    fun `send writes the command bytes to the target address and port`() = runTest {
        val fakeProjector = DatagramSocket(0)
        val connection = ProjectorConnection(this)
        connection.connect("127.0.0.1", fakeProjector.localPort)
        connection.send(AwolCommands.POWER_ON)

        val packet = DatagramPacket(ByteArray(64), 64)
        fakeProjector.soTimeout = 2000
        fakeProjector.receive(packet)

        assertEquals("%1POWR 1", String(packet.data, 0, packet.length, Charsets.US_ASCII))

        fakeProjector.close()
        connection.disconnect()
    }

    @Test
    fun `incoming datagrams are parsed and published on the responses flow`() = runTest {
        val fakeProjector = DatagramSocket(0)
        val connection = ProjectorConnection(this)
        connection.connect("127.0.0.1", fakeProjector.localPort)

        connection.send(AwolCommands.POWER_QUERY)
        val requestPacket = DatagramPacket(ByteArray(64), 64)
        fakeProjector.soTimeout = 2000
        fakeProjector.receive(requestPacket)

        val replyBytes = "%1POWR=1".toByteArray(Charsets.US_ASCII)
        fakeProjector.send(DatagramPacket(replyBytes, replyBytes.size, requestPacket.address, requestPacket.port))

        val response = connection.responses.first()
        assertEquals(AwolResponse.Success("%1", "POWR", "1"), response)

        fakeProjector.close()
        connection.disconnect()
    }
}
