package app.tessera

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import app.tessera.ui.App
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Draws the main screens and saves them as pictures, so they can be checked without a device. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w800dp-h1280dp-xhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val out = File(System.getProperty("shots.dir") ?: "build/shots").apply { mkdirs() }

    private fun shot(name: String) {
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { v.draw(android.graphics.Canvas(bmp)) }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Run the main thread until [ok] holds (puzzles are made on a background thread). */
    private fun pump(ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!ok()) {
            check(System.currentTimeMillis() < end) { "timed out" }
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); Thread.sleep(20)
        }
    }

    private fun game(): Game {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("tessera", 0).edit().clear().commit()
        return Game(app)
    }

    @Test fun screens() {
        val g = game()
        rule.setContent { App(g) }
        rule.waitUntil(20_000) { g.S.p != null }
        shot("1-new-8x8")
        val p = g.S.p!!; val n = p.n
        g.setAutoX(true)
        g.tap(p.sol[0]); g.tap(p.sol[0])                       // correct animal, row 0
        val wrong = (1 * n until 2 * n).first { p.sol[1] != it % n && kotlin.math.abs(it % n - p.sol[0]) > 1 }
        g.tap(wrong); g.tap(wrong)                              // a wrong guess -> red ×
        g.dragStart(5 * n); for (x in 1 until n) g.dragOver(5 * n + x)
        rule.mainClock.advanceTimeBy(2000)
        shot("2-playing")
        g.show("menu"); shot("3-menu")
        rule.runOnUiThread { g.goDaily() }
        try { pump { g.S.p != null && g.S.mode.isDaily } }
        catch (e: Throwable) { throw AssertionError("daily: loading=${g.loading} mode=${g.S.mode} p=${g.S.p != null} view=${g.view}", e) }
        shot("4-daily")
        // solve it
        val q = g.S.p!!
        for (r in 0 until q.n) { g.tap(r * q.n + q.sol[r]); g.tap(r * q.n + q.sol[r]) }
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(1500)
        shot("5-solved")
    }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xxhdpi") fun phoneDark() {
        val g = game()
        rule.setContent { App(g) }
        pump { g.S.p != null }
        val p = g.S.p!!; val n = p.n
        g.setPiece("panda"); g.tap(p.sol[0]); g.tap(p.sol[0]); g.tap(n + 5)
        rule.mainClock.advanceTimeBy(2000)
        shot("6-phone-dark")
        g.show("menu"); shot("7-phone-menu")
    }

    /** The 512×512 icon the Play Store asks for, made from the app's own launcher icon. */
    @Test fun storeIcon() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(ctx.getColor(R.color.icon_bg))
        val fg = ctx.getDrawable(R.drawable.ic_launcher_fg)!!
        val full = (512 * 108f / 72f).toInt(); val off = (512 - full) / 2   // show the 72dp middle of the 108dp layer
        fg.setBounds(off, off, off + full, off + full); fg.draw(c)
        File(out, "play-icon-512.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
