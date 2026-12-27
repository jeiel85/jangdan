package com.jeiel85.jangdan

import com.jeiel85.jangdan.core.*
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
}
