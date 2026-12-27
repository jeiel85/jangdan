package com.jeiel85.jangdan.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max
import kotlin.math.min

/** Every sound but the music. (All are read at the start: Android reads them in the background, and one that is not read yet stays silent.) */
internal val SOUNDS = listOf("left", "right", "low", "high", "deep", "tick", "soe", "shut", "jing", "buk", "sogo", "pipe", "bells", "bow", "clap", "hey", "fizz", "trill", "growl", "yelp", "thump", "gold", "coin", "giggle", "meow", "purr", "croak", "burst", "swap", "throw", "row", "full", "fever", "won", "lost", "over", "join", "wrong", "button", "pop", "whoosh")

/** Plays the sounds and the music, and shakes the hand, as far as the player wants them. */
class Ears(private val host: Host) : Feel, Disposable {
    var sounds = true
    var music = true
    var shakes = true
    private val loaded = HashMap<String, Sound>()
    private val last = HashMap<String, Long>()
    private var tune: Music? = null
    private var name = ""
    private var level = 0f

    init { SOUNDS.forEach(::get) }
    private fun get(n: String) = loaded.getOrPut(n) { Gdx.audio.newSound(Gdx.files.internal("sound/$n.ogg")) }

    override fun sound(name: String, volume: Float, pitch: Float) {
        if (!sounds) return
        // (Dozens of hits may fall into one moment: the same sound again within a blink only makes noise.)
        val now = System.nanoTime(); val gap = 24
        if (now - (last[name] ?: 0L) < gap * 1_000_000L) return
        last[name] = now; get(name).play(volume * .9f, pitch.coerceIn(.5f, 2f), 0f)
    }
    override fun knock(ms: Int, strength: Float) { if (shakes) host.knock(ms, strength) }

    /** Which music there should be ("" for none); it comes and goes softly. */
    fun play(want: String, dt: Float, quiet: Boolean = false) {
        val goal = if (!music || want != name) 0f else if (quiet) .16f else .42f
        level = if (level < goal) min(goal, level + dt * .5f) else max(goal, level - dt * 1.1f)
        tune?.volume = level
        if (want != name && level <= 0f) { tune?.dispose(); tune = null; name = want; if (want.isNotEmpty()) tune = Gdx.audio.newMusic(Gdx.files.internal("sound/$want.ogg")).also { it.isLooping = true; it.volume = 0f; if (music) it.play() } }
        tune?.let { if (music && !it.isPlaying) it.play() else if (!music && it.isPlaying && level <= 0f) it.pause() }
    }
    override fun dispose() { loaded.values.forEach { it.dispose() }; tune?.dispose() }
}
