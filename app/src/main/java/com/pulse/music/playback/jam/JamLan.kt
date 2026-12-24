package com.pulse.music.playback.jam

import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val JAM_PORT = 43821
internal const val BLOCK = 32768
private val random = SecureRandom()
private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

// The address travels in the invite so a hotspot doesn't need multicast discovery.
internal class Invite private constructor(val address: InetAddress, val code: String) {
    val key = SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(code.toByteArray()), "AES")

    companion object {
        fun create(address: InetAddress): Invite {
            require(address is Inet4Address && (address.isSiteLocalAddress || address.isLoopbackAddress))
            val bytes = address.address + ByteArray(6).also(random::nextBytes)
            val code = buildString {
                var acc = 0
                var bits = 0
                for (byte in bytes) {
                    acc = (acc shl 8) or (byte.toInt() and 255)
                    bits += 8
                    while (bits >= 5) {
                        bits -= 5
                        append(ALPHABET[(acc ushr bits) and 31])
                    }
                }
            }
            return Invite(address, code)
        }

        fun parse(raw: String): Invite {
            val code = raw.uppercase().filterNot { it.isWhitespace() || it == '-' }
                .replace('O', '0').replace('I', '1').replace('L', '1')
            require(code.length == 16 && code.all { it in ALPHABET })
            var bits = 0L
            for (ch in code.take(7)) bits = (bits shl 5) or ALPHABET.indexOf(ch).toLong()
            val address = InetAddress.getByAddress(ByteArray(4) { (bits shr (27 - it * 8)).toByte() })
            require(address.isSiteLocalAddress)
            return Invite(address, code)
        }
    }
}

internal fun localAddresses(): List<InetAddress> = NetworkInterface.getNetworkInterfaces()
    .toList().filter { it.isUp && !it.isLoopback &&
        it.name.startsWithAny("wlan", "swlan", "ap", "softap", "wifi", "eth", "bridge", "br_") }
    .sortedBy { if (it.name.startsWithAny("ap", "swlan", "softap", "br_")) 0 else 1 }
    .flatMap { it.inetAddresses.toList() }.filter { it is Inet4Address && it.isSiteLocalAddress }
    .distinct()

private fun String.startsWithAny(vararg prefixes: String) = prefixes.any { startsWith(it) }

@Serializable
internal data class Request(
    val action: String = "sync",
    val song: String = "",
    val position: Long = 0,
)

@Serializable
internal data class Snapshot(
    val song: String = "",
    val title: String = "",
    val artist: String = "",
    val duration: Long = 0,
    val position: Long = 0,
    val playing: Boolean = false,
    val phones: Int = 1,
)

// One short-lived room key, fresh connection challenges and ordered authenticated
// records. No audio URLs, invite codes or persistent device IDs on the wire.
internal class JamWire private constructor(
    private val socket: Socket, private val invite: Invite, private val server: Boolean,
) : Closeable {
    private val input = DataInputStream(socket.getInputStream().buffered())
    private val output = DataOutputStream(socket.getOutputStream().buffered())
    private val challenge = ByteArray(32)
    private var sent = 0L
    private var received = 0L

    init {
        socket.tcpNoDelay = true
        socket.soTimeout = 5000
        val ours = if (server) 0 else 16
        ByteArray(16).also(random::nextBytes).copyInto(challenge, ours)
        output.write(challenge, ours, 16)
        output.flush()
        input.readFully(challenge, 16 - ours, 16)
    }

    private fun aad(direction: Boolean, seq: Long) = java.nio.ByteBuffer.allocate(41)
        .put(challenge).put(if (direction) 1.toByte() else 0.toByte()).putLong(seq).array()

    fun send(bytes: ByteArray, count: Int = bytes.size) {
        require(count in 1..BLOCK)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, invite.key)
        cipher.updateAAD(aad(server, sent++))
        val encrypted = cipher.doFinal(bytes, 0, count)
        check(cipher.iv.size == 12)
        output.writeInt(encrypted.size)
        output.write(cipher.iv)
        output.write(encrypted)
        output.flush()
    }

    fun receive(): ByteArray {
        val size = input.readInt()
        if (size !in 17..BLOCK + 16) throw IOException("Invalid Jam record")
        val iv = ByteArray(12).also(input::readFully)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, invite.key, GCMParameterSpec(128, iv))
        cipher.updateAAD(aad(!server, received++))
        return cipher.doFinal(ByteArray(size).also(input::readFully))
    }

    fun request(request: Request) = send(Json.encodeToString(request).toByteArray())
    fun snapshot(state: Snapshot) = send(Json.encodeToString(state).toByteArray())
    fun readRequest() = Json.decodeFromString<Request>(receive().decodeToString())
    fun readSnapshot() = Json.decodeFromString<Snapshot>(receive().decodeToString())
    override fun close() = socket.close()

    companion object {
        fun accept(socket: Socket, invite: Invite) = JamWire(socket, invite, true)

        fun connect(invite: Invite, port: Int = JAM_PORT, socket: Socket = Socket()): JamWire {
            try {
                socket.connect(InetSocketAddress(invite.address, port), 3500)
                return JamWire(socket, invite, false)
            } catch (e: Exception) {
                socket.close()
                throw e
            }
        }
    }
}
