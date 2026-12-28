package app.hod

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.test.core.app.ApplicationProvider
import app.hod.data.Settings
import app.hod.widget.WidgetConfig
import app.hod.widget.WidgetKind
import app.hod.widget.WidgetPainter
import app.hod.widget.WidgetStyle
import app.hod.widget.Widgets
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Photographs every widget at the sizes a launcher can give it, from one cell to half a screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetSizesTest {
    private val app: HodApp get() = ApplicationProvider.getApplicationContext()
    private val settings = Settings(onboarded = true, name = "احمد")

    /** Where each size stands on the sheet: x, y, width, height. */
    private val spots = listOf(
        listOf(10, 10, 48, 48), listOf(10, 70, 57, 102), listOf(80, 10, 73, 85), listOf(80, 105, 76, 67),
        listOf(10, 190, 57, 214), listOf(80, 190, 76, 320),
        listOf(170, 10, 130, 57), listOf(170, 77, 158, 78), listOf(170, 165, 158, 102), listOf(170, 277, 158, 158), listOf(170, 445, 170, 214),
        listOf(345, 10, 338, 57), listOf(345, 77, 338, 78), listOf(345, 165, 250, 102), listOf(345, 277, 338, 130), listOf(345, 417, 338, 250),
        listOf(695, 10, 338, 420),
    )

    private fun sheet(kind: WidgetKind, habit: Long, style: WidgetStyle?, name: String) {
        val d = Demo(1_798_000_000_000, settings)
        val data = Widgets.data(d.states, settings, d.now)
        val k = 2f
        val sheet = Bitmap.createBitmap((1045 * k).toInt(), (680 * k).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, 0f, sheet.height.toFloat(), 0xFF5B7FD9.toInt(), 0xFFF2B8A0.toInt(), Shader.TileMode.CLAMP) })
        for ((x, y, w, h) in spots) {
            val p = WidgetPainter.paint(app, kind, WidgetConfig(habit, style), data, w.toFloat(), h.toFloat(), k, 24f, false, stillClock = true)
            c.drawBitmap(p.bitmap, x * k, y * k, null)
            for (z in p.zones) assertTrue("$kind ${w}x$h: a tap zone outside the widget ${z.rect}", z.rect.width() > 24 && z.rect.height() > 24 && z.rect.left < w && z.rect.right > 0 && z.rect.top < h && z.rect.bottom > 0)
            p.clock?.let { assertTrue("$kind ${w}x$h: the clock leaves the widget ${it.rect}", it.rect.left >= 0 && it.rect.right <= w && it.rect.top >= 0 && it.rect.bottom <= h) }
        }
        val dir = File(System.getProperty("hod.shots") ?: "build/shots").apply { mkdirs() }
        File(dir, "60-$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun counter() = sheet(WidgetKind.COUNTER, 1, null, "counter")
    @Test fun live() = sheet(WidgetKind.LIVE, 1, null, "live")
    @Test fun liveBuild() = sheet(WidgetKind.PILL, 3, WidgetStyle.LIGHT, "pill-build")
    @Test fun courage() = sheet(WidgetKind.COURAGE, 0, null, "courage")
    @Test fun today() = sheet(WidgetKind.TODAY, 0, null, "today")
    @Test fun journey() = sheet(WidgetKind.JOURNEY, 3, null, "journey")
    @Test fun rings() = sheet(WidgetKind.RINGS, 0, WidgetStyle.DARK, "rings")
    @Test fun week() = sheet(WidgetKind.WEEK, 3, null, "week")
    @Test fun weekQuit() = sheet(WidgetKind.WEEK, 1, WidgetStyle.VIVID, "week-quit")
    @Test fun earnedLooks() {
        sheet(WidgetKind.LIVE, 1, WidgetStyle.SUNSET, "skin-sunset")
        sheet(WidgetKind.COUNTER, 1, WidgetStyle.AURORA, "skin-aurora")
        sheet(WidgetKind.LIVE, 1, WidgetStyle.GOLD, "skin-gold")
        sheet(WidgetKind.JOURNEY, 3, WidgetStyle.STARS, "skin-stars")
    }
}
