package com.jeiel85.jangdan.ui

import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** The colours of the paper ribbon: the side turned to the light, from its middle to where it turns away, and the side in the shade. */
private val WHITE = Color(0xFFFFFFFA)
private val PAPER = Color(0xFFDCD6D4)
private val SHADE = Color(0xFFA6A8D6)
private val DEEP = Color(0xFF7A7CBC)
/** What lies farther off takes on something of the night's colour. */
private val FAR = Color(0xFF2C2A78)
private const val TURN = 2 * PI.toFloat()

/** A band of paper: a row of points along its middle, how near each is (less than none: farther than what the band goes round), how much of its side is turned to us (from 1, its light side, to -1, its dark one), and how wide it is seen. */
class Band(val n: Int) {
    val x = FloatArray(n + 1); val y = FloatArray(n + 1); val z = FloatArray(n + 1); val side = FloatArray(n + 1); val wide = FloatArray(n + 1)
    // (What it is drawn with, kept from frame to frame: see `woven`.)
    internal val points = FloatArray((n + 1) * 12); internal val colours = IntArray((n + 1) * 6); internal val order = ShortArray(n * 24)
    // (Which way is across the band at each point.)
    private val ax = FloatArray(n + 1); private val ay = FloatArray(n + 1)
    /** To be called when the points are set. */
    fun ready() { for (i in 0..n) { val a = max(0, i - 1); val b = min(n, i + 1); val dx = x[b] - x[a]; val dy = y[b] - y[a]; val l = hypot(dx, dy).coerceAtLeast(1e-4f); ax[i] = -dy / l; ay[i] = dx / l } }
    /** A point across the band: `across` is -1 at its one edge and 1 at its other. */
    fun px(i: Int, across: Float) = x[i] + ax[i] * wide[i] / 2 * across
    fun py(i: Int, across: Float) = y[i] + ay[i] * wide[i] / 2 * across
    /** The colour of the paper at a point, on its light side or its dark one. */
    fun colour(i: Int, light: Boolean): Color { val t = abs(side[i]); val c = if (light) lerp(PAPER, WHITE, t) else lerp(SHADE, DEEP, t * .55f); return if (z[i] < 0f) lerp(c, FAR, .26f * min(1f, -z[i] * 2f)) else c }
}

/**
 * The ribbon of the tiger's hat, whirling. It goes up from the tip of the hat and once round a place in the sky, behind it on the upper half of the round and before it on the lower one, and its end flies free.
 * `tip` is where it is tied, `mid` the middle of the round, `a` and `b` how far that reaches to the side and up and down, `turn` how far round it has whirled (in radians), `paper` how wide it is.
 */
fun Band.whirl(tip: Offset, mid: Offset, a: Float, b: Float, turn: Float, paper: Float) {
    for (i in 0..n) {
        val s = i / n.toFloat(); val e = min(1f, s / RISE); val out = sin(e * PI.toFloat() / 2).pow(.85f); val angle = turn - TURN * ROUNDS * s
        // (The middle it turns round goes from the hat to the place in the sky; what whirls also ripples; the free end flies farther out and sinks a little.)
        val ease = e * e * (3 - 2 * e); val cx = tip.x + (mid.x - tip.x) * ease; val cy = tip.y + (mid.y - tip.y) * (1 - (1 - e).pow(1.3f))
        val end = max(0f, (s - .84f) / .16f); val r = out * (1 + .11f * end.pow(1.6f)); val ripple = .09f * sin(TURN * 2.6f * s + turn * 2) * min(1f, s * 4)
        val across = a * r * cos(angle); val up = b * (r + ripple) * sin(angle); val lean = LEAN * ease
        x[i] = cx + across * cos(lean) - up * sin(lean); y[i] = cy + across * sin(lean) + up * cos(lean) + paper * .3f * end * end; z[i] = sin(angle) * out
        side[i] = cos(TURN * FOLDS * s - .9f + .5f * sin(TURN * 1.3f * s + turn))
        wide[i] = paper * (.14f + .86f * abs(side[i]).pow(.8f)) * (1 + .3f * z[i]) * min(1f, .16f + s * 3.2f) * (if (s > .93f) 1 - .55f * ((s - .93f) / .07f).let { it * it } else 1f)
    }
    ready()
}
/** How much of the ribbon goes up to the round; how often the whole of it goes round, and how often it folds over; and how the round leans. */
private const val RISE = .33f
private const val ROUNDS = 1.66f
private const val FOLDS = 2.35f
private const val LEAN = -.16f

/**
 * The ribbon swept across the whole screen, as the way from the title into the yard and back: `part` 0 is before it comes in on the left, 1 when it is out on the right.
 * What is left of its middle line is the yard's, what is right of it the title's.
 */
fun Band.sweep(size: Size, part: Float, paper: Float) {
    val reach = paper * 1.2f + size.width * .3f
    for (i in 0..n) {
        val s = i / n.toFloat(); val u = -.08f + 1.16f * s
        x[i] = -reach + (size.width + 2 * reach) * part + size.width * (.17f * sin(u * PI.toFloat() * 1.25f + part * 2.4f) + .16f * (.5f - u)); y[i] = size.height * u; z[i] = 1f
        side[i] = cos(TURN * 1.15f * s - 1.1f + part * 3f); wide[i] = paper * (.2f + .8f * abs(side[i]).pow(.8f))
    }
    ready()
}

/**
 * Draws a band: all of it, or only what is near (`near`) or far. With `shadow`, only its shadow, on what lies close behind it.
 * It is another shape in every frame. Drawn as a path, each of these would be painted by the processor first and handed over as a picture (which also brought the emulator down after half a minute);
 * as triangles the graphics chip draws it by itself. Before Android 10 a canvas could not do that: there it is still paths.
 */
fun DrawScope.paper(b: Band, near: Boolean? = null, shadow: Boolean = false) = if (Build.VERSION.SDK_INT >= 29) woven(b, near, shadow) else cut(b, near, shadow)

private val SHADOW = Color(0x591B1440)
/** What lies over the paper along its one edge, where it bends away from the light: on its light side, and on its dark one. */
private val BENT = Color(0x2E7672B0)
private val BENT_DARK = Color(0x2E3C3A86)
private val PLAIN = android.graphics.Paint().apply { isAntiAlias = true; color = android.graphics.Color.WHITE }

/** The band as triangles, its colours running from point to point. Across it: a pixel fading in, the paper, the part that bends away, a pixel fading out. */
private fun DrawScope.woven(b: Band, near: Boolean?, shadow: Boolean) {
    for (i in 0..b.n) {
        val soft = 2f / max(b.wide[i], 1f); val light = b.side[i] >= 0f
        val face = if (shadow) SHADOW else b.colour(i, light); val bent = if (shadow) SHADOW else (if (light) BENT else BENT_DARK).compositeOver(face)
        for ((k, across) in ACROSS.withIndex()) {
            val at = if (k == 0) -1f - soft else if (k == 5) 1f + soft else across; val v = i * 6 + k
            b.points[v * 2] = b.px(i, at); b.points[v * 2 + 1] = b.py(i, at)
            b.colours[v] = (if (k < 3) face else bent).let { if (k == 0 || k == 5) it.copy(alpha = 0f) else it }.toArgb()
        }
    }
    var m = 0
    for (i in 0 until b.n) if (near == null || near == b.z[i] >= 0f) for (k in STRIPS) {
        val one = i * 6 + k; val next = one + 6
        b.order[m++] = one.toShort(); b.order[m++] = (one + 1).toShort(); b.order[m++] = next.toShort(); b.order[m++] = next.toShort(); b.order[m++] = (one + 1).toShort(); b.order[m++] = (next + 1).toShort()
    }
    if (m > 0) drawIntoCanvas { it.nativeCanvas.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLES, (b.n + 1) * 12, b.points, 0, null, 0, b.colours, 0, b.order, 0, m, PLAIN) }
}
/** Where the six points across a band are; and from which of them to the next there is something to fill (the third and the fourth are the same place in two colours). */
private val ACROSS = floatArrayOf(-1f, -1f, .3f, .3f, 1f, 1f)
private val STRIPS = intArrayOf(0, 1, 3, 4)

/** The band as paths. */
private fun DrawScope.cut(b: Band, near: Boolean?, shadow: Boolean) {
    var i = 0
    while (i < b.n) {
        // As far as it shows one side, and stays before or behind: a piece of its own, shaded along its length.
        val front = b.z[i] >= 0f; val light = b.side[i] >= 0f; var to = i + 1
        while (to < b.n && (b.z[to] >= 0f) == front && (b.side[to] >= 0f) == light) to++
        if (near == null || near == front) {
            if (shadow) drawPath(strip(b, i, to, -1f, 1f), SHADOW) else {
                val from = Offset(b.x[i], b.y[i]); val end = Offset(b.x[to], b.y[to]); val dx = end.x - from.x; val dy = end.y - from.y; val l = dx * dx + dy * dy
                var last = 0f
                val stops = Array(6) { k -> val at = i + (to - i) * k / 5; val f = if (l < 1f) k / 5f else (((b.x[at] - from.x) * dx + (b.y[at] - from.y) * dy) / l).coerceIn(last, 1f); last = f; f to b.colour(at, light) }
                val brush = if (l < 1f) null else Brush.linearGradient(*stops, start = from, end = end)
                val whole = strip(b, i, to, -1f, 1f); if (brush == null) drawPath(whole, b.colour(i, light)) else drawPath(whole, brush)
                // (Along its one edge it bends away from the light.)
                drawPath(strip(b, i, to, .3f, 1f), if (light) BENT else BENT_DARK)
            }
        }
        i = to
    }
}
/** The part of a band between two of its points and two lines along it. */
private fun strip(b: Band, from: Int, to: Int, one: Float, other: Float) = Path().apply {
    moveTo(b.px(from, one), b.py(from, one)); for (k in from + 1..to) lineTo(b.px(k, one), b.py(k, one)); for (k in to downTo from) lineTo(b.px(k, other), b.py(k, other)); close()
}

// ---------------------------------------------------------------- the name

/** How high the name is for its width. */
const val NAME = 124f / 233
private fun line(vararg p: Float) = Path().apply { moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]) }
/**
 * The game's name in thick round strokes, in a space 233 wide and 124 high. The short stroke of each ㅏ ends in a coloured head, like the drum's stick:
 * the red one is for the left head of the drum and the blue one for the right.
 */
private val LETTERS = listOf(
    line(12f, 15f, 65f, 15f), line(39f, 16f, 32f, 38f, 10f, 57f), line(35f, 33f, 47f, 48f, 67f, 57f), line(82f, 10f, 82f, 63f), line(82f, 35f, 104f, 35f),
    line(179f, 15f, 135f, 15f, 135f, 51f, 181f, 51f), line(196f, 10f, 196f, 65f), line(196f, 35f, 218f, 35f), line(136f, 76f, 136f, 106f, 212f, 106f),
)
private val RING = Offset(49f, 91f)
private val DOTS = listOf(Offset(107f, 35f) to RED, Offset(221.5f, 35f) to BLUE)

/** Writes the name `wide` wide with its upper left corner at a place: warm cream letters that stand out a little from the night, with a dark edge all round so that the white ribbon does not run into them. */
fun DrawScope.name(at: Offset, wide: Float) {
    val u = wide / 233f
    fun all(down: Float, more: Float, colour: Color?) = translate(at.x, at.y + down * u) {
        val s = Stroke((19.5f + more) * u, cap = StrokeCap.Round, join = StrokeJoin.Round); val m = Matrix().apply { scale(u, u) }
        for (l in LETTERS) drawPath(Path().apply { addPath(l); transform(m) }, colour ?: CREAM, style = s)
        drawCircle(colour ?: CREAM, 20.5f * u, RING * u, style = s)
        for ((p, c) in DOTS) drawCircle(colour ?: c, (10.8f + more / 2) * u, p * u)
    }
    all(0f, 10f, EDGE); all(6f, 10f, EDGE); all(5f, 0f, Color(0xFFB9743A)); all(0f, 0f, null)
    // (A little light on the two dots, as on the discs that come down in the game.)
    for ((p, _) in DOTS) drawCircle(CREAM.copy(alpha = .35f), 3.4f * u, at + (p + Offset(-3.6f, -3.8f)) * u)
}
private val EDGE = Color(0xFF0C0D3A)
