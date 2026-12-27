package com.jeiel85.jangdan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.jangdan.R
import com.jeiel85.jangdan.core.*
import com.jeiel85.jangdan.shop.*

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and time stands still in all of them. */
private object Mute : Sounds { override fun drum(side: Int) {}; override fun beat(first: Boolean) {}; override fun end() {} }

@Composable
private fun Yard(at: () -> Piece, time: Float = 0f, best: String = "", open: String = "", cheered: Int = 0, record: Boolean = false, back: Boolean = false) {
    MaterialTheme(lightColorScheme(primary = RED, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        // (`back`: taken up again after a stop, a beat of the counting later.)
        val play = remember { Play(at(), time).also { if (back) { it.hold(); it.resume(0L); it.now += it.piece.jangdan.beat * 1.2f } } }
        Madang(play, remember { Best(best) }, Mute, true, {}, {}, open = open, cheered = cheered, record = record, frozen = true, leave = {})
    }
}

/**
 * A piece played up to a time (in milliseconds): every stroke on its time, but every `skip`-th note is let go by and every third of the rest is a little late;
 * with `half`, the last note of both heads before that time has only its left head struck.
 */
private fun played(which: Int, until: Int, skip: Int = 0, half: Boolean = false): Piece {
    val p = Piece(which); val lone = if (half) p.notes.indexOfLast { it.stroke == DEONG && it.at <= until + 400 } else -1
    for ((i, n) in p.notes.withIndex()) {
        if (i == lone) { p.strike(KUNG, n.at - 60); continue }
        if (n.at > until || (skip > 0 && i % skip == skip - 1)) continue
        val at = n.at + if (i % 3 == 1) 110 else 0
        if (n.stroke and KUNG != 0) p.strike(KUNG, at); if (n.stroke and DEOK != 0) p.strike(DEOK, at)
    }
    p.pass(until); return p
}
private fun whole(which: Int, skip: Int) = played(which, JANGDAN[which].length, skip)

@Preview(widthDp = 411, heightDp = 914) @Composable fun First() = Yard({ Piece(0) })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Count() = Yard({ played(1, 1500) }, time = 1500f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Going() = Yard({ played(0, 9100) }, time = 9100f, best = "1;3;40;71;0;0", cheered = FINE_ONE)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Missed() = Yard({ played(2, 15250, skip = 4, half = true) }, time = 15250f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Quick() = Yard({ played(3, 30200, skip = 9) }, time = 30200f, best = "1;3;40;71;0;120", cheered = NEAR_ONE)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Yard({ played(1, 12300) }, time = 12300f, best = "1;3;40;71;0;0", open = "pause")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Again() = Yard({ played(1, 12300) }, time = 12300f, best = "1;3;40;71;0;0", back = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Over() = Yard({ whole(1, 7) }, time = JANGDAN[1].length.toFloat(), best = "1;4;40;115;0;0", record = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Pick() = Yard({ whole(1, 7) }, time = JANGDAN[1].length.toFloat(), best = "1;4;40;115;0;0", open = "pick")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Rules() = Yard({ played(1, 6000) }, time = 6000f, open = "rules")
@Preview(widthDp = 914, heightDp = 411) @Composable fun Wide() = Yard({ played(0, 12300, skip = 6) }, time = 12300f, best = "1;3;40;71;0;0")
@Preview(widthDp = 914, heightDp = 411) @Composable fun WideFirst() = Yard({ Piece(0) })
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Yard({ played(3, 9200, skip = 5) }, time = 9200f, best = "1;3;40;71;0;90")
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun Large() = Yard({ played(1, 12300) }, time = 12300f, best = "1;3;40;71;0;0")

/** The screens around the yard. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. */
@Composable
private fun Shell(page: String = "", best: String = "1;12;58;104;0;91", which: Int = 0, kept: Piece? = null, part: Float = 0f, offer: Offer = Offer.Closed(Why.NotOnSale), ads: Ads = NoAds, first: Screen = Screen.Title) {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    MaterialTheme(lightColorScheme(primary = RED, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
        App(remember { Best(best) }, Mute, Taste(true, true) { _, _ -> }, shop, ads, {}, {}, "0.2.1", which = which, first = first, page = page, kept = kept, time = if (kept == null) 0f else 12300f, part = part, frozen = true)
    }
}
/** Where the band of ads lies. */
private object BandOfAds : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(58.dp).background(Color(0x66000000)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
private fun halfway() = played(1, 12300)

@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(first = Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell(best = "")
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(which = 1, kept = halfway(), ads = BandOfAds)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Sweep() = Shell(which = 1, kept = halfway(), part = .5f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo() = Shell("how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell("settings")
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell("settings", best = "", offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell("settings", offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell("credits")
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(which = 1, kept = halfway(), ads = BandOfAds)
@Preview(widthDp = 914, heightDp = 411) @Composable fun HowToWide() = Shell("how")
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(which = 2, kept = halfway(), ads = BandOfAds)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun MenuLarge() = Shell(which = 3, ads = BandOfAds)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun HowToLarge() = Shell("how")
@Preview(widthDp = 600, heightDp = 960) @Composable fun MenuTablet() = Shell(ads = BandOfAds)

// ---------------------------------------------------------------- the store's pictures (tools/store.sh)
private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: the yard with the tiger, and the ribbon of its hat round the game's name beside it. */
@Preview(device = COVER) @Composable fun StoreCover() {
    val yard = ImageBitmap.imageResource(R.drawable.title); val band = remember { Band(240) }
    Canvas(Modifier.fillMaxSize()) {
        ground(yard, 250f, 492f, .56f); val wide = 470f; val mid = Offset(700f, 190f)
        band.whirl(Offset(251f, 492f - 680 * .56f + 1f), mid + Offset(0f, 8f), 300f, 142f, .79f, 42f)
        // (Here it comes from the side: what leads up to the round goes in behind it.)
        for (i in 0..80) if (band.z[i] >= 0f) band.z[i] = -.001f
        paper(band, near = false)
        name(mid - Offset(wide / 2, wide * NAME / 2), wide); paper(band, near = true)
    }
}
@Preview(device = PHONE) @Composable fun Store1() = Shell(which = 1)
@Preview(device = PHONE) @Composable fun Store2() = Yard({ played(0, 9100) }, time = 9100f, best = "1;3;40;71;0;0", cheered = FINE_ONE)
@Preview(device = PHONE) @Composable fun Store3() = Yard({ played(3, 30200, skip = 9) }, time = 30200f, best = "1;3;40;71;0;120", cheered = NEAR_ONE)
@Preview(device = PHONE) @Composable fun Store4() = Shell("how")
@Preview(device = PHONE) @Composable fun Store5() = Yard({ whole(1, 7) }, time = JANGDAN[1].length.toFloat(), best = "1;4;40;115;0;0", record = true)
