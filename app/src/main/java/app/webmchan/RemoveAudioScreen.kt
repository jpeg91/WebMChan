// #removeaudio
package app.webmchan

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Remove Audio Stream: pick a WebM and save a copy with its audio stream taken out completely. Nothing is
 * re-encoded (the video streams are copied as they are), so it takes moments and loses nothing. The page
 * is in black and white ([AccentMode.mono]). [RemoveAudioRunner] holds the state and does the work.
 */
@Composable
fun RemoveAudioScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val ctx = LocalContext.current
    val running = RemoveAudioRunner.running
    val busyElsewhere = BatchRunner.busy || RawFfmpegRunner.running
    val check = RemoveAudioRunner.check

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) RemoveAudioRunner.setInput(ctx, uri)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        P5Button("← Back", onClick = onBack, kind = P5Kind.Ghost)
        P5Title("Remove audio stream")
        Text(
            "Choose a WebM file and save a copy with its audio stream removed completely. The video isn't " +
                "re-encoded, so it looks exactly the same and this takes moments. The original isn't changed. " +
                "The copy is saved wherever ordinary conversions are saved (see Settings), with _no-audio " +
                "added to its name.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        P5Button(
            if (RemoveAudioRunner.inputUri == null) "Choose WebM file" else "Change WebM file",
            onClick = { picker.launch(arrayOf("video/webm")) },
            enabled = !running,
            modifier = Modifier.fillMaxWidth(),
            kind = P5Kind.Secondary,
        )
        Text(
            if (RemoveAudioRunner.inputUri == null) "No file chosen." else "File: ${RemoveAudioRunner.inputName}",
            style = MaterialTheme.typography.bodySmall,
        )
        val status = when (check) {
            AudioCheck.CHECKING -> "Looking at the file…"
            AudioCheck.HAS_AUDIO -> "It has an audio stream, which will be removed."
            AudioCheck.NO_AUDIO -> "This file has no audio stream, so there's nothing to remove."
            AudioCheck.NOT_WEBM -> "This doesn't look like a WebM file, so I can't use it here."
            AudioCheck.UNREADABLE -> "I couldn't read this file as a video."
            AudioCheck.NONE -> null
        }
        if (status != null) {
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = if (check == AudioCheck.HAS_AUDIO || check == AudioCheck.CHECKING) P5.White else MaterialTheme.colorScheme.tertiary,
            )
        }

        if (busyElsewhere) {
            Text(
                "A conversion is running, so this is disabled until it finishes (they'd otherwise interfere with each other).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            P5Button(
                if (running) "Removing…" else "Remove audio stream",
                onClick = { RemoveAudioRunner.run(ctx) },
                enabled = !running && !busyElsewhere && check == AudioCheck.HAS_AUDIO,
                modifier = Modifier.weight(1f),
            )
            if (running) {
                P5Button(
                    "Cancel",
                    onClick = { RemoveAudioRunner.cancel() },
                    kind = P5Kind.Secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        RemoveAudioRunner.resultMsg?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = if (RemoveAudioRunner.resultFailed) MaterialTheme.colorScheme.error else P5.White,
            )
        }
        RemoveAudioRunner.savedUri?.let { saved ->
            P5Button(
                "Share",
                onClick = {
                    try {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "video/webm"
                            putExtra(Intent.EXTRA_STREAM, saved)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share webm"))
                    } catch (_: Exception) {
                        Toast.makeText(ctx, "Couldn't share this file.", Toast.LENGTH_SHORT).show()
                    }
                },
                kind = P5Kind.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
