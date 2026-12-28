package com.jeiel85.jangdan.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.jeiel85.jangdan.core.Drum
import com.jeiel85.jangdan.core.Event
import com.jeiel85.jangdan.core.Mark
import com.jeiel85.jangdan.core.Note
import com.jeiel85.jangdan.core.Phase
import com.jeiel85.jangdan.core.Run
import com.jeiel85.jangdan.core.Side
import com.jeiel85.jangdan.core.Sort
import com.jeiel85.jangdan.core.Trick
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The shadow play while it goes on: two stairs of clouds, goblins that come down them one step a beat and land on the drum at their moment, the tiger, his band, the people who watch.
 * How bright the lamp behind the paper is, is how much one can still take. The music is made here, beat by beat, out of who has joined.
 */
class Stage(private val kit: Kit, private val ui: Ui, private val feel: Feel, val run: Run, private val drum: Drum, /** How much later than it was meant a hand comes on this phone, as found out so far. */ var drift: Float = 0f) {
    /** Whether the player has played before; if not, time waits at the first goblins until they are struck. */
    var taught = false
    /** Without the score and the like at the top: something is being chosen there. */
    var bare = false
    /** Whether a bot plays (then nothing is found out about the phone). */
    var played = false
    /** Seconds since the round was won or the lamp went out. */
    var done = 0f; private set
    private val bits = Bits(kit)
    private var time = 0f
    private var base = 0L
    private val known = BooleanArray(3)
    private var held: Note? = null
    /** The side that time waits for, while playing is learned. */
    val asks get() = held?.side
    private var hint = ""; private var hintFor = 0f
    private val toldOf = HashSet<String>()
    private var pose = 0; private var poseFor = 0f; private val struck = floatArrayOf(9f, 9f)
    private val ring = floatArrayOf(9f, 9f); private val ringGreat = BooleanArray(2)
    private val judged = arrayOf("", ""); private val judgedAgo = floatArrayOf(9f, 9f)
    private var row = 0; private var rowAgo = 9f
    private var shout = ""; private var shoutAgo = 9f
    private var flash = 0f; private var shake = 0f; private var gloom = 0f; private var light = run.light
    private var whirl = 0f; private var spin = 2f; private var ribbon = 0f
    private var counting = true; private var counted = 0
    private var chiefHit = 0f; private var chiefUp = 0f; private var chiefIn = 0f
    private val pulse = FloatArray(Trick.entries.size) { 9f }
    private var cheer = 0f
    private var lit = 0f
    private class Fly(val pic: String, var x: Float, var y: Float, val vx: Float, val vy: Float, val size: Float, val mirror: Boolean, val spin: Float, val chief: Boolean) { var age = 0f }
    private val flies = ArrayList<Fly>()

    private val c get() = ui.w / 2
    /** The height at which the goblins land. */
    private val pad get() = ui.low + 5.35f
    private val top get() = ui.high - 3.15f
    private fun sign(s: Side) = if (s == Side.LEFT) -1f else 1f

    /** A round begins. */
    fun fresh() { done = 0f; counting = true; counted = 0; held = null; hint = ""; hintFor = 0f; pose = 0; chiefIn = 0f; if (run.chief) caption("chief", "대장이 먼저 보여 줘요. 그대로 따라 쳐요") }
    /** Going on after a pause or an ad: a bar is counted first. */
    fun again() { run.back(); done = 0f; counting = true; counted = 0; held = null; pose = 0 }
    fun hush() { held = null }
    private fun caption(key: String, s: String, seconds: Float = 4.2f) { if (toldOf.add(key)) { hint = s; hintFor = seconds } }

    /** A finger comes down; `nanos` is when (0: now). */
    fun touch(x: Float, nanos: Long) { val side = if (x < c) Side.LEFT else Side.RIGHT; hit(side, if (nanos == 0L || base == 0L) run.now else run.now + ((nanos - base) / 1e6f).coerceIn(-90f, 60f)) }
    private fun hit(side: Side, raw: Float) {
        if (run.phase != Phase.PLAY) return; val h = held
        // (While time waits, the wrong side only makes a sound.)
        if (h != null) { if (h.side == side || h.side == Side.BOTH) run.strike(side, h.at) else beat(side); return }
        val before = run.events.size; run.strike(side, raw - drift)
        if (!played) for (k in before until run.events.size) { val e = run.events[k]; if (e is Event.Hit && e.n.side == side && !run.fever) { drift = (drift + (raw - e.n.at - drift) * .035f).coerceIn(-25f, 90f); run.slack = max(0f, drift) } }
    }
    /** The drum sounds and the tiger moves. */
    private fun beat(side: Side) {
        val k = if (side == Side.LEFT) 0 else 1; val both = struck[1 - k] < .07f; struck[k] = 0f; pose = if (both) 3 else 1 + k; poseFor = .15f; spin += 1.2f
        feel.sound(if (k == 0) "left" else "right", 1f, 1f + (drum.ordinal * .05f) * (if (k == 0) -1f else 1f))
    }

    fun step(dt: Float) {
        time += dt; hintFor -= dt; if (hintFor < 0f && held == null) hint = ""; poseFor -= dt; if (poseFor < 0f && run.phase == Phase.PLAY) pose = 0
        for (a in listOf(struck, ring, judgedAgo, pulse)) for (i in a.indices) a[i] += dt
        rowAgo += dt; shoutAgo += dt; flash = max(0f, flash - dt * 3.2f); shake = max(0f, shake - dt * 3f); gloom = max(0f, gloom - dt * 2.2f); chiefHit = max(0f, chiefHit - dt * 3.5f); chiefUp = max(0f, chiefUp - dt * 4f); cheer = max(0f, cheer - dt * .9f); lit += ((if (run.fever) 1f else 0f) - lit) * min(1f, dt * 5f)
        light += (run.light - light) * min(1f, dt * 6f); spin += ((if (run.fever) 9f else 2.4f + min(run.row, 40) * .06f) - spin) * min(1f, dt * 2f); whirl += spin * dt; ribbon += ((if (run.phase == Phase.LOST) 4f else 12f + min(run.row, 50) * .85f) - ribbon) * min(1f, dt * 4f)
        if (run.phase == Phase.PLAY) { val was = run.now; var ms = dt * 1000f
            if (held == null && !taught) run.notes.firstOrNull { it.mark == Mark.NONE && it.sort != Sort.ROLL && it.sort != Sort.CAT }?.let { n -> if (!known[n.side.ordinal] && was + ms >= n.at) { ms = max(0f, n.at - was); held = n; hint = when (n.side) { Side.LEFT -> "도깨비가 북에 닿았어요. 왼쪽을 톡!"; Side.RIGHT -> "이번엔 오른쪽을 톡!"; Side.BOTH -> "줄로 묶인 둘은 양손으로 함께!" }; hintFor = 99f } }
            held?.let { n -> if (n.mark != Mark.NONE) { known[n.side.ordinal] = true; held = null; hint = ""; if (known.all { it }) { taught = true; hint = "좋아요! 박자에 맞춰 이어 쳐요"; hintFor = 2.6f } } }
            if (held == null || ms < dt * 999f) run.step(ms); base = System.nanoTime(); if (held == null) music(was, run.now) else base = 0L
        } else done += dt
        hear(); bits.step(dt)
        flies.removeAll { f -> f.age += dt; if (f.chief) { if (f.age > .3f) { chiefHit = 1f; shake = max(shake, .5f); feel.sound("thump", .55f, .9f + .2f * (f.age % .1f) * 10); bits.dust(c, chiefY, 5, 5f, Ink.GOLD, 1.2f); true } else false } else f.age > .75f }
        if (run.fever && MathUtils.randomBoolean(dt * 7f)) bits.strips(c, ui.h + .4f, 2, ui.w / 2, 1f)
    }

    // ---- The music
    private val tune = intArrayOf(55, 57, 60, 62, 64, 67, 69, 72, 74, 76)
    private fun note(p: Int, volume: Float) { val m = tune[p.coerceIn(0, 9)]; if (m < 68) feel.sound("low", volume, 2f.pow((m - 60) / 12f)) else feel.sound("high", volume, 2f.pow((m - 72) / 12f)) }
    /** Plays what falls between two moments: the ground beat, and everybody who has joined. */
    private fun music(from: Float, to: Float) {
        val split = run.jangdan.split; val step = run.beat / split; val bar = floor(to / run.bar).toInt()
        if (counting) { val n = run.notes.firstOrNull { it.mark == Mark.NONE }; val begin = if (n == null) 0f else floor((if (n.call > 0f) n.call else n.at) / run.bar + .001f) * run.bar; val left = (begin - to) / run.beat; if (left <= 0f) counting = false else if (left <= 4f) { val k = 4 - left.toInt(); if (k != counted) { counted = k; feel.sound("clap", .8f, if (k == 4) 1.2f else 1f); spin += 2f } } }
        for (n in run.notes) { if (n.call > to) break; if (n.call > 0f && n.call > from && n.call <= to) { chiefUp = 1f; feel.sound("throw", .5f, if (n.side == Side.LEFT) .85f else 1.1f); feel.sound(if (n.side == Side.RIGHT) "right" else "left", .42f, .86f); note(n.pitch, .34f) } }
        for (n in run.notes) if (n.mark == Mark.NONE && n.sort == Sort.HOP && n.at - run.beat > from && n.at - run.beat <= to) feel.sound("swap", .55f)
        for (k in (floor(from / step).toInt() + 1)..floor(to / step).toInt()) {
            val s = Math.floorMod(k, 4 * split); val b = s / split; val off = s % split; val wild = run.fever
            fun joins(t: Trick, sound: String, volume: Float, pitch: Float = 1f) { if (run[t] > 0) { pulse[t.ordinal] = 0f; feel.sound(sound, volume, pitch) } }
            if (off == 0) feel.sound("tick", if (b == 0) .42f else .24f, if (b == 0) 1.12f else 1f)
            val root = intArrayOf(5, 2, 0, 5, 5, 2, 7, 0)[Math.floorMod(bar, 8)]; if (s == 0 || s == 2 * split) feel.sound("deep", .5f, 2f.pow((root - if (s == 0) 0 else 5) / 12f))
            if (off == 0) { joins(Trick.SOE, if (b == 0) "soe" else "shut", if (b == 0) .30f else .24f); if (b % 2 == 0) joins(Trick.BUK, "buk", .5f) } else if (run[Trick.SOE] > 1 && off == split - 1) joins(Trick.SOE, "shut", .15f, 1.05f)
            if (s == 0) { joins(Trick.JING, "jing", .42f); if (bar % 2 == 0) joins(Trick.EOREUM, "bow", .24f, 2f.pow((root - 5) / 12f)); if (bar % 4 == 0) joins(Trick.SPARKS, "fizz", .30f) }
            if (off == split - 1) joins(Trick.SOGO, "sogo", .28f); if (off == split / 2 && split > 1) joins(Trick.SANGMO, "bells", .20f); if (off == 0 && b % 2 == 1) joins(Trick.CAKES, "clap", .20f)
            if (s == 3 * split) { if (bar % 2 == 1) { joins(Trick.BEONA, "trill", .22f); joins(Trick.MASK, "hey", .30f) }; if (bar % 4 == 2) joins(Trick.LION, "growl", .30f) }
            if (off == 0 && (wild || (run[Trick.PIRI] > 0 && bar % 4 >= 2))) { val p = arrayOf(intArrayOf(5, 7, 8, 7), intArrayOf(9, 8, 7, 5), intArrayOf(6, 7, 9, 8), intArrayOf(7, 6, 5, 5))[Math.floorMod(bar, 4)][b]; pulse[Trick.PIRI.ordinal] = 0f; feel.sound("pipe", if (wild) .42f else .26f, 2f.pow((tune[p] - 72) / 12f)) }
        }
    }

    /** Whoever else wants to know what happens (the goals). */
    var seen: (Event) -> Unit = {}
    private fun hear() {
        for (e in run.events) when (e) {
            is Event.Drum -> beat(e.side)
            is Event.Hit -> { val n = e.n; note(n.pitch, .8f); if (e.great && n.pitch < 5) note(n.pitch + 5, .3f); flash = min(1f, flash + if (e.great) .34f else .16f); row = run.row; rowAgo = 0f; feel.knock(if (n.side == Side.BOTH) 26 else 14, if (e.great) .6f else .35f)
                for (s in if (n.side == Side.BOTH) listOf(Side.LEFT, Side.RIGHT) else listOf(n.side)) { val k = if (s == Side.LEFT) 0 else 1; val x = c + sign(s) * REACH; ring[k] = 0f; ringGreat[k] = e.great; judged[k] = if (e.great) "얼쑤" else "좋다"; judgedAgo[k] = 0f; val up = MathUtils.random(8f, 11f); flies += Fly(picture(n, s), x, pad + .3f, sign(s) * MathUtils.random(1.5f, 3.4f), up, if (n.side == Side.BOTH) 2.5f else 2f, s == Side.RIGHT, MathUtils.random(300f, 640f) * -sign(s), run.chief); bits.dust(x, pad, if (e.great) 5 else 3, 4.5f, if (e.great) Ink.GOLD else Ink.LEATHER, .9f); if (e.great) bits.splinters(x, pad, 4, 7f, Ink.GLOW, .7f) }
                if (n.sort == Sort.GOLD) { feel.sound("gold", .8f); bits.coins(c + sign(n.side) * REACH, pad + .4f, 6) } else if (n.side == Side.BOTH) { shake = max(shake, .35f); if (e.great) feel.sound("yelp", .3f, .7f) } else if (n.id % 3 == 0) feel.sound("yelp", .22f, 1f + n.id % 5 * .06f) }
            is Event.Miss -> { gloom = 1f; shake = max(shake, .6f); feel.sound("giggle", .7f, if (e.n.side == Side.BOTH) .8f else 1f); feel.knock(40, .5f); val k = if (e.n.side == Side.RIGHT) 1 else 0; judged[k] = if (e.spared) "봐줬다" else "아이고"; judgedAgo[k] = 0f; if (e.spared) pulse[Trick.BEONA.ordinal] = 0f; row = run.row }
            is Event.By -> feel.sound("purr", .5f)
            is Event.Scratch -> { gloom = 1f; shake = .6f; feel.sound("meow", .8f); feel.knock(40, .5f); val k = if (e.n.side == Side.LEFT) 0 else 1; judged[k] = "야옹!"; judgedAgo[k] = 0f; row = run.row; caption("cat2", "고양이는 치지 말고 보내 줘요") }
            is Event.Tap -> { shake = max(shake, .22f); flash = min(.8f, flash + .10f); feel.knock(8, .3f); if (e.count % 3 == 0) feel.sound("croak", .4f, .8f + min(.8f, e.count * .02f)); bits.splinters(c + MathUtils.random(-1f, 1f), pad + 5.1f, 2, 6f, Ink.GOLD, .7f) }
            is Event.Rolled -> if (e.count > 0) { feel.sound("burst", .9f); shake = 1f; flash = 1f; bits.dust(c, pad + 5.1f, 14, 8f, Ink.GREEN, 1.6f); bits.coins(c, pad + 5.1f, min(16, 3 + e.count / 2)); bits.word(commas(e.gain), c, pad + 8.1f, 1f, Ink.PAPER, 1.3f); cheer = 1f }
            is Event.Row -> { shout = arrayOf("얼쑤!", "좋다!", "잘한다!", "지화자!")[(e.row / 10 - 1) % 4]; shoutAgo = 0f; cheer = 1f; feel.sound("row", .6f, 1f + min(6, e.row / 10) * .03f); bits.strips(c, pad + 3f, 8, 2f, 9f) }
            is Event.Full -> { feel.sound("full", .8f); shout = "신명이 찼어요!"; shoutAgo = 0f }
            is Event.Fever -> { feel.sound("fever", 1f); shout = "신명!"; shoutAgo = 0f; flash = 1f; shake = .8f; cheer = 1f; feel.knock(120, .8f); bits.strips(c, pad + 4f, 26, 4f, 13f); caption("fever", "신명이 나면 어느 쪽을 쳐도 맞아요", 3f) }
            is Event.Calm -> Unit
            is Event.Cleared -> { feel.sound("won", .9f); pose = 4; poseFor = 9f; cheer = 1f; flash = 1f; bits.strips(c, pad + 2f, 34, 4f, 14f); bits.word(if (e.clean) "하나도 안 놓쳤어요!" else "잘 놀았다!", c, pad + 6f, .92f, Ink.PAPER, 1.8f); bits.word("+" + commas(e.gain), c, pad + 4.9f, .7f, Ink.PAPER, 1.8f); if (run.chief) feel.sound("thump", 1f, .7f) }
            is Event.Lost -> { feel.sound("lost", 1f); pose = 5; poseFor = 99f; feel.knock(300, .8f); gloom = 1f }
        }
        run.events.forEach { seen(it) }; run.events.clear()
    }

    // ---- What is seen
    private val chiefY get() = ui.high - 3.7f
    private fun picture(n: Note, s: Side) = when (n.sort) { Sort.GOLD -> "gold"; Sort.HOP -> "hop"; Sort.CAT -> "cat"; Sort.BIG -> if (s == Side.LEFT) "fat0" else "fat1"; else -> "imp${n.id % 4}" }
    /** Where a step of the stair is, so many beats before the drum. */
    private fun stairX(s: Side, beats: Float): Float { val k = floor(beats); return c + sign(s) * (REACH + MathUtils.lerp(aside(k), aside(k + 1), beats - k)) }
    private fun aside(step: Float) = if (step <= 0f) 0f else if (step.toInt() % 2 == 1) .44f else -.10f
    private fun stairY(beats: Float) = pad + (top - pad) / 4f * beats
    private fun swell() = 1 + .5f * exp(-(run.now % run.beat) / 90f)

    fun draw() {
        val b = kit.batch; val jolt = shake * shake * .16f; ui.cam.position.set(c + sin(time * 71f) * jolt, ui.h / 2 + sin(time * 83f + 1f) * jolt, 0f); ui.cam.update(); b.projectionMatrix = ui.cam.combined
        val p = kit.picture("scene${run.place.ordinal}"); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.03f; kit.draw(p, c, ui.h / 2, p.regionWidth * k, p.regionHeight * k)
        val beatNow = if (run.phase == Phase.PLAY) exp(-(run.now % run.beat) / 110f) else 0f; val lamp = kit.picture("lamp")
        kit.lit { kit.draw(lamp, c, pad + 1.2f, 15f, 15f, 0f, Color.WHITE, .10f + .06f * beatNow + .30f * flash + .16f * lit); if (lit > .02f) for (i in 0 until 12) { val a = time * 24f + i * 30f; kit.draw(kit.fade, c + MathUtils.cosDeg(a) * 6f, pad + 1.2f + MathUtils.sinDeg(a) * 6f, 2.6f, 12f, a + 90f, Ink.GLOW, .10f * lit) } }
        if (run.chief) chief(); stairs(); ribbon(); people(false); tiger(); pads(); goblins(); for (f in flies) fly(f); bits.draw(); people(true)
        dark(); ui.cam.position.set(c, ui.h / 2, 0f); ui.cam.update(); b.projectionMatrix = ui.cam.combined; sayings(); if (!bare) hud(); bits.words(ui.px)
    }
    private fun chief() {
        chiefIn = min(1f, chiefIn + .03f); val gone = if (run.phase == Phase.REST) min(1f, done * 1.2f) else 0f; val hi = chiefUp > .15f; val p = kit.picture(if (hi) "chief1" else "chief0"); val h = 4.5f; val w = h * p.regionWidth / p.regionHeight; val y = chiefY + (1 - Interpolation.swingOut.apply(max(.001f, chiefIn))) * 5f + gone * gone * 7f + sin(time * 2f) * .06f
        kit.blur(p, c + sin(time * 60f) * chiefHit * .12f, y, w, h * (1 - chiefHit * .08f), sin(time * 1.4f) * 2f + chiefHit * 7f + gone * 260f, Color.WHITE, 1f - gone * .6f, .02f + gone * .3f)
    }
    private fun stairs() {
        val cloud = kit.picture("cloud"); for (s in SIDES) for (i in 4 downTo 1) { val x = stairX(s, i.toFloat()); val y = stairY(i.toFloat()) - .62f; val w = 1.95f - i * .08f; kit.draw(cloud, x, y - .06f * swell(), w, w * cloud.regionHeight / cloud.regionWidth, 0f, Color.WHITE, .82f - i * .07f) }
    }
    private fun pads() {
        for ((k, s) in SIDES.withIndex()) { val x = c + sign(s) * REACH; val n = run.notes.firstOrNull { it.mark == Mark.NONE && it.sort != Sort.ROLL && (it.side == s || it.side == Side.BOTH) && it.at > run.now - 60f }; val wait = held?.let { it.side == s || it.side == Side.BOTH } == true
            kit.draw(kit.ring, x, pad, 1.95f, 1.95f, 0f, if (wait) Ink.RED else Ink.DARK, if (wait) .7f + .3f * sin(time * 9f) else .55f)
            // A ring that closes as the goblin comes down.
            if (n != null && run.phase == Phase.PLAY) { val r = (n.at - run.now) / run.beat; if (r in 0f..1.6f) { val d = 1.95f + r * 1.9f; kit.draw(kit.ring, x, pad, d, d, 0f, if (n.sort == Sort.CAT) Ink.ASH else if (n.side == Side.BOTH) Ink.RED else Ink.GOLD, (1.6f - r) * .5f) } }
            if (ring[k] < .32f) { val t = ring[k] / .32f; val d = 1.9f + t * (if (ringGreat[k]) 3.2f else 1.6f); kit.lit { kit.draw(kit.ring, x, pad, d, d, 0f, if (ringGreat[k]) Ink.GLOW else Ink.CREAM, (1 - t) * .95f) } } }
    }
    private fun goblins() {
        for (i in run.notes.indices.reversed()) { val n = run.notes[i]; val r = (n.at - run.now) / run.beat; if (n.sort == Sort.ROLL) { toad(n); continue }
            if (r > (if (n.call > 0f) 4f else 4.5f)) continue; if (n.mark == Mark.GREAT || n.mark == Mark.GOOD) continue
            if (n.mark != Mark.NONE) { leaving(n); continue }; if (r < -1f) continue
            for (s in if (n.side == Side.BOTH) SIDES else listOf(n.side)) goblin(n, s, r)
            if (n.side == Side.BOTH) { val f = 1 - (r - floor(r)); val y = stairY(max(0f, r)) + sin(Math.PI.toFloat() * f) * .5f + .1f; val x0 = stairX(Side.LEFT, max(0f, r)) + .7f; val x1 = stairX(Side.RIGHT, max(0f, r)) - .7f; val a = ((4.5f - r) * 2f).coerceIn(0f, 1f); var px = x0; var py = y; for (j in 1..10) { val u = j / 10f; val qx = MathUtils.lerp(x0, x1, u); val qy = y - 4 * u * (1 - u) * (.35f + .1f * sin(time * 8f)); kit.line(px, py, qx, qy, .11f, Ink.RED, a * .9f); px = qx; py = qy } } }
        run.notes.firstOrNull { it.mark == Mark.NONE && (it.at - run.now) / run.beat < 3.4f && it.sort in listOf(Sort.CAT, Sort.HOP, Sort.ROLL, Sort.GOLD) && !toldOf.contains(it.sort.name) }?.let { if (held == null && taught) caption(it.sort.name, when (it.sort) { Sort.CAT -> "고양이는 치지 말고 보내 줘요"; Sort.HOP -> "다리 긴 도깨비는 막판에 건너뛰어요"; Sort.ROLL -> "두꺼비가 앉으면 마구 두드려요!"; else -> "돈주머니다! 놓치지 마세요" }, 3.2f) }
    }
    private fun goblin(n: Note, s: Side, r: Float) {
        val on = max(0f, r); val f = 1 - (on - floor(on)); val f1 = if (on == 0f) 1f else f; var x = stairX(s, on); var y = stairY(on) + sin(Math.PI.toFloat() * f1) * .52f; val p = kit.picture(picture(n, s)); val size = (if (n.sort == Sort.BIG) 2.55f else 2.05f) * (1.04f - on * .05f); var look = s; var turn = sin(f1 * 3.14f) * 7f * -sign(s)
        if (n.sort == Sort.HOP) { val other = if (s == Side.LEFT) Side.RIGHT else Side.LEFT; if (on > 1f) { x = stairX(other, on); look = other } else { val u = 1 - on; x = MathUtils.lerp(stairX(other, 1f), stairX(s, 0f), u); y = MathUtils.lerp(stairY(1f), pad, u) + sin(3.1416f * u) * 1.7f; turn = u * 360f * -sign(s); look = other } }
        val near = f1 < .16f; val squash = if (near) 1 - .16f * (1 - f1 / .16f) else 1f; val far = max(0f, on - 3.4f); val w = size * p.regionWidth / p.regionHeight * (2 - squash); val pop = if (n.call > 0f) min(1f, (4 - on) * 5f + .2f) else 1f; val half = n.half != null && n.half == s
        if (!half) kit.blur(p, x, y + far * 1.4f, w * pop * (if (look == Side.RIGHT) -1f else 1f), size * squash * pop, turn, Color.WHITE, ((4.5f - r) * 1.6f).coerceIn(0f, 1f), far * .11f)
    }
    /** Whoever was not struck runs off with a laugh; a cat strolls on. */
    private fun leaving(n: Note) {
        val t = (run.now - n.gone) / 700f; if (t > 1f) return
        for (s in if (n.side == Side.BOTH) SIDES else listOf(n.side)) { val p = kit.picture(picture(n, s)); val cat = n.sort == Sort.CAT; val size = if (n.sort == Sort.BIG) 2.5f else 2f; val x = c + sign(s) * (REACH + t * (if (cat) 1.6f else -1.2f) * if (n.mark == Mark.BY) 1f else 1.3f); val y = pad - t * (if (cat) 2.6f else 1.2f) + if (cat) 0f else abs(sin(t * 9f)) * .9f
            kit.blur(p, x, y, size * p.regionWidth / p.regionHeight * (if (s == Side.RIGHT) -1f else 1f) * (if (cat) 1f else -1f), size, sin(t * 26f) * 10f, Color.WHITE, 1 - t, t * .1f) }
    }
    private fun toad(n: Note) {
        val r = (n.at - run.now) / run.beat; if (r > 1.5f || n.mark != Mark.NONE) return; val p = kit.picture("toad"); val down = Interpolation.bounceOut.apply((1 - max(0f, r) / 1.5f).coerceIn(0f, 1f)); val size = 2.7f + min(1.7f, n.taps * .055f); val shiver = if (n.taps > 0) sin(time * 50f) * .05f * min(4f, 1 + n.taps * .08f) else 0f
        val y = pad + 5.1f + (1 - down) * 5f; kit.draw(p, c + shiver, y, size * p.regionWidth / p.regionHeight, size, shiver * 40f)
        if (r <= 0f) { val left = ((n.until - run.now) / (n.until - n.at)).coerceIn(0f, 1f); kit.box(c - 1.6f, y - size / 2 - .34f, 3.2f, .16f, Ink.DARK, .6f); kit.box(c - 1.6f, y - size / 2 - .34f, 3.2f * left, .16f, Ink.GOLD); if (n.taps > 0) ui.title("${n.taps}", c, y - .1f, 1.1f + min(.6f, n.taps * .02f), Ink.PAPER, shade = Ink.NIGHT) }
    }
    private fun fly(f: Fly) {
        val p = kit.picture(f.pic); val x: Float; val y: Float; val grow: Float; val t: Float
        if (f.chief) { t = f.age / .3f; x = MathUtils.lerp(f.x, c, t); y = MathUtils.lerp(f.y, chiefY, t) + sin(3.14f * t) * 1.2f; grow = 1f - t * .25f } else { t = f.age / .75f; x = f.x + f.vx * f.age; y = f.y + f.vy * f.age - 9f * f.age * f.age; grow = 1 + t * 1.5f }
        val h = f.size * grow; kit.blur(p, x, y, h * p.regionWidth / p.regionHeight * if (f.mirror) -1f else 1f, h, f.spin * f.age, Color.WHITE, if (f.chief) 1f else (1 - t) * .95f, if (f.chief) 0f else t * .24f)
    }
    /** The long paper ribbon of his hat: the more beats in a row, the longer. */
    private fun ribbon() {
        val hx = c; val hy = pad + 3.35f + if (pose == 4) abs(sin(time * 6f)) * .5f else 0f; val n = ribbon.toInt(); var px = hx; var py = hy; val col = if (run.fever) Ink.GOLD else Ink.PAPER
        for (i in 1..n) { val a = whirl - i * .21f; val l = .25f + i * .046f; val x = hx + MathUtils.cos(a) * l * 1.18f; val y = hy + .55f + MathUtils.sin(a) * l * .62f; kit.line(px, py, x, y, .25f - i * .002f, Ink.DARK, .30f); kit.line(px, py + .03f, x, y + .03f, .19f - i * .0014f, col, .95f - i * .006f); px = x; py = y }
    }
    private fun tiger() {
        val p = kit.picture("tiger$pose"); val h = 6.5f; val sway = if (run.phase == Phase.PLAY) sin(run.now / run.beat * 3.1416f) else 0f; val hop = if (pose == 4) abs(sin(time * 6f)) * .7f else 0f; val sq = 1 - .06f * exp(-min(struck[0], struck[1]) * 14f) + if (pose == 0) .012f * sway else 0f
        val y = pad - .1f + hop - h * (1 - sq) / 2; kit.draw(p, c, y, h * p.regionWidth / p.regionHeight * (2 - sq), h * sq, if (pose == 0) sway * 1.6f else 0f)
    }
    /** The band beside him, and in front the heads of those who watch, dark against the paper. */
    private fun people(front: Boolean) {
        if (!front) { val here = Trick.entries.filter { run[it] > 0 }; for ((i, t) in here.withIndex()) { val rank = i / 6; val spot = floatArrayOf(-2.55f, 2.55f, -3.75f, 3.75f, -1.5f, 1.5f)[i % 6]; val x = c + spot + rank * (if (spot > 0f) -.55f else .55f); val q = pulse[t.ordinal]; val hop = max(0f, sin(min(1f, q / .22f) * 3.1416f)) * .34f + cheer * abs(sin(time * 9f + i)) * .3f; val p = kit.picture("man${t.ordinal}"); val h = 2.15f - rank * .1f; val y = ui.low + 2.35f - rank * .75f; kit.draw(p, x, y + hop, h * p.regionWidth / p.regionHeight * if (spot > 0f) -1f else 1f, h, sin(time * 3f + i * 1.7f) * 4f, SHADOWED, 1f) }; return }
        val n = (ui.w / 1.15f).toInt() + 2; for (i in 0 until n) { val seed = i * 7919 % 13 / 13f; val x = (i - .5f) * 1.15f + seed * .4f; val r = .62f + seed * .26f; val up = cheer * abs(sin(time * 8f + i * 2.1f)) * .4f + max(0f, sin(run.now / run.beat * 3.1416f + i % 2 * 3.1416f)) * .07f; val y = ui.low * .4f + .12f + seed * .28f + up; kit.draw(kit.disc, x, y, r * 2, r * 2.1f, 0f, Ink.NIGHT); kit.box(x - r * 1.25f, y - 2.4f, r * 2.5f, 2f, Ink.NIGHT); when (i % 4) { 0 -> kit.draw(kit.disc, x, y + r * 1.05f, r * .62f, r * .62f, 0f, Ink.NIGHT); 1 -> { kit.box(x - r * .40f, y + r * .9f, r * .80f, r * .72f, Ink.NIGHT); kit.draw(kit.disc, x, y + r * 1.62f, r * .80f, r * .26f, 0f, Ink.NIGHT); kit.draw(kit.disc, x, y + r * .95f, r * 3.1f, r * .34f, 0f, Ink.NIGHT) }; 2 -> for (s in intArrayOf(-1, 1)) kit.draw(kit.disc, x + s * r * .75f, y + r * .75f, r * .6f, r * .6f, 0f, Ink.NIGHT) } }
    }
    /** The less light, the closer the dark. */
    private fun dark() {
        val l = if (run.phase == Phase.LOST) max(0f, light - done) else light; val p = kit.picture("dark"); val flick = 1 + .012f * sin(time * 17f) + .008f * sin(time * 29f) - gloom * .16f * abs(sin(time * 30f)); val s = (1.05f + 1.15f * l.pow(.8f)) * flick * if (run.phase == Phase.LOST) max(.5f, 1 - done * .4f) else 1f; val w = max(ui.w * 1.15f, ui.h * .62f) * s; val h = ui.h * .98f * s; val y = pad + 2.6f; val a = .55f + .33f * (1 - l)
        kit.draw(p, c, y, w, h, 0f, Color.WHITE, a); if (c - w / 2 > 0f) { kit.box(-1f, y - h / 2, c - w / 2 + 1f, h, EDGE, a); kit.box(c + w / 2, y - h / 2, ui.w - c - w / 2 + 1f, h, EDGE, a) }; if (y + h / 2 < ui.h + 1f) kit.box(-1f, y + h / 2, ui.w + 2f, ui.h + 1f - y - h / 2, EDGE, a); if (y - h / 2 > -1f) kit.box(-1f, -1f, ui.w + 2f, y - h / 2 + 1f, EDGE, a)
    }
    private fun sayings() {
        for ((k, s) in SIDES.withIndex()) if (judgedAgo[k] < .5f && judged[k].isNotEmpty()) { val t = judgedAgo[k] / .5f; val good = judged[k] == "얼쑤"; ui.title(judged[k], c + sign(s) * REACH, pad - 1.42f - t * .12f, (if (good) .74f else .58f) * if (t < .15f) 1.4f - t * 2.6f else 1f, if (good) Ink.PAPER else if (judged[k] == "좋다") Ink.CREAM else Ink.RED, alpha = min(1f, (1 - t) * 3f), shade = Ink.NIGHT) }
        if (row >= 5 && run.phase == Phase.PLAY && run.roll == null) { val pop = 1 + .28f * exp(-rowAgo * 16f); ui.title("$row", c, pad + 5.75f, 1.25f * pop, Ink.PAPER, shade = Ink.NIGHT, alpha = .95f); if (run.times > 1) ui.title("×${run.times}", c, pad + 4.88f, .62f, Ink.PAPER, shade = Ink.RED) }
        if (shoutAgo < 1.1f) { val t = shoutAgo / 1.1f; val z = if (t < .12f) .4f + t * 6f else 1.12f - min(.12f, (t - .12f) * 1.5f); ui.title(shout, c, pad + 7.2f, 1.35f * z, Ink.PAPER, alpha = min(1f, (1 - t) * 4f), shade = Ink.RED, within = ui.w - 1f) }
        if (counting && counted in 1..4 && run.phase == Phase.PLAY && held == null) { val f = (run.now % run.beat) / run.beat; ui.title(arrayOf("하나", "둘", "셋", "넷")[counted - 1], c, pad + 5.8f, 1.7f * (1.2f - .2f * min(1f, f * 4f)), Ink.PAPER, alpha = min(1f, (1 - f) * 3f), shade = Ink.RED) }
        if (hint.isNotEmpty()) { val w = min(9f, ui.w - .6f); val y = ui.low + 1.95f; ui.panel(c, y, w, 1.35f); ui.title(hint, c, y, .5f, Ink.DARK, within = w - 1f) }
    }
    private fun hud() {
        val y = ui.high - .72f; val low = run.light < .3f; val beatNow = if (low) .5f + .5f * sin(time * 10f) else 1f
        kit.lit { kit.draw(kit.picture("lamp"), .82f, y, 2.6f * (.5f + run.light * .6f), 2.6f * (.5f + run.light * .6f), 0f, Color.WHITE, .75f * light) }; ui.fit("gear0", .82f, y, .98f, .98f, turn = if (low) sin(time * 22f) * 6f else 0f)
        val w = 3.1f; val x = 1.5f; kit.plate(x, y - .2f, w, .4f, .2f, Ink.NIGHT, .8f); if (light > .02f) kit.plate(x + .06f, y - .14f, max(.28f, (w - .12f) * light), .28f, .14f, if (low) Ink.RED else Ink.GOLD, beatNow)
        ui.title(commas(run.score), ui.w - 1.75f, y, .74f, Ink.PAPER, Align.right, shade = Ink.NIGHT, within = 3.2f)
        // The string of lanterns: high spirits.
        val n = 9; val y1 = ui.high - 1.55f; val part = if (run.fever) (run.feverUntil - run.now) / (run.feverUntil - run.feverFrom) else run.spirit; val lantern = kit.picture("lantern");
        fun sag(u: Float) = y1 - .42f * 4 * u * (1 - u)
        var px = .2f; var py = sag(0f); for (i in 1..24) { val u = i / 24f; val qx = .2f + (ui.w - .4f) * u; val qy = sag(u); kit.line(px, py, qx, qy, .045f, Ink.DARK); px = qx; py = qy }
        for (i in 0 until n) { val u = (i + .5f) / n; val lx = .2f + (ui.w - .4f) * u; val on = (part * n - i).coerceIn(0f, 1f); val h = .82f; val swing = sin(time * 2.4f + i) * 5f * (1 + lit); val ly = sag(u) - .38f; if (on > .05f) kit.lit { kit.draw(kit.picture("lamp"), lx, ly, 1.7f, 1.7f, 0f, Color.WHITE, on * (.55f + .25f * lit * sin(time * 12f + i))) }; kit.draw(lantern, lx, ly, h * lantern.regionWidth / lantern.regionHeight, h, swing, if (on > .5f) Color.WHITE else UNLIT, 1f) }
        kit.plate(c - 2.7f, ui.low + .16f, 5.4f, .98f, .2f, Ink.NIGHT); ui.words("${run.round}번째 마당 · ${Words.name(run.jangdan)}", c, ui.low + .78f, .36f, Ink.CREAM); val go = (run.now / run.end).coerceIn(0f, 1f); kit.box(c - 1.8f, ui.low + .36f, 3.6f, .08f, Ink.CARD, .8f); kit.box(c - 1.8f, ui.low + .36f, 3.6f * go, .08f, Ink.GOLD)
    }
    private companion object { const val REACH = 3.2f; val SIDES = listOf(Side.LEFT, Side.RIGHT); val SHADOWED = Color.valueOf("8A5A44"); val UNLIT = Color.valueOf("5C3A30"); val EDGE = Color(16 / 255f, 8 / 255f, 8 / 255f, 1f) }
}
