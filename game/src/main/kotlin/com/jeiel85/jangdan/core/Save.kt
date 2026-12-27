package com.jeiel85.jangdan.core

/** What is bought with coins, for every run to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** A mistake costs less light. */ OIL(3, 80, 80), /** A little more room for every beat. */ SKIN(3, 70, 70), /** Begins with some high spirits. */ BELL(3, 60, 60), /** Begins with somebody in the band. */ GUIDE(2, 150, 200), /** More coins. */ PURSE(5, 60, 60);
    fun cost(level: Int) = price + dearer * level
}
/** The drums; each but the first brings somebody along. */
enum class Drum(val price: Int, val trick: Trick?) { PAULOWNIA(0, null), PINE(200, Trick.SOE), CLAY(320, Trick.SOGO), GOURD(450, Trick.MASK), BRONZE(600, Trick.JING), LACQUER(800, Trick.SANGMO) }

/** What is kept between runs. It is written as one line: `3;best score;most rounds;runs;coins;gear,…;drums (0 or 1),…;the one in use;how often each joined the band,…;longest row`. */
class Save(line: String = "") {
    var best = 0; private set
    var rounds = 0; private set
    var runs = 0; private set
    var coins = 0; private set
    var row = 0; private set
    val gear = IntArray(Gear.entries.size)
    private val drums = IntArray(Drum.entries.size) { if (it == 0) 1 else 0 }
    var drum = Drum.PAULOWNIA; private set
    val met = IntArray(Trick.entries.size)

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 10 && p[0] == "3") {
            val whole = (p.subList(1, 5) + p[9]).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val b = numbers(p[6], drums.size) { 1 }; val u = p[7].toIntOrNull() ?: -1; val m = numbers(p[8], met.size) { Int.MAX_VALUE }
            // (All or nothing: a line that makes no sense is not half believed.)
            if (whole.all { it >= 0 } && g != null && b != null && m != null && b[0] == 1 && u in b.indices && b[u] == 1) { best = whole[0]; rounds = whole[1]; runs = whole[2]; coins = whole[3]; row = whole[4]; g.forEachIndexed { i, v -> gear[i] = v }; b.forEachIndexed { i, v -> drums[i] = v }; m.forEachIndexed { i, v -> met[i] = v }; drum = Drum.entries[u] }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(d: Drum) = drums[d.ordinal] == 1
    val line get() = "3;$best;$rounds;$runs;$coins;${gear.joinToString(",")};${drums.joinToString(",")};${drum.ordinal};${met.joinToString(",")};$row"

    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= g.most || coins < g.cost(l)) return false; coins -= g.cost(l); gear[g.ordinal]++; return true }
    fun buy(d: Drum): Boolean { if (has(d) || coins < d.price) return false; coins -= d.price; drums[d.ordinal] = 1; drum = d; return true }
    fun use(d: Drum) { if (has(d)) drum = d }
    fun earn(n: Int) { coins = (coins + n).coerceAtMost(9_999_999) }
    fun met(t: Trick) { met[t.ordinal] = (met[t.ordinal].toLong() + 1).coerceAtMost(9_999_999).toInt() }
    /** A run is over. Says whether it brought more than any before. */
    fun note(score: Int, done: Int, longest: Int): Boolean { val more = runs > 0 && score > best; runs++; best = maxOf(best, score); rounds = maxOf(rounds, done); row = maxOf(row, longest); return more }
    fun wipe() { best = 0; rounds = 0; runs = 0; coins = 0; row = 0; gear.fill(0); drums.fill(0); drums[0] = 1; drum = Drum.PAULOWNIA; met.fill(0) }
}
