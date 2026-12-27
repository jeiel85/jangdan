package com.jeiel85.jangdan.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.jangdan.R
import com.jeiel85.jangdan.core.*
import com.jeiel85.jangdan.shop.Offer
import com.jeiel85.jangdan.shop.Shop
import com.jeiel85.jangdan.shop.Why
import kotlin.math.roundToInt

private const val POLICY = "https://jeiel85.github.io/jangdan/privacy.html"
private val FAINT = Color(0xFF6A5B4E)
private val LINE = Color(0xFFEDE0C8)
/** The red of the discs, dark enough to be read as letters on the cloth. */
private val WINE = Color(0xFFB2341F)
private val GREEN = Color(0xFF2F7D4F)
private val WOOD = Color(0xFF7A4326)

/** A page: the cloth banner of a pungmul troupe, hung from a pole, with teeth of coloured cloth along its sides and its foot. What it holds scrolls. */
@Composable
private fun Page(name: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(
    // (A touch beside the banner takes it down.)
    Modifier.fillMaxSize().background(Color(0x990B0D22)).pointerInput(close) { detectTapGestures { close() } }.safeDrawingPadding().padding(horizontal = 6.dp, vertical = 6.dp), contentAlignment = Alignment.Center,
) {
    Column(Modifier.widthIn(max = 540.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name }) {
        Canvas(Modifier.fillMaxWidth().height(16.dp)) { pole() }
        Column(Modifier.weight(1f, fill = false).padding(horizontal = 6.dp).drawBehind { cloth() }.padding(start = TOOTH, end = TOOTH, bottom = TOOTH)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(start = 16.dp, end = 2.dp)) {
                Text(name, Modifier.align(Alignment.CenterStart).padding(end = 52.dp).semantics { heading() }, fontSize = 21.sp, fontWeight = FontWeight.Black, color = INK)
                IconButton(close, Modifier.align(Alignment.CenterEnd).size(48.dp)) { Icon(Icons.Outlined.Close, "닫기", tint = INK) }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(4.dp)) { for (c in listOf(RED, GOLD, BLUE)) Box(Modifier.weight(1f).fillMaxHeight().background(c)) }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), content = content)
        }
    }
}
/** How far the teeth stand out. */
private val TOOTH = 9.dp
/** The pole the banner hangs from, with a golden knob at each end. */
private fun DrawScope.pole() {
    val y = size.height * .56f; val h = size.height * .56f
    drawRoundRect(WOOD, Offset(h * .4f, y - h / 2), Size(size.width - h * .8f, h), CornerRadius(h / 2)); drawRoundRect(Color(0x40FFFFFF), Offset(h, y - h * .32f), Size(size.width - h * 2, h * .16f), CornerRadius(h * .08f))
    for (x in listOf(h * .72f, size.width - h * .72f)) { drawCircle(Color(0xFFB57A17), h * .72f, Offset(x, y)); drawCircle(GOLD, h * .58f, Offset(x, y - h * .06f)) }
}
/** The cloth with its teeth: red, blue and golden by turns. */
private fun DrawScope.cloth() {
    val t = TOOTH.toPx(); val n = (size.height / (t * 2.1f)).roundToInt().coerceAtLeast(2); val each = (size.height - t) / n; val m = (size.width / (t * 2.1f)).roundToInt().coerceAtLeast(2); val wide = (size.width - 2 * t) / m
    val colours = listOf(RED, BLUE, GOLD)
    fun tooth(a: Offset, b: Offset, tip: Offset, i: Int) = drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(tip.x, tip.y); close() }, colours[i % 3])
    for (i in 0 until n) { val y = i * each; tooth(Offset(t + 1, y), Offset(t + 1, y + each), Offset(0f, y + each / 2), i); tooth(Offset(size.width - t - 1, y), Offset(size.width - t - 1, y + each), Offset(size.width, y + each / 2), i) }
    for (i in 0 until m) { val x = t + i * wide; tooth(Offset(x, size.height - t - 1), Offset(x + wide, size.height - t - 1), Offset(x + wide / 2, size.height), i) }
    drawRect(PANEL, Offset(t, 0f), Size(size.width - 2 * t, size.height - t))
}

/** A part of a page: nothing but its words, one under the other. */
@Composable
private fun Plate(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth(), content = content)
@Composable
private fun Head(text: String) = Row(Modifier.padding(top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(16.dp)) { drawCircle(GOLD); drawCircle(RED, size.width * .34f) }; Text(text, Modifier.padding(start = 7.dp).semantics { heading() }, fontSize = 15.sp, fontWeight = FontWeight.Black, color = WINE)
}

// ---------------------------------------------------------------- how to play

/** How to play: a small yard in which the drum is struck as it should be, with a ring wherever the screen would be touched; and under it what the signs are. */
@Composable
fun How(frozen: Boolean = false, close: () -> Unit) = Page("놀이 방법", close) {
    Spacer(Modifier.height(12.dp)); Shown(frozen)
    Told({ Discs(KUNG, DEOK) }, "왼쪽은 쿵, 오른쪽은 덕", "동그라미가 북면에 닿을 때 화면의 그쪽을 눌러요.")
    Told({ Discs(DEONG, DEONG) }, "금빛 막대는 덩", "양쪽을 함께 눌러요.")
    Told({ Text("2점", fontSize = 23.sp, fontWeight = FontWeight.Black, color = WINE) }, "얼쑤는 2점, 좋다는 1점", "때에 꼭 맞으면 얼쑤, 조금 어긋나면 좋다예요. 놓치거나 헛치면 이어 친 수가 끊겨요.")
    Told({ Image(ImageBitmap.imageResource(R.drawable.lantern), null, Modifier.height(46.dp)) }, "처음 한 마디는 박만 세요", "네 마디에 한 번, 그리고 마지막 두 마디는 가락이 조금 바뀌어요.")
}

@Composable
private fun Told(sign: @Composable RowScope.() -> Unit, name: String, text: String) = Row(Modifier.fillMaxWidth().padding(top = 15.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
    Row(Modifier.width(72.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, content = sign)
    Column(Modifier.padding(start = 12.dp)) { Text(name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK); Text(text, Modifier.padding(top = 2.dp), fontSize = 15.sp, lineHeight = 21.sp, color = FAINT) }
}
/** Two strokes as they come down: a disc for each head, or two joined by a bar. */
@Composable
private fun Discs(left: Int, right: Int) {
    val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    Canvas(Modifier.size(70.dp, 32.dp)) {
        val r = size.height * .45f; val y = size.height / 2; val xs = listOf(r * 1.1f, size.width - r * 1.1f)
        if (left == DEONG) drawLine(GOLD, Offset(xs[0], y), Offset(xs[1], y), r * .5f)
        for ((s, x) in listOf(left, right).zip(xs)) {
            drawCircle(if (s == DEONG) GOLD else if (s == KUNG) RED else BLUE, r, Offset(x, y)); if (s == DEONG) drawCircle(INK.copy(alpha = .5f), r * .95f, Offset(x, y), style = Stroke(r * .08f))
            val t = measurer.measure(said(s), TextStyle(fontSize = with(density) { (r * .95f).toSp() }, fontWeight = FontWeight.Black)); drawText(t, if (s == DEONG) INK else CREAM, Offset(x - t.size.width / 2f, y - t.size.height / 2f))
        }
    }
}

/** The small yard: a piece that plays itself (see Piece.steer), a few rounds of it over and over. Every time a head is struck, a ring shows the touch. */
@Composable
private fun Shown(frozen: Boolean) {
    val art = art(); val measurer = rememberTextMeasurer(); val density = LocalDensity.current
    val words = remember(measurer, density) {
        fun made(text: String, sp: Int) = measurer.measure(text, TextStyle(fontSize = sp.sp, fontWeight = FontWeight.Bold))
        Words(listOf("쿵", "덕", "덩").map { made(it, 12) }, made("얼쑤", 24), made("좋다", 22), listOf("하나", "둘", "셋", "넷").map { made(it, 26) })
    }
    // (It begins shortly before its first stroke is due; for a picture, just after a stroke of both heads.)
    val j = JANGDAN[0]; val from = j.round - 900; val still = j.round + 3 * j.cell + 60
    val play = remember { Play(Piece(0), (if (frozen) still else from).toFloat()).also { if (frozen) it.piece.steer(still) } }
    val struck = remember { floatArrayOf(-9f, -9f).also { if (frozen) it.fill(play.clock - .06f) } }; val cheer = remember { floatArrayOf(if (frozen) still - 60f else -9999f, FINE_ONE.toFloat()) }
    if (!frozen) LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }; val passed = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(.05f); last = now
            play.clock += passed; val t = play.now + passed * 1000
            if (t > j.round * 5) { play.fresh(0); play.off(0L, -from); play.now = from.toFloat(); cheer[0] = -9999f; continue }
            val heads = play.piece.steer(t.toInt()); play.now = t
            for (side in listOf(KUNG, DEOK)) if (heads and side != 0) struck[side - 1] = play.clock
            if (heads != 0) cheer[0] = t
        }
    }
    // (Laid out as if it were much higher, so that only its lower part is seen: the drum, the tiger, and the strokes coming down on them. On a low screen it is a lower strip, so that the words under it are seen too.)
    Canvas(Modifier.fillMaxWidth().aspectRatio(if (LocalConfiguration.current.screenHeightDp < 480) 3f else 1.42f).clip(RoundedCornerShape(12.dp)).semantics { contentDescription = "동그라미가 내려와 북면에 닿을 때마다 그쪽을 치는 모습" }) {
        val top = -size.height * .5f; yard(art, words, play.piece, play.now, true, Look(struck, cheer[0], cheer[1].toInt(), play.clock), top, size.height, 0)
        val lay = Lay(size, top, size.height)
        for (side in listOf(KUNG, DEOK)) { val age = play.clock - struck[side - 1]; if (age in 0f..(.34f)) { val at = Offset(lay.x(side), lay.due); drawCircle(CREAM.copy(alpha = .8f * (1 - age / .34f)), lay.r * .8f, at); drawCircle(CREAM.copy(alpha = 1f - age / .34f), lay.r * (1.3f + 3.2f * age), at, style = Stroke(lay.r * .2f)) } }
    }
}

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, the record, which can be wiped (`wipe`), and taking the ads away for good (`buy` opens Play's sheet).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
fun Settings(taste: Taste, shop: Shop, best: Record, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }
    Plate { Toggle("소리", taste.sound) { taste.sound(it) }; HorizontalDivider(color = LINE); Toggle("진동", taste.feel) { taste.feel(it) } }

    Head("기록")
    Plate {
        if (best.plays > 0) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) { for ((i, r) in JANGDAN.withIndex()) Count(r.name, if (best.most[i] > 0) "${best.most[i]}점" else "-") }
            Text("끝까지 친 판 ${best.plays}번", Modifier.fillMaxWidth().padding(top = 8.dp), fontSize = 14.sp, color = FAINT, textAlign = TextAlign.Center)
        } else Text("아직 기록이 없어요", Modifier.padding(top = 12.dp), fontSize = 15.sp, color = INK)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = best.plays > 0, contentPadding = PaddingValues(vertical = 8.dp)) { Text("기록 지우기", fontSize = 15.sp, color = if (best.plays > 0) WINE else FAINT.copy(alpha = .5f)) }
    }

    Head("광고")
    Plate {
        val offer = shop.offer
        Text("광고 영구 제거", Modifier.padding(top = 10.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 14.sp, lineHeight = 20.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = GREEN); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK)
            }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp)) { Text("${offer.price}에 사기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LINE).padding(horizontal = 12.dp, vertical = 10.dp), fontSize = 14.sp, color = INK,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(vertical = 8.dp)) { Text("구매 복원", fontSize = 15.sp, color = INK) } else Spacer(Modifier.height(2.dp))
    }
    Policy()
    Text("버전 $version", Modifier.fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") }, text = { Text("장단마다의 최고 점수와 친 횟수가 모두 지워져요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = WINE) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = INK) } }, containerColor = PANEL,
    )
}

/** A number of the record over what it is of. */
@Composable
private fun RowScope.Count(what: String, number: String) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
    // (Set by the line the letters stand on: with and without Hangul in it a line is not as high.)
    Text(number, Modifier.paddingFromBaseline(top = 22.sp), fontSize = 19.sp, fontWeight = FontWeight.Black, color = INK, maxLines = 1); Text(what, Modifier.padding(top = 2.dp), fontSize = 12.sp, color = FAINT, textAlign = TextAlign.Center)
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text("개인정보처리방침", fontSize = 15.sp, color = INK) }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = INK, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 16.sp, color = INK); Switch(on, null) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF15155F)).padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Name(170.dp); Text("버전 $version", Modifier.padding(top = 12.dp), fontSize = 13.sp, color = CREAM.copy(alpha = .85f))
    }
    Head("만든 곳")
    Plate { Line("기획 · 개발", "EL Studio"); HorizontalDivider(color = LINE); Line("그림", "이미지 생성 AI로 그렸어요"); HorizontalDivider(color = LINE); Line("소리", "게임 안에서 만들어 내는 소리예요") }
    Head("쓰인 것들")
    Plate {
        Line("Jetpack Compose · AndroidX", "Apache License 2.0"); HorizontalDivider(color = LINE); Line("Kotlin · kotlinx.coroutines", "Apache License 2.0"); HorizontalDivider(color = LINE)
        Line("Google Mobile Ads SDK", "Google"); HorizontalDivider(color = LINE); Line("Google Play Billing Library", "Google")
    }
    Text("© 2026 EL Studio", Modifier.padding(top = 20.dp).fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center)
}

@Composable
private fun Line(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
}
