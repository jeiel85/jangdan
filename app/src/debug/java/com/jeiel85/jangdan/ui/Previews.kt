package com.jeiel85.jangdan.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.jangdan.core.*

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. Nothing sounds and time stands still in all of them. */
@Composable
private fun Screen(at: () -> Piece, time: Float = 0f, best: String = "", open: String = "", cheered: Int = 0, record: Boolean = false) {
    val sound = remember { object : Sounds { override fun drum(side: Int) {}; override fun beat(first: Boolean) {}; override fun end() {} } }
    MaterialTheme(lightColorScheme(primary = RED, onPrimary = CREAM, surface = PANEL, onSurface = INK)) {
        Madang(remember { Best(best) }, sound, true, {}, {}, open = open, at = remember { at() }, time = time, cheered = cheered, record = record, frozen = true)
    }
}

/**
 * A piece played up to a time (in milliseconds): every stroke on its time, but every `skip`-th note is let go by and every third of the rest is a little late;
 * with `half`, the last note of both heads before that time has only its left head struck.
 */
private fun played(which: Int, until: Int, skip: Int = 0, half: Boolean = false): Piece {
    val p = Piece(which); val lone = if (half) p.notes.indexOfLast { it.stroke == DEONG && it.at <= until + 400 } else -1
    for ((i, n) in p.notes.withIndex()) {
        if (i == lone) { p.strike(KUNG, n.at - 60); continue }
        if (n.at > until || (skip > 0 && i % skip == skip - 1)) continue
        val at = n.at + if (i % 3 == 1) 110 else 0
        if (n.stroke and KUNG != 0) p.strike(KUNG, at); if (n.stroke and DEOK != 0) p.strike(DEOK, at)
    }
    p.pass(until); return p
}
private fun whole(which: Int, skip: Int) = played(which, JANGDAN[which].length, skip)

@Preview(widthDp = 411, heightDp = 914) @Composable fun First() = Screen({ Piece(0) })
@Preview(widthDp = 411, heightDp = 914) @Composable fun Count() = Screen({ played(1, 1500) }, time = 1500f, best = "1;3;40;71;0;0")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Going() = Screen({ played(0, 9100) }, time = 9100f, best = "1;3;40;71;0;0", cheered = FINE_ONE)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Missed() = Screen({ played(2, 15250, skip = 4, half = true) }, time = 15250f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Quick() = Screen({ played(3, 30200, skip = 9) }, time = 30200f, best = "1;3;40;71;0;120", cheered = NEAR_ONE)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Pick() = Screen({ played(1, 6000) }, time = 6000f, best = "1;3;40;71;0;0", open = "pick")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Record() = Screen({ whole(1, 7) }, time = JANGDAN[1].length.toFloat(), best = "1;4;40;115;0;0", record = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Rules() = Screen({ Piece(0) }, open = "rules")
@Preview(widthDp = 914, heightDp = 411) @Composable fun Wide() = Screen({ played(0, 12300, skip = 6) }, time = 12300f)
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen({ played(3, 9200, skip = 5) }, time = 9200f, best = "1;3;40;71;0;90")
