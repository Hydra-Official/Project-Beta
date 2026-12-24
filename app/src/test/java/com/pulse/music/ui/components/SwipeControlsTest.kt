package com.pulse.music.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeControlsTest {
    @Test fun horizontalAndVerticalSwipesAreDistinct() {
        assertEquals(Swipe.LEFT, swipeDirection(-75f, 20f, 56f))
        assertEquals(Swipe.RIGHT, swipeDirection(56f, -5f, 56f))
        assertEquals(Swipe.DOWN, swipeDirection(-17f, 90f, 72f))
        assertEquals(Swipe.UP, swipeDirection(3f, -42f, 32f))
    }

    @Test fun smallOrAmbiguousDragsDoNotTriggerActions() {
        assertNull(swipeDirection(0f, 0f, 0f))
        assertNull(swipeDirection(-55f, 5f, 56f))
        assertNull(swipeDirection(4f, 71f, 72f))
        assertNull(swipeDirection(-84f, 90f, 56f))
    }

    @Test fun releaseRespectsReversalsAndIntentionalFlicks() {
        assertFalse(settleForward(.6f, -1.6f, .15f))
        assertFalse(settleForward(.01f, 3f, .15f))
        assertFalse(settleForward(.12f, .2f, .15f))
        assertTrue(settleForward(.15f, 0f, .15f))
        assertTrue(settleForward(.08f, 1.5f, .15f))
    }
}
