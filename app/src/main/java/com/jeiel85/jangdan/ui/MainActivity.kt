package com.jeiel85.jangdan.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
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
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jeiel85.jangdan.R
import com.jeiel85.jangdan.core.*

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var best: Best
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    /** Whether the yard is in front and has the window's focus: the piece stands still while it is not. (The notification shade takes the focus without a pause.) */
    private var awake by mutableStateOf(false)
    private var resumed = false
    private var focused = false
    /**
     * In a build that can be debugged, what happens in the yard is also written to the log (tag "jangdan"), for tools/play.py: while a piece goes
     * the screen changes all the time and a screen-reader dump cannot be taken, so the script reads this instead.
     */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("jangdan", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        best = Best(kept.getString("best", "").orEmpty())
        // (The yard is a night: the marks of the system's bars are light, whatever the phone's own theme is.)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        setContent {
            var on by remember { mutableStateOf(kept.getBoolean("sound", true)) }
            sound.on = on
            MaterialTheme(lightColorScheme(primary = RED, onPrimary = CREAM, surface = PANEL, onSurface = INK)) {
                Madang(best, sound, on, setSound = { on = !on; kept.edit { putBoolean("sound", on) } }, save = { kept.edit { putString("best", best.log) } }, chose = { kept.edit { putInt("which", it) } },
                    first = kept.getInt("which", 0).coerceIn(JANGDAN.indices), awake = awake, tell = tell)
            }
        }
    }
    override fun onResume() { super.onResume(); resumed = true; awake = focused }
    override fun onPause() { resumed = false; awake = false; super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private const val RULES = "장구를 장단에 맞춰 쳐요. 화면 왼쪽을 누르면 쿵(북편), 오른쪽을 누르면 덕(채편), 양쪽을 함께 누르면 덩이에요.\n\n" +
    "위에서 내려오는 동그라미가 장구의 북면에 닿을 때 그쪽을 쳐요. 금빛 막대로 이어진 두 개는 덩이라 양쪽을 함께 쳐요.\n\n" +
    "때를 잘 맞추면 2점(얼쑤), 조금 어긋나면 1점(좋다)이에요. 놓치거나 헛치면 이어 친 수가 끊겨요.\n\n" +
    "처음 한 마디는 박만 세요. 네 마디에 한 번, 그리고 마지막 두 마디는 가락이 조금 바뀌어요.\n\n" +
    "화면에서 나갔다 오거나 이 창을 닫은 뒤에는 멈춰 있다가, 북을 치면 이어서 가요."
/** How long after a piece is over its panel comes, in seconds. */
private const val END = .9f
/**
 * A touch is told a little after it happened. So as time goes by a note is given up this many milliseconds later than a stroke could still be for it
 * (a stroke is judged by its own time, and loses the notes that were past by then itself); and the strokes that come this soon after the one that
 * set the piece off or sent it on (the other thumb of the same press) only sound.
 */
private const val LATE = 60
private const val TOGETHER = 120

/**
 * The whole yard: the rhythm's name, the score and the row on top, the strokes coming down, and the drum whose two heads are the two halves of the screen.
 * `awake` is whether it is in front. `first` is the rhythm to begin with. `open`, `at`, `time`, `cheered`, `record` and `frozen` are for drawing it as a picture:
 * a panel that is open ("pick", "rules" or none), a piece already under way or over and its time, a cheer showing, whether it beat the best, and time standing still.
 * `tell`, if given, is told what happens as it happens (see MainActivity.tell): "pads lx ly rx ry" (where the two heads are on the screen), "pick 1", "go",
 * "strike 1 4625 fine 7" (the head, the piece's time in milliseconds, what it was: fine, near, half or stray, and the note it was for),
 * "lost 9 3" (the last note lost and how many are by now; written before the stroke that found it past its time), "over 61 28 5 3 19" (score, fine, near, lost, longest row), "again", "held" and "goes".
 */
@Composable
fun Madang(best: Best, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, save: () -> Unit, chose: (Int) -> Unit = {}, first: Int = 0, awake: Boolean = true,
           open: String = "", at: Piece? = null, time: Float = 0f, cheered: Int = 0, record: Boolean = false, frozen: Boolean = false, tell: ((String) -> Unit)? = null) {
    var piece by remember { mutableStateOf(at ?: Piece(first)) }
    var beat by remember { mutableIntStateOf(0) }
    // What moves, read only where things are drawn: the piece's time in milliseconds, and a clock in seconds for what shimmers and flashes.
    var now by remember { mutableFloatStateOf(time) }
    var clock by remember { mutableFloatStateOf(10f) }
    val struck = remember { floatArrayOf(-9f, -9f) }
    val cheer = remember { floatArrayOf(time - 120f, cheered.toFloat()) }
    /** The moment (of the system's clock since boot, as touches are stamped) at which the piece's time was none, and the next beat to be ticked. */
    val origin = remember { longArrayOf(0L) }
    val sentAt = remember { longArrayOf(0L) }
    val nextBeat = remember { intArrayOf(0) }
    var began by remember { mutableStateOf(time > 0f) }
    /** Whether the piece is waiting to be sent on: after the yard was out of sight and after a panel was open. It goes on with the next stroke. */
    var held by remember { mutableStateOf(false) }
    /** What the top of the screen says, kept as values of their own so that it is written again only when they change. */
    var score by remember { mutableIntStateOf(piece.score) }
    var row by remember { mutableIntStateOf(piece.row) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    var endedAt by remember { mutableFloatStateOf(-9f) }
    var shown by remember { mutableStateOf(piece.over) }
    var fresh by remember { mutableStateOf(record) }
    val art = Art(ImageBitmap.imageResource(R.drawable.janggu), ImageBitmap.imageResource(R.drawable.tiger_up), ImageBitmap.imageResource(R.drawable.tiger_down), ImageBitmap.imageResource(R.drawable.lantern))
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val words = remember(measurer, density) {
        fun made(text: String, sp: Int) = measurer.measure(text, TextStyle(fontSize = sp.sp, fontWeight = FontWeight.Bold))
        Words(listOf("쿵", "덕", "덩").map { made(it, 15) }, made("얼쑤!", 30), made("좋다", 26), listOf("하나", "둘", "셋", "넷").map { made(it, 34) })
    }

    // (The piece is not something Compose watches: whatever changes what is shown as words counts `beat` up, and it is read here, after it.)
    val p = beat.let { piece }
    val j = p.jangdan; val over = p.over
    val still = sheet != "" || !awake || frozen || (over && shown)

    fun hold() { if (began && !piece.over && !held) { held = true; tell?.invoke("held") } }
    // (Held the moment the yard leaves the front, not a frame later: the screen may not be drawn again before it is gone.)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { hold() }
    fun finish(q: Piece) { endedAt = clock; sound.end(); fresh = best.note(q.which, q.score); save(); tell?.invoke("over ${q.score} ${q.fine} ${q.near} ${q.lost} ${q.longest}"); beat++ }
    fun told(q: Piece) { if (q.score != score) score = q.score; if (q.row != row) row = q.row }

    LaunchedEffect(still, piece) {
        if (still) { hold(); return@LaunchedEffect }
        var last = 0L
        while (true) {
            val frame = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((frame - last) / 1e9f).coerceAtMost(.1f); last = frame
            val q = piece
            // (The clock goes only while something moves: a piece going, a head just struck, the end coming. A yard that waits is not drawn again.)
            if ((began && !held) || clock - maxOf(struck[0], struck[1]) < .3f) clock += passed
            if (q.over) { if (!shown && clock - endedAt >= END) shown = true; continue }
            if (!began || held) continue
            val t = (SystemClock.uptimeMillis() - origin[0]).toInt(); val r = q.jangdan
            // The beat is ticked through the round to come in on and the rounds, not after.
            while (nextBeat[0] * r.beat <= t && nextBeat[0] < (r.rounds + 1) * r.beats) { sound.beat(nextBeat[0] % r.beats == 0); nextBeat[0]++ }
            val did = q.pass(t - LATE); now = t.toFloat()
            if (did and LOST_ONE != 0) tell?.invoke("lost ${q.dropped} ${q.lost}")
            if (did and OVER != 0) finish(q)
            told(q)
        }
    }

    /** A head is struck, at a moment of the system's clock (a touch's own stamp: nearer the finger than the picture it is seen in). */
    val press by rememberUpdatedState { side: Int, uptime: Long ->
        val q = piece
        // (Nothing is struck while a panel is open or after the end, however the touch got here.)
        if (sheet == "" && !q.over) {
            sound.drum(side); struck[side - 1] = clock
            if (!began) { origin[0] = uptime; sentAt[0] = uptime; nextBeat[0] = 0; began = true; tell?.invoke("go"); beat++ }
            else if (held) { origin[0] = uptime - now.toLong(); sentAt[0] = uptime; held = false; tell?.invoke("goes") }
            else if (uptime - sentAt[0] >= TOGETHER) {
                val t = (uptime - origin[0]).toInt(); val did = q.strike(side, t); val what = did and (FINE_ONE or NEAR_ONE)
                if (what != 0) { cheer[0] = t.toFloat(); cheer[1] = what.toFloat() }
                // (What the stroke found past its time first, then the stroke: in the order they happened.)
                if (did and LOST_ONE != 0) tell?.invoke("lost ${q.dropped} ${q.lost}")
                tell?.invoke("strike $side $t ${if (did and FINE_ONE != 0) "fine" else if (did and NEAR_ONE != 0) "near" else if (did and HALF != 0) "half" else "stray"} ${q.last}")
                if (did and OVER != 0) finish(q)
                told(q)
            }
        }
    }
    fun anew(which: Int, word: String) {
        piece = Piece(which); began = false; held = false; now = 0f; shown = false; fresh = false; score = 0; row = 0; cheer[0] = -9999f; cheer[1] = 0f; nextBeat[0] = 0; sheet = ""
        tell?.invoke(word); beat++
    }

    BackHandler(sheet != "") { sheet = "" }
    // While a piece goes, going back (a swipe in from the edge of the screen, with a thumb meant for the drum) holds it; once more, held, leaves.
    BackHandler(sheet == "" && began && !over && !held) { hold() }

    Box(Modifier.fillMaxSize()) {
        val top = with(density) { WindowInsets.safeDrawing.getTop(this) + 76.dp.toPx() }; val foot = with(density) { WindowInsets.safeDrawing.getBottom(this).toFloat() }
        Canvas(
            Modifier.fillMaxSize()
                // (The lowest part of the screen, where the thumbs are, is kept from the system's edge gestures, as far as the system allows.)
                .systemGestureExclusion { c -> with(density) { Rect(0f, c.size.height - foot - 200.dp.toPx(), c.size.width.toFloat(), c.size.height - foot) } }
                .then(if (tell == null) Modifier else Modifier.onGloballyPositioned { c -> c.boundsInWindow().let { b -> Lay(b.size, top, b.height - foot).let { tell("pads ${(b.left + it.x(KUNG)).toInt()} ${(b.top + it.due).toInt()} ${(b.left + it.x(DEOK)).toInt()} ${(b.top + it.due).toInt()}") } } })
                .semantics {
                    contentDescription = "장구. 왼쪽은 쿵, 오른쪽은 덕"
                    customActions = listOf(KUNG to "쿵 치기", DEOK to "덕 치기", DEONG to "덩 치기").map { (what, says) -> CustomAccessibilityAction(says) { val t = SystemClock.uptimeMillis(); if (what and KUNG != 0) press(KUNG, t); if (what and DEOK != 0) press(DEOK, t); true } }
                }
                .pointerInput(Unit) {
                    // (Every finger that comes down is a stroke of its own: two thumbs at once are both heads.)
                    awaitPointerEventScope { while (true) { val e = awaitPointerEvent(); for (c in e.changes) if (c.changedToDown()) { press(if (c.position.x < size.width / 2f) KUNG else DEOK, c.uptimeMillis); c.consume() } } }
                },
        ) { yard(art, words, piece, now, began, Look(struck, cheer[0], cheer[1].toInt(), clock), top, size.height - foot) }

        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val narrow = maxWidth < 380.dp
            Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
                Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${j.name} ▾", Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x33FFFFFF)).clickable(role = Role.Button) { sheet = "pick" }.semantics { contentDescription = "장단 고르기. 지금 ${j.name}" }.padding(horizontal = 12.dp, vertical = 9.dp),
                        fontSize = 16.sp, fontWeight = FontWeight.Bold, color = CREAM, maxLines = 1, softWrap = false)
                    Text("${score}점", Modifier.padding(start = 10.dp).semantics { contentDescription = "점수 $score" }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = CREAM, maxLines = 1, softWrap = false)
                    if (row >= 4) Text("×$row", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).background(GOLD).padding(horizontal = 7.dp, vertical = 2.dp).semantics { contentDescription = "이어 친 수 $row" }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = INK, maxLines = 1, softWrap = false)
                    Text(if (!narrow && best.most[p.which] > 0) "최고 ${best.most[p.which]}" else "", Modifier.weight(1f).padding(start = 10.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CREAM.copy(alpha = .75f), maxLines = 1, softWrap = false)
                    Round(Icons.AutoMirrored.Outlined.HelpOutline, "놀이 방법") { sheet = "rules" }
                    Round(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", setSound)
                }
                // How much of the piece is played. (Drawn from the piece's time with every picture.)
                Canvas(Modifier.fillMaxWidth().height(6.dp).clearAndSetSemantics { }) { played(now / piece.jangdan.length) }
            }
            if (!over && sheet == "" && (!began || (held && !frozen))) Text(
                if (began) "북을 치면 이어서 가요" else "${j.name}: ${words(j.plain, j.split)}\n왼쪽은 쿵, 오른쪽은 덕, 함께 치면 덩.\n북을 치면 시작해요",
                Modifier.align(Alignment.TopCenter).padding(top = 150.dp, start = 16.dp, end = 16.dp).clip(RoundedCornerShape(14.dp)).background(PANEL.copy(alpha = .95f)).padding(horizontal = 16.dp, vertical = 10.dp),
                fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = INK, textAlign = TextAlign.Center,
            )
        }

        if (over && shown && sheet == "") Panel(j.name, null) {
            Text("${p.score} / ${p.most}점", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = INK)
            Text("얼쑤 ${p.fine} · 좋다 ${p.near} · 놓침 ${p.lost}", Modifier.padding(top = 8.dp), fontSize = 15.sp, color = INK)
            Text("가장 길게 이어 친 수 ${p.longest}", Modifier.padding(top = 4.dp), fontSize = 15.sp, color = INK)
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("최고 ${best.most[p.which]}점", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
                if (fresh) Text("새 기록", Modifier.padding(start = 8.dp).clip(RoundedCornerShape(8.dp)).background(RED).padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Button({ anew(p.which, "again") }, Modifier.padding(top = 16.dp).heightIn(min = 52.dp).widthIn(min = 180.dp)) { Text("다시 치기", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            TextButton({ sheet = "pick" }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("장단 고르기", fontSize = 15.sp, color = INK) }
        }
        if (sheet == "pick") Panel("장단 고르기", { sheet = "" }) {
            for ((i, r) in JANGDAN.withIndex()) {
                val called = words(r.plain, r.split); val record = if (best.most[i] > 0) "최고 ${best.most[i]} / ${chartSize(i) * 2}" else "기록 없음"
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(if (i == p.which) GOLD.copy(alpha = .35f) else INK.copy(alpha = .06f))
                        .clickable(role = Role.Button) { chose(i); anew(i, "pick $i") }.semantics(mergeDescendants = true) { contentDescription = "${r.name}. $called. $record" }.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, Modifier.weight(1f).clearAndSetSemantics { }, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
                        Text(record, Modifier.clearAndSetSemantics { }, fontSize = 13.sp, color = INK.copy(alpha = .75f))
                    }
                    Text(called, Modifier.padding(top = 2.dp).clearAndSetSemantics { }, fontSize = 14.sp, color = INK.copy(alpha = .85f))
                }
            }
            TextButton({ sheet = "" }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
        if (sheet == "rules") Panel("놀이 방법", { sheet = "" }) {
            Text(RULES, fontSize = 15.sp, lineHeight = 22.sp, color = INK)
            TextButton({ sheet = "" }, Modifier.padding(top = 6.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, color = INK) }
        }
    }
}

/** How many notes a rhythm's piece has (the same every time). */
private val SIZES by lazy { JANGDAN.map { chart(it).size } }
private fun chartSize(which: Int) = SIZES[which]

@Composable
private fun Round(icon: ImageVector, says: String, onClick: () -> Unit) = IconButton(onClick, Modifier.size(48.dp)) { Icon(icon, says, tint = CREAM) }

/** A panel over the yard. A touch beside it closes it, if it can be closed; one that cannot be closed leaves what shows beside it to be touched. */
@Composable
private fun Panel(title: String, close: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(Color(0x990B0D22)).then(if (close != null) Modifier.pointerInput(close) { detectTapGestures { close() } } else Modifier).safeDrawingPadding().padding(24.dp), contentAlignment = Alignment.Center,
) {
    Column(
        Modifier.widthIn(max = 330.dp).clip(RoundedCornerShape(24.dp)).background(PANEL).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = title }.verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.padding(bottom = 12.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = INK, textAlign = TextAlign.Center)
        content()
    }
}
