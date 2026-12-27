package com.jeiel85.jangdan.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.edit
import com.jeiel85.jangdan.core.Best
import com.jeiel85.jangdan.core.Breaks
import com.jeiel85.jangdan.core.JANGDAN
import com.jeiel85.jangdan.shop.NoAds
import com.jeiel85.jangdan.shop.PlayAds
import com.jeiel85.jangdan.shop.PlayShop

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    private lateinit var best: Best
    private lateinit var shop: PlayShop
    private val kept by lazy { getSharedPreferences("play", Context.MODE_PRIVATE) }
    private var resumed = false
    private var focused = false
    private var asked = false
    /** Whether the game is in front: resumed, and its window the one that is touched (not under the notification shade, a system dialog or an ad). */
    private var awake by mutableStateOf(false)
    /** In a build that can be debugged, what happens is also written to the log (tag "jangdan"), for tools/play.py: the yard is a picture that never stands still. */
    private val tell: ((String) -> Unit)? by lazy { if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) { words: String -> Log.d("jangdan", words); Unit } else null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        best = Best(kept.getString("best", "").orEmpty())
        shop = PlayShop(this, kept, tell)
        // (It is night throughout: the marks of the system's bars are light, whatever the phone's own theme is.)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        // (A debug build can be started in the yard, for tools/play.py, with a piece of the rhythm chosen lying ready until the drum is struck: --ez waits true; and without ads, so that none comes between its touches:
        // --ez ads false; or with a full-screen ad due after the very first piece, to see one: --ez eager true.)
        val waits = tell != null && intent.getBooleanExtra("waits", false)
        val ads = if (tell != null && !intent.getBooleanExtra("ads", true)) NoAds else PlayAds(this, { shop.free }, if (tell != null && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell)
        val taste = Taste(kept.getBoolean("sound", true), kept.getBoolean("feel", true)) { name, on -> kept.edit { putBoolean(name, on) } }
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            sound.on = taste.sound
            MaterialTheme(lightColorScheme(primary = RED, onPrimary = Color.White, surface = PANEL, onSurface = INK)) {
                App(
                    best, sound, taste, shop, ads, save = { kept.edit { putString("best", best.log) } }, buy = { shop.buy(this) }, version = version,
                    which = kept.getInt("which", 0).coerceIn(JANGDAN.indices), chose = { kept.edit { putInt("which", it) } }, awake = awake, first = if (waits) Screen.Play else Screen.Logo, tell = tell,
                )
            }
        }
    }
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); resumed = true; awake = focused; if (asked) shop.ask(); asked = true }
    override fun onPause() { resumed = false; awake = false; super.onPause() }
    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); focused = hasFocus; awake = resumed && focused }
    override fun onDestroy() { shop.close(); sound.release(); super.onDestroy() }
}
