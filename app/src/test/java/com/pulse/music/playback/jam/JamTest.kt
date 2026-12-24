package com.pulse.music.playback.jam

import java.net.InetAddress
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class JamTest {
    @Test(timeout = 10000) fun fourCharacterCodeFindsHostOnLan() {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val invite = Invite.create(InetAddress.getLoopbackAddress())
        val host = JamHost(invite, scope, { _, count -> Snapshot(phones = count) },
            { _, _ -> throw UnsupportedOperationException() }, {}, port = 0)
        try {
            host.start()
            val found = Invite.discover(invite.code.lowercase())
            assertEquals(4, found.code.length)
            assertEquals(invite.code, found.code)
            assertEquals(invite.address, found.address)
            assertEquals(invite.key, found.key)
        } finally {
            host.close()
            scope.cancel()
        }
    }

    @Test fun codesRoundTripAcrossWifiAndHotspotRanges() {
        for (ip in listOf("192.168.43.1", "10.247.53.144", "172.31.13.77")) {
            val invite = Invite.create(InetAddress.getByName(ip))
            val parsed = Invite.parse(invite.code.lowercase(), invite.address)
            assertEquals(invite.address, parsed.address)
            assertEquals(invite.key, parsed.key)
        }
        for (bad in listOf("ABC", "0000000000000000", "ZZZZZ", "0".repeat(17))) {
            assertTrue(runCatching { Invite.parse(bad, InetAddress.getByName("192.168.43.1")) }.isFailure)
        }
    }

    @Test fun correctsDriftWithoutRepeatedSeeking() {
        assertEquals(Alignment(), alignment(4211, 4200, true))
        assertEquals(Alignment(6000), alignment(6000, 4000, true))
        assertEquals(Alignment(2000), alignment(2000, 2050, false))
        assertEquals(1.04f, alignment(1100, 1000, true).speed)
        assertEquals(.96f, alignment(900, 1000, true).speed)
        var offset = 145.0
        var speed = 1f
        repeat(30) {
            val fix = alignment(5000 + offset.toLong(), 5000, true, speed)
            speed = fix.speed
            assertNull(fix.seek)
            offset -= (fix.speed - 1) * 180.0
        }
        assertTrue(offset < 15)
    }

    @Test(timeout = 15000) fun hostAndTwoGuestsShareControlsAndRangeReads() {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val address = InetAddress.getByName("127.0.0.1")
        val room = Invite.create(address)
        val current = AtomicReference(Snapshot("one", title = "Local recording", artist = "Example", duration = 90000))
        val members = AtomicInteger()
        val data = ByteArray(BLOCK * 8 + 37) { (it % 239).toByte() }
        val host = JamHost(room, scope,
            answer = { req, count ->
                current.updateAndGet { state ->
                    when (req.action) {
                        "play" -> state.copy(playing = true)
                        "pause" -> state.copy(playing = false)
                        "seek" -> state.copy(position = req.position)
                        else -> state
                    }
                }.copy(phones = count)
            },
            audio = { song, offset ->
                require(song == current.get().song && offset in 0..data.size.toLong())
                data.inputStream().apply { skip(offset) } to (data.size - offset)
            }, countChanged = members::set, port = 0)
        host.start()
        try {
            val port = host.port
            JamWire.connect(room, port).use { alice ->
                fun JamWire.action(action: String = "sync", position: Long = 0): Snapshot {
                    request(Request(action, "one", position))
                    return readSnapshot()
                }
                assertEquals(2, alice.action().phones)
                JamWire.connect(room, port).use { bob ->
                    assertEquals(3, bob.action().phones)
                    assertTrue(alice.action("play").playing)
                    assertTrue(bob.action().playing)
                    bob.action("seek", 43001)
                    assertEquals(43001L, alice.action().position)
                    assertFalse(bob.action("pause").playing)
                    assertFalse(alice.action().playing)
                    val offset = 1324
                    JamStream(room, "one", offset.toLong(), port).use { stream ->
                        val result = ByteArray(stream.length.toInt())
                        var start = 0
                        while (start < result.size) start += stream.read(result, start, minOf(713, result.size - start))
                        assertArrayEquals(data.copyOfRange(offset, data.size), result)
                    }
                    assertEquals(3, members.get())
                    assertTrue(runCatching { JamStream(room, "bad", 0, port).close() }.isFailure)
                    assertTrue(runCatching {
                        JamWire.connect(Invite.create(address), port).use { it.action("play") }
                    }.isFailure)
                    assertFalse(alice.action().playing)
                }
                runBlocking { withTimeout(1500) { while (members.get() != 2) delay(10) } }
                assertEquals(2, alice.action().phones)
                host.close()
                assertTrue(runCatching { alice.action() }.isFailure)
                assertTrue(runCatching { JamWire.connect(room, port).close() }.isFailure)
            }
        } finally {
            host.close()
            scope.cancel()
        }
    }
}
