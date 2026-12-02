// #scrollback
package app.webmchan

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saves the speech bubble's scrollback (see [BatchRunner.scrollback]) to a file of its own in the
 * app's private storage, so the last 50 messages are still there after the app is closed or killed,
 * not just while the process stays alive. Written the same safe way as [HistoryStore].
 */
object ScrollbackStore {
    private const val FILE = "scrollback.json"
    private const val VERSION = 1

    fun save(ctx: Context, entries: List<ScrollbackEntry>) {
        try {
            val root = JSONObject()
            root.put("version", VERSION)
            root.put(
                "entries",
                JSONArray().apply {
                    entries.forEach { e ->
                        put(
                            when (e) {
                                is ScrollbackEntry.VideoStart -> JSONObject().put("type", "video").put("label", e.label)
                                is ScrollbackEntry.Note -> JSONObject().put("type", "note").put("text", e.text).put("attention", e.attention)
                            },
                        )
                    }
                },
            )

            // Written to a temporary file and swapped in, so a crash mid-write can't corrupt the saved copy.
            val tmp = File(ctx.filesDir, "$FILE.tmp")
            tmp.writeText(root.toString())
            val dest = File(ctx.filesDir, FILE)
            if (!tmp.renameTo(dest)) {
                dest.delete()
                tmp.renameTo(dest)
            }
        } catch (_: Exception) {
            // Best effort: losing a save is not worth interrupting anything for.
        }
    }

    /** Empty if nothing was saved, or the file can't be read. */
    fun load(ctx: Context): List<ScrollbackEntry> {
        return try {
            val file = File(ctx.filesDir, FILE)
            if (!file.exists()) return emptyList()
            val arr = JSONObject(file.readText()).optJSONArray("entries") ?: return emptyList()
            val out = ArrayList<ScrollbackEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                when (o.optString("type")) {
                    "video" -> out.add(ScrollbackEntry.VideoStart(o.optString("label")))
                    "note" -> out.add(ScrollbackEntry.Note(o.optString("text"), o.optBoolean("attention")))
                }
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }
}
