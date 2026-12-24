@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.pulse.music.playback.jam

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException

// Guest media stays in the player buffer, outside the persistent catalog cache.
internal class JamDataSource(
    private val normal: DataSource,
    private val jam: JamController,
) : DataSource {
    private var stream: JamStream? = null
    private var current: Uri? = null
    private var remaining = 0L

    override fun addTransferListener(listener: TransferListener) = normal.addTransferListener(listener)

    override fun open(spec: DataSpec): Long {
        if (spec.uri.scheme != "jam") return normal.open(spec)
        try {
            val invite = jam.guestInvite ?: throw IOException("Jam ended")
            val source = JamStream(invite, spec.uri.lastPathSegment ?: throw IOException(), spec.position)
            current = spec.uri
            stream = source
            remaining = if (spec.length == C.LENGTH_UNSET.toLong()) source.length else minOf(source.length, spec.length)
            return remaining
        } catch (e: Exception) {
            throw IOException("Jam audio is unavailable", e)
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        val source = stream ?: return normal.read(buffer, offset, length)
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        try {
            val n = source.read(buffer, offset, minOf(remaining, length.toLong()).toInt())
            remaining -= n
            return n
        } catch (e: Exception) {
            throw IOException("Jam audio interrupted", e)
        }
    }

    override fun getUri(): Uri? = current ?: normal.uri
    override fun getResponseHeaders() = if (current != null) emptyMap() else normal.responseHeaders
    override fun close() {
        val source = stream
        current = null
        stream = null
        if (source == null) normal.close() else source.close()
    }
}
