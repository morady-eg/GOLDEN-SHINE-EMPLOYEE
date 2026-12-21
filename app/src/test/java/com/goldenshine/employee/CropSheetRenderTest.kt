package com.goldenshine.employee

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.ui.components.CropScreen
import org.junit.Rule
import org.junit.Test

/**
 * 17 Dec 2026, his report on the photo sheet: «الشكل بقى صح (دايرة + سلايدر)، بس الأزرار والسلايدر مش
 * بينفذوا». The behaviour is held by SquareJpegTest and by the graphicsLayer in CropScreen; this renders
 * the sheet itself so the shape can be looked at — dim scrim, the circle, the three tools, the track.
 */
class CropSheetRenderTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    /** A picture whose four sides are clearly different, so a turn or a flip would be visible. */
    private fun photo(): Bitmap {
        val bmp = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, 900f, 600f, Paint().apply { color = Color.rgb(118, 168, 220) })
        c.drawCircle(170f, 140f, 95f, Paint().apply { color = Color.RED })
        c.drawRect(0f, 430f, 900f, 600f, Paint().apply { color = Color.rgb(62, 140, 72) })
        c.drawRect(760f, 60f, 840f, 160f, Paint().apply { color = Color.YELLOW })
        return bmp
    }

    @Test
    fun cropSheet() {
        paparazzi.snapshot {
            CropScreen(bitmap = photo(), onCancel = {}, onSave = {})
        }
    }
}
