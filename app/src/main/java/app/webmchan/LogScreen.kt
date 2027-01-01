// #logscreen
package app.webmchan

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date

/** The Menu page: where the History, Settings, Logs and About pages are reached from. */
@Composable
fun MenuScreen(
    onBack: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onLog: () -> Unit,
    onAbout: () -> Unit,
    /** Switches to the other mode: Audio Mode from the video screen, Video Mode from Audio Mode. */
    onSwitchMode: () -> Unit = {},
    /** Opens Battle-Cards (the same screen as History's Battle-Cards button). */
    onBattleCards: () -> Unit = {},
    /** Opens Raw FFmpeg, the power-user page for typing a command line by hand. */
    onRawFfmpeg: () -> Unit = {},
    /** Opens Remove Audio Stream, which takes the audio out of a WebM without re-encoding it. */
    onRemoveAudio: () -> Unit = {},
) {
    // The system back gesture/button closes this page instead of leaving the app.
    BackHandler(onBack = onBack)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        P5Button("← Back", onClick = onBack, kind = P5Kind.Ghost)
        P5Title("Menu")
        // The other mode, always first. Audio Mode's button wears the Prince purple whichever screen this is.
        if (AccentMode.audio) {
            P5Button("Video Mode", onClick = onSwitchMode, modifier = Modifier.fillMaxWidth(), accent = P5.redFor(false) to P5.redDeepFor(false))
        } else {
            P5Button("Audio Mode", onClick = onSwitchMode, modifier = Modifier.fillMaxWidth(), accent = P5.redFor(true) to P5.redDeepFor(true))
        }
        P5Button("History", onClick = onHistory, modifier = Modifier.fillMaxWidth())
        P5Button("Settings", onClick = onSettings, modifier = Modifier.fillMaxWidth())
        P5Button("Logs", onClick = onLog, modifier = Modifier.fillMaxWidth())
        // Battle-Cards always wears its green, whichever mode the app is in.
        P5Button("Battle-Cards", onClick = onBattleCards, modifier = Modifier.fillMaxWidth(), accent = BattleGreen.Red to BattleGreen.RedDeep)
        // Raw FFmpeg always wears its warning-sign yellow, whichever mode the app is in.
        P5Button("Raw FFmpeg", onClick = onRawFfmpeg, modifier = Modifier.fillMaxWidth(), accent = SafetyYellow.Red to SafetyYellow.RedDeep)
        // Remove Audio Stream always wears black and white, whichever mode the app is in.
        P5Button("Remove Audio Stream", onClick = onRemoveAudio, modifier = Modifier.fillMaxWidth(), accent = MonoAccent.Fill to MonoAccent.Red)
        P5Button("About", onClick = onAbout, kind = P5Kind.Secondary, modifier = Modifier.fillMaxWidth())
    }
}

/**
 * The Logs page: every conversion from the last 12 hours, newest first, each with its card details
 * and its complete log. Failed and cancelled conversions are included, since those are the ones whose
 * logs are most wanted. The live log on the main screen is cleared when a new batch starts; these
 * are kept (and saved, so they survive the app being closed).
 */
@Composable
fun LogScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    // Only the last 12 hours (older ones are dropped from the saved list as new ones are added).
    val oldest = System.currentTimeMillis() - ConversionLogStore.KEEP_MILLIS
    val logs = BatchRunner.conversionLogs.filter { it.whenMillis >= oldest }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        P5Button("← Back", onClick = onBack, kind = P5Kind.Ghost)
        P5Title("Logs")
        Text(
            "Every conversion from the last 12 hours, newest first, each with its complete log. " +
                "Failed and cancelled ones are included.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (logs.isEmpty()) {
            Text(
                "No conversions yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            logs.asReversed().forEach { entry ->
                // The same video tried again gets the same id, so the time is part of the key.
                key(entry.id, entry.whenMillis) { LogCard(entry) }
            }
        }
    }
}

@Composable
private fun LogCard(entry: ConversionLog) {
    val clipboard = LocalClipboardManager.current
    var open by remember { mutableStateOf(false) }

    // The stripe down the edge matches the cards on the main screen: white once done, amber if it failed.
    val accent = when (entry.outcome) {
        ItemStatus.DONE -> P5.White
        ItemStatus.FAILED -> P5.Amber
        else -> P5.GreyDim
    }
    val outcomeText = when (entry.outcome) {
        ItemStatus.DONE -> "Done"
        ItemStatus.FAILED -> "Failed"
        else -> "Not converted"
    }
    val whenText = remember(entry.whenMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(entry.whenMillis))
    }
    // What Copy log puts on the clipboard: the card's details, then the whole log.
    val copyText = remember(entry) {
        buildString {
            append(entry.name).append('\n')
            append(outcomeText).append(" · ").append(whenText).append('\n')
            append(entry.sourceLine).append('\n')
            append("Settings: ").append(entry.settingsLine).append('\n')
            if (entry.detail.isNotBlank()) append(entry.detail).append('\n')
            append('\n').append(entry.log)
        }
    }

    P5Card(Modifier.fillMaxWidth(), accent = accent) {
        Text(entry.name, style = MaterialTheme.typography.titleMedium)
        Text("${entry.sourceLine} · $outcomeText", style = MaterialTheme.typography.bodySmall)
        Text(whenText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (entry.settingsLine.isNotBlank()) {
            Text(
                "Settings: ${entry.settingsLine}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (entry.detail.isNotBlank()) {
            Text(
                entry.detail,
                style = MaterialTheme.typography.bodySmall,
                color = if (entry.outcome == ItemStatus.FAILED) MaterialTheme.colorScheme.error else Color.Unspecified,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (open) "Hide log ▴" else "Show log ▾",
                style = MaterialTheme.typography.labelLarge,
                color = P5.RedBright,
                modifier = Modifier
                    .clickable { open = !open }
                    .padding(vertical = 10.dp),
            )
            Spacer(Modifier.weight(1f))
            P5Button(
                "Copy log",
                onClick = { clipboard.setText(AnnotatedString(copyText)) },
                kind = P5Kind.Secondary,
            )
        }
        if (open) {
            val shape = remember { CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp) }
            // Selectable, for copying just part of it. Copy log above takes all of it.
            SelectionContainer {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .clip(shape)
                        .background(Color.Black)
                        .border(1.5.dp, P5.Line, shape)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                ) {
                    Text(
                        entry.log.ifBlank { "(nothing was logged)" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                    )
                }
            }
        }
    }
}