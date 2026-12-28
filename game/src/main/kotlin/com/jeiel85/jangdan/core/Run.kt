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
    private var dice = Random(seed + 1)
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
    /** How many of the masked dancers there were when this round was written. */
    private var masks = 0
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

    private fun open() { masks = this[Trick.MASK]; notes = Rules.write(round, seed, 1 + .8f * masks, first); now = 0f; feverFrom = -1f; feverUntil = -1f; spared = this[Trick.BEONA]; slips = 0; told = spirit >= 1f }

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

    /** The run as it stands, as one line: what is left of it when the system closes the game. The beats are not in it, only which of them are over: the same round can be written again. */
    val line: String get() = (listOf(1, seed, phase.ordinal, round, row, bestRow, score, coins, greats, hits, spared, slips, if (told) 1 else 0, if (first) 1 else 0, masks) + listOf(now, light, spirit, feverFrom, feverUntil) + listOf(gear, tricks).map { it.joinToString(",") } +
        notes.filter { it.mark != Mark.NONE || it.taps > 0 }.joinToString("/") { "${it.id},${it.mark.ordinal},${it.taps},${it.gone}" }).joinToString(";")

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

    companion object {
        /** The run that wrote this line; null where the line makes no sense. */
        fun read(line: String): Run? {
            val p = line.split(";"); if (p.size != 23 || p[0] != "1") return null
            fun numbers(l: List<String>): List<Int>? { return l.map { it.toIntOrNull() ?: return null } }
            val n = numbers(p.subList(1, 15)) ?: return null; val f = p.subList(15, 20).map { it.toFloatOrNull()?.takeIf { v -> v.isFinite() } ?: return null }; val phase = Phase.entries.getOrNull(n[1]) ?: return null
            val gear = numbers(p[20].split(",")) ?: return null; val tricks = numbers(p[21].split(",")) ?: return null
            if (gear.size != Gear.entries.size || Gear.entries.any { gear[it.ordinal] !in 0..it.most } || tricks.size != Trick.entries.size || Trick.entries.any { tricks[it.ordinal] !in 0..it.most + 1 }) return null
            if (n[2] !in 1..500 || n.drop(3).any { it < 0 } || n[11] > 1 || n[12] > 1 || n[13] > Trick.MASK.most + 1 || f[0] !in 0f..Rules.end(n[2]) + 1000f || f[1] !in 0f..1f || (f[1] == 0f) != (phase == Phase.LOST) || f[2] !in 0f..1f || (phase == Phase.REST) != (f[0] >= Rules.end(n[2]))) return null
            // (Dice of its own from here on, the same every time this line is read.)
            val r = Run(n[0], gear.toIntArray(), Drum.PAULOWNIA, IntArray(Trick.entries.size), n[12] == 1); r.dice = Random(line.hashCode()); r.round = n[2]; tricks.forEachIndexed { i, v -> r.tricks[i] = v }; r.masks = n[13]
            r.notes = Rules.write(r.round, r.seed, 1 + .8f * r.masks, r.first); val by = r.notes.associateBy { it.id }
            if (p[22].isNotEmpty()) for (t in p[22].split("/")) { val w = t.split(","); if (w.size != 4) return null; val i = numbers(w.subList(0, 3)) ?: return null; val note = by[i[0]] ?: return null; note.mark = Mark.entries.getOrNull(i[1]) ?: return null; note.taps = i[2].takeIf { it in 0..999 } ?: return null; note.gone = w[3].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null }
            r.phase = phase; r.row = n[3]; r.bestRow = n[4]; r.score = n[5]; r.coins = n[6]; r.greats = n[7]; r.hits = n[8]; r.spared = n[9]; r.slips = n[10]; r.told = n[11] == 1
            r.now = f[0]; r.light = f[1]; r.spirit = f[2]; r.feverFrom = f[3]; r.feverUntil = f[4]; r.events.clear(); return r
        }
    }
}
