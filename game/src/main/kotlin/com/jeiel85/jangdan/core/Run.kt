package com.jeiel85.jangdan.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Phase { PLAY, /** Between two rounds: somebody may join. */ REST, LOST }

/** What happened, for whoever shows it. */
sealed class Event {
    /** The drum sounds, whether it was right or not. */
    class Drum(val side: Side) : Event()
    class Hit(val n: Note, val great: Boolean, val gain: Int) : Event()
    class Miss(val n: Note, val spared: Boolean) : Event()
    /** A cat was let by. */
    class By(val n: Note) : Event()
    class Scratch(val n: Note) : Event()
    class Tap(val n: Note, val count: Int) : Event()
    class Rolled(val n: Note, val count: Int, val gain: Int) : Event()
    /** Every ten in a row. */
    class Row(val row: Int) : Event()
    object Full : Event()
    class Fever(val until: Float) : Event()
    object Calm : Event()
    class Cleared(val round: Int, val gain: Int, val clean: Boolean) : Event()
    object Lost : Event()
}

/** A performance: round after round, as long as the lantern burns. Time (`now`) is in milliseconds since the round began. */
class Run(private val seed: Int, private val gear: IntArray = IntArray(Gear.entries.size), drum: Drum = Drum.PAULOWNIA, val tricks: IntArray = IntArray(Trick.entries.size), /** Somebody who never played: the first round begins with one thing at a time, and mistakes cost half. */ private val first: Boolean = false) {
    private val dice = Random(seed + 1)
    var phase = Phase.PLAY; private set
    var round = 1; private set
    var notes = emptyList<Note>(); private set
    var now = 0f; private set
    var light = 1f; private set
    var spirit = 0f; private set
    /** High spirits last until then; they begin with a bar. */
    var feverFrom = -1f; private set
    var feverUntil = -1f; private set
    var row = 0; private set
    var bestRow = 0; private set
    var score = 0; private set
    var coins = 0; private set
    var greats = 0; private set
    var hits = 0; private set
    private var spared = 0; private var slips = 0; private var told = false
    val events = ArrayList<Event>()
    /** How much later than they happen touches are told, beyond the usual (a phone whose sound comes late). */
    var slack = 0f

    init { drum.trick?.let { tricks[it.ordinal]++ }; repeat(gear[Gear.GUIDE.ordinal]) { offers().firstOrNull()?.let(::add) }; spirit = .22f * gear[Gear.BELL.ordinal]; open() }
    operator fun get(t: Trick) = tricks[t.ordinal]
    val lost get() = phase == Phase.LOST
    val place get() = Rules.place(round)
    val jangdan get() = Rules.jangdan(round)
    val chief get() = Rules.chief(round)
    val beat get() = Rules.beat(round)
    val bar get() = beat * 4
    val end get() = Rules.end(round)
    val fever get() = now >= feverFrom && now < feverUntil
    val great get() = Rules.GREAT + 9f * this[Trick.SOGO]
    val good get() = Rules.GOOD + 5f * gear[Gear.SKIN.ordinal]
    val most get() = 5 + 2 * this[Trick.PIRI]
    val times get() = Rules.times(row, most) * if (fever) 2 else 1
    /** The wild drumming that goes on now, if any. */
    val roll get() = notes.firstOrNull { it.sort == Sort.ROLL && it.mark == Mark.NONE && now > it.at - 150f }

    private fun open() { notes = Rules.write(round, seed, 1 + .8f * this[Trick.MASK], first); now = 0f; feverFrom = -1f; feverUntil = -1f; spared = this[Trick.BEONA]; slips = 0; told = spirit >= 1f }

    fun step(ms: Float) {
        if (phase != Phase.PLAY) return; val was = fever; now += ms
        for (n in notes) { if (n.mark != Mark.NONE) continue; if (n.at > now + 400f) break
            when {
                n.sort == Sort.ROLL -> if (now > n.until + Rules.LATE + slack) { n.mark = Mark.GREAT; n.gone = now; val gain = n.taps * (6 + 4 * this[Trick.LION]) * min(3, Rules.times(row, most)); score += gain; coins += n.taps / 8 * this[Trick.LION]; shine(.004f * n.taps * (1 + .5f * this[Trick.LION])); fill(.008f * n.taps); events += Event.Rolled(n, n.taps, gain) }
                n.half != null -> if (now > n.halfAt + Rules.HANDS + Rules.LATE + slack) { score += 5 * times; land(n, false, 5 * times) }
                now > n.at + good + Rules.LATE + slack -> if (n.sort == Sort.CAT) { n.mark = Mark.BY; n.gone = now; score += 10 * times; fill(.03f); events += Event.By(n) } else miss(n)
            }
            if (phase != Phase.PLAY) return }
        if (spirit >= 1f && feverUntil < now && feverFrom < now) { feverFrom = (kotlin.math.floor(now / bar) + 1) * bar; if (feverFrom < end - bar) { feverUntil = feverFrom + beat * (8 + 4 * this[Trick.SANGMO]) } else feverFrom = Float.MAX_VALUE }
        if (fever && !was) { spirit = 0f; told = false; if (this[Trick.SPARKS] > 0) shine(.18f); events += Event.Fever(feverUntil) } else if (was && !fever) events += Event.Calm
        if (now >= end) { phase = Phase.REST; val clean = slips == 0; val gain = 100 * round + if (clean) 300 else 0; score += gain; coins += if (clean) 6 else 0; shine(.30f + .15f * this[Trick.CAKES]); events += Event.Cleared(round, gain, clean) }
    }
    private fun shine(n: Float) { light = min(1f, light + n) }
    private fun fill(n: Float) { if (fever) return; spirit = min(1f, spirit + n * (1 + .25f * this[Trick.SOE])); if (spirit >= 1f && !told) { told = true; events += Event.Full } }

    /** One hand on the drum at this moment. */
    fun strike(side: Side, at: Float = now) {
        if (side == Side.BOTH) { strike(Side.LEFT, at); strike(Side.RIGHT, at); return }
        events += Event.Drum(side); if (phase != Phase.PLAY) return
        roll?.let { if (at <= it.until + Rules.LATE) { it.taps++; events += Event.Tap(it, it.taps); return } }
        val wild = at >= feverFrom && at < feverUntil
        for (n in notes) {
            if (n.mark != Mark.NONE || n.sort == Sort.ROLL || n.sort == Sort.CAT || n.at < at - good - Rules.LATE) continue; if (n.at > at + good) break; val off = abs(at - n.at); if (off > good) continue
            if (n.side == Side.BOTH && !wild) { if (n.half == null) { n.half = side; n.halfAt = at; n.off = off; return }; if (n.half == side) continue; if (at - n.halfAt > Rules.HANDS) continue; val great = max(off, n.off) <= this.great; val gain = (if (great) 20 else 10) * (1 + this[Trick.BUK]) * times; score += gain; land(n, great, gain); return }
            if (n.side == side || wild) { val great = off <= this.great; val gain = (if (great) 10 else 5) * times; score += gain; land(n, great, gain); return }
        }
        val cat = notes.firstOrNull { it.mark == Mark.NONE && it.sort == Sort.CAT && it.side == side && abs(at - it.at) < 95f }
        if (cat != null) { cat.mark = Mark.MISS; cat.gone = at; events += Event.Scratch(cat); slip(cat); return }
        // (A beat that is not there costs a little: drumming without listening does not carry one through.)
        light -= .014f; if (light <= 0f) over()
    }
    private fun land(n: Note, great: Boolean, gain: Int) {
        n.mark = if (great) Mark.GREAT else Mark.GOOD; n.gone = now; hits++; if (great) greats++; row++; bestRow = max(bestRow, row); shine(if (great) .011f else .004f); if (great && this[Trick.JING] > 0 && abs(n.at % bar) < 2f) shine(.022f * this[Trick.JING]); fill(if (great) .021f else .010f); if (n.sort == Sort.GOLD) coins += 3
        events += Event.Hit(n, great, gain); if (row % 10 == 0) events += Event.Row(row)
    }
    private fun miss(n: Note) { n.mark = Mark.MISS; n.gone = now; if (spared > 0) { spared--; slips++; events += Event.Miss(n, true); return }; events += Event.Miss(n, false); slip(n) }
    private fun slip(n: Note) { slips++; row = if (this[Trick.EOREUM] > 0) row / 2 else 0; light -= Rules.loss(round) * (if (first && round == 1) .5f else 1f) * (if (n.side == Side.BOTH) 1.15f else 1f) * (1 - .07f * gear[Gear.OIL.ordinal]); if (light <= 0f) over() }
    private fun over() { light = 0f; phase = Phase.LOST; events += Event.Lost }

    /** Three who could still join. */
    fun offers(): List<Trick> = Trick.entries.filter { this[it] < it.most }.shuffled(dice).take(3)
    fun add(t: Trick) { if (this[t] < t.most) tricks[t.ordinal]++ }
    fun next() { if (phase != Phase.REST) return; round++; phase = Phase.PLAY; open() }
    /** After a pause or a new start: goes back to a bar before the first beat that is still to come, so that it can be counted in. */
    fun back() { val n = notes.firstOrNull { it.mark == Mark.NONE } ?: return; val from = kotlin.math.floor(n.at / bar) * bar - bar; if (from < now) { for (o in notes) if (o.mark == Mark.NONE) o.half = null; now = max(0f, from) } }
    /** The lantern is lit again. */
    fun revive() { if (phase != Phase.LOST) return; phase = Phase.PLAY; light = .65f; back() }
    /** Begins at a later round (for pictures and tests). */
    fun skip(to: Int) { round = to; light = 1f; open() }
}
