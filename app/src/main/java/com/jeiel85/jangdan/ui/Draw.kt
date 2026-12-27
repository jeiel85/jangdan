package com.jeiel85.jangdan.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jeiel85.jangdan.core.*
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

val CREAM = Color(0xFFFFF4DC)
val INK = Color(0xFF2B1D14)
val PANEL = Color(0xFFFFF8EA)
val RED = Color(0xFFE5533D)
val BLUE = Color(0xFF3F7FE0)
val GOLD = Color(0xFFF2B63C)
val LOSTGREY = Color(0xFF8A88A0)

class Art(val janggu: ImageBitmap, val up: ImageBitmap, val down: ImageBitmap, val lantern: ImageBitmap, val yard: ImageBitmap)
/** Words written on the picture, measured beforehand: the three strokes (by their number), the two cheers, and the counting in. */
class Words(val strokes: List<TextLayoutResult>, val fine: TextLayoutResult, val near: TextLayoutResult, val count: List<TextLayoutResult>)

/** A number between 0 and 1 that is always the same for the same two numbers. */
private fun chance(a: Int, b: Int): Float { var h = a * 374761393 + b * 668265263; h = (h xor (h ushr 13)) * 1274126177; return ((h xor (h ushr 16)) and 0xFFFF) / 65536f }

/**
 * How the yard lies in a space, from `top` (under what is written at the top) to `bottom`: the drum at the bottom, its two heads under the two ways the strokes come down,
 * the lanterns at the top. On a wide screen it keeps to the middle, so that the drum is not larger than the height allows.
 */
class Lay(val size: Size, val top: Float, val bottom: Float) {
    val wide = min(size.width, (bottom - top) * .66f)
    val mid = size.width / 2
    val drumWide = wide * .76f
    val drumHigh = drumWide * .7f
    val drumTop = bottom - drumHigh - wide * .035f
    /** Where the strokes are due: the middle of the heads. */
    val due = drumTop + drumHigh * .5f
    /** Where they come into sight. */
    val from = top + wide * .2f
    val r = wide * .068f
    fun x(side: Int) = if (side == KUNG) mid - drumWide * .455f else mid + drumWide * .455f
    /** How far down a stroke is whose time is so many milliseconds away (less than none: past the heads). */
    fun y(away: Float) = due - away / FALL * (due - from)
}

/** What moves besides the piece itself: when each head was last struck, when a note was last played and how finely (on the piece's own time), and the time a picture's shimmer goes by. */
class Look(val struck: FloatArray, val cheerAt: Float, val cheer: Int, val time: Float)

/**
 * The night yard: moon and lanterns, the strokes coming down, the tiger, and the drum. `now` is the piece's time in milliseconds; before it has begun (`off`, and its time come) nothing comes down.
 * `due` is the time from which it is played, or played again after a stop: in the round before it the beat is counted, and what was to be struck before that time is not shown any more.
 */
fun DrawScope.yard(art: Art, words: Words, p: Piece, now: Float, off: Boolean, look: Look, top: Float, bottom: Float, due: Int = p.jangdan.round) {
    val began = off && now >= 0f
    val lay = Lay(size, top, bottom); val j = p.jangdan; val u = lay.wide / 100f
    // The same night as on the title: its sky, stars, a moon, and the wall with its lights behind the drum, which stands on the ground before it.
    val matTop = lay.drumTop + lay.drumHigh * .74f; sky(0f, matTop)
    for (n in 0 until 60) drawCircle(CREAM.copy(alpha = .25f + .5f * chance(n, 3) * (.6f + .4f * sin(look.time * (1f + chance(n, 4)) + n))), u * (.25f + chance(n, 5) * .35f), Offset(size.width * chance(n, 1), lay.drumTop * chance(n, 2)))
    drawCircle(Color(0x22FFF2C4), u * 15f, Offset(lay.mid + lay.wide * .3f, lay.from + u * 12f)); drawCircle(Color(0xFFFFF0C2), u * 9f, Offset(lay.mid + lay.wide * .3f, lay.from + u * 12f))
    // (Its picture is laid so that the ground begins at the foot of the wall there. It is dimmed: what is to be seen are the strokes.)
    val dot = u * .14f; val wall = (matTop - 622 * dot).roundToInt(); walls(art.yard, lay.mid.roundToInt(), lay.mid.roundToInt(), wall, dot)
    if (wall + art.yard.height * dot < size.height) drawRect(GROUND, Offset(0f, wall + art.yard.height * dot - 1f), Size(size.width, size.height - wall - art.yard.height * dot + 1f))
    drawRect(Brush.verticalGradient(0f to Color(0x0010104F), .3f to Color(0x9910104F), 1f to Color(0x8010104F), startY = matTop - 260 * dot, endY = matTop + 128 * dot), Offset(0f, matTop - 260 * dot))

    fun put(img: ImageBitmap, mid: Offset, wide: Float) { val high = wide * img.height / img.width; drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset((mid.x - wide / 2).toInt(), (mid.y - high / 2).toInt()), IntSize(wide.toInt(), high.toInt())) }
    fun write(t: TextLayoutResult, mid: Offset, colour: Color, alpha: Float = 1f) = drawText(t, colour, Offset(mid.x - t.size.width / 2f, mid.y - t.size.height / 2f), alpha)

    // The lanterns, one for each beat of a round, on a line across; the beat's own lantern glows, and fades as the beat goes.
    val beatNow = if (began && !p.over) (now / j.beat).toInt() % j.beats else -1; val into = if (began) (now % j.beat) / j.beat else 0f
    val line = Path().apply { moveTo(lay.mid - lay.wide * .52f, top + u * 2f); quadraticTo(lay.mid, top + u * 9f, lay.mid + lay.wide * .52f, top + u * 2f) }
    drawPath(line, Color(0xFF0E1026), style = Stroke(u * .6f))
    for (b in 0 until j.beats) {
        val f = (b + .5f) / j.beats; val x = lay.mid + lay.wide * (f - .5f) * .92f; val y = top + u * 2f + u * 7f * 2f * f * (1f - f) * 2f + u * 8.5f
        if (b == beatNow) drawCircle(Brush.radialGradient(listOf(Color(0x99FFD27A), Color(0x00FFD27A)), Offset(x, y), u * 17f), u * 17f, Offset(x, y), alpha = 1f - into * .8f)
        put(art.lantern, Offset(x, y), u * (if (b == beatNow) 7.6f - into * .8f else 6.8f))
    }

    // The two ways down, and where the strokes are due.
    for (side in listOf(KUNG, DEOK)) {
        val x = lay.x(side); val tint = if (side == KUNG) RED else BLUE
        drawLine(Brush.verticalGradient(listOf(tint.copy(alpha = 0f), tint.copy(alpha = .2f)), lay.from, lay.due), Offset(x, lay.from), Offset(x, lay.due), lay.r * 2.1f)
    }

    // A stroke on its way: whether it is still to be seen, how far off it is, and (let go by) how much of it is left.
    fun shown(i: Int): Boolean { val away = p.notes[i].at - now; return p.notes[i].at >= due && away >= -420f && away <= FALL && p.fate[i] != FINELY && p.fate[i] != NEARLY }
    fun left(i: Int) = if (p.fate[i] == LOST) (1f + (p.notes[i].at - now) / 420f).coerceIn(0f, 1f) * .7f else 1f
    // The bar that joins the two of a 덩 goes down behind the tiger and the drum: nothing lies over its face.
    if (began) for (i in p.notes.indices) if (p.notes[i].stroke == DEONG && shown(i)) lay.y(p.notes[i].at - now).let { y -> drawLine((if (p.fate[i] == LOST) LOSTGREY else GOLD).copy(alpha = left(i) * .8f), Offset(lay.x(KUNG), y), Offset(lay.x(DEOK), y), lay.r * .5f, StrokeCap.Round) }

    // The tiger behind the drum: arms up for a moment after a note is played, and it bobs with the beat while the piece goes.
    val happy = began && look.cheer != 0 && now - look.cheerAt in 0f..260f; val bob = if (began && !p.over) abs(sin(into * 3.1416f)) * u * 1.6f else 0f
    val tiger = if (happy) art.up else art.down; val high = lay.wide * .43f; val tw = high * tiger.width / tiger.height
    drawImage(tiger, IntOffset.Zero, IntSize(tiger.width, tiger.height), IntOffset((lay.mid - tw / 2).toInt(), (lay.drumTop + lay.drumHigh * .2f - high - bob).toInt()), IntSize(tw.toInt(), high.toInt()))

    put(art.janggu, Offset(lay.mid, lay.drumTop + lay.drumHigh / 2), lay.drumWide)
    for (side in listOf(KUNG, DEOK)) {
        val at = Offset(lay.x(side), lay.due); val tint = if (side == KUNG) RED else BLUE
        val since = look.time - look.struck[side - 1]; if (since in 0f..(.16f)) drawCircle(CREAM.copy(alpha = .55f * (1f - since / .16f)), lay.r * (1.2f + since * 4f), at)
        drawCircle(Color(0x66000000), lay.r * 1.12f, at); drawCircle(tint, lay.r * 1.12f, at, style = Stroke(u * 1.1f)); write(words.strokes[side - 1], at, CREAM, .55f)
    }

    // The strokes on their way: a round one for one head, two joined by a bar for both. One that was let go by turns grey and falls past.
    if (began) for ((i, n) in p.notes.withIndex()) {
        if (!shown(i)) continue
        val y = lay.y(n.at - now); val lost = p.fate[i] == LOST; val alpha = left(i)
        for (side in listOf(KUNG, DEOK)) if (n.stroke and side != 0 && p.struck(i) and side == 0) {
            val at = Offset(lay.x(side), y); val colour = if (lost) LOSTGREY else if (n.stroke == DEONG) GOLD else if (side == KUNG) RED else BLUE
            drawCircle(Color(0x55000000), lay.r, at + Offset(0f, u * .8f), alpha = alpha); drawCircle(colour, lay.r, at, alpha = alpha); drawCircle(CREAM, lay.r, at, alpha = alpha * .9f, style = Stroke(u * .7f))
            write(words.strokes[n.stroke - 1], at, if (n.stroke == DEONG && !lost) INK else CREAM, alpha)
        }
    }

    // The cheer for a note just played, and the counting in before the first.
    val since = now - look.cheerAt
    if (began && look.cheer != 0 && since in 0f..520f) write(if (look.cheer == FINE_ONE) words.fine else words.near, Offset(lay.mid, lay.from + (lay.due - lay.from) * .2f - since / 520f * u * 4f), if (look.cheer == FINE_ONE) GOLD else CREAM, 1f - (since / 520f) * (since / 520f))
    if (began && now < due && !p.over) write(words.count[((now - (due - j.round)) / j.beat).toInt().coerceIn(0, j.beats - 1)], Offset(lay.mid, lay.from + (lay.due - lay.from) * .2f), CREAM, 1f - into * .7f)
}

/** How much of the piece is played: a line that fills. */
fun DrawScope.played(part: Float) {
    val y = size.height / 2; val r = size.height / 2
    drawLine(CREAM.copy(alpha = .2f), Offset(r, y), Offset(size.width - r, y), size.height, StrokeCap.Round)
    if (part > 0f) drawLine(GOLD, Offset(r, y), Offset(r + (size.width - 2 * r) * part.coerceIn(0f, 1f), y), size.height, StrokeCap.Round)
}
