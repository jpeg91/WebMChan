// #removeaudio
package app.webmchan

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File

/** The pieces of Remove Audio Stream that need no phone (checked by RemoveAudioTest). */
object RemoveAudio {
    /** "my clip (2).webm" becomes "my clip 2_no-audio.webm": only letters, digits, spaces and . _ - are kept. */
    fun outputName(inputName: String): String {
        val base = inputName.substringBeforeLast('.', inputName)
        val kept = base.filter { it.isLetterOrDigit() || it in " ._-" }
            .replace(Regex(" {2,}"), " ")
            .trim()
            .trim('.')
            .take(100)
            .trim()
        return (kept.ifBlank { "video" }) + "_no-audio.webm"
    }

    /**
     * Copies every video stream as it is and nothing else: no audio of any kind, and no re-encoding, so the
     * picture is bit for bit the same. The file's own tags and chapters come along.
     */
    fun args(input: String, output: String): List<String> = listOf(
        "-y", "-hide_banner", "-i", input,
        "-map", "0:v", "-c", "copy",
        "-map_metadata", "0", "-map_chapters", "0",
        "-f", "webm", output,
    )
}

/** What looking at the chosen file found. */
enum class AudioCheck { NONE, CHECKING, HAS_AUDIO, NO_AUDIO, NOT_WEBM, UNREADABLE }

/**
 * Backs the Remove Audio Stream page (see RemoveAudioScreen): the chosen file and the run itself live here, not
 * in the composable, so closing the page doesn't lose them or abandon a run, the same way [RawFfmpegRunner] works.
 * It never runs at the same time as a batch or Raw FFmpeg (they share one ffmpeg engine and one log).
 */
object RemoveAudioRunner {
    var inputUri by mutableStateOf<Uri?>(null)
        private set
    var inputName by mutableStateOf("")
        private set
    var check by mutableStateOf(AudioCheck.NONE)
        private set
    var running by mutableStateOf(false)
        private set
    var resultMsg by mutableStateOf<String?>(null)
        private set
    var resultFailed by mutableStateOf(false)
        private set
    var savedUri by mutableStateOf<Uri?>(null)
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var activeSession: FFmpegSession? = null

    /** Takes the chosen file and looks at it: is it a WebM, and does it have an audio stream to remove? */
    fun setInput(ctx: Context, uri: Uri) {
        if (running) return
        val appCtx = ctx.applicationContext
        inputUri = uri
        inputName = Converter.displayName(appCtx, uri)
        check = AudioCheck.CHECKING
        resultMsg = null
        resultFailed = false
        savedUri = null
        scope.launch {
            val info = Converter.probe(appCtx, uri)
            if (inputUri != uri) return@launch // another file was chosen meanwhile
            check = when {
                info == null -> AudioCheck.UNREADABLE
                info.container != "Matroska/WebM" -> AudioCheck.NOT_WEBM
                info.hasAudio -> AudioCheck.HAS_AUDIO
                else -> AudioCheck.NO_AUDIO
            }
        }
    }

    fun run(ctx: Context) {
        if (running || BatchRunner.busy || RawFfmpegRunner.running) return
        val uri = inputUri ?: return
        if (check != AudioCheck.HAS_AUDIO) return
        val appCtx = ctx.applicationContext
        val outName = RemoveAudio.outputName(inputName)
        running = true
        resultMsg = null
        resultFailed = false
        savedUri = null
        scope.launch {
            var staged: File? = null
            var outFile: File? = null
            try {
                val stage = Converter.stageSource(appCtx, uri, shouldStop = { false }) { }
                val stagedFile = (stage as? StageResult.Ok)?.file
                if (stagedFile == null) {
                    resultMsg = (stage as? StageResult.Fail)?.message ?: "Couldn't read the file."
                    resultFailed = true
                    return@launch
                }
                staged = stagedFile
                val finalOut = File.createTempFile("webmchan-noaudio-", ".webm", appCtx.cacheDir)
                outFile = finalOut

                val lines = StringBuilder()
                val session = withContext(Dispatchers.IO) {
                    runSession(RemoveAudio.args(stagedFile.absolutePath, finalOut.absolutePath)) { lines.append(it).append('\n') }
                }
                if (ReturnCode.isCancel(session.returnCode)) {
                    resultMsg = "Cancelled."
                    resultFailed = true
                    return@launch
                }
                if (!ReturnCode.isSuccess(session.returnCode) || finalOut.length() == 0L) {
                    resultMsg = "Couldn't remove the audio stream.\n" + lines.toString().takeLast(300).trim()
                    resultFailed = true
                    return@launch
                }
                // Looked at again before it is saved: the copy must have its video and no audio at all.
                val after = Converter.probeFile(finalOut)
                if (after == null || after.hasAudio) {
                    resultMsg = "The copy wasn't what it should be (" +
                        (if (after == null) "it can't be read" else "it still has audio") + "), so I haven't saved it."
                    resultFailed = true
                    return@launch
                }
                val before = stagedFile.length()
                val size = finalOut.length()
                val saved = withContext(Dispatchers.IO) {
                    OutputStorage.save(appCtx, finalOut, outName, "video/webm") {
                        Converter.saveToDownloads(appCtx, finalOut, outName, "video/webm")
                    }
                }
                savedUri = saved.uri
                resultMsg = if (saved.uri != null) {
                    "Audio stream removed (${NoteText.mb(before)} to ${NoteText.mb(size)}). ${saved.message}"
                } else saved.message
                resultFailed = saved.uri == null
            } catch (e: Exception) {
                resultMsg = "Failed: ${e.message}"
                resultFailed = true
            } finally {
                staged?.delete()
                outFile?.delete()
                running = false
            }
        }
    }

    private suspend fun runSession(tokens: List<String>, onLog: (String) -> Unit): FFmpegSession =
        suspendCancellableCoroutine { cont ->
            val session = FFmpegKit.executeWithArgumentsAsync(
                tokens.toTypedArray(),
                { completed -> if (cont.isActive) cont.resumeWith(Result.success(completed)) },
                { log -> onLog(log.message) },
                { },
            )
            activeSession = session
            cont.invokeOnCancellation { session.cancel() }
        }

    /** Stops the run that is going, if any. Does nothing to any other ffmpeg work. */
    fun cancel() {
        activeSession?.let { FFmpegKit.cancel(it.sessionId) }
    }
}
