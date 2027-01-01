package app.webmchan

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * A board's picture size rules: the minimum and maximum width and height, applied to the frame
 * while keeping its aspect ratio. 0 = no such limit. None of this applies to a Custom resolution.
 */
object SizeLimits {
    /** The largest WebM width and height, as stated in the /wsg/ notice. Applied to every board. */
    const val BOARD_MAX_PX = 2048

    /** Smallest even height at which both minimums are met. 0 when there is no minimum. */
    fun minHeight(width: Int, height: Int, minW: Int, minH: Int): Int {
        if (minW <= 0 && minH <= 0) return 0
        val aspect = width.toDouble() / height
        val need = ceil(max(minH.toDouble(), minW / aspect)).toInt()
        return (need + 1) / 2 * 2
    }

    /** Largest even height at which both maximums are met. [Int.MAX_VALUE] when there is no maximum. */
    fun maxHeight(width: Int, height: Int, maxW: Int, maxH: Int): Int {
        if (maxW <= 0 && maxH <= 0) return Int.MAX_VALUE
        val aspect = width.toDouble() / height
        var most = Double.MAX_VALUE
        if (maxH > 0) most = maxH.toDouble()
        if (maxW > 0) most = min(most, maxW / aspect)
        // The small amount stops an exact fit being rounded down by floating point.
        return max(2, floor(most + 1e-6).toInt() / 2 * 2)
    }

    /**
     * True when the shape is so wide or so tall that no size meets both the minimum and the
     * maximum without cropping or stretching.
     */
    fun conflicts(width: Int, height: Int, minW: Int, minH: Int, maxW: Int, maxH: Int): Boolean =
        minHeight(width, height, minW, minH) > maxHeight(width, height, maxW, maxH)

    fun conflictMessage(minW: Int, minH: Int, maxW: Int, maxH: Int): String =
        "This shape can't meet both this board's minimum (${minW}×${minH}) and maximum " +
            "(${maxW}×${maxH}). Crop it in the editor, or use Custom with your own resolution."

    /**
     * The ffmpeg scale filter for a board that has a minimum and/or maximum: [height] is the
     * automatic pick, worked out again by ffmpeg on the real (auto-rotated) frame so that the
     * result is even, keeps its shape and stays inside the limits.
     */
    fun scaleFilter(height: Int, minW: Int, minH: Int, maxW: Int, maxH: Int): String {
        val want = if (minW > 0 || minH > 0) "2*ceil(max($height,max($minH,$minW/a))/2)" else "$height"
        val most = listOfNotNull(
            if (maxH > 0) "$maxH" else null,
            if (maxW > 0) "$maxW/a" else null,
        )
        val h = when (most.size) {
            0 -> want
            1 -> "min($want,2*floor((${most[0]}+0.000001)/2))"
            else -> "min($want,2*floor((min(${most[0]},${most[1]})+0.000001)/2))"
        }
        val w = if (maxW > 0) "min(2*ceil(oh*a/2),$maxW)" else "2*ceil(oh*a/2)"
        return "scale=w='$w':h='$h'"
    }
}
