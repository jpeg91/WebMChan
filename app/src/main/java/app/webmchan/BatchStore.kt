// #batchstore
package app.webmchan

import android.content.Context
import android.net.Uri
import app.webmchan.battle.ConversionFacts
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saves the queue and the Finished list to a small JSON file in the app's private storage, so they
 * come back if the app is closed or Android stops it. Loaded once, when the app starts.
 */
object BatchStore {
    private const val FILE = "batch_state.json"
    private const val VERSION = 1

    /** [runActive]: a batch was running (or paused) when this was saved, so it didn't finish cleanly. */
    data class State(val queue: List<QueueItem>, val finished: List<QueueItem>, val lastId: Long, val runActive: Boolean)

    fun save(ctx: Context, queue: List<QueueItem>, finished: List<QueueItem>, lastId: Long, runActive: Boolean) {
        try {
            val root = JSONObject()
            root.put("version", VERSION)
            root.put("lastId", lastId)
            root.put("runActive", runActive)
            root.put("queue", JSONArray().apply { queue.forEach { put(toJson(it)) } })
            root.put("finished", JSONArray().apply { finished.forEach { put(toJson(it)) } })

            // Write to a temporary file, then swap it in, so a crash mid-write can't corrupt the saved copy.
            val tmp = File(ctx.filesDir, "$FILE.tmp")
            tmp.writeText(root.toString())
            val dest = File(ctx.filesDir, FILE)
            if (!tmp.renameTo(dest)) {
                dest.delete()
                tmp.renameTo(dest)
            }
        } catch (_: Exception) {
            // Best effort: losing a save is not worth interrupting a conversion for.
        }
    }

    /** null if nothing was saved, or the file can't be read. */
    fun load(ctx: Context): State? {
        return try {
            val file = File(ctx.filesDir, FILE)
            if (!file.exists()) return null
            val root = JSONObject(file.readText())
            State(
                queue = readItems(root.optJSONArray("queue")),
                finished = readItems(root.optJSONArray("finished")),
                lastId = root.optLong("lastId", 0L),
                runActive = root.optBoolean("runActive", false),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readItems(arr: JSONArray?): List<QueueItem> {
        if (arr == null) return emptyList()
        val out = ArrayList<QueueItem>()
        for (i in 0 until arr.length()) {
            fromJson(arr.optJSONObject(i) ?: continue)?.let { out.add(it) }
        }
        return out
    }

    /** null if the card isn't an Audio Mode card. */
    private fun readAudio(o: JSONObject?): AudioSpec? {
        if (o == null) return null
        val images = ArrayList<AudioImage>()
        val arr = o.optJSONArray("images")
        if (arr != null) {
            for (n in 0 until arr.length()) {
                val a = arr.optJSONArray(n) ?: continue
                images.add(AudioImage(a.optString(0, ""), a.optInt(1, 0), a.optInt(2, 0), a.optInt(3, 0) == 1, a.optDouble(4, 0.0), a.optDouble(5, 0.0)))
            }
        }
        return AudioSpec(images, o.optBoolean("cover", false), o.optString("title", ""), o.optString("artist", ""), o.optString("tc", ""))
    }

    /** null if the card has none (a card made before Battle-Cards recorded them, or not a finished card). */
    private fun readFacts(o: JSONObject?): ConversionFacts? {
        if (o == null) return null
        return ConversionFacts(
            groupId = o.optLong("g", 0L),
            sourceBytes = o.optLong("sb", 0L).coerceAtLeast(0L),
            sourceContainer = o.optString("sc", ""),
            convMillis = o.optLong("ms", 0L).coerceAtLeast(0L),
        )
    }

    /** null if there is no edit, or it can't be read (the card then simply has none). */
    private fun readEdit(o: JSONObject?): EditSpec? {
        if (o == null) return null
        return try {
            val arr = o.getJSONArray("clips")
            val clips = ArrayList<EditClip>()
            for (n in 0 until arr.length()) {
                val c = arr.getJSONArray(n)
                val a = c.getDouble(0)
                val b = c.getDouble(1)
                if (b > a) clips.add(EditClip(a, b))
            }
            if (clips.isEmpty()) return null
            val crop = o.optJSONArray("crop")?.let { CropRect(it.getInt(0), it.getInt(1), it.getInt(2), it.getInt(3)) }
            EditSpec(clips, crop)
        } catch (_: Exception) {
            null
        }
    }

    internal fun toJson(i: QueueItem): JSONObject = JSONObject().apply {
        put("id", i.id)
        put("uri", i.uri.toString())
        put("name", i.name)
        put("status", i.status.name)
        put("probeFailed", i.probeFailed)
        put("partsDone", i.partsDone)
        put("partsTotal", i.partsTotal)
        put("extraParts", i.extraParts)
        put("hasThumb", i.hasThumb)
        put("inPen", i.inPen)
        i.customName?.let { put("customName", it) }
        i.thumbSec?.let { put("thumbSec", it) }
        i.edit?.let { e ->
            put(
                "edit",
                JSONObject().apply {
                    put("clips", JSONArray().apply { e.clips.forEach { c -> put(JSONArray().put(c.startSec).put(c.endSec)) } })
                    e.crop?.let { c -> put("crop", JSONArray().put(c.x).put(c.y).put(c.w).put(c.h)) }
                }
            )
        }
        i.audio?.let { a ->
            put(
                "audio",
                JSONObject().apply {
                    put("images", JSONArray().apply { a.images.forEach { im -> put(JSONArray().put(im.path).put(im.w).put(im.h).put(if (im.animated) 1 else 0).put(im.fps).put(im.loopSec)) } })
                    put("cover", a.coverFromTags)
                    put("title", a.title)
                    put("artist", a.artist)
                    put("tc", a.cardText)
                }
            )
        }
        i.facts?.let { f ->
            put(
                "facts",
                JSONObject().apply {
                    put("g", f.groupId)
                    put("sb", f.sourceBytes)
                    put("sc", f.sourceContainer)
                    put("ms", f.convMillis)
                }
            )
        }
        i.detail?.let { put("detail", it) }
        i.savedUri?.let { put("savedUri", it.toString()) }
        // The Advanced tuning is global, so it isn't saved here.
        i.settings?.let {
            put(
                "settings",
                JSONObject().apply {
                    put("lb", it.limitBytes)
                    put("dur", it.maxDurationSec)
                    put("audio", it.keepAudio)
                    put("minW", it.minWidth)
                    put("minH", it.minHeight)
                    put("maxW", it.maxWidth)
                    put("maxH", it.maxHeight)
                    put("fast", it.fastEncode)
                    put("vp9", it.useVp9)
                    put("fastest", it.fastest)
                    put("best", it.bestQuality)
                    put("fps", it.targetFps)
                    put("custom", it.isCustom)
                    put("ak", it.audioKbps)
                    put("am", it.audioMode)
                    put("tcs", it.titleCardSec)
                    put("cw", it.customWidth)
                    put("ch", it.customHeight)
                    put("label", it.targetLabel)
                }
            )
        }
        i.info?.let {
            put(
                "info",
                JSONObject().apply {
                    put("d", it.durationSec)
                    put("w", it.width)
                    put("h", it.height)
                    put("fps", it.fps)
                    put("fpsReadable", it.fpsReadable)
                    put("targetedFps", it.targetedFps)
                    put("audio", it.hasAudio)
                    put("bytes", it.fileBytes)
                    put("fmt", it.container)
                    put("vc", it.videoCodec)
                    put("vk", it.videoKbps)
                    put("ac", it.audioCodec)
                    put("pv", it.probeVersion)
                    put("ct", it.colorTransfer)
                    put("cm", it.colorMatrix)
                    put("cr", it.colorRange)
                    put("ak", it.audioSourceKbps)
                }
            )
        }
    }

    internal fun fromJson(o: JSONObject): QueueItem? = try {
        QueueItem(
            id = o.getLong("id"),
            uri = Uri.parse(o.getString("uri")),
            name = o.getString("name"),
            info = o.optJSONObject("info")?.let {
                SourceInfo(
                    it.getDouble("d"), it.getInt("w"), it.getInt("h"), it.getDouble("fps"), it.getBoolean("audio"),
                    // Absent in files saved by older versions (which read back as readable, as before).
                    fpsReadable = it.optBoolean("fpsReadable", true),
                    targetedFps = it.optDouble("targetedFps", 0.0),
                    fileBytes = it.optLong("bytes", 0L),
                    container = it.optString("fmt", ""),
                    videoCodec = it.optString("vc", ""),
                    videoKbps = it.optInt("vk", 0),
                    audioCodec = it.optString("ac", ""),
                    // Absent in files saved before the probe read rotation (version 1).
                    probeVersion = it.optInt("pv", 1),
                    colorTransfer = it.optString("ct", ""),
                    colorMatrix = it.optString("cm", ""),
                    colorRange = it.optString("cr", ""),
                    audioSourceKbps = it.optInt("ak", 0),
                )
            },
            probeFailed = o.optBoolean("probeFailed", false),
            status = try {
                ItemStatus.valueOf(o.getString("status"))
            } catch (_: Exception) {
                ItemStatus.WAITING
            },
            detail = if (o.has("detail")) o.getString("detail") else null,
            savedUri = if (o.has("savedUri")) Uri.parse(o.getString("savedUri")) else null,
            // Absent in files saved by older versions: those read back as "not split".
            partsDone = o.optInt("partsDone", 0),
            partsTotal = o.optInt("partsTotal", 0),
            // Absent in files saved by older versions: no extra splits.
            extraParts = o.optInt("extraParts", 0).coerceAtLeast(0),
            hasThumb = o.optBoolean("hasThumb", false),
            // Absent in files saved by older versions: not in the Holding Pen.
            inPen = o.optBoolean("inPen", false),
            // Absent when the card has no typed name (and in files saved by older versions).
            customName = if (o.has("customName")) o.getString("customName") else null,
            // Absent when no thumbnail frame was picked (and in files saved by older versions).
            thumbSec = if (o.has("thumbSec")) o.optDouble("thumbSec", -1.0).takeIf { it >= 0.0 } else null,
            // Absent when the card has no edit (and in files saved by older versions).
            edit = readEdit(o.optJSONObject("edit")),
            // Absent on a video card (and in files saved before Audio Mode).
            audio = readAudio(o.optJSONObject("audio")),
            // Absent on a card made before Battle-Cards recorded them (and on any unfinished card).
            facts = readFacts(o.optJSONObject("facts")),
            // Absent when no run was active (and in files saved by older versions).
            settings = o.optJSONObject("settings")?.let {
                runCatching {
                    Settings(
                        limitBytes = it.getLong("lb"),
                        maxDurationSec = it.getInt("dur"),
                        keepAudio = it.getBoolean("audio"),
                        minWidth = it.optInt("minW", 0),
                        minHeight = it.optInt("minH", 0),
                        // Absent in files saved by older versions: a board target gets the board maximum.
                        maxWidth = it.optInt("maxW", if (it.optBoolean("custom", false)) 0 else SizeLimits.BOARD_MAX_PX),
                        maxHeight = it.optInt("maxH", if (it.optBoolean("custom", false)) 0 else SizeLimits.BOARD_MAX_PX),
                        fastEncode = it.optBoolean("fast", false),
                        useVp9 = it.optBoolean("vp9", false),
                        fastest = it.optBoolean("fastest", false),
                        // Absent in files saved by older versions: not Best quality.
                        bestQuality = it.optBoolean("best", false),
                        targetFps = it.optInt("fps", Converter.DEFAULT_FPS),
                        isCustom = it.optBoolean("custom", false),
                        // Absent in files saved by older versions: the old fixed 64 kbps.
                        audioKbps = it.optInt("ak", Converter.DEFAULT_AUDIO_KBPS),
                        // Absent in files saved before Audio Mode: a video card.
                        audioMode = it.optBoolean("am", false),
                        titleCardSec = it.optInt("tcs", 0),
                        // Absent in files saved by older versions: no custom resolution.
                        customWidth = it.optInt("cw", 0),
                        customHeight = it.optInt("ch", 0),
                        targetLabel = it.optString("label", ""),
                    )
                }.getOrNull()
            },
        )
    } catch (_: Exception) {
        null
    }
}