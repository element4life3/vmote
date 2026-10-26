package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class WakeOnLanSendTest {

    @Test
    fun `send delivers the magic packet over UDP`() = runTest {
        DatagramSocket(0, InetAddress.getLoopbackAddress()).use { listener ->
            listener.soTimeout = 3000

            WakeOnLan.send("b8:d8:2d:ad:2b:b6", InetAddress.getLoopbackAddress(), listener.localPort)

            val received = DatagramPacket(ByteArray(256), 256)
            listener.receive(received)
            assertArrayEquals(
                WakeOnLan.magicPacket("b8:d8:2d:ad:2b:b6"),
                received.data.copyOfRange(0, received.length)
            )
        }
    }
}
