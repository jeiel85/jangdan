package com.jeiel85.jangdan.core

import java.util.Random

/** Players by whom the game is measured (see RulesTest) and shown (see Desktop.kt). */
enum class Bot(/** How far from the beat they are, mostly. */ val sway: Float, /** How often they do not see something. */ val blind: Float) { /** Drums somewhere, all the time. */ MASH(0f, 0f), /** Somebody who keeps time fairly well. */ CASUAL(48f, .055f), /** Somebody who has played for a while. */ SKILLED(27f, .014f) }

class Player(private val bot: Bot, seed: Int) {
    private val dice = Random(seed.toLong() * 77 + 5); private var wait = 0f; private var round = 0; private class Plan(val at: Float, val side: Side); private val plans = ArrayList<Plan>(); private var seen = 0; private var from = 0f
    fun step(run: Run, ms: Float) {
        if (run.phase != Phase.PLAY) return
        if (bot == Bot.MASH) { wait -= ms; if (wait <= 0f) { wait = 110f + dice.nextFloat() * 160f; run.strike(if (dice.nextBoolean()) Side.LEFT else Side.RIGHT) }; return }
        if (round != run.round || run.now < from) { round = run.round; seen = 0; plans.clear() }; from = run.now
        run.roll?.let { wait -= ms; if (wait <= 0f) { wait = if (bot == Bot.SKILLED) 95f else 135f; run.strike(if (it.taps % 2 == 0) Side.LEFT else Side.RIGHT) } }
        while (seen < run.notes.size && run.notes[seen].at < run.now + 300f) { val n = run.notes[seen++]; if (n.mark != Mark.NONE || n.sort == Sort.ROLL) continue
            // (Faster and trickier things are missed more often.)
            val hard = 1f + (run.round - 1) * .16f + (if (n.sort == Sort.HOP) 1.6f else 0f); val off = dice.nextGaussian().toFloat() * bot.sway * (.88f + .06f * hard)
            if (n.sort == Sort.CAT) { if (dice.nextFloat() < bot.blind * 2f * hard) plans += Plan(n.at + off, n.side); continue }; if (dice.nextFloat() < bot.blind * hard) continue
            if (n.side == Side.BOTH) { plans += Plan(n.at + off, Side.LEFT); plans += Plan(n.at + off + dice.nextFloat() * 24f, Side.RIGHT) } else plans += Plan(n.at + off, if (dice.nextFloat() < bot.blind * .5f * hard) (if (n.side == Side.LEFT) Side.RIGHT else Side.LEFT) else n.side) }
        val due = plans.filter { it.at <= run.now }.sortedBy { it.at }; plans.removeAll(due.toSet()); for (p in due) run.strike(p.side, p.at)
    }
    /** Plays to the end, taking whoever is offered first. Says how many rounds were done. */
    fun play(run: Run, most: Int = 40): Int { var n = 0; while (!run.lost && run.round <= most && n++ < 400_000) { if (run.phase == Phase.REST) { run.offers().firstOrNull()?.let(run::add); run.next() }; step(run, 8f); run.step(8f); run.events.clear() }; return run.round - 1 }
}
