package com.pulse.music

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class AndroidReleaseTest {
    private val release = Json.decodeFromString<AndroidRelease>(
        """{"versionCode":5,"versionName":"1.0.4","sha256":"${"ab".repeat(32)}"}"""
    )

    @Test fun onlyNewerBuilds() {
        assertTrue(release.eligible(4))
        assertFalse(release.eligible(5))
        assertFalse(release.eligible(6))
        assertEquals("Beta-Android-1.0.4.apk", release.filename)
    }

    @Test fun rejectInvalidMetadata() {
        assertFalse(release.copy(versionName = "../1.0.4").eligible(4))
        assertFalse(release.copy(sha256 = "0").eligible(4))
        assertFalse(release.copy(sha256 = "z".repeat(64)).eligible(4))
    }

    @Test fun deferredRemindersApplyOnlyToTheSameRelease() {
        assertFalse(shouldRemind(5, 5, 100, 99))
        assertTrue(shouldRemind(5, 5, 100, 100))
        assertTrue(shouldRemind(6, 5, 100, 99))
    }

    @Test fun releaseNotesAreOptionalAndBounded() {
        assertEquals("", release.notes)
        val updated = release.copy(notes = "Improved playback")
        assertEquals(updated, Json.decodeFromString<AndroidRelease>(Json.encodeToString(updated)))
        assertTrue(updated.eligible(4))
        assertFalse(release.copy(notes = "x".repeat(2001)).eligible(4))
    }
}
