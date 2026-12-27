package com.jeiel85.jangdan

import com.jeiel85.jangdan.core.*
import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    /** The first note of a piece that is a stroke of one kind. */
    private fun Piece.first(stroke: Int) = notes.indexOfFirst { it.stroke == stroke }

    @Test fun `every rhythm's patterns fill its round, begin with both heads, and can be played with two thumbs`() {
        assertEquals(listOf("세마치", "자진모리", "굿거리", "휘모리"), JANGDAN.map { it.name })
        for (j in JANGDAN) {
            for (p in listOf(j.plain, j.turned)) { assertEquals(j.name, j.cells, p.length); assertEquals('D', p[0]); assertTrue(p.all { it in "DKT-" }) }
            assertNotEquals(j.plain, j.turned); assertTrue("the turned one has more in it", j.turned.count { it != '-' } > j.plain.count { it != '-' })
            assertEquals(j.cells * j.cell, j.round); assertEquals(j.split * j.cell, j.beat)
            // A round to come in on is at least as long as a stroke is on its way: the first stroke is seen from the very top.
            assertTrue(j.round >= FALL); assertTrue("a piece is about half a minute", j.length in 28_000..42_000)
            val notes = chart(j); assertEquals(notes.map { it.at }.sorted(), notes.map { it.at }); assertEquals(j.round, notes.first().at); assertTrue(notes.last().at < j.length - TAIL)
            assertEquals((0 until j.rounds).sumOf { (if (j.turns(it)) j.turned else j.plain).count { c -> c != '-' } }, notes.size)
            // No head is wanted twice within reach of one stroke: what a stroke is for is never in doubt when it is on time.
            for (side in listOf(KUNG, DEOK)) notes.filter { it.stroke and side != 0 }.zipWithNext { a, b -> assertTrue("${j.name}: ${b.at - a.at}", b.at - a.at >= 200 && b.at - a.at > 2 * FINE) }
        }
        val j = JANGDAN[1]; assertEquals(listOf(3, 7, 11, 12, 13), (0 until j.rounds).filter { j.turns(it) })
        // The fourth round of a piece is the turned pattern, note for note.
        val fourth = chart(j).filter { it.at in 4 * j.round until 5 * j.round }; assertEquals(j.turned.filter { it != '-' }.map { stroke(it) }, fourth.map { it.stroke })
        assertEquals(j.turned.indices.filter { j.turned[it] != '-' }.map { 4 * j.round + it * j.cell }, fourth.map { it.at })
    }

    @Test fun `a pattern is called out beat by beat`() {
        assertEquals("덩 / 덩 덕 / 쿵 덕", words(JANGDAN[0].plain, 3)); assertEquals("덩 / 쿵 / 쿵 덕 / 쿵", words(JANGDAN[1].plain, 3))
        assertEquals("덩 / 덕 / 쿵 덕 / 쿵", words(JANGDAN[3].plain, 2)); assertEquals("덩 덕 / - / 쿵", words("D-T---K--", 3))
        assertEquals(DEONG, KUNG or DEOK); assertEquals(listOf(DEONG, KUNG, DEOK, 0), "DKT-".map { stroke(it) })
    }

    @Test fun `a stroke on its time is fine, a little off is near, and too far off meets nothing`() {
        for ((away, fate, flag) in listOf(Triple(0, FINELY, FINE_ONE), Triple(FINE, FINELY, FINE_ONE), Triple(-FINE, FINELY, FINE_ONE), Triple(FINE + 1, NEARLY, NEAR_ONE), Triple(-NEAR, NEARLY, NEAR_ONE), Triple(NEAR, NEARLY, NEAR_ONE))) {
            val p = Piece(0); val i = p.first(KUNG)
            // (What comes before it is let go by first: the strokes that want the left head are lost by then. The right-head one just before it may still be
            // within reach, and is lost as time goes on, which the stroke also says; so only what the stroke itself did is looked at.)
            p.pass(p.notes[i].at - NEAR - 1); assertTrue((0 until i).filter { p.notes[it].stroke and KUNG != 0 }.all { p.fate[it] == LOST })
            assertEquals("$away", flag, p.strike(KUNG, p.notes[i].at + away) and (FINE_ONE or NEAR_ONE or HALF or STRAY)); assertEquals(fate, p.fate[i]); assertEquals(i, p.last); assertEquals(1, p.row); assertEquals(if (fate == FINELY) 2 else 1, p.score)
        }
        for (away in listOf(-NEAR - 1, NEAR + 1)) {
            val p = Piece(0); val i = p.first(KUNG); p.pass(p.notes[i].at - NEAR - 1)
            val did = p.strike(KUNG, p.notes[i].at + away); assertTrue("$away", did and STRAY != 0); assertEquals(1, p.stray); assertEquals(0, p.score)
            assertEquals(if (away < 0) AHEAD else LOST, p.fate[i])
        }
    }

    @Test fun `a note of both heads wants both, and is as fine as the worse of the two`() {
        val at = Piece(0).notes[0].at; assertEquals(DEONG, Piece(0).notes[0].stroke)
        var p = Piece(0); assertEquals(HALF, p.strike(KUNG, at - 10)); assertEquals(AHEAD, p.fate[0]); assertEquals(KUNG, p.struck(0)); assertEquals(0, p.row)
        assertEquals(FINE_ONE, p.strike(DEOK, at + 30)); assertEquals(FINELY, p.fate[0]); assertEquals(1, p.row); assertEquals(2, p.score)
        // One of the two late: the whole stroke is only near.
        p = Piece(0); assertEquals(HALF, p.strike(DEOK, at)); assertEquals(NEAR_ONE, p.strike(KUNG, at + FINE + 20)); assertEquals(NEARLY, p.fate[0]); assertEquals(1, p.score)
        // The same head twice is not both: the second meets nothing.
        p = Piece(0); assertEquals(HALF, p.strike(KUNG, at)); assertEquals(STRAY, p.strike(KUNG, at + 20)); assertEquals(AHEAD, p.fate[0]); assertEquals(1, p.stray)
        // Only one head in time: lost when its time is past.
        assertEquals(0, p.pass(at + NEAR)); assertEquals(LOST_ONE, p.pass(at + NEAR + 1)); assertEquals(LOST, p.fate[0]); assertEquals(1, p.lost); assertEquals(0, p.score)
    }

    @Test fun `the wrong head meets nothing, breaks the row and leaves the note to be played`() {
        val p = Piece(0); val j = p.jangdan
        // 덩 / 덩 덕 / 쿵 덕: the first two played, then the left head where the right is wanted.
        for (i in 0..1) { p.strike(KUNG, p.notes[i].at); p.strike(DEOK, p.notes[i].at) }; assertEquals(2, p.row); assertEquals(DEOK, p.notes[2].stroke)
        assertEquals(STRAY, p.strike(KUNG, p.notes[2].at)); assertEquals(0, p.row); assertEquals(2, p.longest); assertEquals(AHEAD, p.fate[2])
        assertEquals(FINE_ONE, p.strike(DEOK, p.notes[2].at + 5)); assertEquals(1, p.row); assertEquals(6, p.score); assertEquals(j.round + 5 * j.cell, p.notes[2].at)
        // A stroke that comes after a note's time is past says both: that note is lost, and what the stroke itself was for. Which note was lost and which was struck are kept apart.
        assertEquals(LOST_ONE or FINE_ONE, p.strike(DEOK, p.notes[4].at)); assertEquals(3, p.dropped); assertEquals(4, p.last); assertEquals(LOST, p.fate[3]); assertEquals(FINELY, p.fate[4]); assertEquals(1, p.row)
    }

    @Test fun `of two notes near a stroke the earlier one is played, and one that is passed over is lost in its turn`() {
        val p = Piece(3); val j = p.jangdan
        // The fourth round of 휘모리 is 덩 - 덕 덕 쿵 덕 쿵: two strokes of the right head a cell apart.
        val a = p.notes.indexOfFirst { it.at == 4 * j.round + 2 * j.cell }; assertEquals(DEOK, p.notes[a].stroke); assertEquals(DEOK, p.notes[a + 1].stroke); assertEquals(j.cell, p.notes[a + 1].at - p.notes[a].at)
        p.pass(p.notes[a].at - NEAR - 1); val lost = p.lost; assertEquals(a, lost)
        // Between the two, nearer the second but still within reach of the first: it is for the first.
        assertEquals(NEAR_ONE, p.strike(DEOK, p.notes[a].at + 150)); assertEquals(NEARLY, p.fate[a]); assertEquals(AHEAD, p.fate[a + 1])
        assertEquals(FINE_ONE, p.strike(DEOK, p.notes[a + 1].at)); assertEquals(2, p.row)
        // Nothing struck: each is lost once its time is NEAR past, in order, and time passed twice loses nothing twice.
        assertEquals(0, p.pass(p.notes[a + 2].at + NEAR)); assertEquals(LOST_ONE, p.pass(p.notes[a + 2].at + NEAR + 1)); assertEquals(a + 2, p.dropped); assertEquals(a + 1, p.last); assertEquals(0, p.row); assertEquals(lost + 1, p.lost)
        assertEquals(0, p.pass(p.notes[a + 2].at + NEAR + 1)); assertEquals(lost + 1, p.lost); assertEquals(2, p.longest)
    }

    @Test fun `every stroke on its time plays a whole piece finely, in every rhythm`() {
        for (which in JANGDAN.indices) {
            val p = Piece(which); val did = ArrayList<Int>()
            for (n in p.notes) { if (n.stroke and KUNG != 0) did += p.strike(KUNG, n.at); if (n.stroke and DEOK != 0) did += p.strike(DEOK, n.at) }
            assertEquals(p.notes.size, p.fine); assertEquals(0, p.near); assertEquals(0, p.lost); assertEquals(0, p.stray); assertEquals(p.notes.size, p.row); assertEquals(p.notes.size, p.longest)
            assertEquals(p.most, p.score); assertEquals(p.notes.size * 2, p.most); assertTrue(p.fate.all { it == FINELY })
            assertEquals(p.notes.count { it.stroke == DEONG }, did.count { it == HALF }); assertEquals(p.notes.size, did.count { it == FINE_ONE })
            // It is over when its length is, once, and after that nothing happens.
            assertFalse(p.over); assertEquals(0, p.pass(p.jangdan.length - 1)); assertEquals(OVER, p.pass(p.jangdan.length)); assertTrue(p.over)
            assertEquals(0, p.pass(p.jangdan.length + 500)); assertEquals(0, p.strike(KUNG, p.jangdan.length + 600)); assertEquals(0, p.stray); assertEquals(p.most, p.score)
        }
    }

    @Test fun `strokes a little off play a whole piece nearly`() {
        val p = Piece(1)
        for (n in p.notes) { if (n.stroke and KUNG != 0) p.strike(KUNG, n.at - 100); if (n.stroke and DEOK != 0) p.strike(DEOK, n.at + 100) }
        // (A stroke of both heads has one early and one late; single ones are all 100 off.)
        assertEquals(0, p.fine); assertEquals(p.notes.size, p.near); assertEquals(0, p.lost); assertEquals(0, p.stray); assertEquals(p.notes.size, p.score); assertEquals(p.notes.size, p.longest)
    }

    @Test fun `a piece left alone loses every note and is over at its end`() {
        val p = Piece(2); val did = ArrayList<Int>(); var t = 0
        while (!p.over) { t += 16; val d = p.pass(t); if (d != 0) did += d; assertTrue(t < 60_000) }
        assertEquals(p.notes.size, p.lost); assertEquals(0, p.score); assertEquals(0, p.longest); assertTrue(p.fate.all { it == LOST }); assertEquals(OVER, did.last() and OVER); assertEquals(1, did.count { it and OVER != 0 })
        assertTrue(t >= p.jangdan.length && t < p.jangdan.length + 16)
        // Strokes at no note's time, all through a piece: nothing but strays (a stroke before anything is near takes nothing away).
        val q = Piece(0); assertEquals(STRAY, q.strike(KUNG, 100)); assertEquals(STRAY, q.strike(DEOK, 900)); assertEquals(2, q.stray); assertTrue(q.fate.all { it == AHEAD })
    }

    @Test fun `the best of each rhythm is kept, and a wrong save is not read`() {
        val best = Best(); assertEquals("1;0;0;0;0;0", best.log)
        assertFalse("a first piece beats nothing", best.note(1, 70)); assertEquals("1;1;0;70;0;0", best.log)
        assertFalse(best.note(1, 60)); assertFalse("as much is not more", best.note(1, 70)); assertTrue(best.note(1, 71)); assertFalse(best.note(3, 5)); assertEquals("1;5;0;71;0;5", best.log)
        assertEquals(best.log, Best(best.log).log); assertEquals(71, Best(best.log).most[1]); assertEquals(5, Best(best.log).plays)
        val full = JANGDAN.map { chart(it).size * 2 }; assertEquals("1;4;" + full.joinToString(";"), Best("1;4;" + full.joinToString(";")).log)
        for (wrong in listOf("", "2;5;0;71;0;5", "1;5;0;71;0", "1;5;0;71;0;5;0", "1;x;0;71;0;5", "1;5;0;-1;0;5", "1;0;0;71;0;5", "1;5;${full[0] + 1};0;0;0", "1;5;0;0;0;${full[3] + 1}")) assertEquals(wrong, "1;0;0;0;0;0", Best(wrong).log)
        assertEquals("1;3;0;0;0;0", Best("1;3;0;0;0;0").log)
    }

    @Test fun `a stopped piece is taken up again on a beat, before anything that is still to be struck`() {
        for (which in JANGDAN.indices) {
            val whole = Piece(which); val j = whole.jangdan; var t = 0
            while (t < j.length) {
                // Played finely up to a moment, stopped there and taken up again.
                val p = Piece(which); p.steer(t); val ahead = p.notes.indices.filter { p.fate[it] == AHEAD }; val score = p.score; val lost = p.lost; val due = p.back(t)
                assertEquals("${j.name} at $t", 0, due % j.beat); assertTrue(due >= j.round); assertTrue("$due for $t", due <= maxOf(t, j.round))
                assertTrue("not far back", t < j.round || due > t - j.beat - NEAR - 1); assertTrue("all that is still to be struck comes after the counting", ahead.all { p.notes[it].at >= due })
                // The counting and what is gone through a second time change nothing.
                assertEquals(0, p.pass(due - j.round)); assertEquals(0, p.pass(due)); assertEquals(score, p.score); assertEquals(lost, p.lost)
                // And the rest can be played to the end as if it had never been stopped.
                p.steer(j.length); assertTrue(p.over); assertEquals(p.most, p.score); assertEquals(p.notes.size, p.longest); assertEquals(0, p.stray)
                t += 137
            }
        }
    }

    @Test fun `a piece stopped in the round that is only counted starts from its beginning`() {
        for (at in listOf(0, 1, 700, JANGDAN[0].round - 1, JANGDAN[0].round, JANGDAN[0].round + JANGDAN[0].beat - 1)) assertEquals(JANGDAN[0].round, Piece(0).back(at))
        // (The first note, not struck yet, holds it there for as long as it can still be struck.)
        val p = Piece(0); assertEquals(DEONG, p.notes[0].stroke); p.pass(p.notes[0].at + NEAR); assertEquals(p.jangdan.round, p.back(p.notes[0].at + NEAR))
    }

    @Test fun `of a note of both heads that was half struck when the piece was stopped, both are to be struck again`() {
        val p = Piece(0); val at = p.notes[0].at; assertEquals(HALF, p.strike(KUNG, at - 40)); val due = p.back(at - 30); assertEquals(at, due); assertEquals(0, p.struck(0)); assertEquals(AHEAD, p.fate[0])
        assertEquals(HALF, p.strike(KUNG, at)); assertEquals(FINE_ONE, p.strike(DEOK, at)); assertEquals(FINELY, p.fate[0]); assertEquals(0, p.stray)
        // One that was played, or lost, is not to be struck again.
        val q = Piece(0); q.steer(at); q.pass(q.notes[1].at + NEAR + 1); assertEquals(LOST, q.fate[1]); val again = q.back(q.notes[1].at + NEAR + 1); assertTrue(again <= q.notes[1].at + NEAR + 1 && again > at)
        assertEquals(FINELY, q.fate[0]); assertEquals(LOST, q.fate[1]); assertEquals(1, q.lost); assertEquals(0, q.pass(again)); assertEquals(1, q.lost)
    }

    @Test fun `a piece that shows how it is done strikes every head on its very time`() {
        for (which in JANGDAN.indices) {
            val p = Piece(which); var t = 0; var struck = 0
            while (!p.over) { t += 17; val heads = p.steer(t); val due = p.notes.filter { it.at in t - 16..t }; assertEquals(due.fold(0) { a, n -> a or n.stroke }, heads); struck += due.size }
            assertEquals(p.notes.size, struck); assertEquals(p.most, p.score); assertEquals(0, p.stray); assertEquals(0, p.lost); assertEquals(0, p.steer(t + 100))
        }
    }

    @Test fun `a full-screen ad comes only after two pieces, and not again for a while`() {
        val b = Breaks(first = 2, apart = 150)
        assertFalse("not when the game is opened", b.due(0)); b.finished(); assertFalse("not after the first piece", b.due(60))
        b.finished(); assertTrue("after the second", b.due(120)); assertTrue("asking does not use it up", b.due(121))
        b.shown(121); assertFalse(b.due(122)); b.finished(); assertFalse("not sooner than two and a half minutes after the last", b.due(270)); assertTrue(b.due(271))
        b.shown(271); assertFalse(b.due(300)); assertTrue(b.due(500))
        assertTrue("pieces count, not asking", Breaks(1, 0).also { it.finished() }.due(0)); assertFalse(Breaks(1, 0).due(999))
    }

    @Test fun `the record can be wiped`() {
        val b = Best("1;5;12;71;0;5"); b.wipe(); assertEquals("1;0;0;0;0;0", b.log); assertFalse("a first piece after it beats nothing", b.note(1, 50)); assertEquals("1;1;0;50;0;0", b.log)
    }
}
