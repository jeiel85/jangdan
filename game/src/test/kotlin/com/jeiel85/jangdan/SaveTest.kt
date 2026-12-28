package com.jeiel85.jangdan

import com.jeiel85.jangdan.core.*
import com.jeiel85.jangdan.view.Words
import org.junit.Assert.*
import org.junit.Test

class SaveTest {
    private val full = "3;48700;7;9;314;1,0,2,1,0;1,1,0,0,0,0;1;41,12,8,0,17,3,0,22,5,0,1,2;63"
    @Test fun `what is written is read again`() { val s = Save(full); assertEquals(full, s.line); assertEquals(48700, s.best); assertEquals(7, s.rounds); assertEquals(314, s.coins); assertEquals(63, s.row); assertEquals(2, s[Gear.BELL]); assertEquals(Drum.PINE, s.drum); assertTrue(s.has(Drum.PINE)); assertEquals(41, s.met[Trick.SOE.ordinal]) }
    @Test fun `nonsense begins anew`() { val new = Save().line; for (l in listOf("", "3", "1;2;0,0,0,0", full.replace("3;48700", "3;-1"), full.replace("1,0,2,1,0", "9,0,2,1,0"), full.replace(";1;41", ";2;41"), full.replace("1,1,0,0,0,0", "0,1,0,0,0,0"), full.dropLast(3), "$full;1")) assertEquals(l, new, Save(l).line) }
    @Test fun `gear is bought step by step`() { val s = Save(); assertFalse(s.buy(Gear.OIL)); s.earn(1000); assertTrue(s.buy(Gear.OIL)); assertEquals(1000 - Gear.OIL.cost(0), s.coins); assertTrue(s.buy(Gear.OIL)); assertTrue(s.buy(Gear.OIL)); assertFalse(s.buy(Gear.OIL)); assertEquals(3, s[Gear.OIL]) }
    @Test fun `a drum is bought once and used`() { val s = Save(); s.use(Drum.BRONZE); assertEquals(Drum.PAULOWNIA, s.drum); s.earn(600); assertTrue(s.buy(Drum.BRONZE)); assertEquals(Drum.BRONZE, s.drum); assertEquals(0, s.coins); assertFalse(s.buy(Drum.BRONZE)); s.use(Drum.PAULOWNIA); assertEquals(Drum.PAULOWNIA, s.drum) }
    @Test fun `only more is a record`() { val s = Save(); assertFalse(s.note(100, 2, 9)); assertFalse(s.note(100, 1, 12)); assertTrue(s.note(101, 1, 3)); assertEquals(101, s.best); assertEquals(2, s.rounds); assertEquals(12, s.row); assertEquals(3, s.runs) }
    @Test fun `wiping forgets all`() { val s = Save(full); s.wipe(); assertEquals(Save().line, s.line) }
    @Test fun `gear and drum count in a run`() { val g = IntArray(Gear.entries.size); g[Gear.GUIDE.ordinal] = 2; g[Gear.BELL.ordinal] = 1; val r = Run(5, g, Drum.CLAY); assertEquals(3, r.tricks.sum()); assertTrue(r[Trick.SOGO] >= 1); assertEquals(.22f, r.spirit, 0f); assertTrue(r.events.isEmpty()) }
    @Test fun `ads leave room between them`() { val b = Breaks(2, 1000); assertFalse(b.due(5000)); b.finished(); assertFalse(b.due(5000)); b.finished(); assertTrue(b.due(5000)); b.shown(5000); b.finished(); b.finished(); assertFalse(b.due(5500)); assertTrue(b.due(6001)) }

    @Test fun `a run goes on just as it stood`() {
        var rests = 0; var lost = 0; var fevers = 0; var rolls = 0
        for (seed in 1..9) {
            val r = Run(seed, IntArray(Gear.entries.size) { minOf(seed % 3, Gear.entries[it].most) }, Drum.entries[seed % Drum.entries.size], first = seed % 2 == 0); val who = Player(if (seed % 3 == 0) Bot.CASUAL else Bot.SKILLED, seed); var n = 0
            fun Run.beats() = notes.map { listOf(it.id, it.at, it.side, it.sort, it.pitch, it.bar, it.until, it.call, it.mark, it.taps) }
            fun same(): Run {
                val q = Run.read(r.line)!!; assertEquals(r.line, q.line); assertEquals(r.beats(), q.beats()); assertEquals(r.phase, q.phase); assertEquals(r.fever, q.fever); assertEquals(r.times, q.times); assertEquals(r.good, q.good, 0f); assertEquals(r.great, q.great, 0f); for (t in Trick.entries) assertEquals(r[t], q[t])
                assertEquals("the same dice every time", q.offers(), Run.read(r.line)!!.offers()); return Run.read(r.line)!!
            }
            while (!r.lost && r.round < 9 && n++ < 60_000) {
                if (r.phase == Phase.REST) { rests++; same(); r.offers().firstOrNull()?.let(r::add); val q = same(); r.next(); q.next(); assertEquals(r.line, q.line); assertEquals(r.beats(), q.beats()) }
                who.step(r, 8f); r.step(8f); r.events.clear(); if (n % 97 == 0) { if (r.fever) fevers++; if (r.notes.any { it.taps > 0 && it.mark == Mark.NONE }) rolls++; same() }
            }
            if (r.lost) { lost++; val q = same(); q.revive(); assertEquals(Phase.PLAY, q.phase); assertEquals(.65f, q.light, 0f) }
        }
        assertTrue("rests $rests", rests > 20); assertTrue("lost $lost", lost > 2); assertTrue("fevers $fevers", fevers > 5); assertTrue("rolls $rolls", rolls > 1)
    }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).also { repeat(900) { _ -> it.step(8f) } }.line; assertNotNull(Run.read(good)); val p = good.split(";"); assertTrue(p[22], p[22].isNotEmpty())
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(2, "9"), with(2, "1"), with(2, "2"), with(3, "0"), with(4, "-1"), with(12, "2"), with(14, "99"), with(15, "NaN"), with(15, "-1"), with(15, "999999"), with(16, "0"), with(16, "1.5"), with(17, "2"), with(20, "0"), with(20, p[20].replaceFirst("0", "99")), with(21, p[21] + ",0"), with(22, "9999,1,0,0"), with(22, "1,99,0,0"), with(22, "1,1"))) assertNull(bad, Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Tally): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Tally.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Tally.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Tally.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        val more = Goals("1;${p[1]};${p[2]};999999,${p[3].split(",").drop(1).joinToString(",")}"); assertEquals("asked for less than it was", a.need - 1, more.far(0)); assertFalse(more.has(a))
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }
}
