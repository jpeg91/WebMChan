package app.webmchan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SizeLimitsTest {
    @Test
    fun ultrawideIsLimitedByWidth() {
        assertEquals(864, SizeLimits.maxHeight(2560, 1080, 2048, 2048))
    }

    @Test
    fun tallPictureIsLimitedByHeight() {
        assertEquals(2048, SizeLimits.maxHeight(1080, 3840, 2048, 2048))
    }

    @Test
    fun noMaximumMeansNoLimit() {
        assertEquals(Int.MAX_VALUE, SizeLimits.maxHeight(2560, 1080, 0, 0))
    }

    @Test
    fun exactFitAtTheEdgeIsNotAClash() {
        assertFalse(SizeLimits.conflicts(2048, 1000, 1000, 1000, 2048, 2048))
    }

    @Test
    fun tooWideForHrClashes() {
        assertTrue(SizeLimits.conflicts(2560, 1080, 1000, 1000, 2048, 2048))
        assertFalse(SizeLimits.conflicts(1920, 1080, 1000, 1000, 2048, 2048))
    }
}
