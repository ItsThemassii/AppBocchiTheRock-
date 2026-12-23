package com.bocchifan.app

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.bocchifan.app.game.BocchiMood
import com.bocchifan.app.game.drawBocchi
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Dibuja a las cuatro integrantes en cada emoción (screenshots/bocchi), en láminas y como animación. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BocchiDrawingTest {
    private val members = listOf("bocchi", "nijika", "ryo", "kita")

    /** Lámina de emociones (columnas) por integrantes (filas). */
    private fun sheet(cell: Int, rows: List<String>, moods: List<BocchiMood>, t: Float): Bitmap {
        val image = ImageBitmap(cell * moods.size, cell * rows.size)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
            drawRect(Color(0xFFFFF6EE))
        }
        rows.forEachIndexed { r, member ->
            moods.forEachIndexed { c, mood ->
                val one = ImageBitmap(cell, cell)
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(one), Size(cell.toFloat(), cell.toFloat())) { drawBocchi(mood, t, member) }
                Canvas(image).drawImage(one, androidx.compose.ui.geometry.Offset(c * cell.toFloat(), r * cell.toFloat()), androidx.compose.ui.graphics.Paint())
            }
        }
        return image.asAndroidBitmap()
    }

    private fun save(b: Bitmap, name: String) {
        val dir = File("screenshots/bocchi").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun everyMemberAndMoodMoves() {
        val moods = BocchiMood.entries.toList()
        val a = sheet(400, members, moods, 0.7f)
        val b = sheet(400, members, moods, 1.05f)
        save(a, "lamina_a")
        save(b, "lamina_b")
        for (r in members.indices) for (c in moods.indices) {
            var changed = 0
            for (x in 0 until 400 step 4) if (a.getPixel(c * 400 + x, r * 400 + 260) != b.getPixel(c * 400 + x, r * 400 + 260)) changed++
            assertTrue("${members[r]} ${moods[c]} se mueve", changed > 0)
        }
    }

    @Test
    fun frames() {
        // 4 s a 20 cuadros por segundo; con ffmpeg se convierten en una animación.
        if (System.getenv("BOCCHI_FRAMES") == null) return
        repeat(84) { i -> save(sheet(240, members, BocchiMood.entries.toList(), i / 20f), "anim_%02d".format(i)) }
    }
}
