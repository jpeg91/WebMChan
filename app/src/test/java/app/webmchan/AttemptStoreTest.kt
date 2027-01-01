package app.webmchan

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

/** The saved record of finished attempts (AttemptStore). Plain JVM tests: no phone needed (./gradlew test). */
class AttemptStoreTest {

    private val limit = 1000L
    private val over = BestTry(500, 1100.5, 1200L)
    private val under = BestTry(380, 850.0, 900L)
    private val withBest = AttemptRecord(2, 990.0, 360, 900L, 380, 64, 900L, 360, 380, listOf(over, under))

    @Test
    fun survivesBeingWrittenAndRead() {
        assertEquals(withBest, AttemptRecord.decode(withBest.encode()))
    }

    @Test
    fun theLastAttemptsTimeIsKept() {
        val r = withBest.copy(lastPass2Sec = 372.4)
        assertEquals(372.4, AttemptRecord.decode(r.encode())!!.lastPass2Sec, 0.0)
    }

    /** A record saved before the time was kept has one number fewer on its first line: still readable, time unknown. */
    @Test
    fun aRecordFromAnOlderVersionStillLoads() {
        val old = "v1\n2 990.0 360 900 380 64 900 360 380\n500 1100.5 1200\n380 850.0 900\nend\n"
        assertEquals(withBest, AttemptRecord.decode(old))
        assertEquals(0.0, AttemptRecord.decode(old)!!.lastPass2Sec, 0.0)
    }

    @Test
    fun halfWrittenTextIsIgnored() {
        assertEquals(null, AttemptRecord.decode(withBest.encode().dropLast(8)))
        assertEquals(null, AttemptRecord.decode(""))
    }

    @Test
    fun missingKeptFileForgetsOnlyTheAttemptsThatFitted() {
        val r = withBest.checked(0L, limit)!!
        assertEquals(1, r.done)
        assertEquals(listOf(over), r.tries)
        assertEquals(0L, r.bestSize)
        assertEquals(null, withBest.copy(done = 1, tries = listOf(under)).checked(0L, limit))
    }

    @Test
    fun savedRecordComesBackForTheSameConversionOnly() {
        val dir = Files.createTempDirectory("tries").toFile()
        try {
            val first = AttemptRecord(1, 800.0, lastSize = 1200L, lastVideoKbps = 500, lastAudioKbps = 64)
            AttemptFiles(dir, "video|settings").save("content://video", first)
            assertEquals(first, AttemptFiles(dir, "video|settings").load(limit))
            assertEquals(null, AttemptFiles(dir, "video|other settings").load(limit))
            AttemptFiles(dir, "video|settings").clear()
            assertEquals(0, dir.listFiles()!!.size)
        } finally {
            dir.deleteRecursively()
        }
    }
}
