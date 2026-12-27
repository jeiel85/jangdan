package com.jeiel85.jangdan.core

/** Which side of the drum: the deep left one (쿵), the bright right one (덕), or both (덩). */
enum class Side { LEFT, RIGHT, BOTH }

/**
 * The rhythms, thinned out for two thumbs. A bar has four beats of `split` steps each; D both (덩), K left (쿵), T right (덕).
 * For each there are easy, middling and hard bars. `pace` is beats a minute at first.
 */
enum class Jangdan(val split: Int, val pace: Float, val bars: List<List<String>>) {
    GUTGEORI(3, 92f, listOf(listOf("D..T..K..T..", "D.....K..T..", "D..T..K....."), listOf("D..T..K.TT..", "D..TK.K..T..", "D..T.TK..T.."), listOf("D.TT.KK.TT..", "D..TKTK.TT..", "K.TT.KD..T.K"))),
    JAJINMORI(3, 112f, listOf(listOf("D..T..K..T..", "D..D..K..T..", "D..T..D....."), listOf("D..D..D.TKT.", "K.TK.T..D.T.", "D..T..K.TK.T"), listOf("D.TKT.K.TKT.", "K.TKT.K.TKT.", "D.TK.TKT.K.."))),
    DONGSALPURI(4, 98f, listOf(listOf("D...T...K...T...", "D.T.....K...T...", "D...T.T.K......."), listOf("D.T...T.K.T.T...", "D.T.K.K.T.K.T...", "K..T..T.K..T..T."), listOf("D.T.K.KTK.T.K.T.", "D.T.K.T.KTK.T.K.", "K..T..K.D.T.KTK."))),
    HWIMORI(2, 148f, listOf(listOf("D.T.K.T.", "D...K.T.", "D.T.D..."), listOf("D.T.KTK.", "D.TTK.T.", "K.TTK.TK"), listOf("D.TTKTK.", "K.TTKTKT", "KTKTD.TT")));
    val steps get() = 4 * split
}

/** Where they play: each for two rounds. */
enum class Place { VILLAGE, MARKET, PASS, PALACE }

/** Who comes down the steps. */
enum class Sort { /** Hit when it lands. */ IMP, /** Both sides at once. */ BIG, /** Carries a purse. */ GOLD, /** Changes to the other side just before it lands. */ HOP, /** Must be let by. */ CAT, /** For a while everybody drums as fast as they can. */ ROLL }
enum class Mark { NONE, GREAT, GOOD, MISS, /** A cat that was let by. */ BY }

/** Something to be hit (or not) at the moment `at`, in milliseconds since the round began. `pitch` is its note in the tune, `call` when the chief showed it (0: he did not). */
class Note(val id: Int, val at: Float, val side: Side, val sort: Sort, val pitch: Int, val bar: Int, val until: Float = at, val call: Float = 0f) {
    var mark = Mark.NONE; var gone = 0f
    /** One hand of two has struck. */
    var half: Side? = null; var halfAt = 0f; var off = 0f; var taps = 0
}
