package com.jeiel85.jangdan.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.jeiel85.jangdan.core.*
import com.jeiel85.jangdan.shop.Ads
import com.jeiel85.jangdan.shop.Shop

/** The screens of the game: the studio's mark, the title with its menu, and the yard. */
enum class Screen { Logo, Title, Play }

/** A little shake in the hand: a tick (a stroke right on its time), a bad one (a long row broken off). */
enum class Shake { Tick, Bad }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Bad -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
})

/** The best of each rhythm and the pieces played as a screen shows them: plain numbers, so that a screen is drawn again when they change (the record itself is not something Compose watches). */
data class Record(val plays: Int, val most: List<Int>)

/** What the player set: sound, and the shakes in the hand. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
}

/** How long the ribbon takes to sweep across the screen, in milliseconds. */
private const val SWEEP = 760

/**
 * The whole game. Opened, it shows the studio's mark, then the title; from there a piece of the rhythm chosen is started, or how to play, the settings and the credits are opened; from the yard back to the title
 * (a piece that is not over is kept, and can be gone on with while the game is open). The way between the title and the yard is the ribbon of the tiger's hat, swept across the screen: what it leaves behind is the other one.
 * `which` is the rhythm chosen last, and `chose` is told when another one is. `first` is the screen to begin on (the yard, with a piece that waits for a stroke, when tools/play.py asks for that).
 * `page` is for drawing the title with a page open ("how", "settings", "credits"), `kept` and `time` for drawing it with a piece left unfinished, `part` for drawing the ribbon on its way across.
 * `tell`, if given, is told which screen is up: "screen title -", "screen title settings", "screen play -".
 */
@Composable
fun App(best: Best, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, save: () -> Unit, buy: () -> Unit, version: String, which: Int = 0, chose: (Int) -> Unit = {}, awake: Boolean = true, first: Screen = Screen.Logo,
        page: String = "", kept: Piece? = null, time: Float = 0f, part: Float = 0f, frozen: Boolean = false, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    var chosen by rememberSaveable { mutableIntStateOf(which) }
    val play = remember { Play(kept ?: Piece(which), time) }
    // (Whether a piece lying ready waits for a stroke: when the yard is the first thing seen.)
    var waits by remember { mutableStateOf(screen == Screen.Play) }
    // How far the ribbon has swept: 0 the title, 1 the yard.
    val way = remember { Animatable(if (screen == Screen.Play) 1f else part) }
    if (!frozen) LaunchedEffect(screen) { way.animateTo(if (screen == Screen.Play) 1f else 0f, tween(SWEEP, easing = FastOutSlowInEasing)) }
    val under by remember { derivedStateOf { way.value > 0f } }; val over by remember { derivedStateOf { way.value < 1f } }
    // (Counted up when the record is wiped: it is not something Compose watches.)
    var wiped by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }
    val choose = { i: Int -> chosen = i; chose(i) }

    if (tell != null) LaunchedEffect(screen, open) { tell("screen ${screen.name.lowercase()} ${if (screen == Screen.Title && open != "") open else "-"}") }

    // (While the ribbon is still on its way into the yard, back turns it round.)
    BackHandler(screen == Screen.Play && over) { screen = Screen.Title }
    Box(Modifier.fillMaxSize()) {
        if (screen != Screen.Logo) {
            if (under) Madang(
                play, best, sound, taste.sound, setSound = { taste.sound(!taste.sound) }, save = save, chose = choose, on = screen == Screen.Play && !over, waits = waits, awake = awake, ads = ads, feel = feel, frozen = frozen,
                leave = { if (play.piece.over) play.fresh(chosen); screen = Screen.Title }, tell = tell,
            )
            val record = remember(screen, wiped) { Record(best.plays, best.most.toList()) }
            val band = remember { Band(64) }; val edge = remember { Path() }
            // (Going away, or with a page open over it, the title is not there to be read or touched.)
            val live = screen == Screen.Title && open == ""
            if (over) Box(Modifier.fillMaxSize().then(if (live) Modifier else Modifier.clearAndSetSemantics { }).drawWithContent {
                val p = way.value
                if (p <= 0f) drawContent() else if (p < 1f) {
                    band.sweep(size, p, size.minDimension * .34f)
                    edge.reset(); edge.moveTo(band.x[0], band.y[0]); for (i in 1..band.n) edge.lineTo(band.x[i], band.y[i])
                    val far = size.width * 3; edge.lineTo(far, band.y[band.n]); edge.lineTo(far, band.y[0]); edge.close()
                    clipPath(edge) { this@drawWithContent.drawContent() }; paper(band)
                }
            }) {
                Title(
                    record, chosen, choose, play.piece.takeIf { play.under }, live, shown = open == "", ads, frozen,
                    start = { play.fresh(chosen); waits = false; sound.drum(KUNG); sound.drum(DEOK); screen = Screen.Play; tell?.invoke("start") },
                    resume = { waits = false; sound.drum(KUNG); sound.drum(DEOK); screen = Screen.Play }, show = { open = it },
                )
            }
            // (The page that is going away is still drawn while it goes.)
            var last by remember { mutableStateOf(open) }
            if (open != "") last = open
            BackHandler(open != "") { open = "" }
            // A scroll, rolled down and rolled up again.
            AnimatedVisibility(open != "", Modifier.align(Alignment.TopCenter), enter = expandVertically(tween(340), Alignment.Top) + fadeIn(tween(120)), exit = shrinkVertically(tween(240), Alignment.Top) + fadeOut(tween(240))) {
                when (last) {
                    "how" -> How(frozen) { open = "" }
                    "settings" -> Settings(taste, shop, record, version, buy, wipe = { best.wipe(); save(); wiped++ }) { open = "" }
                    else -> Credits(version) { open = "" }
                }
            }
        }
        AnimatedVisibility(screen == Screen.Logo, enter = fadeIn(), exit = fadeOut(tween(360))) { Logo({ if (screen == Screen.Logo) screen = Screen.Title }, frozen) }
    }
}
