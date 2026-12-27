package com.jeiel85.jangdan.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/** Who may join the band after a round; each is heard from then on. */
enum class Trick(val most: Int) {
    /** 꽹과리: high spirits come sooner. */ SOE(2), /** 징: the first beat of a bar gives light. */ JING(2), /** 북: both hands count for more. */ BUK(2), /** 소고: a little more room for a perfect beat. */ SOGO(2), /** 태평소: a row counts for more. */ PIRI(2), /** 상모: high spirits last longer. */ SANGMO(2),
    /** 버나: a mistake or two in every round is forgiven. */ BEONA(2), /** 어름사니: a mistake costs only half the row. */ EOREUM(1), /** 사자: more from the wild drumming. */ LION(2), /** 탈꾼: more goblins with purses. */ MASK(2), /** 줄불: high spirits begin with a burst of light. */ SPARKS(1), /** 떡장수: more light after a round. */ CAKES(2)
}

/** The numbers of the game. Times are in milliseconds. */
object Rules {
    const val GREAT = 58f; const val GOOD = 118f
    /** The two hands of one beat may be so far apart. */
    const val HANDS = 130f
    /** Touches are told a little late: a beat is not lost before this much more has passed. */
    const val LATE = 45f
    /** Every so many rounds the chief of the goblins comes himself: he shows a bar, and it is played back to him. */
    const val CHIEF = 4
    const val ROUND = 23000f

    fun place(round: Int) = Place.entries[(round - 1) / 2 % Place.entries.size]
    fun jangdan(round: Int) = Jangdan.entries[(round - 1) % Jangdan.entries.size]
    fun chief(round: Int) = round % CHIEF == 0
    /** How much faster than at first. */
    fun hurry(round: Int) = min(1.42f, 1.035f.pow(round - 1))
    fun beat(round: Int) = 60000f / (jangdan(round).pace * hurry(round))
    fun bars(round: Int): Int { val n = (ROUND / (4 * beat(round))).roundToInt(); return if (chief(round)) (n + 1) / 2 * 2 else n }
    /** What a mistake costs of the light, and what a hit gives. */
    fun loss(round: Int) = min(.30f, .105f + .0145f * (round - 1))
    fun times(row: Int, most: Int) = min(most, 1 + row / 10)
    fun coins(got: Int, rounds: Int, purse: Int) = ((got + rounds * 7) * (1 + .2f * purse)).toInt()

    /** Writes a round: which goblin lands when. The first bar is only counted. Always the same for the same seed. */
    fun write(round: Int, seed: Int, gold: Float = 1f, first: Boolean = false): List<Note> {
        val d = Random(seed * 31 + round); val j = jangdan(round); val beat = beat(round); val step = beat / j.split; val bar = beat * 4; val bars = bars(round); val out = ArrayList<Note>(); var id = 0; val chief = chief(round)
        // The tune: five notes to the octave; it wanders by small steps and comes home at the end of every fourth bar.
        var at = 4; fun pitch(last: Boolean): Int { at = if (last) 5 else (at + intArrayOf(-2, -1, -1, 1, 1, 2)[d.nextInt(6)]).coerceIn(0, 9); return at }
        val roll = if (round >= 2 && !chief) bars / 2 else -1; var before = -1; val phrase = ArrayList<String>()
        for (b in 0 until bars) {
            if (chief && b % 2 == 0) continue
            val from = bar * (b + 1); if (b == roll) { out += Note(id++, from, Side.BOTH, Sort.ROLL, 5, b, from + beat * 3); continue }
            val hard = ((round - 1) * .30f + b / bars.toFloat() * .95f + (if (chief) .5f else 0f) + (d.nextFloat() - .5f) * .5f).toInt().coerceIn(0, 2); val pool = j.bars[hard]
            // A bar comes back now and then: what was played once is known.
            val text = if (first && round == 1 && b < LESSON.size) LESSON[b] else if (phrase.size >= 2 && d.nextFloat() < .35f) phrase[phrase.size - 2] else { var n = d.nextInt(pool.size); if (n == before) n = (n + 1) % pool.size; before = n; pool[n] }; phrase += text
            val swap = d.nextFloat() < .22f && round > 1; val steps = text.indices.filter { text[it] != '.' }
            for ((n, k) in steps.withIndex()) {
                val c = text[k]; var side = when (c) { 'D' -> Side.BOTH; 'K' -> Side.LEFT; else -> Side.RIGHT }; if (swap && side != Side.BOTH) side = if (side == Side.LEFT) Side.RIGHT else Side.LEFT
                val t = from + step * k; val lone = (n == 0 || (k - steps[n - 1]) * step > 260f) && (n == steps.size - 1 || (steps[n + 1] - k) * step > 260f); val x = d.nextFloat(); val y = d.nextFloat()
                val sort = when { side == Side.BOTH -> Sort.BIG; !chief && round >= 2 && lone && n > 0 && x < min(.24f, .10f + .015f * round) -> Sort.CAT; !chief && round >= 3 && lone && x > 1 - min(.34f, .10f + .03f * round) -> Sort.HOP; y < .07f * gold -> Sort.GOLD; else -> Sort.IMP }
                out += Note(id++, t, side, sort, pitch(n == steps.size - 1 && b % 4 == 3), b, t, if (chief) t - bar else 0f)
            }
        }
        return out
    }
    /** The very first bars of somebody who never played: left, right, both. */
    private val LESSON = listOf("K.....T.....", "K..T..K..T..", "D.....D.....")
    /** When the round is over. */
    fun end(round: Int) = beat(round) * 4 * (bars(round) + 1) + max(300f, beat(round))
}
