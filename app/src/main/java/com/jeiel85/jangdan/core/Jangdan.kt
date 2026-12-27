package com.jeiel85.jangdan.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** The strokes of a janggu: the left head with the palm, the right head with the stick, and both at once. */
const val KUNG = 1
const val DEOK = 2
const val DEONG = 3

/** How near its time a stroke must be, in milliseconds, to be a fine one, and to count at all. */
const val FINE = 80
const val NEAR = 160
/** How long a stroke is on its way down the screen before its time, in milliseconds. */
const val FALL = 1800
/** How long a piece goes on after its last round, in milliseconds. */
const val TAIL = 700

/**
 * A rhythm: so many beats in a round, each split in so many, each such cell so many milliseconds long; how many rounds a piece of it has;
 * and its two patterns, a letter a cell: D both heads (덩), K the left (쿵), T the right (덕), - none.
 * (The patterns are the well-known ones made plainer for playing with two thumbs: the rolls and grace strokes are left out.)
 */
class Jangdan(val name: String, val beats: Int, val split: Int, val cell: Int, val rounds: Int, val plain: String, val turned: String) {
    val cells get() = beats * split
    val beat get() = split * cell
    val round get() = cells * cell
    /** A whole piece: one round of only the beat, to come in on, then its rounds and a little after. */
    val length get() = (rounds + 1) * round + TAIL
    /** Whether a round (from 0) is the turned pattern: every fourth, and the last two. */
    fun turns(round: Int) = round % 4 == 3 || round >= rounds - 2
}

val JANGDAN = listOf(
    Jangdan("세마치", 3, 3, 222, 16, "D--D-TKT-", "D-TD-TKT-"),
    Jangdan("자진모리", 4, 3, 200, 14, "D--K--K-TK--", "D-TK-TK-TK--"),
    Jangdan("굿거리", 4, 3, 286, 10, "D-TK--K-TK--", "D-TK-TK-TK-T"),
    Jangdan("휘모리", 4, 2, 250, 16, "D-T-KTK-", "D-TTKTK-"),
)

fun stroke(letter: Char) = when (letter) { 'D' -> DEONG; 'K' -> KUNG; 'T' -> DEOK; else -> 0 }
fun said(stroke: Int) = when (stroke) { DEONG -> "덩"; KUNG -> "쿵"; DEOK -> "덕"; else -> "" }
/** A pattern as it is called out, beat by beat: "덩 / 덩 덕 / 쿵 덕". A beat with no stroke is "-". */
fun words(pattern: String, split: Int) = pattern.chunked(split).joinToString(" / ") { part -> part.filter { it != '-' }.map { said(stroke(it)) }.joinToString(" ").ifEmpty { "-" } }

/** A stroke to be played: its time from the start of the piece, in milliseconds, and which stroke. */
class Note(val at: Int, val stroke: Int)

/** Every stroke of a piece, in order. */
fun chart(j: Jangdan): List<Note> = (0 until j.rounds).flatMap { r ->
    (if (j.turns(r)) j.turned else j.plain).mapIndexedNotNull { c, letter -> stroke(letter).takeIf { it != 0 }?.let { Note((r + 1) * j.round + c * j.cell, it) } }
}

/** What became of a note. */
const val AHEAD = 0
const val FINELY = 1
const val NEARLY = 2
const val LOST = 3

/** What a stroke or the passing of time did. */
const val FINE_ONE = 1
const val NEAR_ONE = 2
const val HALF = 4
const val STRAY = 8
const val LOST_ONE = 16
const val OVER = 32

/** A piece being played. Time is given from outside, in milliseconds from its start. It only goes forward, but for one thing: a piece that was stopped is taken up again a little earlier (see `back`). */
class Piece(val which: Int) {
    val jangdan = JANGDAN[which]
    val notes = chart(jangdan)
    val fate = IntArray(notes.size)
    /** Which heads of a note were struck in time so far, and how far off the worse of them was. */
    private val got = IntArray(notes.size)
    private val off = IntArray(notes.size)
    var fine = 0; private set
    var near = 0; private set
    var lost = 0; private set
    /** Strokes that met no note. */
    var stray = 0; private set
    /** Notes played one after another without a lost one or a stray stroke between, and the longest such row. */
    var row = 0; private set
    var longest = 0; private set
    var over = false; private set
    /** The note the last stroke was for, and the last one lost. */
    var last = -1; private set
    var dropped = -1; private set
    private var first = 0
    val score get() = fine * 2 + near
    val most get() = notes.size * 2
    fun struck(note: Int) = got[note]

    /**
     * A head is struck (KUNG the left, DEOK the right) at a time. It is for the earliest note not yet played that wants that head and is near enough;
     * a note of both heads is played when both were struck in time, and is as fine as the worse of the two. Says FINE_ONE, NEAR_ONE, HALF or STRAY (and what `pass` says).
     */
    fun strike(side: Int, at: Int): Int {
        if (over) return 0
        val did = pass(at); if (over) return did
        for (i in first until notes.size) {
            val n = notes[i]; if (n.at - at > NEAR) break
            if (fate[i] != AHEAD || n.stroke and side == 0 || got[i] and side != 0 || abs(n.at - at) > NEAR) continue
            got[i] = got[i] or side; off[i] = max(off[i], abs(n.at - at)); last = i
            if (got[i] != n.stroke) return did or HALF
            row++; longest = max(longest, row)
            return if (off[i] <= FINE) { fate[i] = FINELY; fine++; did or FINE_ONE } else { fate[i] = NEARLY; near++; did or NEAR_ONE }
        }
        stray++; row = 0; return did or STRAY
    }

    /** Time has come to here: notes whose time is too long past are lost. Says LOST_ONE if any was, and OVER once, when the piece is. */
    fun pass(at: Int): Int {
        if (over) return 0
        var did = 0
        while (first < notes.size && (fate[first] != AHEAD || notes[first].at + NEAR < at)) {
            if (fate[first] == AHEAD) { fate[first] = LOST; lost++; row = 0; dropped = first; did = did or LOST_ONE }
            first++
        }
        if (at >= jangdan.length) { over = true; did = did or OVER }
        return did
    }

    /**
     * The piece was stopped at a time and is taken up again. Says from when it is played again: the last beat before that time, or before the next note still to be played if that comes sooner
     * (never within the round that is only counted). Before it a round of beats is to be counted, so that nothing has to be struck at once.
     * What was judged stays judged; of a note of both heads that had only one struck when it was stopped, both are to be struck again.
     */
    fun back(at: Int): Int {
        var next = at
        for (i in notes.lastIndex downTo first) if (fate[i] == AHEAD) { got[i] = 0; off[i] = 0; next = min(next, notes[i].at) }
        return max(jangdan.round, next / jangdan.beat * jangdan.beat)
    }

    /** Plays by itself, for showing how it is done: every head of a note whose time has come is struck on that very time. Says which heads were. */
    fun steer(at: Int): Int {
        var heads = 0
        for (n in notes) { if (n.at > at) break; if (n.at <= steered) continue; for (side in listOf(KUNG, DEOK)) if (n.stroke and side != 0) { strike(side, n.at); heads = heads or side } }
        steered = max(steered, at); pass(at); return heads
    }
    private var steered = -1
}

/** What is remembered: pieces played to the end, and the best score of each rhythm. */
class Best(saved: String = "") {
    var plays = 0; private set
    val most = IntArray(JANGDAN.size)

    init {
        val p = saved.split(";").map { it.toIntOrNull() }
        if (p.size == 2 + JANGDAN.size && p[0] == 1 && p.all { it != null && it >= 0 } && JANGDAN.indices.all { p[2 + it]!! <= chart(JANGDAN[it]).size * 2 } && (p[1]!! > 0 || p.drop(2).all { it == 0 })) {
            plays = p[1]!!; for (i in JANGDAN.indices) most[i] = p[2 + i]!!
        }
    }

    /** Writes a finished piece down. Says whether it beat a best score that was there. */
    fun note(which: Int, score: Int): Boolean { val beat = most[which] > 0 && score > most[which]; plays++; most[which] = max(most[which], score); return beat }
    /** Forgets all of it. */
    fun wipe() { plays = 0; most.fill(0) }

    val log get() = "1;$plays;" + most.joinToString(";")
}
