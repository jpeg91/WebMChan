package app.webmchan

import java.io.File
import java.util.Locale

/** One finished attempt of a Best quality conversion (see [Converter.convert]). */
internal data class BestTry(
    /** The video bitrate that was asked for. */
    val vKbps: Int,
    /** What came out: the file's size less its audio's expected share. */
    val videoBytes: Double,
    /** The whole file's size. */
    val size: Long,
)

/**
 * What the finished attempts of an unfinished conversion showed, saved after each one so that a
 * conversion that is killed (or cancelled) carries on with the next bitrate, not the first one again.
 */
internal data class AttemptRecord(
    /** How many attempts are finished. */
    val done: Int,
    /** The size being aimed for next (not Best quality, which plans from [tries]). */
    val budgetBytes: Double,
    /** Best quality's frame height, kept for every attempt. */
    val lockedHeight: Int = 0,
    val lastSize: Long = 0L,
    val lastVideoKbps: Int = 0,
    val lastAudioKbps: Int = 0,
    /** Best quality: the fullest result that fits (0 = none), which is kept as a file beside the record. */
    val bestSize: Long = 0L,
    val bestHeight: Int = 0,
    val bestVKbps: Int = 0,
    val tries: List<BestTry> = emptyList(),
    /** How long the last attempt's encoding step took, in seconds (0 = not known, or a record from an older version). */
    val lastPass2Sec: Double = 0.0,
) {
    fun encode(): String = buildString {
        appendLine("v1")
        appendLine("$done $budgetBytes $lockedHeight $lastSize $lastVideoKbps $lastAudioKbps $bestSize $bestHeight $bestVKbps $lastPass2Sec")
        tries.forEach { appendLine("${it.vKbps} ${it.videoBytes} ${it.size}") }
        appendLine("end")
    }

    /**
     * The record as it can be used, given the size of the kept file ([keptLength], 0 if there is none).
     * If that file isn't the one the record describes, the attempts that fitted are forgotten (they have
     * to be made again to get a file back) and only the oversized ones are kept. null = nothing usable.
     */
    fun checked(keptLength: Long, limitBytes: Long): AttemptRecord? {
        if (bestSize == 0L || keptLength == bestSize) return this
        val over = tries.filter { it.size > limitBytes }
        if (over.isEmpty()) return null
        return copy(done = over.size, tries = over, bestSize = 0L, bestHeight = 0, bestVKbps = 0)
    }

    companion object {
        /** null if the text isn't a complete record. */
        fun decode(text: String): AttemptRecord? = try {
            val lines = text.trim().lines()
            require(lines.first() == "v1" && lines.last() == "end")
            val h = lines[1].split(' ')
            AttemptRecord(
                h[0].toInt(), h[1].toDouble(), h[2].toInt(), h[3].toLong(), h[4].toInt(), h[5].toInt(),
                h[6].toLong(), h[7].toInt(), h[8].toInt(),
                lines.subList(2, lines.size - 1).map { line ->
                    val f = line.split(' ')
                    BestTry(f[0].toInt(), f[1].toDouble(), f[2].toLong())
                },
                // Absent in a record saved by an older version.
                lastPass2Sec = h.getOrNull(9)?.toDoubleOrNull() ?: 0.0,
            )
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * The files one conversion's record is kept in. They live beside the pass-1 analysis and are named the
 * same way, with a ".src" owner mark, so [Converter.pruneAnalysis] and the Cache page treat them alike.
 */
internal class AttemptFiles(dir: File, key: String) {
    private val name = "tries-" + java.security.MessageDigest.getInstance("SHA-1")
        .digest(key.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(Locale.US, it) }.take(24)
    private val record = File(dir, "$name.txt")
    private val owner = File(dir, "$name.src")

    /** Where Best quality keeps its fullest result that fits. */
    val best = File(dir, "$name.webm")

    fun load(limitBytes: Long): AttemptRecord? {
        val read = try {
            if (record.exists()) AttemptRecord.decode(record.readText()) else null
        } catch (_: Exception) {
            null
        }
        val usable = read?.checked(if (best.exists()) best.length() else 0L, limitBytes)
        // A file no record vouches for is from a run that was cut off: it mustn't linger.
        if (usable == null || usable.bestSize == 0L) best.delete()
        return usable
    }

    fun save(sourceId: String, r: AttemptRecord) {
        try {
            owner.writeText(sourceId)
            // Written aside and swapped in, so a kill part-way can't leave half a record.
            val tmp = File(record.path + ".tmp")
            tmp.writeText(r.encode())
            if (!tmp.renameTo(record)) {
                record.delete()
                tmp.renameTo(record)
            }
        } catch (_: Exception) {
            // Best effort: without it a resumed conversion just starts from the first attempt.
        }
    }

    fun clear() {
        record.delete()
        best.delete()
        owner.delete()
    }
}
