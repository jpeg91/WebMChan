package app.webmchan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Remove Audio Stream's file name and ffmpeg arguments (RemoveAudioRunner.kt). Plain JVM tests: no phone needed (./gradlew test). */
class RemoveAudioTest {
    @Test
    fun outputNameAddsNoAudioBeforeTheEnding() {
        assertEquals("clip_no-audio.webm", RemoveAudio.outputName("clip.webm"))
        assertEquals("my clip_no-audio.webm", RemoveAudio.outputName("my clip.WEBM"))
    }

    @Test
    fun outputNameKeepsOnlySafeCharacters() {
        assertEquals("my clip 2_no-audio.webm", RemoveAudio.outputName("my clip (2).webm"))
        assertEquals("ab_no-audio.webm", RemoveAudio.outputName("a&b#.webm"))
        assertEquals("video_no-audio.webm", RemoveAudio.outputName("???.webm"))
        assertEquals("video_no-audio.webm", RemoveAudio.outputName(""))
    }

    @Test
    fun outputNameOfAFileWithNoEndingKeepsTheWholeName() {
        assertEquals("noending_no-audio.webm", RemoveAudio.outputName("noending"))
    }

    @Test
    fun argsCopyTheVideoAndMapNoAudio() {
        val a = RemoveAudio.args("/in.webm", "/out.webm")
        assertEquals(listOf("-i", "/in.webm"), a.subList(a.indexOf("-i"), a.indexOf("-i") + 2))
        // Only video is mapped, and it is copied, never re-encoded.
        assertEquals("0:v", a[a.indexOf("-map") + 1])
        assertEquals(1, a.count { it == "-map" })
        assertEquals("copy", a[a.indexOf("-c") + 1])
        assertFalse(a.contains("0:a"))
        assertFalse(a.contains("libvpx") || a.contains("libvpx-vp9"))
        assertEquals("/out.webm", a.last())
        assertTrue(a.contains("webm"))
    }
}
