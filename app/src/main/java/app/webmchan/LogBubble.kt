// #lognotes
package app.webmchan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The speech bubble above the log: the app telling the person, in plain words, what is going on. It
 * shows the latest message; tapping it opens a window listing earlier messages, across every video
 * converted this session, not just this one (see [ScrollbackWindow]). A message that wants a second
 * look is amber. Nothing is drawn until there is a message.
 */
@Composable
fun LogBubble(notes: List<UserNote>, scrollback: List<ScrollbackEntry>, header: String? = null, live: String? = null) {
    val hasHeader = !header.isNullOrBlank()
    if (notes.isEmpty() && !hasHeader && live == null) return
    val last = notes.lastOrNull()
    var open by remember { mutableStateOf(false) }
    val shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
    val attention = live == null && last?.attention == true
    val edge = if (attention) P5.Amber else P5.Line
    val fill = if (attention) P5.Amber.copy(alpha = 0.16f) else P5.Panel
    val message = live ?: last?.text
    // The two messages before the current one, oldest first (the live text, if any, stands in for the latest note).
    val previous = (if (live != null) notes else notes.dropLast(1)).takeLast(2).map { it.text }
    // With 4 or more messages in all, a row of dots above says there are still older ones.
    val showDots = notes.size + (if (live != null) 1 else 0) >= 4
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(fill)
                .border(1.5.dp, edge, shape)
                .clickable(enabled = scrollback.isNotEmpty()) { open = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Column {
                // Where the run is up to ("Video 2/5: attempt 1/7..."): smaller, greyed and underlined, above the message.
                if (hasHeader) {
                    Text(
                        header!!,
                        style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                        color = P5.Grey,
                    )
                }
                // Older messages, greyed and getting smaller the older they are (oldest at the top).
                if (showDots) {
                    Text(
                        ".....",
                        fontSize = 9.sp,
                        lineHeight = 9.sp,
                        color = P5.GreyDim,
                        modifier = Modifier.padding(top = if (hasHeader) 4.dp else 0.dp),
                    )
                }
                previous.forEachIndexed { n, text ->
                    val older = previous.size - 1 - n // 0 = the one just before the current message
                    Text(
                        text,
                        fontSize = if (older == 0) 12.sp else 10.5.sp,
                        lineHeight = if (older == 0) 15.sp else 13.sp,
                        color = if (older == 0) P5.Grey else P5.GreyDim,
                        modifier = Modifier.padding(top = if (n == 0 && !showDots && hasHeader) 4.dp else 2.dp),
                    )
                }
                if (message != null) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = P5.White,
                        modifier = Modifier.padding(top = if (hasHeader || previous.isNotEmpty() || showDots) 4.dp else 0.dp),
                    )
                }
            }
        }
        // The tail, pointing down at the log the message comes from.
        Canvas(Modifier.padding(start = 24.dp).size(width = 18.dp, height = 9.dp)) {
            val tail = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width * 0.25f, size.height)
                close()
            }
            drawPath(tail, edge)
        }
    }
    if (open) ScrollbackWindow(scrollback) { open = false }
}

/** Small icon buttons for the corner of the log: copy, and bigger / smaller. Drawn here, so no icon library is needed. */
@Composable
fun LogCopyButton(onClick: () -> Unit) {
    LogIconBox("Copy log", onClick) {
        val u = size.width / 24f
        val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = P5.White,
            topLeft = Offset(8f * u, 7f * u),
            size = Size(12f * u, 14f * u),
            cornerRadius = CornerRadius(2f * u, 2f * u),
            style = stroke,
        )
        val back = Path().apply {
            moveTo(15.5f * u, 3f * u)
            lineTo(6f * u, 3f * u)
            lineTo(4f * u, 5f * u)
            lineTo(4f * u, 16.5f * u)
            lineTo(5.5f * u, 17f * u)
        }
        drawPath(back, P5.White, style = stroke)
    }
}

/** Up arrow to make the log bigger, down arrow to make it smaller. */
@Composable
fun LogSizeButton(expanded: Boolean, onClick: () -> Unit) {
    LogIconBox(if (expanded) "Shrink log" else "Expand log", onClick) {
        val u = size.width / 24f
        val stroke = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val tipY = if (expanded) 19f else 5f
        val tailY = if (expanded) 5f else 19f
        val headY = if (expanded) 13f else 11f
        val arrow = Path().apply {
            moveTo(12f * u, tailY * u)
            lineTo(12f * u, tipY * u)
            moveTo(6f * u, headY * u)
            lineTo(12f * u, tipY * u)
            lineTo(18f * u, headY * u)
        }
        drawPath(arrow, P5.White, style = stroke)
    }
}

@Composable
private fun LogIconBox(label: String, onClick: () -> Unit, draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) { draw() }
    }
}

/**
 * The last [BatchRunner.scrollback] messages, oldest first and scrolled to the newest, spanning every video
 * converted this session. A thin line and a small heading mark where each new video's messages begin.
 */
@Composable
private fun ScrollbackWindow(entries: List<ScrollbackEntry>, onClose: () -> Unit) {
    val listState = rememberLazyListState()
    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) listState.scrollToItem(entries.lastIndex)
    }
    AlertDialog(
        onDismissRequest = onClose,
        shape = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp),
        containerColor = P5.Ink,
        titleContentColor = P5.White,
        textContentColor = P5.White,
        title = { Text("Messages".uppercase(), style = MaterialTheme.typography.titleMedium) },
        text = {
            LazyColumn(
                state = listState,
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(entries) { i, entry ->
                    when (entry) {
                        is ScrollbackEntry.VideoStart -> Column {
                            if (i > 0) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .height(1.dp)
                                        .background(P5.Line),
                                )
                            }
                            Text(entry.label, style = MaterialTheme.typography.labelSmall, color = P5.Grey)
                        }
                        is ScrollbackEntry.Note -> NoteRow(UserNote(entry.text, entry.attention))
                    }
                }
            }
        },
        confirmButton = { P5Button("Close", onClick = onClose) },
    )
}

@Composable
private fun NoteRow(note: UserNote) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(if (note.attention) P5.Amber else P5.Line),
        )
        Text(
            note.text,
            style = MaterialTheme.typography.bodySmall,
            color = P5.White,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}
