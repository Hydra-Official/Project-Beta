package com.pulse.music.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerArtworkTest {
    @Test
    fun `requests a larger cover while preserving flags and query`() {
        assertEquals(
            "https://yt3.googleusercontent.com/cover=w1024-h1024-l90-rj?token=sample",
            playerArtworkOverride("https://yt3.googleusercontent.com/cover=w120-h120-l90-rj?token=sample"),
        )
        assertEquals(
            "https://lh3.googleusercontent.com/cover=s1024-c",
            playerArtworkOverride("https://lh3.googleusercontent.com/cover=s240-c"),
        )
    }

    @Test
    fun `keeps device images other hosts and already large covers`() {
        assertNull(playerArtworkOverride("content://media/external/audio/media/1"))
        assertNull(playerArtworkOverride("https://art.example/cover=w120-h120"))
        assertNull(playerArtworkOverride("https://yt3.googleusercontent.com/cover=w1200-h1200"))
    }
}
