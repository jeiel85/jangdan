package com.jeiel85.jangdan

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.jeiel85.jangdan.core.Side
import com.jeiel85.jangdan.core.Trick
import com.jeiel85.jangdan.view.Bare
import com.jeiel85.jangdan.view.Game
import com.jeiel85.jangdan.view.Over
import java.util.zip.Deflater

private val SIZE = (System.getenv("SIZE") ?: "540x1200").split("x").map { it.toInt() }
private val WIDE = SIZE[0]
private val TALL = SIZE[1]

/**
 * No words: the game in a window. "film <folder> <seed> <from> <until> <every> [round]": the game plays itself without a window,
 * and what is seen between two moments (in seconds) is saved every so many seconds, 540x1200 each (or as large as SIZE=1080x1920 in the environment says). With a round (1, 2, ...), the moments count from its beginning, and somebody joined after each before; with 0, somebody plays for the first time, does what is asked, and then nothing.
 * "pages <folder>": every screen once, as after some runs.
 * "monkey <seed> <minutes>": everything is pressed at random, to see whether something breaks (Monkey.kt).
 */
fun main(args: Array<String>) {
    val config = Lwjgl3ApplicationConfiguration(); config.setTitle("장단")
    if (args.isEmpty()) { config.setWindowedMode(486, 1080); config.setForegroundFPS(60); Lwjgl3Application(Game(Bare("desktop", false)), config); return }
    config.setInitialVisible(false); config.setWindowedMode(270, 600); config.disableAudio(true)
    if (args[0] == "monkey") monkey(args[1].toInt(), args[2].toFloat(), "3;48700;7;9;99999;1,0,2,1,0;1,1,0,0,0,0;1;4,2,1,0,3,3,0,2,1,0,2,5;63", WIDE, TALL, config) else if (args[0] == "pages") pages(args[1], config) else film(args[1], args[2].toInt(), args[3].toFloat(), args[4].toFloat(), args[5].toFloat(), args.getOrNull(6)?.toInt() ?: 1, config)
}
/** Learns the first thing offered. */
private class Pupil(private val game: Game) { private var held = 0f; fun step(dt: Float) { if (game.over == Over.JOIN) { held += dt; if (held > 1.6f) { held = 0f; game.ui.places.split("|").firstOrNull { it.startsWith("놀이패 ") }?.let { game.ui.tap(it.substringBefore(":")) } } } else held = 0f } }
private fun shoot(buffer: FrameBuffer, path: String) { buffer.begin(); val p = Pixmap.createFromFrameBuffer(0, 0, WIDE, TALL); buffer.end(); PixmapIO.writePNG(FileHandle(path), p, Deflater.BEST_SPEED, true); p.dispose() }

private fun film(out: String, seed: Int, from: Float, until: Float, every: Float, round: Int, config: Lwjgl3ApplicationConfiguration) {
    val game = Game(Bare()).also { it.seed = seed; it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL; it.auto = round > 0 }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            game.start(); val b = game.stage!!; val run = b.run; if (round > 1) { repeat(minOf(round - 1, 12)) { run.offers().firstOrNull()?.let(run::add) }; run.skip(round); b.fresh() }
            val pupil = Pupil(game); val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0; var next = from; var t = 0f; var asked = 0f
            while (t < until) { pupil.step(1f / 60); val s = b.asks; if (s != null) { asked += 1f / 60; if (asked > .9f) { asked = 0f; if (s != Side.RIGHT) b.touch(1f, 0L); if (s != Side.LEFT) b.touch(9f, 0L) } } else asked = 0f; buffer.begin(); game.render(); buffer.end(); if (t >= next) { next += every; shoot(buffer, "$out/%03d.png".format(n++)) }; t += 1f / 60 }
            println("$n pictures, round ${run.round}, ${run.phase}, row ${run.row}, light ${run.light}, score ${run.score}, coins ${run.coins}, tricks ${Trick.entries.filter { run[it] > 0 }}"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}

private fun pages(out: String, config: Lwjgl3ApplicationConfiguration) {
    val host = Bare("0.3.0").also { it.write("save", "3;48700;7;9;314;1,0,2,1,0;1,1,0,0,0,0;1;4,2,1,0,3,3,0,2,1,0,2,5;63"); it.write("goals", "1;1,1,1,1,1,0,1,0,0" + ",0".repeat(21) + ";5,7,8;14,1,22") }
    val game = Game(host).also { it.tick = 1f / 60; it.wide = WIDE; it.tall = TALL; it.seed = 11; it.auto = true }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun render() {
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, WIDE, TALL, false); var n = 0
            fun wait(s: Float) { var t = 0f; while (t < s) { buffer.begin(); game.render(); buffer.end(); t += 1f / 60 } }
            fun shot(name: String, after: Float = 1f) { wait(after); shoot(buffer, "$out/%02d-$name.png".format(n++)) }
            shot("logo", .7f); wait(3.4f); shot("title"); game.show(Over.SHOP); shot("gear", .3f); game.ui.tap("장구"); shot("drums", .3f)
            for (o in listOf(Over.GOALS, Over.BOOK, Over.SETTINGS, Over.HOW, Over.CREDITS, Over.WIPE)) { game.show(o); shot(o.name.lowercase(), .3f) }
            game.show(Over.NONE); wait(.1f); game.ui.tap("게임 시작"); wait(6f); game.show(Over.PAUSE); shot("pause", .3f); game.show(Over.NONE)
            val run = game.stage!!.run; var t = 0f; while (game.over != Over.JOIN && !run.lost && t < 60f) { wait(.25f); t += .25f }; shot("join", .9f)
            // (Now nobody drums.)
            game.ui.places.split("|").firstOrNull { it.startsWith("놀이패 ") }?.let { game.ui.tap(it.substringBefore(":")) }; game.idle(); t = 0f; while (game.over != Over.LOST && t < 90f) { if (game.over == Over.JOIN) game.ui.places.split("|").first { it.startsWith("놀이패 ") }.let { game.ui.tap(it.substringBefore(":")) }; wait(.25f); t += .25f }
            shot("lost", .9f); game.ui.tap("끝내기"); shot("result", 1.6f); println("$n pages"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}
