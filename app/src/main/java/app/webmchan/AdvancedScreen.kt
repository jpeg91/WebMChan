// #advanced
package app.webmchan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One editable number: how it's labelled, explained and read back. */
private data class FieldSpec(
    val key: String,
    val label: String,
    val help: String,
    val integer: Boolean,
)

private val FIELDS = listOf(
    FieldSpec(
        "maxThreads", "Thread cap (0 = no limit)",
        "Default 0 (no limit). Allowed 0 to 64. The most CPU threads the decoder and the encoder may " +
            "each use, in both passes. With no limit, ffmpeg uses every core of the phone. Fewer " +
            "threads means less heat and less memory in use at once, but a slower conversion. Use " +
            "this if you've allowed unrestricted battery use for WebMChan but Android still stops " +
            "the app under a heavy load (Best quality on a long or large video, for example). Try 4, " +
            "then 2 if it still happens. A number above your phone's core count changes nothing.", true,
    ),
    FieldSpec(
        "firstTargetPct", "First attempt target (% of limit)",
        "Default 99. Allowed 80 to 110. How full the first encode aims to make the file. " +
            "The rest is margin against overshooting. Above 100 the file is expected to go over " +
            "the limit (for testing).", false,
    ),
    FieldSpec(
        "retryMarginPct", "Retry target (% of limit)",
        "Default 97.5. Allowed 80 to 110. What a retry aims for after going over. Above 100 a " +
            "retry no longer aims to get under the limit (for testing).", false,
    ),
    FieldSpec(
        "maxAttempts", "Maximum attempts",
        "Default 4. Allowed 1 to 8. Encodes tried before giving up on a clip.", true,
    ),
    FieldSpec(
        "minAudioKbps", "Lowest audio bitrate (kbps)",
        "Default 32. Allowed 8 to 256. Audio may drop this low on a tight budget instead of failing " +
            "the clip. Never above the audio bitrate chosen under Sound.", true,
    ),
    FieldSpec(
        "minVideoKbps", "Lowest video bitrate (kbps)",
        "Default 40. Allowed 10 to 500. Below this a clip is reported as too long for the limit.", true,
    ),
    FieldSpec(
        "normalBpp", "Detail threshold (Quality and Speed)",
        "Default 0.06. Allowed 0.01 to 0.5. Smallest bits-per-pixel a frame size needs to be chosen. " +
            "Higher picks smaller frames.", false,
    ),
    FieldSpec(
        "fastestBpp", "Detail threshold (Fastest)",
        "Default 0.12. Allowed 0.01 to 1.", false,
    ),
    FieldSpec(
        "lengthGraceSec", "Length grace (seconds)",
        "Default 1. Allowed 0 to 10. Taken off every board's length limit (a 300 s board is treated " +
            "as 299 s). The screens still show the board's real limit.", false,
    ),
    FieldSpec(
        "trimToleranceSec", "Trim tolerance (seconds)",
        "Default 0.5. Allowed 0 to 5. An overshoot this small is trimmed off instead of becoming " +
            "another part.", false,
    ),
    FieldSpec(
        "floorBudgetPct", "Easy clips: frame size budget (% of video bitrate)",
        "Default 70. Allowed 0 to 100. Simple clips can't use the whole bitrate budget, so they come out " +
            "far under the size limit. The app predicts the smallest size the encoder can reach at " +
            "its best quality from the source, and uses the biggest frame size (up to 1080p) whose " +
            "prediction is at most this % of the budget, if that is bigger than the detail threshold " +
            "would pick. Lower is more cautious. 0 turns this off. Not used in Fastest mode or with a " +
            "Custom resolution.", false,
    ),
    FieldSpec(
        "floorFactor", "Easy clips: prediction factor",
        "Default 3.5. Allowed 1 to 10. Scales the prediction above. Fitted from a few test clips, " +
            "where it came out between 2.75 and 3.97. Higher predicts bigger files, so smaller frames " +
            "are picked.", false,
    ),
    FieldSpec(
        "bestMaxAttempts", "Best quality: maximum attempts",
        "Default 7. Allowed 1 to 12. Best quality keeps re-encoding with a corrected bitrate until the " +
            "file lands inside the accepted range below. This caps how many full encodes that may take. " +
            "The fullest result that fits is kept, and a clip that can't use more bits stops early.", true,
    ),
    FieldSpec(
        "bestMinFillPct", "Best quality: accepted from (% of limit)",
        "Default 98. Allowed 80 to 100. A result at or above this (and not over the limit) is accepted " +
            "at once. Below it, Best quality encodes again with a higher bitrate.", false,
    ),
    FieldSpec(
        "bestAimPct", "Best quality: target (% of limit)",
        "Default 98.5. Allowed from the accepted value above up to 100. What every Best quality attempt " +
            "aims for, the first one included. It sits a little low on purpose: the encoder tends to come out " +
            "slightly over what it is aimed at, and an attempt over the limit is wasted.", false,
    ),
    FieldSpec(
        "bestCpuUsed", "Best quality: encoder effort (cpu-used)",
        "Default 1. Allowed 0 to 3. 0 is the slowest and gives the most detail per bit; each step up is " +
            "quicker and slightly softer. Quality mode uses 2.", true,
    ),
    FieldSpec(
        "bestArnrMaxFrames", "Best quality: alt-ref blend frames",
        "Default 7. Allowed 0 to 15. How many neighbouring frames are blended into each hidden " +
            "alt-ref frame, which the frames around it then copy from. More cleans up noise in that " +
            "reference better, for more time.", true,
    ),
    FieldSpec(
        "bestArnrStrength", "Best quality: alt-ref blend strength",
        "Default 5. Allowed 0 to 6. How strongly those frames are blended. It only affects the hidden " +
            "reference frame, never a frame that is shown. 0 turns the blending off.", true,
    ),
    FieldSpec(
        "previewEveryFrames", "Live preview: frames between pictures",
        "Default 30. Allowed 1 to 1000. The converting card shows a new picture of the frame being encoded " +
            "after this many frames of the video (1 = every frame). It counts frames, not seconds, so it keeps " +
            "pace with the encoder: a slow phone or a hard clip gets a picture every so often in real time, " +
            "a fast one more often. The frames are counted after the frame-rate cap, so 30 at a 30 fps cap is " +
            "about one picture per second of video. The switch is under Settings > While converting. Each " +
            "picture is a tiny extra image made alongside the video, so it costs next to nothing, even at 1. " +
            "Applies from the next conversion.", true,
    ),
    FieldSpec(
        "bracketWebAnimation", "Quality bracket: web animation from (bits per pixel)",
        "Default 0.026 (about 80 kbps at 240p and 30 fps). Below this a queued video's card says " +
            "\"still image\". The bracket starts have to rise in order; one that doesn't is " +
            "raised to match the one before it.", false,
    ),
    FieldSpec(
        "bracketProAnimation", "Quality bracket: pro animation from (bits per pixel)",
        "Default 0.041 (about 126 kbps at 240p and 30 fps).", false,
    ),
    FieldSpec(
        "bracketOldWebVideo", "Quality bracket: old web video from (bits per pixel)",
        "Default 0.065 (about 200 kbps at 240p and 30 fps).", false,
    ),
    FieldSpec(
        "bracketQuality", "Quality bracket: quality from (bits per pixel)",
        "Default 0.13 (about 400 kbps at 240p and 30 fps).", false,
    ),
    FieldSpec(
        "bracketHighQuality", "Quality bracket: high quality from (bits per pixel)",
        "Default 0.28 (about 860 kbps at 240p and 30 fps).", false,
    ),
    FieldSpec(
        "bracketUltraQuality", "Quality bracket: ultra high quality from (bits per pixel)",
        "Default 0.62 (about 1900 kbps at 240p and 30 fps). Bits per pixel is the video bitrate " +
            "divided by pixels per second, so a bigger frame or a higher frame rate needs more kbps for " +
            "the same bracket.", false,
    ),
    FieldSpec(
        "bracketSizeExponent", "Quality bracket: frame size correction (exponent)",
        "Default 0.5. Allowed 0 to 1. Larger frames get more out of each bit, so before the bracket " +
            "starts above are applied, the bits per pixel is multiplied by (frame pixels divided by a 240p " +
            "frame's pixels) to this power. 240p is unchanged. At 0.5 this is roughly the frame height " +
            "divided by 240, so 720p counts three times over. 0 turns it off.", false,
    ),
)

private fun Tuning.asText(): Map<String, String> = mapOf(
    "maxThreads" to maxThreads.toString(),
    "firstTargetPct" to firstTargetPct.toString(),
    "retryMarginPct" to retryMarginPct.toString(),
    "maxAttempts" to maxAttempts.toString(),
    "minAudioKbps" to minAudioKbps.toString(),
    "minVideoKbps" to minVideoKbps.toString(),
    "normalBpp" to normalBpp.toString(),
    "fastestBpp" to fastestBpp.toString(),
    "lengthGraceSec" to lengthGraceSec.toString(),
    "trimToleranceSec" to trimToleranceSec.toString(),
    "floorBudgetPct" to floorBudgetPct.toString(),
    "floorFactor" to floorFactor.toString(),
    "bestMaxAttempts" to bestMaxAttempts.toString(),
    "bestMinFillPct" to bestMinFillPct.toString(),
    "bestAimPct" to bestAimPct.toString(),
    "bestCpuUsed" to bestCpuUsed.toString(),
    "bestArnrMaxFrames" to bestArnrMaxFrames.toString(),
    "bestArnrStrength" to bestArnrStrength.toString(),
    "previewEveryFrames" to previewEveryFrames.toString(),
    "bracketWebAnimation" to bracketWebAnimation.toString(),
    "bracketProAnimation" to bracketProAnimation.toString(),
    "bracketOldWebVideo" to bracketOldWebVideo.toString(),
    "bracketQuality" to bracketQuality.toString(),
    "bracketHighQuality" to bracketHighQuality.toString(),
    "bracketUltraQuality" to bracketUltraQuality.toString(),
    "bracketSizeExponent" to bracketSizeExponent.toString(),
)

/**
 * Reads the text fields back into a [Tuning]. An entry that isn't a number keeps its previous
 * value from [base], and [onUnreadable] is called so the screen can say so.
 */
private fun Map<String, String>.toTuning(base: Tuning, onUnreadable: () -> Unit): Tuning {
    fun dbl(key: String, def: Double): Double {
        val v = this[key]?.trim()?.replace(',', '.')?.toDoubleOrNull()
        if (v == null) onUnreadable()
        return v ?: def
    }
    fun int(key: String, def: Int): Int {
        val v = this[key]?.trim()?.toIntOrNull()
        if (v == null) onUnreadable()
        return v ?: def
    }
    return Tuning(
        maxThreads = int("maxThreads", base.maxThreads),
        firstTargetPct = dbl("firstTargetPct", base.firstTargetPct),
        retryMarginPct = dbl("retryMarginPct", base.retryMarginPct),
        maxAttempts = int("maxAttempts", base.maxAttempts),
        minAudioKbps = int("minAudioKbps", base.minAudioKbps),
        minVideoKbps = int("minVideoKbps", base.minVideoKbps),
        normalBpp = dbl("normalBpp", base.normalBpp),
        fastestBpp = dbl("fastestBpp", base.fastestBpp),
        lengthGraceSec = dbl("lengthGraceSec", base.lengthGraceSec),
        trimToleranceSec = dbl("trimToleranceSec", base.trimToleranceSec),
        floorBudgetPct = dbl("floorBudgetPct", base.floorBudgetPct),
        floorFactor = dbl("floorFactor", base.floorFactor),
        bestMaxAttempts = int("bestMaxAttempts", base.bestMaxAttempts),
        bestMinFillPct = dbl("bestMinFillPct", base.bestMinFillPct),
        bestAimPct = dbl("bestAimPct", base.bestAimPct),
        bestCpuUsed = int("bestCpuUsed", base.bestCpuUsed),
        bestArnrMaxFrames = int("bestArnrMaxFrames", base.bestArnrMaxFrames),
        bestArnrStrength = int("bestArnrStrength", base.bestArnrStrength),
        previewEveryFrames = int("previewEveryFrames", base.previewEveryFrames),
        bracketWebAnimation = dbl("bracketWebAnimation", base.bracketWebAnimation),
        bracketProAnimation = dbl("bracketProAnimation", base.bracketProAnimation),
        bracketOldWebVideo = dbl("bracketOldWebVideo", base.bracketOldWebVideo),
        bracketQuality = dbl("bracketQuality", base.bracketQuality),
        bracketHighQuality = dbl("bracketHighQuality", base.bracketHighQuality),
        bracketUltraQuality = dbl("bracketUltraQuality", base.bracketUltraQuality),
        bracketSizeExponent = dbl("bracketSizeExponent", base.bracketSizeExponent),
    )
}

/**
 * About > Advanced settings: the numbers that steer how videos are fitted into a size limit, so
 * they can be tried out without rebuilding the app. The defaults are the recommended values.
 */
@Composable
fun AdvancedScreen(onBack: () -> Unit, onCache: () -> Unit = {}) {
    val ctx = LocalContext.current
    BackHandler(onBack = onBack)

    val fields = remember { mutableStateMapOf<String, String>().apply { putAll(TuningStore.current.asText()) } }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        P5Button("← Back", onClick = onBack, kind = P5Kind.Ghost)
        P5Title("Advanced settings", size = 30.sp)
        P5Button(
            "Cache →",
            onClick = onCache,
            kind = P5Kind.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
        BattleCardsSwitches()
        Text(
            "For testing. These numbers steer how videos are fitted into a size limit; the defaults " +
                "are the recommended values. Changes apply from the next conversion, and anything " +
                "you've changed is listed at the top of the log.",
            style = MaterialTheme.typography.bodyMedium,
        )

        for (spec in FIELDS) {
            OutlinedTextField(
                value = fields[spec.key] ?: "",
                onValueChange = { fields[spec.key] = it; message = null },
                label = { Text(spec.label) },
                supportingText = { Text(spec.help) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (spec.integer) KeyboardType.Number else KeyboardType.Decimal
                ),
                singleLine = true,
                shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = P5.RedBright) }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            P5Button(
                "Save",
                onClick = {
                    var unreadable = false
                    val asked = fields.toTuning(TuningStore.current) { unreadable = true }
                    val saved = TuningStore.save(ctx, asked)
                    // Show what was actually kept (values outside their range are pulled back in).
                    fields.putAll(saved.asText())
                    message = when {
                        unreadable -> "Saved. Some entries weren't numbers, so they kept their previous values."
                        saved != asked -> "Saved. Some values were outside their allowed range and were adjusted."
                        else -> "Saved. Applies from the next conversion."
                    }
                },
                modifier = Modifier.weight(1f),
            )
            P5Button(
                "Reset to defaults",
                onClick = {
                    TuningStore.reset(ctx)
                    fields.putAll(TuningStore.current.asText())
                    message = "Back to the default values."
                },
                kind = P5Kind.Secondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}