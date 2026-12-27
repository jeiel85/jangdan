package com.jeiel85.jangdan.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jeiel85.jangdan.R
import com.jeiel85.jangdan.core.*
import com.jeiel85.jangdan.shop.Ads
import com.jeiel85.jangdan.shop.NoAds

private const val RULES = "장구를 장단에 맞춰 쳐요. 화면 왼쪽을 누르면 쿵(북편), 오른쪽을 누르면 덕(채편), 양쪽을 함께 누르면 덩이에요.\n\n" +
    "위에서 내려오는 동그라미가 장구의 북면에 닿을 때 그쪽을 쳐요. 금빛 막대로 이어진 두 개는 덩이라 양쪽을 함께 쳐요.\n\n" +
    "때를 잘 맞추면 2점(얼쑤), 조금 어긋나면 1점(좋다)이에요. 놓치거나 헛치면 이어 친 수가 끊겨요.\n\n" +
    "처음 한 마디는 박만 세요. 네 마디에 한 번, 그리고 마지막 두 마디는 가락이 조금 바뀌어요.\n\n" +
    "멈췄다가 계속하면 박을 한 마디 세고, 멈춘 곳보다 조금 앞에서 이어져요."
/** How long after a piece is over its panel comes, in seconds. */
private const val END = .9f
/** A breath before the counting begins, in milliseconds. */
private const val LEAD = 350
/**
 * A touch is told a little after it happened. So as time goes by a note is given up this many milliseconds later than a stroke could still be for it
 * (a stroke is judged by its own time, and loses the notes that were past by then itself); and the strokes that come this soon after the one that
 * set a waiting piece off (the other thumb of the same press) only sound.
 */
private const val LATE = 60
private const val TOGETHER = 120

/**
 * A piece as the screens share it: it is kept outside the yard and the title, so that one that is left can be gone on with. It lies ready, or goes (`began`), or was stopped (`held`).
 * Its time is told by the system's clock since boot, as touches are stamped: `at` says what a moment of that clock is on the piece's own time.
 */
class Play(piece: Piece, time: Float = 0f) {
    var piece by mutableStateOf(piece); private set
    var began by mutableStateOf(time > 0f); private set
    var held by mutableStateOf(false); private set
    /** What moves, read only where things are drawn: the piece's time in milliseconds, and a clock in seconds for what shimmers and flashes. */
    var now by mutableFloatStateOf(time)
    var clock by mutableFloatStateOf(10f)
    /** From when it is played, or played again after a stop: in the round before that the beat is counted. */
    var due = piece.jangdan.round; private set
    /** The next beat to be ticked. */
    var beat = 0
    private var origin = 0L
    /** Whether a piece was begun and not brought to its end: such a one can be gone on with. */
    val under get() = began && !piece.over
    fun at(uptime: Long) = (uptime - origin).toInt()
    /** Another piece, lying ready. */
    fun fresh(which: Int) { piece = Piece(which); began = false; held = false; now = 0f; due = piece.jangdan.round; beat = 0 }
    /** It sets out at this moment, or a little (`lead` milliseconds) after it. */
    fun off(uptime: Long, lead: Int = 0) { origin = uptime + lead; now = -lead.toFloat(); began = true; held = false; beat = 0 }
    fun hold() { held = true }
    /** Taken up again after a stop: a round of beats is counted from this moment on, and then it goes on from a little before where it was stopped. */
    fun resume(uptime: Long) { due = piece.back(now.toInt()); val from = due - piece.jangdan.round; origin = uptime - from; now = from.toFloat(); beat = from / piece.jangdan.beat; held = false }
}

/**
 * The yard, where the game is played: the rhythm's name, the score and the row on top, the strokes coming down, and the drum whose two heads are the two halves of the screen.
 * `on` is whether it is played on; if not, it is what is seen while the title goes away or comes back. A piece that lies ready then sets out by itself, with its counted round, and a stopped one is taken up again;
 * but if `waits`, a piece that lies ready sets out only with the first stroke (tools/play.py asks for such a one; and a piece that was lost with the app itself comes back as one).
 * `ads` is told when a piece is over and asked before the next one starts; `feel` gives a little shake in the hand; `leave`, if given, goes back to the title (a piece that is not over is kept in `play`).
 * `awake` is whether it is in front. `open`, `cheered`, `record` and `frozen` are for drawing it as a picture: a panel that is open ("pause", "rules", "pick" or none), a cheer showing, whether the piece beat the best, and time standing still.
 * `tell`, if given, is told what happens as it happens (see MainActivity.tell): "pads lx ly rx ry" (where the two heads are on the screen), "pick 1", "go" (a piece sets out),
 * "strike 1 4625 fine 7" (the head, the piece's time in milliseconds, what it was: fine, near, half or stray, and the note it was for; a stroke while the beat is counted only sounds, and is not told),
 * "lost 9 3" (the last note lost and how many are by now; written before the stroke that found it past its time), "over 61 28 5 3 19" (score, fine, near, lost, longest row), "again",
 * "held", "resumed", "goes 5400" (counted, and played again from this time on), "leave".
 */
@Composable
fun Madang(play: Play, best: Best, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: () -> Unit, chose: (Int) -> Unit = {}, on: Boolean = true, waits: Boolean = false, awake: Boolean = true, ads: Ads = NoAds,
           feel: (Shake) -> Unit = {}, open: String = "", cheered: Int = 0, record: Boolean = false, frozen: Boolean = false, leave: (() -> Unit)? = null, tell: ((String) -> Unit)? = null) {
    val piece = play.piece; val began = play.began
    var beat by remember { mutableIntStateOf(0) }
    val struck = remember { floatArrayOf(-9f, -9f) }
    val cheer = remember(piece) { floatArrayOf(play.now - 120f, cheered.toFloat()) }
    val sentAt = remember { longArrayOf(0L) }
    /** Whether the piece lying here waits for a stroke. (Only the first does: one asked for afterwards sets out by itself.) */
    val lies = remember { booleanArrayOf(waits) }
    /** Whether the counting after a stop still goes on. */
    val counting = remember(piece) { booleanArrayOf(false) }
    /** What the top of the screen says, kept as values of their own so that it is written again only when they change. */
    var score by remember(piece) { mutableIntStateOf(piece.score) }
    var row by remember(piece) { mutableIntStateOf(piece.row) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    var endedAt by remember(piece) { mutableFloatStateOf(-9f) }
    var shown by remember(piece) { mutableStateOf(piece.over) }
    var fresh by remember(piece) { mutableStateOf(record) }
    // (While the very first piece is counted in, it is said which side is which.)
    var hint by remember(piece) { mutableStateOf(best.plays == 0 && !piece.over) }
    val art = art()
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val words = remember(measurer, density) {
        fun made(text: String, sp: Int) = measurer.measure(text, TextStyle(fontSize = sp.sp, fontWeight = FontWeight.Bold))
        Words(listOf("쿵", "덕", "덩").map { made(it, 15) }, made("얼쑤", 30), made("좋다", 26), listOf("하나", "둘", "셋", "넷").map { made(it, 34) })
    }

    // (The piece is not something Compose watches: whatever changes what is shown as words counts `beat` up, and it is read here, after it.)
    val p = beat.let { piece }
    val j = p.jangdan; val over = p.over
    val still = !on || sheet != "" || !awake || frozen || (over && shown)

    /** Stopped: nothing goes on until the player says so. */
    fun hold() { if (on && !piece.over && sheet == "") { if (play.began) play.hold(); sheet = "pause"; tell?.invoke("held") } }
    fun resume() { sheet = ""; tell?.invoke("resumed") }
    // (Held the moment the yard leaves the front, not a frame later: the screen may not be drawn again before it is gone.)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (play.began) hold() }
    LaunchedEffect(awake) { if (!awake && play.began && !frozen) hold() }
    // As soon as nothing is in the way any more (the title, a panel, an ad): off it goes, or on.
    val clear = on && awake && sheet == "" && !frozen
    LaunchedEffect(clear, piece) {
        if (!clear) return@LaunchedEffect
        val since = SystemClock.uptimeMillis()
        if (play.held) { cheer[0] = -9999f; counting[0] = true; play.resume(since) } else if (!play.began && !lies[0]) { play.off(since, LEAD); tell?.invoke("go") }
    }
    fun finish(q: Piece) { endedAt = play.clock; sound.end(); fresh = best.note(q.which, q.score); save(); ads.finished(); tell?.invoke("over ${q.score} ${q.fine} ${q.near} ${q.lost} ${q.longest}"); beat++ }
    fun told(q: Piece) { if (q.score != score) score = q.score; if (q.row != row) { if (row >= 4 && q.row == 0) feel(Shake.Bad); row = q.row } }

    LaunchedEffect(still, piece) {
        if (still) return@LaunchedEffect
        var last = 0L
        while (true) {
            val frame = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((frame - last) / 1e9f).coerceAtMost(.1f); last = frame
            val q = play.piece
            // (The clock goes only while something moves: a piece going, a head just struck, the end coming. A yard that waits is not drawn again.)
            if ((play.began && !play.held) || play.clock - maxOf(struck[0], struck[1]) < .3f) play.clock += passed
            if (q.over) { if (!shown && play.clock - endedAt >= END) shown = true; continue }
            if (!play.began || play.held) continue
            val t = play.at(SystemClock.uptimeMillis()); val r = q.jangdan
            // The beat is ticked through the round to come in on and the rounds, not after.
            while (play.beat * r.beat <= t && play.beat < (r.rounds + 1) * r.beats) { sound.beat(play.beat % r.beats == 0); play.beat++ }
            val did = q.pass(t - LATE); play.now = t.toFloat()
            if (counting[0] && t >= play.due) { counting[0] = false; tell?.invoke("goes ${play.due}") }
            if (hint && t > r.round * 2) hint = false
            if (did and LOST_ONE != 0) tell?.invoke("lost ${q.dropped} ${q.lost}")
            if (did and OVER != 0) finish(q)
            told(q)
        }
    }

    /** A head is struck, at a moment of the system's clock (a touch's own stamp: nearer the finger than the picture it is seen in). */
    val press by rememberUpdatedState { side: Int, uptime: Long ->
        val q = play.piece
        // (Nothing is struck while a panel is open or after the end, however the touch got here.)
        if (on && sheet == "" && !q.over) {
            sound.drum(side); struck[side - 1] = play.clock
            if (!play.began) { play.off(uptime); sentAt[0] = uptime; tell?.invoke("go") }
            else if (uptime - sentAt[0] >= TOGETHER) {
                val t = play.at(uptime)
                // (While the beat is counted a stroke only sounds.)
                if (t >= play.due - NEAR) {
                    val did = q.strike(side, t); val what = did and (FINE_ONE or NEAR_ONE)
                    if (what != 0) { cheer[0] = t.toFloat(); cheer[1] = what.toFloat() }
                    if (what == FINE_ONE) feel(Shake.Tick)
                    // (What the stroke found past its time first, then the stroke: in the order they happened.)
                    if (did and LOST_ONE != 0) tell?.invoke("lost ${q.dropped} ${q.lost}")
                    tell?.invoke("strike $side $t ${if (did and FINE_ONE != 0) "fine" else if (did and NEAR_ONE != 0) "near" else if (did and HALF != 0) "half" else "stray"} ${q.last}")
                    if (did and OVER != 0) finish(q)
                    told(q)
                }
            }
        }
    }
    fun anew(which: Int, word: String) { sheet = ""; lies[0] = false; play.fresh(which); tell?.invoke(word) }

    // (Back stops the piece rather than leaving it: a swipe in from the edge of the screen may have been a thumb meant for the drum. From the end panel it goes to the title.)
    BackHandler(on && (sheet != "" || leave != null)) {
        when { sheet == "rules" -> sheet = "pause"; sheet == "pick" -> sheet = ""; sheet == "pause" -> resume(); over && shown -> { tell?.invoke("leave"); leave?.invoke() }; else -> hold() }
    }

    Box(Modifier.fillMaxSize()) {
        val top = with(density) { WindowInsets.safeDrawing.getTop(this) + 76.dp.toPx() }; val foot = with(density) { WindowInsets.safeDrawing.getBottom(this).toFloat() }
        Canvas(
            Modifier.fillMaxSize()
                // (The lowest part of the screen, where the thumbs are, is kept from the system's edge gestures, as far as the system allows.)
                .systemGestureExclusion { c -> with(density) { Rect(0f, c.size.height - foot - 200.dp.toPx(), c.size.width.toFloat(), c.size.height - foot) } }
                .then(if (tell == null) Modifier else Modifier.onGloballyPositioned { c -> c.boundsInWindow().let { b -> Lay(b.size, top, b.height - foot).let { tell("pads ${(b.left + it.x(KUNG)).toInt()} ${(b.top + it.due).toInt()} ${(b.left + it.x(DEOK)).toInt()} ${(b.top + it.due).toInt()}") } } })
                .then(if (!on) Modifier else Modifier.semantics {
                    contentDescription = "장구. 왼쪽은 쿵, 오른쪽은 덕"
                    customActions = listOf(KUNG to "쿵 치기", DEOK to "덕 치기", DEONG to "덩 치기").map { (what, says) -> CustomAccessibilityAction(says) { val t = SystemClock.uptimeMillis(); if (what and KUNG != 0) press(KUNG, t); if (what and DEOK != 0) press(DEOK, t); true } }
                })
                .pointerInput(Unit) {
                    // (Every finger that comes down is a stroke of its own: two thumbs at once are both heads.)
                    awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); for (c in e.changes) if (c.changedToDown()) { press(if (c.position.x < size.width / 2f) KUNG else DEOK, c.uptimeMillis); c.consume() } } }
                },
        ) { yard(art, words, play.piece, play.now, play.began, Look(struck, cheer[0], cheer[1].toInt(), play.clock), top, size.height - foot, play.due) }

        BoxWithConstraints(Modifier.fillMaxSize().then(if (on) Modifier else Modifier.clearAndSetSemantics { }).safeDrawingPadding()) {
            val narrow = maxWidth < 360.dp * density.fontScale; val wide = maxWidth > maxHeight
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp)) {
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(j.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = CREAM, maxLines = 1, softWrap = false)
                    Text("${score}점", Modifier.padding(start = 12.dp).semantics { contentDescription = "점수 $score" }, fontSize = 21.sp, fontWeight = FontWeight.Black, color = CREAM, maxLines = 1, softWrap = false)
                    if (row >= 4) Text("×$row", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).background(GOLD).padding(horizontal = 7.dp, vertical = 2.dp).semantics { contentDescription = "이어 친 수 $row" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = INK, maxLines = 1, softWrap = false)
                    Text(if (!narrow && best.most[p.which] > 0) "최고 ${best.most[p.which]}" else "", Modifier.weight(1f).padding(start = 12.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CREAM.copy(alpha = .8f), maxLines = 1, softWrap = false)
                    Round(Icons.Outlined.Pause, "잠깐 멈춤") { hold() }
                }
                // How much of the piece is played. (Drawn from the piece's time with every picture.)
                Canvas(Modifier.fillMaxWidth().padding(end = 8.dp).height(6.dp).clearAndSetSemantics { }) { played(play.now / play.piece.jangdan.length) }
            }
            if (!over && sheet == "" && (!began || hint)) {
                // (Between the two ways the strokes come down, under where the beat is counted.)
                val lay = with(density) { Lay(Size(maxWidth.toPx(), maxHeight.toPx()), 76.dp.toPx(), maxHeight.toPx()) }; val down = with(density) { (lay.from + (lay.due - lay.from) * .32f).toDp() }; val room = with(density) { (lay.x(DEOK) - lay.x(KUNG) - lay.r * 2.6f).toDp() }
                Text(
                    "왼쪽은 쿵\n오른쪽은 덕\n함께 치면 덩" + if (began) "" else "\n북을 치면 시작해요",
                    (if (wide) Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 84.dp) else Modifier.align(Alignment.TopCenter).offset(y = down).widthIn(max = room)).clip(RoundedCornerShape(14.dp)).background(PANEL.copy(alpha = .95f)).padding(horizontal = 16.dp, vertical = 9.dp),
                    fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = INK, textAlign = TextAlign.Center,
                )
            }
        }

        if (on && over && shown && sheet == "") Panel(j.name, null) {
            Text("${p.score} / ${p.most}점", fontSize = 26.sp, fontWeight = FontWeight.Black, color = INK)
            Text("얼쑤 ${p.fine} · 좋다 ${p.near} · 놓침 ${p.lost}", Modifier.padding(top = 8.dp), fontSize = 15.sp, color = INK)
            Text("가장 길게 이어 친 수 ${p.longest}", Modifier.padding(top = 4.dp), fontSize = 15.sp, color = INK)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("최고 ${best.most[p.which]}점", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
                if (fresh) Text("새 기록", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(RED).padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            // (Between two pieces is where a full-screen ad may come, now and then.)
            Button({ ads.between { anew(p.which, "again") } }, Modifier.padding(top = 16.dp).heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("다시 치기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton({ sheet = "pick" }, Modifier.padding(top = 8.dp).heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("장단 고르기", fontSize = 16.sp, color = INK) }
            if (leave != null) TextButton({ ads.between { tell?.invoke("leave"); leave() } }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
        }
        if (on && sheet == "pick") Panel("장단 고르기", { sheet = "" }) {
            for ((i, r) in JANGDAN.withIndex()) {
                val called = words(r.plain, r.split); val most = if (best.most[i] > 0) "최고 ${best.most[i]} / ${chartSize(i) * 2}" else "기록 없음"
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(if (i == p.which) GOLD.copy(alpha = .35f) else INK.copy(alpha = .06f))
                        .clickable(role = Role.Button) { ads.between { chose(i); anew(i, "pick $i") } }.semantics(mergeDescendants = true) { contentDescription = "${r.name}. $called. $most" }.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, Modifier.weight(1f).clearAndSetSemantics { }, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
                        Text(most, Modifier.clearAndSetSemantics { }, fontSize = 13.sp, color = INK.copy(alpha = .75f))
                    }
                    Text(called, Modifier.padding(top = 2.dp).clearAndSetSemantics { }, fontSize = 14.sp, color = INK.copy(alpha = .85f))
                }
            }
            TextButton({ sheet = "" }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
        // (A touch beside this one does nothing: a thumb still drumming would send the piece on.)
        if (on && sheet == "pause") Panel("잠깐 멈춤", null) {
            Button({ resume() }, Modifier.heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("계속하기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            OutlinedButton({ sheet = "rules" }, Modifier.padding(top = 8.dp).heightIn(min = 52.dp).widthIn(min = 200.dp)) { Text("놀이 방법", fontSize = 16.sp, color = INK) }
            Row(
                Modifier.padding(top = 4.dp).width(200.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).toggleable(soundOn, role = Role.Switch) { setSound() }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) { Text("소리", fontSize = 16.sp, color = INK); Switch(soundOn, null) }
            if (leave != null) TextButton({ sheet = ""; tell?.invoke("leave"); leave() }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, color = INK) }
        }
        if (on && sheet == "rules") Panel("놀이 방법", { sheet = "pause" }) {
            Text(RULES, fontSize = 15.sp, lineHeight = 22.sp, color = INK)
            TextButton({ sheet = "pause" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
    }
}

/** How many notes a rhythm's piece has (the same every time). */
private val SIZES by lazy { JANGDAN.map { chart(it).size } }
internal fun chartSize(which: Int) = SIZES[which]

/** The game's pictures. */
@Composable
internal fun art() = Art(ImageBitmap.imageResource(R.drawable.janggu), ImageBitmap.imageResource(R.drawable.tiger_up), ImageBitmap.imageResource(R.drawable.tiger_down), ImageBitmap.imageResource(R.drawable.lantern), ImageBitmap.imageResource(R.drawable.title))

@Composable
private fun Round(icon: ImageVector, says: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(48.dp)) { Icon(icon, says, tint = CREAM) }

/** A panel over the yard. A touch beside it closes it, if it can be closed. */
@Composable
private fun Panel(title: String, close: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x990B0D22)).pointerInput(close) { detectTapGestures { close?.invoke() } }.safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 330.dp).clip(RoundedCornerShape(24.dp)).background(PANEL).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.padding(bottom = 12.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = INK, textAlign = TextAlign.Center)
        content()
    }
}
