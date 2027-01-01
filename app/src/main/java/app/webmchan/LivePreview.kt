// #livepreview
package app.webmchan

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Locale

/*
 * The live preview on the converting card: while a video is encoding, the picture box on its card shows the
 * frame that is being encoded right now, refreshed every so many frames.
 *
 * It costs almost nothing because ffmpeg is given a SECOND OUTPUT on the same command: one small JPEG, thinned
 * to one frame in every [Tuning.previewEveryFrames] BEFORE it is scaled (so only that one frame is
 * resized and JPEG-coded), constantly overwritten. The thinning counts frames, not seconds, so it keeps pace
 * with the encoder however fast or slow the phone is. The frames are counted as the encoder gets them (after
 * the frame-rate cap), so "every 30 frames" means every 30th frame of the finished video.
 * It shows the real frame being encoded (after the crop, the size change, the tone-mapping and the picked thumbnail frame), because it is made from the same
 * decode. Only the encoding pass has it (pass 1 writes nothing to show).
 *
 * This file holds the pieces with no Android work in them (the ffmpeg arguments and the filter graph change,
 * which unit tests check) and the small bit of state the card reads. The running of ffmpeg is in
 * [Converter.executeWithPreview].
 */
object LivePreview {
    /** The long side of the preview picture, in pixels. The card's box is small, so this is plenty. */
    const val MAX_EDGE = 160

    /** The picture's file name in the cache folder (ffmpeg writes "<name>.tmp" first, then renames it, so a half-written picture is never read). */
    const val FILE_NAME = "live-preview.jpg"

    /** The range "a picture every this many frames" can be set to in Advanced settings. 1 = every frame. */
    const val MIN_EVERY_FRAMES = 1
    const val MAX_EVERY_FRAMES = 1000
    const val DEFAULT_EVERY_FRAMES = 30

    /** The JPEG quality ffmpeg is told to use (2 is best, 31 worst). At this size 8 gives a few KB. */
    private const val JPEG_QUALITY = 8

    // ---- What the card reads ----

    /** True while an encoding pass is writing preview pictures. The card only shows the preview then. */
    var running by mutableStateOf(false)
        private set

    /** Set if the preview output ever made an encode fail: it is then left off until the app restarts. */
    @Volatile
    private var disabled = false

    fun usable(): Boolean = !disabled

    fun disable() {
        disabled = true
    }

    fun file(ctx: Context): File = File(ctx.cacheDir, FILE_NAME)

    /** Starts a pass: any older picture is thrown away, so the card never shows a frame from an earlier pass. */
    fun begin(ctx: Context) {
        delete(ctx)
        running = true
    }

    /** Ends a pass (finished, failed, skipped or cancelled): the picture is not in use, so it is deleted. */
    fun end(ctx: Context) {
        running = false
        delete(ctx)
    }

    fun delete(ctx: Context) {
        File(ctx.cacheDir, FILE_NAME).delete()
        File(ctx.cacheDir, "$FILE_NAME.tmp").delete()
    }

    // ---- The ffmpeg side (plain strings, checked by LivePreviewTest) ----

    /**
     * The filter that keeps one frame in every [everyFrames], starting with the first (frames 0, N, 2N ...), or
     * null for every frame (nothing to thin). Its quotes stop ffmpeg reading the comma as the end of the filter.
     */
    fun thinFilter(everyFrames: Int): String? {
        val n = everyFrames.coerceIn(MIN_EVERY_FRAMES, MAX_EVERY_FRAMES)
        return if (n <= 1) null else "select='not(mod(n,$n))'"
    }

    /**
     * Makes a frame fit inside [MAX_EDGE] x [MAX_EDGE] (aspect kept, even sides) and ready for JPEG.
     * Fast, not pretty: it is shown in a small box.
     */
    fun shrinkFilters(): String =
        "scale=$MAX_EDGE:$MAX_EDGE:force_original_aspect_ratio=decrease:force_divisible_by=2:flags=fast_bilinear," +
            "format=yuvj420p"

    /**
     * The filters for a source that is read straight (no filter graph): the frame-rate cap ([fpsFilter], or null
     * when the source is not reduced) comes first so the frames are counted as the encoder gets them, then the
     * frames are thinned, then [pictureFilters] (the crop, size and colour work the real output gets, without its
     * frame-rate cap) are applied to the few that are left, then the picture is shrunk.
     */
    fun plainChain(everyFrames: Int, fpsFilter: String?, pictureFilters: String): String =
        listOfNotNull(fpsFilter, thinFilter(everyFrames), pictureFilters, shrinkFilters()).joinToString(",")

    /** The tail every preview output has: no sound or extras, one JPEG, written over and over, via a temp name. */
    private fun outputTail(file: File, durationSec: Double): List<String> = listOf(
        "-an", "-sn", "-dn", "-map_metadata", "-1", "-map_chapters", "-1",
        "-t", String.format(Locale.US, "%.3f", durationSec),
        "-c:v", "mjpeg", "-q:v", JPEG_QUALITY.toString(),
        "-fps_mode", "passthrough",
        "-f", "image2", "-update", "1", "-atomic_writing", "1",
        file.absolutePath,
    )

    /**
     * The second output for a source read straight: the first video stream again, through [plainChain].
     * Added to the command AFTER the main output's file name, so its options belong to it alone.
     */
    fun plainOutput(file: File, durationSec: Double, fpsFilter: String?, pictureFilters: String, everyFrames: Int): List<String> =
        listOf("-map", "0:v:0", "-vf", plainChain(everyFrames, fpsFilter, pictureFilters)) + outputTail(file, durationSec)

    /**
     * For a command that uses a filter graph: the graph with the final picture [vout] split in two. One
     * copy still goes to [vout] (so the main output is unchanged), the other is thinned and shrunk into
     * [vpv]. null if the graph has no [vout] to split (then there is no preview).
     */
    fun splitGraph(graph: String, everyFrames: Int): String? {
        if (graph.indexOf("[vout]") < 0 || graph.contains("[vfull]") || graph.contains("[vpv]")) return null
        return graph.replace("[vout]", "[vfull]") +
            ";[vfull]split[vout][vsrc];[vsrc]" + listOfNotNull(thinFilter(everyFrames), shrinkFilters()).joinToString(",") + "[vpv]"
    }

    /** The second output for a filter-graph command: the [vpv] branch made by [splitGraph]. */
    fun graphOutput(file: File, durationSec: Double): List<String> =
        listOf("-map", "[vpv]") + outputTail(file, durationSec)

    /**
     * The first `q=` number of the LAST progress line of an ffmpeg log: the main video's quantiser. With a
     * second video output ffmpeg adds another q= to every progress line (the preview's), so reading just the
     * last q= in the log would read that one. Same answer as before when there is only one.
     */
    fun mainEncoderQ(log: String?): String? =
        STATS_Q.findAll(log.orEmpty()).lastOrNull()?.groupValues?.get(1)

    private val STATS_Q = Regex("""frame=\s*\d+[^\r\n]*?\bq=(-?\d+(?:\.\d+)?)""")
}
