package com.jeiel85.jangdan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.jangdan.R
import com.jeiel85.jangdan.core.*
import com.jeiel85.jangdan.shop.Ads
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** What the band of ads takes up at the foot of the screen, and a little air. */
private val BAND = 66.dp
/** Where things are in the title's picture (res title.webp, 1024 wide), in its own dots: the tip of the hat's golden stick, the line on the ground to stand on the foot of the screen, and how much of its sides is only yard, without tiger. */
private const val TIP_X = 514f
private const val TIP_Y = 48f
private const val FLOOR = 728f
private const val SIDE_L = 188
private const val SIDE_R = 184
internal val GROUND = Color(0xFFCF9060)
/** The plates of the menu: something of the night, a little darker. */
private val PLATE = Color(0xE60E1040)
private val RIM = Color(0x59FFF4DC)

/** What whirls and sways on the title, in the time of the rhythm chosen: how far round the ribbon has whirled, how far the lanterns have swung, and the time in the rhythm's round, in milliseconds. Read only where things are drawn. */
private class Whirl { var turn by mutableFloatStateOf(STILL); var swing by mutableFloatStateOf(.6f); var time by mutableFloatStateOf(60f) }
/** The ribbon at its finest, for a picture. */
internal const val STILL = .35f

/**
 * The title: the same yard at night. The tiger sits behind its drum at the foot, and from the tip of its hat a long paper ribbon goes up and whirls round the game's name, in the time of the rhythm that is chosen;
 * the lanterns light up with its strokes, the red ones with the left head and the blue ones with the right. Between the name and the tiger lies the menu.
 * On a screen lying on its side the menu is beside them. `left`, if there is one, is the piece that was left unfinished: then it can be gone on with (`resume`), or a new one started (`start`).
 * `live` is whether it can be touched, `shown` false while a page is open (the band of ads is away meanwhile). `frozen` draws it standing still, for a picture.
 */
@Composable
fun Title(best: Record, chosen: Int, choose: (Int) -> Unit, left: Piece?, live: Boolean, shown: Boolean, ads: Ads, frozen: Boolean = false, start: () -> Unit, resume: () -> Unit, show: (String) -> Unit) {
    val j = JANGDAN[chosen]; val whirl = remember { Whirl() }
    if (!frozen) LaunchedEffect(chosen, shown) {
        whirl.time = 0f; var last = 0L
        // (Under a page it stands still.)
        while (shown) {
            val now = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((now - last) / 1e6f).coerceAtMost(50f); last = now
            whirl.time = (whirl.time + passed) % j.round; val into = (whirl.time % j.beat) / j.beat
            // One whirl to a round, with a pull on every beat; the lanterns swing once to and fro in two beats.
            whirl.turn += TURN * passed / j.round * (1 + .45f * cos(TURN * into)); whirl.swing += PI.toFloat() * passed / j.beat
        }
    }
    val yard = ImageBitmap.imageResource(R.drawable.title); val lamps = listOf(ImageBitmap.imageResource(R.drawable.lamp_red), ImageBitmap.imageResource(R.drawable.lamp_blue)); val band = remember { Band(240) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current; val high = maxHeight; val across = maxWidth; val wide = across > high
        val edges = WindowInsets.safeDrawing; val top = with(density) { edges.getTop(this).toDp() }; val foot = with(density) { edges.getBottom(this).toDp() }
        val inL = with(density) { edges.getLeft(this, LocalLayoutDirection.current).toDp() }; val inR = with(density) { edges.getRight(this, LocalLayoutDirection.current).toDp() }
        // How it all lies. The tiger stands on the band of ads, as large as leaves the name and the menu their room.
        val floor = high - foot - if (ads.on) BAND else 6.dp; val room = floor - top; val low = room < 640.dp
        val dot = minOf(across / 1000, room * (if (wide) .52f else if (low) .3f else .36f) / 680, 1.dp * .62f)
        val mid = if (wide) inL + (across - inL - inR) * .27f else across / 2; val tip = floor - dot * (FLOOR - TIP_Y)
        val lamp = if (low) 18.dp else if (wide) 21.dp else 28.dp; val line = lamp * (if (wide || low) 1.85f else 2f)
        val large = !wide && !low && across >= 560.dp; val much = if (large) 1.2f else 1f
        val rows = Rows(if (low || wide) 46.dp else 52.dp * much, if (wide || !low) 30.dp * much else 0.dp, if (low || wide) 50.dp else 62.dp * much, 48.dp * much, if (low) 7.dp else 11.dp * much)
        // The name: as large as there is width and height for, with room for the ribbon that goes round it.
        val space = tip - top - line - (if (wide) 0.dp else rows.high) - 16.dp
        val name = minOf(if (wide) (across - inL - inR) * .36f else across * .70f, space / (NAME * (1 + OVER + UNDER)), 400.dp); val lowName = name * NAME
        val rest = (space - lowName * (1 + OVER + UNDER)).coerceAtLeast(0.dp); val nameTop = top + line + lowName * OVER + rest * (if (wide) .6f else .36f)
        val centre = DpOffset(mid, nameTop + lowName * .56f); val round = minOf(name * .5f + name * .19f, (if (wide) mid - inL else across / 2) - 20.dp)

        Canvas(Modifier.fillMaxSize().graphicsLayer { }) { ground(yard, mid.toPx(), floor.toPx(), dot.toPx()) }
        Canvas(Modifier.fillMaxSize()) {
            lanterns(lamps, top.toPx() + 3.dp.toPx(), lamp.toPx(), if (wide || low) .45f else .8f, whirl, j)
            band.whirl(Offset(mid.toPx() + (TIP_X - 512) * dot.toPx(), tip.toPx() + 2 * dot.toPx()), Offset(centre.x.toPx(), centre.y.toPx()), round.toPx(), lowName.toPx() * .56f, whirl.turn, name.toPx() * .088f); paper(band, near = false)
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer { }) { name(Offset(mid.toPx() - name.toPx() / 2, nameTop.toPx()), name.toPx()) }
        Box(Modifier.offset(mid - name / 2, nameTop).size(name, lowName).semantics { contentDescription = "장단"; heading() })
        Canvas(Modifier.fillMaxSize()) { whirl.turn; translated(4.dp.toPx()) { paper(band, near = true, shadow = true) }; paper(band, near = true) }

        Column(
            if (wide) Modifier.offset(x = inL + (across - inL - inR) * .72f - minOf(across * .23f, 205.dp), y = top + 34.dp).size(minOf(across * .46f, 410.dp), floor - top - 40.dp)
            else Modifier.align(Alignment.TopCenter).offset(y = nameTop + lowName * (1 + UNDER) + rest * .34f).width(minOf(across - 28.dp, 440.dp * much)),
            verticalArrangement = if (wide) Arrangement.spacedBy(rows.gap, Alignment.CenterVertically) else Arrangement.spacedBy(rows.gap), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Rhythms(best, chosen, rows.choose, live, choose)
            if (rows.beats > 0.dp) Beats(j, whirl, Modifier.fillMaxWidth().height(rows.beats))
            Row(Modifier.fillMaxWidth().height(rows.start), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (left != null) { Bar("이어 하기", left.jangdan.name, live, resume, Modifier.weight(1f).fillMaxHeight()); Plate("새로 하기", live, start, Modifier.fillMaxWidth(.33f).height(maxOf(48.dp, rows.start * .84f))) }
                else Bar("게임 시작", null, live, start, Modifier.weight(1f).fillMaxHeight())
            }
            Row(Modifier.fillMaxWidth().height(rows.pages), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Plate("놀이 방법", live, { show("how") }, Modifier.weight(1.1f).fillMaxHeight()); Plate("설정", live, { show("settings") }, Modifier.weight(.8f).fillMaxHeight()); Plate("만든 이들", live, { show("credits") }, Modifier.weight(1.1f).fillMaxHeight())
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).safeDrawingPadding()) { if (shown) ads.Banner(Modifier) }
    }
}
private const val TURN = 2 * PI.toFloat()
/** How far the ribbon goes beyond the name above and below it, as a part of the name's height. */
private const val OVER = .1f
private const val UNDER = .27f
/** How high the rows of the menu are: the rhythms, the strokes of the one that is chosen (none: they are left out), the start, the pages; and the gap between them. */
private class Rows(val choose: Dp, val beats: Dp, val start: Dp, val pages: Dp, val gap: Dp) { val high get() = choose + beats + start + pages + gap * (if (beats > 0.dp) 3 else 2) }
private inline fun DrawScope.translated(down: Float, draw: DrawScope.() -> Unit) { drawContext.transform.translate(0f, down); draw(); drawContext.transform.translate(0f, -down) }

// ---------------------------------------------------------------- the yard

/** The sky, and the yard under it with the tiger: the picture with its middle at `mid` and the ground at `floor`, `dot` being the size of one of its dots. Beside it the yard goes on (see `walls`). */
internal fun DrawScope.ground(yard: ImageBitmap, mid: Float, floor: Float, dot: Float) {
    val top = floor - FLOOR * dot; val h = (yard.height * dot).roundToInt(); val y = top.roundToInt()
    sky(minOf(0f, top - 786 * dot), top + 390 * dot)
    val x0 = (mid - 512 * dot).roundToInt(); val x1 = x0 + (1024 * dot).roundToInt()
    walls(yard, x0, x1, y, dot); drawImage(yard, IntOffset.Zero, IntSize(yard.width, yard.height), IntOffset(x0, y), IntSize(x1 - x0, h))
    if (y + h < size.height) drawRect(GROUND, Offset(0f, y + h - 1f), Size(size.width, size.height - y - h + 1f))
}
/** The night sky, in the colours it has in the picture, from its darkest at the top to the light over the wall. */
internal fun DrawScope.sky(from: Float, to: Float) = drawRect(Brush.verticalGradient(0f to Color(0xFF0D0D4D), .13f to Color(0xFF110F56), .35f to Color(0xFF12125F), .68f to Color(0xFF151568), 1f to Color(0xFF1C1B70), startY = from, endY = to))
/** The wall of the yard with its lights, to the left of `x0` and to the right of `x1`: the picture's own sides, where there is no tiger, over and over, each time the other way round. */
internal fun DrawScope.walls(yard: ImageBitmap, x0: Int, x1: Int, y: Int, dot: Float, alpha: Float = 1f) {
    val h = (yard.height * dot).roundToInt()
    // (A dot over the seam, so that no line of sky shows there; not where it is seen through.)
    val seam = if (alpha < 1f) 0 else 1
    fun part(at: Int, side: Int, wide: Int, turned: Boolean) {
        val w = (wide * dot).roundToInt()
        val draw: DrawScope.() -> Unit = { drawImage(yard, IntOffset(side, 0), IntSize(wide, yard.height), IntOffset(at - seam, y), IntSize(w + 2 * seam, h), alpha) }
        if (turned) scale(-1f, 1f, Offset(at + w / 2f, 0f), draw) else draw()
    }
    var x = x0; var turned = true; val l = (SIDE_L * dot).roundToInt(); while (x > 0) { x -= l; part(x, 0, SIDE_L, turned); turned = !turned }
    x = x1; turned = true; val r = (SIDE_R * dot).roundToInt(); while (x < size.width) { part(x, 1024 - SIDE_R, SIDE_R, turned); x += r; turned = !turned }
}

/** The lanterns on their line across the sky, red and blue by turns. Each swings a little, and lights up when its head of the drum would be struck. */
private fun DrawScope.lanterns(lamps: List<ImageBitmap>, top: Float, wide: Float, slack: Float, whirl: Whirl, j: Jangdan) {
    val sag = wide * slack; fun line(x: Float) = (x / size.width).let { top + 4 * it * (1 - it) * sag }
    drawPath(Path().apply { moveTo(-2f, top); quadraticTo(size.width / 2, top + 2 * sag, size.width + 2, top) }, Color(0xFFE8CDB4), style = Stroke(wide * .07f))
    val lit = floatArrayOf(glow(j, whirl.time, KUNG), glow(j, whirl.time, DEOK)); val n = (size.width / (wide * 1.42f)).roundToInt().let { it + 1 - it % 2 }
    for (i in 0 until n) {
        val x = size.width * (i + .5f) / n; val y = line(x); val lamp = lamps[i % 2]; val shine = lit[i % 2]; val h = wide * lamp.height / lamp.width
        rotate(sin(whirl.swing + i * .55f) * 5f, Offset(x, y)) {
            val at = Offset(x, y + h * .62f); val r = wide * (1.05f + .35f * shine)
            drawCircle(Brush.radialGradient(listOf((if (i % 2 == 0) Color(0xFFFF7A4A) else Color(0xFF5AA0FF)).copy(alpha = .28f + .5f * shine), Color.Transparent), at, r), r, at)
            drawImage(lamp, IntOffset.Zero, IntSize(lamp.width, lamp.height), IntOffset((x - wide / 2).roundToInt(), (y - wide * .05f).roundToInt()), IntSize(wide.roundToInt(), h.roundToInt()))
        }
    }
}
/** How brightly a head's last stroke still shines at a time in the rhythm's round: 1 when it is struck, none a good quarter of a second later. */
private fun glow(j: Jangdan, time: Float, side: Int): Float { var most = 0f; for ((c, letter) in j.plain.withIndex()) if (stroke(letter) and side != 0) { val since = time - c * j.cell; if (since in 0f..280f) most = maxOf(most, 1f - since / 280f) }; return most }

// ---------------------------------------------------------------- the menu

/** The rhythms side by side, each with its best so far. The one chosen stands out. */
@Composable
private fun Rhythms(best: Record, chosen: Int, high: Dp, live: Boolean, choose: (Int) -> Unit) = Row(Modifier.fillMaxWidth().height(high).clip(CircleShape).background(PLATE).border(1.5.dp, RIM, CircleShape).padding(horizontal = 5.dp).selectableGroup()) {
    val any = best.most.any { it > 0 }
    for ((i, r) in JANGDAN.withIndex()) {
        val on = i == chosen; val most = best.most[i]; val density = LocalDensity.current
        BoxWithConstraints(
            // (One thing for a screen reader, with nothing inside: otherwise its name and whether it is chosen are told of two.)
            Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clearAndSetSemantics {
                contentDescription = "${r.name}. ${words(r.plain, r.split)}. ${if (most > 0) "최고 ${most}점" else "기록 없음"}"
                role = Role.RadioButton; selected = on; if (live) onClick { choose(i); true } else disabled()
            }.selectable(on, enabled = live, role = Role.RadioButton) { choose(i) },
            contentAlignment = Alignment.Center,
        ) {
            // (No larger than its place, however large the letters of the system are set.)
            val large = with(density) { minOf(16.sp.toDp() * (high / 52.dp).coerceAtLeast(1f), maxWidth * .218f, high * .34f) }; val small = with(density) { minOf(12.sp.toDp() * (high / 52.dp).coerceAtLeast(1f), high * .25f) }
            Column(Modifier.fillMaxWidth().fillMaxHeight().padding(vertical = 5.dp).clip(CircleShape).background(if (on) CREAM else Color.Transparent), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Word(r.name, large, FontWeight.Black, if (on) INK else CREAM)
                if (any) Word(if (most > 0) "${most}점" else "-", small, FontWeight.SemiBold, if (on) INK.copy(alpha = .8f) else CREAM.copy(alpha = .8f))
            }
        }
    }
}

/** The strokes of the rhythm chosen, a round of them, with a gap between the beats: each lights up in its time. (Nothing of it sounds; what they are is read out with the rhythm itself.) */
@Composable
private fun Beats(j: Jangdan, whirl: Whirl, modifier: Modifier) {
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    Canvas(modifier.clearAndSetSemantics { }) {
        val gap = .55f; val step = minOf(size.width / (j.cells + gap * (j.beats - 1) + .2f), size.height * 1.5f); val r = minOf(step * .44f, size.height * .43f); val all = step * (j.cells + gap * (j.beats - 1))
        val letters = (1..3).map { measurer.measure(said(it), TextStyle(fontSize = with(density) { (r * 1.02f).toSp() }, fontWeight = FontWeight.Black)) }
        for ((c, letter) in j.plain.withIndex()) {
            val at = Offset((size.width - all) / 2 + step * (c + .5f + gap * (c / j.split)), size.height / 2); val s = stroke(letter); val since = whirl.time - c * j.cell; val lit = if (since in 0f..260f) 1f - since / 260f else 0f
            if (s == 0) drawCircle(CREAM.copy(alpha = .3f), r * .2f, at) else disc(s, at, r * (1f + .16f * lit), letters[s - 1], lit)
        }
    }
}
/** A stroke's disc, as it comes down in the game. */
private fun DrawScope.disc(s: Int, at: Offset, r: Float, letter: TextLayoutResult, lit: Float = 0f) {
    if (lit > 0f) drawCircle(CREAM.copy(alpha = .45f * lit), r * 1.3f, at)
    drawCircle(if (s == DEONG) GOLD else if (s == KUNG) RED else BLUE, r, at); drawCircle(CREAM, r * .94f, at, style = Stroke(r * .12f))
    drawText(letter, if (s == DEONG) INK else CREAM, Offset(at.x - letter.size.width / 2f, at.y - letter.size.height / 2f), drawStyle = Fill)
}

/** The start: the golden bar between the two heads, as the 덩 comes down in the game. `under`, if given, is written small under its words. Touched, it gives a little. */
@Composable
private fun Bar(text: String, under: String?, live: Boolean, go: () -> Unit, modifier: Modifier) {
    val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState(); val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    BoxWithConstraints(
        modifier.graphicsLayer { if (pressed) { scaleX = .97f; scaleY = .97f } }.clip(CircleShape).clickable(touch, null, enabled = live, role = Role.Button, onClick = go).semantics { contentDescription = text; if (under != null) stateDescription = under },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val r = size.height / 2 - 2.dp.toPx(); val y = size.height / 2; val x0 = r + 2.dp.toPx(); val x1 = size.width - x0
            drawLine(Color(0x66000022), Offset(x0, y + 3.dp.toPx()), Offset(x1, y + 3.dp.toPx()), r * 1.62f); drawLine(Color(0xFFC88A1E), Offset(x0, y), Offset(x1, y), r * 1.6f); drawLine(GOLD, Offset(x0, y - r * .05f), Offset(x1, y - r * .05f), r * 1.42f)
            drawLine(Color(0x55FFFFFF), Offset(x0, y - r * .62f), Offset(x1, y - r * .62f), r * .1f)
            for ((s, x) in listOf(KUNG to x0, DEOK to x1)) {
                drawCircle(Color(0x66000022), r, Offset(x, y + 2.dp.toPx())); drawCircle(CREAM, r, Offset(x, y)); drawCircle(if (s == KUNG) RED else BLUE, r * .86f, Offset(x, y))
                val t = measurer.measure(said(s), TextStyle(fontSize = with(density) { (r * .92f).toSp() }, fontWeight = FontWeight.Black)); drawText(t, CREAM, Offset(x - t.size.width / 2f, y - t.size.height / 2f))
            }
        }
        val more = (maxHeight / 62.dp).coerceAtLeast(1f); val large = with(density) { minOf(22.sp.toDp() * more, maxHeight * (if (under == null) .42f else .33f), (maxWidth - maxHeight * 2) * .23f) }; val small = with(density) { minOf(12.sp.toDp() * more, maxHeight * .2f) }
        Column(Modifier.clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) {
            Word(text, large, FontWeight.Black, INK); if (under != null) Word(under, small, FontWeight.Bold, INK.copy(alpha = .85f))
        }
    }
}

/** Words on a sign of the menu, in letters `size` high, taking no more height than the letters themselves. (No larger than the sign, however large the letters of the system are set: the sizes come from the signs.) */
@Composable
private fun Word(text: String, size: Dp, weight: FontWeight, colour: Color) = Box(Modifier.height(size * 1.18f), contentAlignment = Alignment.Center) {
    Text(text, Modifier.wrapContentHeight(unbounded = true), fontSize = with(LocalDensity.current) { size.toSp() }, fontWeight = weight, color = colour, maxLines = 1, softWrap = false)
}

/** Something smaller of the menu: a plain plate with its words. */
@Composable
private fun Plate(text: String, live: Boolean, go: () -> Unit, modifier: Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier.clip(CircleShape).background(PLATE).border(1.5.dp, RIM, CircleShape).clickable(enabled = live, role = Role.Button, onClick = go), contentAlignment = Alignment.Center) {
        Word(text, with(density) { minOf(16.sp.toDp() * (maxHeight / 50.dp).coerceAtLeast(1f), (maxWidth - 18.dp) / (text.length * .96f), maxHeight * .42f) }, FontWeight.Bold, CREAM)
    }
}

/** The game's name as the title has it, `wide` wide. */
@Composable
internal fun Name(wide: Dp) = Canvas(Modifier.size(wide, wide * NAME).clearAndSetSemantics { contentDescription = "장단"; heading() }) { name(Offset.Zero, size.width) }
