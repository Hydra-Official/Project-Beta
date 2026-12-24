package com.pulse.music.playback.jam

import java.io.Closeable
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class JamHost(
    val invite: Invite,
    private val scope: CoroutineScope,
    private val answer: suspend (Request, Int) -> Snapshot,
    private val audio: suspend (String, Long) -> Pair<InputStream, Long>,
    private val countChanged: (Int) -> Unit,
    port: Int = JAM_PORT,
) : Closeable {
    private val server = ServerSocket().apply {
        reuseAddress = true
        bind(InetSocketAddress(invite.address, port), 16)
    }
    val port get() = server.localPort
    private val sockets = ConcurrentHashMap.newKeySet<Socket>()
    private val users = AtomicInteger(1)
    private var listener: Job? = null

    fun start() {
        listener = scope.launch(Dispatchers.IO) {
            while (isActive && !server.isClosed) {
                val socket = try { server.accept() } catch (_: IOException) { break }
                sockets.add(socket)
                if (server.isClosed || sockets.size > 40) {
                    sockets.remove(socket)
                    socket.close()
                    continue
                }
                launch {
                    try {
                        serve(JamWire.accept(socket, invite))
                    } catch (_: Exception) {
                        // Disconnects, expired streams and incorrect invites affect only this peer.
                    } finally {
                        sockets.remove(socket)
                        socket.close()
                    }
                }
            }
        }
    }

    private suspend fun serve(wire: JamWire) {
        val first = wire.readRequest()
        if (first.action == "audio") {
            val (source, remaining) = audio(first.song, first.position)
            source.use {
                wire.send(remaining.toString().toByteArray())
                val buffer = ByteArray(BLOCK)
                var left = remaining
                while (left > 0) {
                    val n = it.read(buffer, 0, minOf(left, BLOCK.toLong()).toInt())
                    if (n < 1) throw EOFException()
                    wire.send(buffer, n)
                    left -= n
                }
            }
            return
        }
        require(first.action == "sync")
        val count = users.incrementAndGet()
        try {
            countChanged(count)
            var request = first
            while (!server.isClosed) {
                wire.snapshot(answer(request, users.get()))
                request = wire.readRequest()
            }
        } finally {
            countChanged(users.decrementAndGet())
        }
    }

    override fun close() {
        server.close()
        sockets.forEach { runCatching { it.close() } }
        listener?.cancel()
    }
}

internal class JamStream(invite: Invite, song: String, offset: Long, port: Int = JAM_PORT) : Closeable {
    private val wire = JamWire.connect(invite, port)
    val length: Long
    private var buffer = byteArrayOf()
    private var at = 0
    init {
        try {
            wire.request(Request("audio", song, offset))
            length = wire.receive().decodeToString().toLong()
            require(length >= 0)
        } catch (e: Exception) {
            wire.close()
            throw e
        }
    }

    fun read(bytes: ByteArray, start: Int, size: Int): Int {
        if (at == buffer.size) {
            buffer = wire.receive()
            at = 0
        }
        val count = minOf(buffer.size - at, size)
        buffer.copyInto(bytes, start, at, at + count)
        at += count
        return count
    }

    override fun close() = wire.close()
}

// Compare the host's playback snapshot with the guest's playback clock.
// A bounded speed adjustment removes small errors without repeated seeks.
internal data class Alignment(val seek: Long? = null, val speed: Float = 1f)

internal fun alignment(target: Long, position: Long, playing: Boolean): Alignment {
    val delta = (target - position).coerceIn(-60_000, 60_000)
    return when {
        kotlin.math.abs(delta) > if (playing) 180 else 20 -> Alignment(seek = target)
        !playing || kotlin.math.abs(delta) <= 12 -> Alignment()
        else -> Alignment(speed = 1f + (delta / 1500f).coerceIn(-.04f, .04f))
    }
}
