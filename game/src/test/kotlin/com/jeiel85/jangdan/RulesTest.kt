package com.jeiel85.jangdan

import com.jeiel85.jangdan.core.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class RulesTest {
    private fun with(vararg t: Trick) = IntArray(Trick.entries.size).also { a -> t.forEach { a[it.ordinal]++ } }
    /** Goes to this moment, `then` being asked at every step. */
    private fun Run.to(ms: Float, then: () -> Unit = {}) { while (now < ms && phase == Phase.PLAY) { step(1f); then() } }
    /** Plays everything perfectly. */
    private fun Run.perfect(until: Float = end + 1f, off: Float = 0f) { val left = notes.filter { it.sort != Sort.CAT && it.sort != Sort.ROLL }.toMutableList(); to(until) { while (left.isNotEmpty() && left[0].at + off <= now) { val n = left.removeAt(0); strike(n.side, n.at + off) } } }

    @Test fun `every bar fits its rhythm`() { for (j in Jangdan.entries) for (b in j.bars.flatten()) { assertEquals("$j $b", j.steps, b.length); assertTrue(b.all { it in "DKT." }); assertTrue(b[0] == 'D' || b[0] == 'K') } }
    @Test fun `a round is written in order, on its steps, and the same for the same seed`() {
        for (round in 1..16) for (seed in 1..20) { val a = Rules.write(round, seed); val b = Rules.write(round, seed); assertEquals(a.map { listOf(it.at, it.side, it.sort, it.pitch) }, b.map { listOf(it.at, it.side, it.sort, it.pitch) }); val step = Rules.beat(round) / Rules.jangdan(round).split
            assertTrue(a.size > 12); assertTrue(a[0].at >= 4 * Rules.beat(round) - 1); assertTrue(a.zipWithNext().all { (x, y) -> y.at > x.at }); for (n in a) { val k = n.at / step; assertEquals(k, Math.round(k).toFloat(), .02f); assertTrue(n.until < Rules.end(round)); assertTrue(n.pitch in 0..9) }
            // One thumb never has to strike twice within a seventh of a second.
            for (s in listOf(Side.LEFT, Side.RIGHT)) { val mine = a.filter { it.sort != Sort.ROLL && (it.side == s || it.side == Side.BOTH) }; assertTrue("$round $seed", mine.zipWithNext().all { (x, y) -> y.at - x.at > 140f }) } }
    }
    @Test fun `the chief shows a bar before it is asked for`() { val a = Rules.write(4, 3); assertTrue(a.all { it.sort != Sort.CAT && it.sort != Sort.ROLL }); for (n in a) { assertEquals(n.at - 4 * Rules.beat(4), n.call, .01f); assertEquals(1, n.bar % 2) } }
    @Test fun `on the beat everything is perfect`() { for (seed in 1..6) { val r = Run(seed); for (k in 1..5) { r.perfect(); assertEquals(Phase.REST, r.phase); assertEquals(r.hits, r.greats); assertEquals(1f, r.light, 0f); r.next() } } }
    @Test fun `a little off is good, far off is missed`() { val a = Run(2); a.perfect(off = 80f); assertEquals(0, a.greats); assertTrue(a.hits > 10); assertEquals(Phase.REST, a.phase); val b = Run(2); val n = b.notes.first { it.side != Side.BOTH }; b.to(n.at + 200f) { if (b.now == n.at + 150f) b.strike(n.side) }; assertEquals(Mark.MISS, n.mark) }
    @Test fun `both hands are needed, and they may come one after the other`() {
        val a = Run(1); val n = a.notes.first { it.side == Side.BOTH }; a.to(n.at); a.strike(Side.LEFT); assertEquals(Mark.NONE, n.mark); a.to(n.at + 40f); a.strike(Side.RIGHT); assertEquals(Mark.GREAT, n.mark)
        val b = Run(1); val m = b.notes.first { it.side == Side.BOTH }; b.to(m.at); b.strike(Side.LEFT); b.to(m.at + 250f); assertEquals(Mark.GOOD, m.mark); assertEquals(5, b.score)
    }
    @Test fun `the wrong side does not count`() { val r = Run(1); val n = r.notes.first { it.side == Side.LEFT }; r.perfect(n.at - 10f); val had = r.hits; val lit = r.light; r.to(n.at); r.strike(Side.RIGHT); assertEquals(had, r.hits); assertEquals(Mark.NONE, n.mark); assertTrue(r.light < lit) }
    @Test fun `a mistake breaks the row and dims the light, unless somebody helps`() {
        fun after(vararg t: Trick): Run { val r = Run(4, tricks = with(*t)); val n = r.notes.filter { it.sort != Sort.CAT }[9]; val left = r.notes.filter { it !== n && it.sort != Sort.CAT && it.at < n.at }.toMutableList(); r.to(n.at + 200f) { while (left.isNotEmpty() && left[0].at <= r.now) { val m = left.removeAt(0); r.strike(m.side, m.at) } }; assertEquals(Mark.MISS, n.mark); return r }
        val a = after(); assertEquals(0, a.row); assertTrue(a.light < .92f); assertEquals(1f, after(Trick.BEONA).light, 0f); assertEquals(4, after(Trick.EOREUM).row)
    }
    @Test fun `a cat is let by`() { val seed = (1..60).first { s -> Rules.write(2, s).any { it.sort == Sort.CAT } }; val r = Run(seed); r.skip(2); val c = r.notes.first { it.sort == Sort.CAT }; r.perfect(c.at + 250f); assertEquals(Mark.BY, c.mark); val q = Run(seed); q.skip(2); val d = q.notes.first { it.sort == Sort.CAT }; q.perfect(d.at - 5f); q.to(d.at); q.strike(d.side); assertEquals(Mark.MISS, d.mark); assertEquals(0, q.row) }
    @Test fun `in high spirits any side will do`() { val r = Run(6); while (r.events.none { it is Event.Fever } && r.round < 8) { r.perfect(); if (r.events.none { it is Event.Fever }) { r.events.clear(); r.next() } }; assertTrue(r.events.any { it is Event.Fever })
        val q = Run(6, IntArray(Gear.entries.size).also { it[Gear.BELL.ordinal] = 3 }); val left = q.notes.toMutableList(); q.to(q.end - 1f) { while (left.isNotEmpty() && left[0].at <= q.now) { val n = left.removeAt(0); if (q.fever) q.strike(Side.LEFT, n.at) else q.strike(n.side, n.at) } }; assertTrue(q.events.any { it is Event.Fever }); assertTrue(q.events.none { it is Event.Miss }) }
    @Test fun `wild drumming counts every stroke`() { val r = Run(3); r.skip(2); val n = r.notes.first { it.sort == Sort.ROLL }; r.perfect(n.at); var k = 0; r.to(n.until + 100f) { if (r.now < n.until && r.now.toInt() % 100 == 0) { r.strike(Side.LEFT); k++ } }; assertTrue(k > 10); assertEquals(k, n.taps); assertTrue(r.events.any { it is Event.Rolled && it.count == k }) }
    @Test fun `after a pause a bar is counted before the next beat`() { val r = Run(3); val n = r.notes[6]; r.perfect(n.at - 30f); r.back(); val first = r.notes.first { it.mark == Mark.NONE }; assertTrue(first.at - r.now >= r.bar - 1f); assertTrue(first.at - r.now <= 2 * r.bar + 1f); val had = r.hits; r.perfect(); assertTrue(r.hits > had) }
    @Test fun `without a stroke the light goes out, and once it is lit again`() { val r = Run(3); r.to(r.end + 1f); assertEquals(Phase.LOST, r.phase); r.revive(); assertEquals(Phase.PLAY, r.phase); assertEquals(.65f, r.light, 0f); assertTrue(r.notes.first { it.mark == Mark.NONE }.at > r.now + r.bar - 1f) }

    @Test fun `better players come farther`() {
        fun median(b: Bot, runs: Int): Int { val all = (1..runs).map { Player(b, it).play(Run(it * 31), 40) }.sorted(); println("bal $b ${all.first()} ${all[runs / 4]} ${all[runs / 2]} ${all[runs * 3 / 4]} ${all.last()}"); return all[runs / 2] }
        val m = median(Bot.MASH, 40); val c = median(Bot.CASUAL, 60); val s = median(Bot.SKILLED, 40); assertTrue("$m $c $s", m in 0..1 && c in 3..6 && s in 9..18)
    }
}
