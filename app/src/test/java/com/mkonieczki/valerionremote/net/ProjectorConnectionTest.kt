package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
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
        try {
            connection.connect("127.0.0.1", fakeProjector.localPort)
            connection.send(AwolCommands.POWER_ON)

            val packet = DatagramPacket(ByteArray(64), 64)
            fakeProjector.soTimeout = 2000
            fakeProjector.receive(packet)

            assertEquals("%1POWR 1", String(packet.data, 0, packet.length, Charsets.US_ASCII))
        } finally {
            fakeProjector.close()
            connection.disconnect()
        }
    }

    @Test
    fun `incoming datagrams are parsed and published on the responses flow`() = runTest {
        val fakeProjector = DatagramSocket(0)
        val connection = ProjectorConnection(this)
        try {
            connection.connect("127.0.0.1", fakeProjector.localPort)

            // Subscribe BEFORE triggering the exchange. `responses` has replay = 0, so a reply
            // emitted while no collector is attached is dropped — and first() would then wait
            // forever for a packet that already came and went. onSubscription fires after the
            // subscription is registered but before any emission, which is the signal we need.
            val subscribed = CompletableDeferred<Unit>()
            val received = async {
                connection.responses
                    .onSubscription { subscribed.complete(Unit) }
                    .first()
            }
            subscribed.await()

            connection.send(AwolCommands.POWER_QUERY)
            val requestPacket = DatagramPacket(ByteArray(64), 64)
            fakeProjector.soTimeout = 2000
            fakeProjector.receive(requestPacket)

            val replyBytes = "%1POWR=1".toByteArray(Charsets.US_ASCII)
            fakeProjector.send(DatagramPacket(replyBytes, replyBytes.size, requestPacket.address, requestPacket.port))

            assertEquals(AwolResponse.Success("%1", "POWR", "1"), received.await())
        } finally {
            fakeProjector.close()
            connection.disconnect()
        }
    }
}
