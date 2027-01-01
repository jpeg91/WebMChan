// #theme
package app.webmchan

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * WebMChan's look: a Persona 5 inspired theme. Black everywhere, white text, red accents, slanted
 * shapes and heavy italic type. This file only holds the look (colours, type, shapes and a few
 * styled building blocks). None of the app's behaviour lives here.
 */

/**
 * Which accent the app is drawn in. The Audio Mode screen turns [audio] on ("princetheme": the same
 * look with the red swapped for purple). It is Compose state, so everything that reads [P5.Red],
 * [P5.RedBright] or [P5.RedDeep] redraws when it changes.
 */
object AccentMode {
    var audio by mutableStateOf(false)

    /** Battle-Cards: the same look in green (see [BattleGreen]). Takes priority over [audio]. */
    var battle by mutableStateOf(false)

    /** Raw FFmpeg: the same look in safety yellow (see [SafetyYellow]). Takes priority over both. */
    var raw by mutableStateOf(false)

    /** Remove Audio Stream: the same look in black, white and grey (see [MonoAccent]). Takes priority over all of them. */
    var mono by mutableStateOf(false)
}

/** Battle-Cards' accent: #71C558, with a lighter and a darker green to go with it. */
object BattleGreen {
    val Red = Color(0xFF71C558)
    val RedBright = Color(0xFFA0E08A)
    val RedDeep = Color(0xFF2F5A22)
}

/** Princetheme: p5theme with the red replaced by #755FBE (and a lighter and a darker purple to go with it). */
object Prince {
    val Red = Color(0xFF755FBE)
    val RedBright = Color(0xFFA897EC)
    val RedDeep = Color(0xFF3A2E6B)
}

/**
 * Remove Audio Stream's accent: no colour at all. The greys are for fills and stripes (white text stays readable on
 * [Red]); the Menu's button for the mode is pure [Fill] with black text.
 */
object MonoAccent {
    val Red = Color(0xFF757575)
    val RedBright = Color(0xFFEDEDED)
    val RedDeep = Color(0xFF2B2B2B)
    val Fill = Color(0xFFFFFFFF)
}

/** Raw FFmpeg's accent: the yellow and black of a warning sign, for a page with no safety rails of its own. */
object SafetyYellow {
    val Red = Color(0xFFFFC400)
    val RedBright = Color(0xFFFFE066)
    val RedDeep = Color(0xFF5C4600)
}

/**
 * The palette. Red is for fills and big accents; [RedBright] is the red that is safe for small text.
 * In Audio Mode ([AccentMode.audio]) the three reds read as the purples of [Prince]; in Raw FFmpeg
 * ([AccentMode.raw]) they read as the yellows of [SafetyYellow]. [redFor] and its two relatives give
 * a colour for a given mode, for places that can't read the screen's mode (a notification for a run
 * that isn't the screen on show).
 */
object P5 {
    val Black = Color(0xFF080808)
    val Ink = Color(0xFF151515)
    val Panel = Color(0xFF232323)
    val Line = Color(0xFF4A4A4A)
    private val RedVideo = Color(0xFFE60012)
    private val RedBrightVideo = Color(0xFFFF4553)
    private val RedDeepVideo = Color(0xFF7A000B)
    val Red: Color get() = if (AccentMode.mono) MonoAccent.Red else if (AccentMode.raw) SafetyYellow.Red else if (AccentMode.battle) BattleGreen.Red else if (AccentMode.audio) Prince.Red else RedVideo
    val RedBright: Color get() = if (AccentMode.mono) MonoAccent.RedBright else if (AccentMode.raw) SafetyYellow.RedBright else if (AccentMode.battle) BattleGreen.RedBright else if (AccentMode.audio) Prince.RedBright else RedBrightVideo
    val RedDeep: Color get() = if (AccentMode.mono) MonoAccent.RedDeep else if (AccentMode.raw) SafetyYellow.RedDeep else if (AccentMode.battle) BattleGreen.RedDeep else if (AccentMode.audio) Prince.RedDeep else RedDeepVideo
    /** A real red for warnings (low HP, damage, debuffs) that stays red in every mode. */
    val Danger = RedVideo
    val DangerBright = RedBrightVideo
    fun redFor(audio: Boolean): Color = if (audio) Prince.Red else RedVideo
    fun redDeepFor(audio: Boolean): Color = if (audio) Prince.RedDeep else RedDeepVideo
    val White = Color(0xFFFFFFFF)
    val Grey = Color(0xFFC4C4C4)
    val GreyDim = Color(0xFF727272)
    val Amber = Color(0xFFFFC21A)
}

private fun p5ColorScheme() = darkColorScheme(
    primary = P5.Red,
    onPrimary = P5.White,
    primaryContainer = P5.RedDeep,
    onPrimaryContainer = P5.White,
    secondary = P5.White,
    onSecondary = P5.Black,
    tertiary = P5.Amber,
    onTertiary = P5.Black,
    background = P5.Black,
    onBackground = P5.White,
    surface = P5.Black,
    onSurface = P5.White,
    surfaceVariant = P5.Panel,
    onSurfaceVariant = P5.Grey,
    surfaceContainerHigh = P5.Ink,
    outline = P5.Grey,
    outlineVariant = P5.Line,
    error = Color(0xFFFF6B6B),
    onError = P5.Black,
)

private val Heavy = FontFamily.SansSerif

private val P5Typography = Typography(
    headlineMedium = TextStyle(
        fontFamily = Heavy, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = Heavy, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        fontSize = 19.sp, lineHeight = 23.sp, letterSpacing = 0.5.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = Heavy, fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp, lineHeight = 19.sp,
    ),
    bodyMedium = TextStyle(fontFamily = Heavy, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Heavy, fontSize = 12.5.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(
        fontFamily = Heavy, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
        fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = Heavy, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        fontSize = 14.sp, lineHeight = 17.sp, letterSpacing = 0.6.sp,
    ),
)

@Composable
fun P5Theme(content: @Composable () -> Unit) {
    // Rebuilt when the accent changes (Audio Mode is purple, Battle-Cards green, Raw FFmpeg yellow, Remove Audio Stream grey).
    val scheme = remember(AccentMode.audio, AccentMode.battle, AccentMode.raw, AccentMode.mono) { p5ColorScheme() }
    MaterialTheme(colorScheme = scheme, typography = P5Typography, content = content)
}

/** A parallelogram: the top edge is pushed right by [slant], the bottom edge left. */
internal class SlantShape(private val slant: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { slant.toPx() }.coerceAtMost(size.width / 3f)
        return Outline.Generic(slantPath(size.width, size.height, s))
    }
}

internal fun slantPath(w: Float, h: Float, s: Float, dx: Float = 0f, dy: Float = 0f): Path = Path().apply {
    moveTo(s + dx, dy)
    lineTo(w + dx, dy)
    lineTo(w - s + dx, h + dy)
    lineTo(dx, h + dy)
    close()
}

/**
 * The backdrop of every screen: solid black with faint diagonal pinstripes and a couple of red
 * wedges in the corners. It's drawn behind the content, so it stays put while the content scrolls.
 * Also makes plain text white by default.
 */
@Composable
fun P5Background(base: Color = P5.Black, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(base)
            .drawP5Backdrop(),
    ) {
        // Keeps the content clear of the status bar, the navigation bar and any camera cut-out
        // (Android 15 draws apps edge to edge), plus a little breathing room top and bottom. The
        // backdrop above stays full screen. Every page wraps itself in its own P5Background, so
        // this covers all of them.
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                .padding(vertical = 8.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides P5.White) { content() }
        }
    }
}

private fun Modifier.drawP5Backdrop(): Modifier = this.drawBehindCompat { w, h, px ->
    // Pinstripes.
    val gap = px(22f)
    var x = -h
    while (x < w) {
        drawLine(Color.White.copy(alpha = 0.03f), Offset(x, h), Offset(x + h, 0f), strokeWidth = px(1.5f))
        x += gap
    }
    // Top right: a dark wedge with a bright one on top of it.
    drawPath(
        Path().apply { moveTo(w * 0.40f, 0f); lineTo(w, 0f); lineTo(w, h * 0.15f); close() },
        P5.RedDeep,
    )
    drawPath(
        Path().apply { moveTo(w * 0.66f, 0f); lineTo(w, 0f); lineTo(w, h * 0.09f); close() },
        P5.Red,
    )
    // Bottom left.
    drawPath(
        Path().apply { moveTo(0f, h); lineTo(0f, h * 0.90f); lineTo(w * 0.30f, h); close() },
        P5.RedDeep,
    )
}

/**
 * Draws behind the content, handing the block the width, the height and a function that turns
 * dp numbers into pixels (so shapes can be described in dp).
 */
private fun Modifier.drawBehindCompat(
    block: DrawScope.(w: Float, h: Float, px: (Float) -> Float) -> Unit,
): Modifier = this.drawBehind {
    val d = density
    block(size.width, size.height) { dp -> dp * d }
}

enum class P5Kind {
    /** Solid red. The main action. */
    Primary,

    /** Black with a white outline. */
    Secondary,

    /** Just red text. */
    Ghost,
}

/** A slanted, shouty button. The label is shown in capitals. */
@Composable
fun P5Button(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    kind: P5Kind = P5Kind.Primary,
    /** A smaller button (shorter, tighter, smaller text) for crowded rows. */
    compact: Boolean = false,
    /** Smaller still than [compact]: a short one-line label, for a row of several small buttons. */
    dense: Boolean = false,
    /** A fixed colour pair (main, deep) in place of the screen's accent: the Menu's button for the other mode. */
    accent: Pair<Color, Color>? = null,
) {
    val shape = remember { SlantShape(if (dense) 5.dp else if (compact) 6.dp else 9.dp) }
    val fill = when (kind) {
        P5Kind.Primary -> if (enabled) (accent?.first ?: P5.Red) else P5.Panel
        P5Kind.Secondary -> P5.Black
        P5Kind.Ghost -> Color.Transparent
    }
    val textColor = when {
        !enabled -> P5.GreyDim
        kind == P5Kind.Ghost -> P5.RedBright
        // White is hard to read on the light green or yellow fills (including the Menu's own buttons for them).
        kind == P5Kind.Primary && (
            (accent == null && (AccentMode.battle || AccentMode.raw)) ||
                accent?.first == BattleGreen.Red || accent?.first == SafetyYellow.Red || accent?.first == MonoAccent.Fill
            ) -> P5.Black
        else -> P5.White
    }
    val borderColor = if (enabled) P5.White else P5.Line
    Box(
        modifier
            .heightIn(min = if (dense) 30.dp else if (compact) 34.dp else if (kind == P5Kind.Ghost) 40.dp else 46.dp)
            .then(
                if (kind != P5Kind.Ghost && enabled) {
                    Modifier.drawBehindCompat { w, h, px ->
                        val s = px(if (compact) 6f else 9f).coerceAtMost(w / 3f)
                        drawPath(
                            slantPath(w, h, s, px(if (compact) 3f else 4f), px(if (compact) 3f else 4f)),
                            if (kind == P5Kind.Primary) (accent?.second ?: P5.RedDeep) else P5.Red.copy(alpha = 0.8f),
                        )
                    }
                } else Modifier
            )
            .clip(shape)
            .background(fill)
            .then(if (kind == P5Kind.Ghost) Modifier else Modifier.border(if (compact) 1.5.dp else 2.dp, borderColor, shape))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                horizontal = if (dense) 8.dp else if (compact) 6.dp else if (kind == P5Kind.Ghost) 10.dp else 16.dp,
                vertical = if (dense) 4.dp else if (compact) 5.dp else 9.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // A dense button shares its row's width with its neighbours, so its text shrinks a step at a time
        // until it fits (never below 6.5sp) rather than being cut off.
        var denseSize by remember(label) { mutableStateOf(10f) }
        Text(
            label.uppercase(),
            color = textColor,
            onTextLayout = { if (dense && it.hasVisualOverflow && denseSize > 6.5f) denseSize -= 0.5f },
            style = if (dense) {
                MaterialTheme.typography.labelLarge.copy(fontSize = denseSize.sp, lineHeight = (denseSize * 1.2f).sp, letterSpacing = 0.2.sp)
            } else if (compact) {
                MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, lineHeight = 13.sp, letterSpacing = 0.2.sp)
            } else MaterialTheme.typography.labelLarge,
            maxLines = if (dense) 1 else Int.MAX_VALUE,
            softWrap = !dense,
            textAlign = TextAlign.Center,
        )
    }
}

/** The small square buttons on a card (move up, move down, remove, more, fewer). */
@Composable
fun P5SquareButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    accent: Boolean = false,
    /** The button's outer size; the card header uses a smaller one so the title gets more room. */
    size: Dp = 42.dp,
) {
    val shape = remember { SlantShape(6.dp) }
    val color = when {
        !enabled -> P5.Line
        accent -> P5.RedBright
        else -> P5.White
    }
    Box(
        Modifier
            .size(size)
            .padding(3.dp)
            .clip(shape)
            .background(if (enabled) P5.Panel else P5.Black)
            .border(1.5.dp, color, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (enabled) color else P5.GreyDim, style = MaterialTheme.typography.titleSmall)
    }
}

/**
 * A small slanted label for a status or category (Waiting, Done, a quality bracket). Outlined in
 * [color]; with [filled] the whole tag is [color] and the text is black.
 */
@Composable
fun P5Tag(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    val shape = remember { SlantShape(5.dp) }
    Box(
        modifier
            .clip(shape)
            .background(if (filled) color else P5.Black)
            .border(1.5.dp, color, shape)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text.uppercase(),
            color = if (filled) (if ((color == P5.Red && !AccentMode.battle && !AccentMode.raw) || color == P5.Black) P5.White else P5.Black) else color,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.5.sp),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The marker in front of a choice: a diamond, filled red when picked. */
@Composable
fun P5Diamond(selected: Boolean) {
    Box(Modifier.padding(top = 4.dp).size(22.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(12.dp)
                .rotate(45f)
                .background(if (selected) P5.Red else Color.Transparent)
                .border(2.dp, if (selected) P5.Red else P5.GreyDim),
        )
    }
}

/** A section heading: a red slanted banner, tilted a touch, with a hard white shadow. */
@Composable
fun P5SectionTitle(title: String, modifier: Modifier = Modifier) {
    val shape = remember { SlantShape(10.dp) }
    Box(
        modifier
            .padding(end = 6.dp, bottom = 5.dp)
            .graphicsLayer {
                rotationZ = -1.5f
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .drawBehindCompat { w, h, px ->
                val s = px(10f).coerceAtMost(w / 3f)
                drawPath(slantPath(w, h, s, px(4f), px(4f)), P5.White)
            }
            .clip(shape)
            .background(P5.Red)
            .padding(horizontal = 20.dp, vertical = 5.dp),
    ) {
        Text(title.uppercase(), color = P5.White, style = MaterialTheme.typography.titleMedium)
    }
}

/** The big title at the top of a screen: heavy italic capitals with a red drop shadow. */
@Composable
fun P5Title(text: String, modifier: Modifier = Modifier, size: TextUnit = 34.sp, upperCase: Boolean = true) {
    Text(
        if (upperCase) text.uppercase() else text,
        modifier = modifier,
        color = P5.White,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontSize = size,
            lineHeight = size * 1.05f,
            shadow = Shadow(color = P5.Red, offset = Offset(5f, 5f), blurRadius = 0f),
        ),
    )
}

/** What a card being converted is doing, which sets how the light runs round its border. */
enum class RunLook {
    /** Starting, copying the video, checking the audio: slow, pale and pulsing. */
    PREPARING,

    /** Pass 1, the analysis: four short comets, faster, scanning round. */
    ANALYSING,

    /** Pass 2, the encoding: two red comets. */
    ENCODING,

    /** Done, saving the file: two white comets, fast. */
    FINISHING,

    /** Pause Now has been pressed and the encoder is stopping: slowing down, pulsing. */
    PAUSING,
}

/**
 * What the running border needs each frame. Lambdas, so the values are read while drawing and the
 * card isn't recomposed 60 times a second: [phase] is the first comet's place on the outline (0..1
 * per lap), [amber] is 1 at the start of a retry and fades to 0.
 */
class RunBorder(val phase: () -> Float, val look: () -> RunLook, val amber: () -> Float)

/** A one-off effect on a card: a colour flash laid over it, and a sideways shake. */
class CardFx {
    var shakeDp by mutableFloatStateOf(0f)
    var flash by mutableFloatStateOf(0f)
    var flashColor by mutableStateOf(P5.White)
}

/**
 * A card with two cut corners and a coloured stripe down its left edge. [runBorder] puts the light
 * running round the border of the card being converted, [fx] plays a flash or shake on it, and
 * [sweep] (0..1 per pass) draws a soft red band moving down the card's background, for the video
 * that is next in the queue.
 */
@Composable
fun P5Card(
    modifier: Modifier = Modifier,
    accent: Color = P5.Red,
    runBorder: RunBorder? = null,
    fx: CardFx? = null,
    sweep: (() -> Float)? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = remember { CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp) }
    Column(
        modifier
            .then(if (fx != null) Modifier.graphicsLayer { translationX = fx.shakeDp * density } else Modifier)
            .clip(shape)
            .background(P5.Ink)
            .drawBehindCompat { _, _, px ->
                if (sweep != null) drawSweep(sweep())
                drawRect(accent, size = Size(px(6f), size.height))
            }
            .border(1.5.dp, if (runBorder != null) P5.RedDeep.copy(alpha = 0.6f) else P5.Line, shape)
            .then(
                if (runBorder == null && fx == null) Modifier else Modifier.drawWithContent {
                    drawContent()
                    if (runBorder != null) drawRunningBorder(runBorder.phase(), runBorder.look(), runBorder.amber())
                    if (fx != null && fx.flash > 0f) drawRect(fx.flashColor.copy(alpha = fx.flash.coerceIn(0f, 1f)))
                }
            )
            .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

/**
 * A soft red band travelling down the card: faint above, a crisp edge below, so it reads as "going
 * down". It runs on until its whole faded tail has left the bottom of the card, so the tail slides
 * out rather than vanishing when the crisp edge arrives.
 */
private fun DrawScope.drawSweep(t: Float) {
    val band = size.height * 0.6f
    val y = t * (size.height + band)
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, P5.Red.copy(alpha = 0.22f)),
            startY = y - band,
            endY = y,
        ),
        topLeft = Offset(0f, y - band),
        size = Size(size.width, band),
    )
}

/**
 * Comets of light running clockwise round the card's cut-corner outline, each a bright head with a
 * tail that fades behind it. [phase] is the first head's place on the outline, 0..1 for one lap.
 * What they look like follows [look] (see [RunLook]); [amber] tints them (and the border) amber,
 * for the moment a new attempt starts.
 */
private fun DrawScope.drawRunningBorder(phase: Float, look: RunLook, amber: Float) {
    val c = 16.dp.toPx()
    // Drawn a little inside the card's edge: the card is clipped to its shape, and a line on the
    // edge itself would lose half its thickness.
    val i = 2.5.dp.toPx()
    val w = size.width
    val h = size.height
    val outline = Path().apply {
        moveTo(c, i); lineTo(w - i, i); lineTo(w - i, h - c); lineTo(w - c, h - i)
        lineTo(i, h - i); lineTo(i, c); close()
    }
    val measure = PathMeasure().apply { setPath(outline, false) }
    val len = measure.length
    val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Butt, join = StrokeJoin.Round)
    if (amber > 0f) drawPath(outline, P5.Amber.copy(alpha = 0.75f * amber), style = Stroke(width = 2.dp.toPx()))

    val count = if (look == RunLook.ANALYSING) 4 else 2
    val tailScale = when (look) {
        RunLook.PREPARING -> 0.55f
        RunLook.ANALYSING -> 0.4f
        else -> 1f
    }
    // A slow pulse for the stages that are waiting rather than working (a whole number of beats
    // per lap, so it doesn't jump when the lap wraps round).
    val pulse = when (look) {
        RunLook.PREPARING, RunLook.PAUSING -> 0.65f + 0.35f * sin(phase * 2f * PI.toFloat() * 8f)
        else -> 1f
    }
    val body = when (look) {
        RunLook.PREPARING -> P5.Grey
        RunLook.FINISHING -> P5.White
        else -> P5.Red
    }
    val bright = when (look) {
        RunLook.PREPARING, RunLook.FINISHING -> P5.White
        else -> P5.RedBright
    }
    fun tint(color: Color, alpha: Float) = lerp(color, P5.Amber, amber).copy(alpha = alpha * pulse)
    // Longest and faintest first, so the bright head ends up on top; the very tip is white-hot.
    val tail = listOf(
        0.34f * tailScale to tint(body, 0.25f),
        0.23f * tailScale to tint(body, 0.5f),
        0.14f * tailScale to tint(body, 0.8f),
        0.07f * tailScale to tint(bright, 1f),
        0.03f * tailScale to tint(P5.White, 1f),
    )
    for (k in 0 until count) {
        val p = phase + k.toFloat() / count
        val head = (p - p.toInt()) * len
        for ((share, color) in tail) {
            val from = head - share * len
            val seg = Path()
            if (from >= 0f) {
                measure.getSegment(from, head, seg, true)
            } else {
                measure.getSegment(len + from, len, seg, true)
                measure.getSegment(0f, head, seg, true)
            }
            drawPath(seg, color, style = stroke)
        }
    }
}

/**
 * The pixel-art hourglass shown in place of the percentage while there is no percentage yet (the
 * analysis pass, preparing the video). A tiny Windows 95 style cursor: white glass outline, red
 * sand. Shared by the card ([P5Percent]) and the notification ([NotificationArt.percent]), so both
 * draw exactly the same picture. Pixels are (column, row) in a [SIZE] x [SIZE] grid.
 */
object P5Hourglass {
    const val SIZE = 11
    /** Frames in one loop: the sand runs down, and the next loop starts upside down (it looks the same). */
    const val FRAMES = 16

    private val glass = listOf(
        "WWWWWWWWWWW",
        ".W.......W.",
        "..W.....W..",
        "...W...W...",
        "....W.W....",
        "....W.W....",
        "....W.W....",
        "...W...W...",
        "..W.....W..",
        ".W.......W.",
        "WWWWWWWWWWW",
    )

    /** The glass outline. */
    val outline: List<Pair<Int, Int>> = glass.flatMapIndexed { row, line ->
        line.mapIndexedNotNull { col, ch -> if (ch == 'W') col to row else null }
    }

    /**
     * The sand for [frame]: the top row of the upper bulb empties into the bottom row of the lower
     * one three times over, with a grain falling through the neck while it runs.
     */
    fun sand(frame: Int): List<Pair<Int, Int>> {
        val k = frame.mod(FRAMES)
        val stage = minOf(k / 5, 3)
        val out = ArrayList<Pair<Int, Int>>()
        fun row(r: Int, from: Int, to: Int) { for (c in from..to) out.add(c to r) }
        if (stage < 1) row(1, 2, 8)
        if (stage < 2) row(2, 3, 7)
        if (stage < 3) row(3, 4, 6)
        if (stage >= 1) row(9, 2, 8)
        if (stage >= 2) row(8, 3, 7)
        if (stage >= 3) row(7, 4, 6)
        if (k < 15) out.add(5 to 4 + k % 3)
        return out
    }
}

/**
 * A big readout in the style of the 💯 emoji: heavy red italic digits, tilted, with a white
 * outline, a hard black shadow and two slanted underlines. With no [value] (a stage that has no
 * percentage) the digits are replaced by an animated pixel hourglass ([P5Hourglass]) in the same
 * place and style; [frozen] holds it still (while paused). The hourglass is stepped by a plain
 * timer, not Compose's animation system, so it runs even with the phone's animations turned off.
 */
@Composable
fun P5Percent(value: Int?, modifier: Modifier = Modifier, frozen: Boolean = false) {
    val digits = value?.coerceIn(0, 100)?.toString()
    val fill = P5.Red
    val outline = P5.White
    val big = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        fontSize = 38.sp, lineHeight = 40.sp, letterSpacing = (-1).sp,
    )
    val small = big.copy(fontSize = 20.sp, lineHeight = 22.sp, letterSpacing = 0.sp)
    @Composable
    fun Glyphs(style: TextStyle, color: Color, stroked: Boolean) {
        val st = if (stroked) style.copy(drawStyle = Stroke(width = 9f, join = StrokeJoin.Round)) else style
        Text(digits ?: "", style = st, color = color)
    }
    var frame by remember { mutableIntStateOf(0) }
    if (digits == null) {
        androidx.compose.runtime.LaunchedEffect(frozen) {
            while (!frozen) {
                kotlinx.coroutines.delay(125)
                frame = (frame + 1) % P5Hourglass.FRAMES
            }
        }
    }
    Column(
        modifier.graphicsLayer { rotationZ = -6f },
        horizontalAlignment = Alignment.End,
    ) {
        if (digits == null) {
            Canvas(Modifier.size(38.5.dp)) {
                val cell = size.width / P5Hourglass.SIZE
                val shadow = 3.dp.toPx()
                val sand = P5Hourglass.sand(frame)
                fun px(c: Int, r: Int, color: Color, dx: Float = 0f) {
                    drawRect(color, Offset(c * cell + dx, r * cell + dx), Size(cell, cell))
                }
                // Hard shadow, then the white glass, then the red sand on top.
                for ((c, r) in P5Hourglass.outline) px(c, r, Color.Black, shadow)
                for ((c, r) in sand) px(c, r, Color.Black, shadow)
                for ((c, r) in P5Hourglass.outline) px(c, r, outline)
                for ((c, r) in sand) px(c, r, fill)
            }
        } else Row(verticalAlignment = Alignment.Bottom) {
            Box {
                // Hard shadow, white outline, then the red fill on top.
                Box(Modifier.offset(3.dp, 3.dp)) { Glyphs(big, Color.Black, stroked = true) }
                Glyphs(big, outline, stroked = true)
                Glyphs(big, fill, stroked = false)
            }
            Box(Modifier.padding(bottom = 4.dp)) {
                Box(Modifier.offset(2.dp, 2.dp)) { Text("%", style = small.copy(drawStyle = Stroke(width = 7f, join = StrokeJoin.Round)), color = Color.Black) }
                Text("%", style = small.copy(drawStyle = Stroke(width = 7f, join = StrokeJoin.Round)), color = outline)
                Text("%", style = small, color = fill)
            }
        }
        // The two underlines, the lower one shorter and pushed right, as on the emoji.
        Canvas(Modifier.width(76.dp).height(11.dp)) {
            val bar = 3.dp.toPx()
            val slant = 5.dp.toPx()
            drawPath(slantPath(size.width, bar, slant, dx = 3.dp.toPx(), dy = 3.dp.toPx()), Color.Black)
            drawPath(slantPath(size.width, bar, slant), fill)
            val y2 = bar + 2.dp.toPx()
            drawPath(slantPath(size.width * 0.7f, bar, slant, dx = size.width * 0.3f + 3.dp.toPx(), dy = y2 + 3.dp.toPx()), Color.Black)
            drawPath(slantPath(size.width * 0.7f, bar, slant, dx = size.width * 0.3f, dy = y2), fill)
        }
    }
}

/**
 * The "1/3" above the percentage of a split video: [P5Percent]'s look (heavy red italic, white
 * outline, hard black shadow, the same tilt) at a smaller size, without the underlines.
 */
@Composable
fun P5PartCount(current: Int, total: Int, modifier: Modifier = Modifier) {
    val label = "$current/$total"
    val style = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        fontSize = 24.sp, lineHeight = 26.sp, letterSpacing = 0.sp,
    )
    val stroked = style.copy(drawStyle = Stroke(width = 7f, join = StrokeJoin.Round))
    Box(modifier.graphicsLayer { rotationZ = -6f }) {
        Box(Modifier.offset(2.dp, 2.dp)) { Text(label, style = stroked, color = Color.Black) }
        Text(label, style = stroked, color = P5.White)
        Text(label, style = style, color = P5.Red)
    }
}

/**
 * A progress bar: slanted, black, filled with red candy stripes. Takes the progress as a function
 * so only the drawing is redone as it changes. Driven by plain numbers, not by Compose's
 * animation system, so it moves even when the phone has animations turned off.
 */
@Composable
fun P5Progress(progress: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val w = size.width
        val h = size.height
        val s = 9.dp.toPx().coerceAtMost(w / 3f)
        val outline = slantPath(w, h, s)
        drawPath(outline, P5.Panel)
        val p = progress().coerceIn(0f, 1f)
        if (p > 0f) {
            clipPath(outline) {
                clipRect(right = w * p) {
                    drawRect(P5.Red)
                    val step = 16.dp.toPx()
                    var x = -h
                    while (x < w) {
                        drawLine(P5.RedDeep, Offset(x, h), Offset(x + h, 0f), strokeWidth = 5.dp.toPx())
                        x += step
                    }
                }
            }
        }
        drawPath(outline, P5.White, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
fun p5SwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = P5.White,
    checkedTrackColor = P5.Red,
    checkedBorderColor = P5.White,
    uncheckedThumbColor = P5.Grey,
    uncheckedTrackColor = P5.Panel,
    uncheckedBorderColor = P5.Grey,
    disabledCheckedThumbColor = P5.GreyDim,
    disabledCheckedTrackColor = P5.Panel,
    disabledCheckedBorderColor = P5.Line,
    disabledUncheckedThumbColor = P5.GreyDim,
    disabledUncheckedTrackColor = P5.Black,
    disabledUncheckedBorderColor = P5.Line,
)