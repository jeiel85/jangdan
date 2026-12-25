package com.jeiel85.jangdan.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** What the yard asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    /** A head of the drum is struck: 1 the left (a low thump), 2 the right (a sharp slap). */
    fun drum(side: Int)
    /** The beat is counted: the first of a round louder. */
    fun beat(first: Boolean)
    /** The piece is over. */
    fun end()
}

/** Small sounds made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var kung: Int? = null
    @Volatile private var deok: Int? = null
    @Volatile private var tick: Int? = null
    @Volatile private var gong: Int? = null

    init {
        // Making the waves takes a moment on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            /** A hiss that is the same every time: a number between -1 and 1 for each sample. */
            fun hiss(t: Double) = (sin((t * RATE).toInt() * 12.9898) * 43758.5453).let { it - Math.floor(it) } * 2 - 1
            // The left head, with the palm: a low, round thump that falls a little in pitch.
            kung = load("kung-v1", .4) { t -> (sin(2 * PI * (105 - 70 * t) * t) * exp(-9 * t) * .85 + hiss(t) * exp(-70 * t) * .12) * (t / .002).coerceAtMost(1.0) }
            // The right head, with the stick: a dry, high slap.
            deok = load("deok-v1", .18) { t -> (hiss(t) * exp(-55 * t) * .4 + sin(2 * PI * 760 * t) * exp(-38 * t) * .32 + sin(2 * PI * 430 * t) * exp(-30 * t) * .25) * (t / .001).coerceAtMost(1.0) }
            // The beat: a small wooden tick.
            tick = load("tick-v1", .08) { t -> sin(2 * PI * 1500 * t) * exp(-90 * t) * (t / .001).coerceAtMost(1.0) * .5 }
            // The end: a gong left to ring.
            gong = load("gong-v1", 2.0) { t -> (sin(2 * PI * 196 * t) * .5 + sin(2 * PI * 392.6 * t) * .22 + sin(2 * PI * 588 * t) * .1 * exp(-3 * t)) * exp(-1.8 * t) * (t / .006).coerceAtMost(1.0) * (1 + .12 * sin(2 * PI * 4 * t)) * .5 }
        }
    }

    override fun drum(side: Int) = if (side == 1) play(kung, .9f) else play(deok, .75f)
    override fun beat(first: Boolean) = play(tick, if (first) .45f else .22f)
    override fun end() = play(gong, .6f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 1500.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Gamnamu", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}
