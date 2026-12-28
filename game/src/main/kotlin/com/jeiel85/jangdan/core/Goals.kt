package com.jeiel85.jangdan.core

import kotlin.math.max
import kotlin.math.min

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Tally { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Tally, val need: Int, val pay: Int) {
    /** Goblins hit. */ HIT_60(Tally.ALL, 60, 20), /** Just on the beat. */ GREAT_30(Tally.ALL, 30, 20), /** Hit one after the other. */ ROW_10(Tally.ONCE, 10, 20),
    /** Rounds. */ ROUND_1(Tally.RUN, 1, 25), GOLD_4(Tally.ALL, 4, 25), ROW_25(Tally.ONCE, 25, 25),
    /** High spirits. */ FEVER_1(Tally.ALL, 1, 30), ROUND_2(Tally.RUN, 2, 30), BIG_40(Tally.ALL, 40, 30),
    /** Cats let by. */ CAT_4(Tally.ALL, 4, 40), /** Taps in one wild drumming. */ ROLL_12(Tally.ONCE, 12, 40), ROUND_3(Tally.RUN, 3, 40),
    ROW_40(Tally.ONCE, 40, 50), /** Rounds without a mistake. */ CLEAN_1(Tally.ALL, 1, 50), HOP_8(Tally.ALL, 8, 50),
    /** Rounds of the chief. */ CHIEF_1(Tally.ALL, 1, 60), FEVER_4(Tally.RUN, 4, 60), /** Players who have joined so far. */ BAND_6(Tally.ONCE, 6, 60),
    ROW_80(Tally.ONCE, 80, 70), ROUND_5(Tally.RUN, 5, 70), GREAT_200(Tally.RUN, 200, 70),
    ROLL_18(Tally.ONCE, 18, 80), CLEAN_2(Tally.RUN, 2, 80), SCORE_20000(Tally.RUN, 20_000, 80),
    BAND_12(Tally.ONCE, 12, 90), ROUND_7(Tally.RUN, 7, 100), ROW_120(Tally.ONCE, 120, 110),
    CHIEF_2(Tally.RUN, 2, 120), SCORE_60000(Tally.RUN, 60_000, 130), ROUND_10(Tally.RUN, 10, 180)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; 
                // (What is asked for may have been more when this was written: one that is still open is never further than just before its end.)
                c.forEachIndexed { i, v -> count[i] = if (o[i] >= 0 && d[o[i]] == 0) min(v, Goal.entries[o[i]].need - 1) else v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Tally.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

/** Looks on while a run goes on, and counts what the goals ask for. `band`: how many different players have joined so far, in all runs. */
class Watch(private val goals: Goals, private val run: Run, private val band: () -> Int) {
    fun see(e: Event) {
        when (e) {
            is Event.Hit -> {
                goals.add(Goal.HIT_60); if (e.great) goals.add(Goal.GREAT_30); goals.top(Goal.GREAT_200, run.greats); for (g in listOf(Goal.ROW_10, Goal.ROW_25, Goal.ROW_40, Goal.ROW_80, Goal.ROW_120)) goals.top(g, run.row)
                when (e.n.sort) { Sort.GOLD -> goals.add(Goal.GOLD_4); Sort.BIG -> goals.add(Goal.BIG_40); Sort.HOP -> goals.add(Goal.HOP_8); else -> Unit }
            }
            is Event.By -> goals.add(Goal.CAT_4)
            is Event.Tap -> { goals.top(Goal.ROLL_12, e.count); goals.top(Goal.ROLL_18, e.count) }
            is Event.Fever -> { goals.add(Goal.FEVER_1); goals.add(Goal.FEVER_4) }
            is Event.Cleared -> {
                for (g in listOf(Goal.ROUND_1, Goal.ROUND_2, Goal.ROUND_3, Goal.ROUND_5, Goal.ROUND_7, Goal.ROUND_10)) goals.top(g, e.round); if (e.clean) { goals.add(Goal.CLEAN_1); goals.add(Goal.CLEAN_2) }; if (Rules.chief(e.round)) { goals.add(Goal.CHIEF_1); goals.add(Goal.CHIEF_2) }; over()
            }
            is Event.Lost -> over()
            else -> Unit
        }
    }
    private fun over() { goals.top(Goal.SCORE_20000, run.score); goals.top(Goal.SCORE_60000, run.score); goals.top(Goal.BAND_6, band()); goals.top(Goal.BAND_12, band()) }
}
