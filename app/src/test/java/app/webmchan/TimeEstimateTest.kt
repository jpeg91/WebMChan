package app.webmchan

import org.junit.Assert.assertEquals
import org.junit.Test

/** The opening "this will probably take" guess (TimeEstimate). Plain JVM tests: no phone needed (./gradlew test). */
class TimeEstimateTest {

    /** 1000 frames at 640x360, the size the figures were measured at, so the size factor is 1. */
    private fun estimate(vp9: Boolean, best: Boolean) = TimeEstimate.estimate(vp9, best, 1000.0, 640.0 * 360.0)

    @Test
    fun bestQualityCarriesTheMargin() {
        val vp9 = estimate(vp9 = true, best = true)
        assertEquals(1000 * 0.016 * 1.35, vp9.pass1Sec, 1e-9)
        assertEquals(1000 * 0.486 * 1.35, vp9.pass2Sec, 1e-9)
        val vp8 = estimate(vp9 = false, best = true)
        assertEquals(1000 * 0.024 * 1.35, vp8.pass1Sec, 1e-9)
        assertEquals(1000 * 0.082 * 1.35, vp8.pass2Sec, 1e-9)
    }

    @Test
    fun qualityModeIsUnchanged() {
        val e = estimate(vp9 = true, best = false)
        assertEquals(1000 * 0.016, e.pass1Sec, 1e-9)
        assertEquals(1000 * 0.341, e.pass2Sec, 1e-9)
    }

    @Test
    fun roundingUpNeverShowsLessThanTheEstimate() {
        assertEquals("about 10 min", TimeEstimate.phrase(12 * 60.0))
        assertEquals("about 15 min", TimeEstimate.phrase(12 * 60.0, roundUp = true))
        assertEquals("about 3 min", TimeEstimate.phrase(2.2 * 60.0, roundUp = true))
        assertEquals("about 1 h", TimeEstimate.phrase(58 * 60.0, roundUp = true))
        assertEquals("about 5 min", TimeEstimate.phrase(5 * 60.0, roundUp = true))
    }

    @Test
    fun aRetryNamesHowLongTheOversizedAttemptTook() {
        assertEquals(
            "The previous over-sized attempt took 6 min 12 s, so this one will probably take about the same.",
            TimeEstimate.retryMessage(372.4, previousOversized = true),
        )
        assertEquals(
            "The previous over-sized attempt took 45 s, so this one will probably take about the same.",
            TimeEstimate.retryMessage(45.9, previousOversized = true),
        )
    }

    @Test
    fun anAttemptThatFittedIsNotCalledOversized() {
        assertEquals(
            "The previous attempt took 2 min 0 s, so this one will probably take about the same.",
            TimeEstimate.retryMessage(120.0, previousOversized = false),
        )
    }

    @Test
    fun aRetryThatMustRedoTheFirstPassSaysSo() {
        assertEquals(
            "The previous over-sized attempt took 10 min 0 s, and this one has to redo the first pass as well, so it will probably take about 15 min.",
            TimeEstimate.retryMessage(600.0, previousOversized = true, extraPass1Sec = 300.0),
        )
    }
}
