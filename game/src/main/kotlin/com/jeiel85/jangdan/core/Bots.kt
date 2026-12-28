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
    fun play(run: Run, most: Int = 40, see: (Event) -> Unit = {}, joined: (Trick) -> Unit = {}): Int { var n = 0; while (!run.lost && run.round <= most && n++ < 400_000) { if (run.phase == Phase.REST) { run.offers().firstOrNull()?.let { run.add(it); joined(it) }; run.next() }; step(run, 8f); run.step(8f); time += .008; run.events.forEach(see); run.events.clear() }; return run.round - 1 }
    /** Seconds played so far. */
    var time = 0.0; private set
}

/** One who plays run after run and tries for the goals. `then` is told after each: the run, the goals and the minutes gone by. */
fun career(bot: Bot, seed: Int, runs: Int, then: (Int, Goals, Double) -> Unit) { val goals = Goals(); val save = Save(); var t = 0.0; repeat(runs) { t += one(bot, seed * 1009 + it, goals, save) / 60; goals.fresh.clear(); then(it, goals, t) } }
/** How many are done after each run, the minutes, and for how many runs each goal stood open. */
fun pace(runs: Int, who: Int = 5, bots: List<Pair<Bot, Int>> = listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4)) {
    for ((bot, many) in bots) {
        val done = Array(many) { IntArray(who) }; val min = DoubleArray(many); val open = IntArray(Goal.entries.size)
        (0 until who).toList().parallelStream().forEach { w -> val seen = IntArray(Goal.entries.size); career(bot, w + 1, many) { n, g, t -> done[n][w] = g.finished; synchronized(min) { min[n] += t / who }; for (i in 0 until Goals.OPEN) g[i]?.let { seen[it.ordinal]++ } }; synchronized(open) { seen.forEachIndexed { i, v -> open[i] += v } } }
        println("$bot, goals done after a run: " + done.indices.filter { it < 5 || it % 5 == 4 }.joinToString("  ") { "${it + 1}: ${done[it].sorted()[who / 2]} (%.0f min)".format(min[it]) }); println("   runs each stood open: " + Goal.entries.joinToString(" ") { "$it %.1f".format(open[it.ordinal].toFloat() / who) })
    }
}
/** One run of a bot that also tries for the goals; about how many seconds a person takes for it. */
private fun one(bot: Bot, seed: Int, goals: Goals, save: Save): Double { goals.begin(); val run = Run(seed); val watch = Watch(goals, run) { Trick.entries.count { save.met[it.ordinal] > 0 } }; val p = Player(bot, seed); val won = p.play(run, 12, watch::see, save::met); return p.time + 12 + won * 6 }

/** ./gradlew :game:balance -Pruns=12 */
fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 12
    for (b in Bot.entries) { val p = (1..40).toList().parallelStream().map { val r = Run(it * 31); Pair(Player(b, it).play(r, 30), r.score) }.toList(); println("$b: rounds ${p.map { it.first }.sorted().let { "${it[10]} ${it[20]} ${it[30]}" }}, score ${p.map { it.second }.sorted()[20]}") }
    pace(runs, 3, listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4))
}
