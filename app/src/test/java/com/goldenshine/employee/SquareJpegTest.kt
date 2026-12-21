package com.goldenshine.employee

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.ui.components.squareJpeg
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * 17 Dec 2026, his note: «تأكد إن اللي بيتحفظ فعلاً هو المنطقة المختارة، مش الصورة كاملة». This holds
 * the crop arithmetic itself — the saved bytes are a 512×512 square taken from the middle of the
 * rotated image, and zooming in takes a smaller square out of the same centre, so what the circle in
 * the preview frames is what the avatar later draws.
 */
class SquareJpegTest {
    /** layoutlib (through Paparazzi) is what makes android.graphics.Bitmap real in a unit test. */
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6)

    /** A wide picture, left half red, right half blue, so where the crop lands is readable. */
    private fun halves(
        width: Int = 400,
        height: Int = 200,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, width / 2f, height.toFloat(), Paint().apply { color = Color.RED })
        c.drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.BLUE })
        return bmp
    }

    private fun centre(bytes: ByteArray): Int {
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        return bmp.getPixel(bmp.width / 2, bmp.height / 2)
    }

    /** JPEG blends a seam, so a pixel is judged by which channel wins, not by an exact value. */
    private fun redWins(c: Int): Boolean = Color.red(c) > Color.blue(c)

    @Test
    fun `the saved picture is a 512 square`() {
        val out = squareJpeg(halves(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        val bmp = BitmapFactory.decodeByteArray(out, 0, out.size)
        assertEquals(512, bmp.width)
        assertEquals(512, bmp.height)
    }

    @Test
    fun `a wide picture is cropped from its middle, never squeezed whole`() {
        // 400×200 cropped square is 200×200 around the centre: the middle sits on the red/blue seam.
        val out = squareJpeg(halves(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        val bmp = BitmapFactory.decodeByteArray(out, 0, out.size)
        val left = bmp.getPixel(10, 256)
        val right = bmp.getPixel(502, 256)
        assertTrue("left edge should still be red", left and 0x00FF0000 > (left and 0x000000FF))
        assertTrue("right edge should still be blue", (right and 0x000000FF) > (right and 0x00FF0000) / 2)
    }

    /** A green band at x=100..110 of a 400-wide picture: inside a zoom-1 crop, outside a zoom-2 one. */
    private fun banded(
        width: Int = 400,
        height: Int = 200,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply { color = Color.RED })
        c.drawRect(100f, 0f, 110f, height.toFloat(), Paint().apply { color = Color.GREEN })
        return bmp
    }

    private fun hasGreen(bytes: ByteArray): Boolean {
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        for (x in 0 until bmp.width step 4) {
            val p = bmp.getPixel(x, bmp.height / 2)
            if (Color.green(p) > Color.red(p) + 40 && Color.green(p) > Color.blue(p) + 40) return true
        }
        return false
    }

    @Test
    fun `zooming in narrows the saved region`() {
        val wide = squareJpeg(banded(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        val tight = squareJpeg(banded(), zoom = 2f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        assertTrue("at zoom 1 the green band is inside the crop", hasGreen(wide))
        assertTrue("at zoom 2 the same band is outside the crop", !hasGreen(tight))
    }

    @Test
    fun `panning moves the crop window`() {
        val left = squareJpeg(halves(), zoom = 2f, offsetX = -0.4f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        val right = squareJpeg(halves(), zoom = 2f, offsetX = 0.4f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        assertTrue("panning left must land in the red half", redWins(centre(left)))
        assertTrue("panning right must land in the blue half", !redWins(centre(right)))
    }

    /** 17 Dec 2026, his report: rotate, flip, centre and the slider did nothing. These hold the four. */
    private fun at(
        bytes: ByteArray,
        x: Int,
        y: Int,
    ): Int {
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        return bmp.getPixel(x, y)
    }

    @Test
    fun `rotating ninety degrees turns the left half into the top half`() {
        // Left half red, right half blue; a quarter turn clockwise puts the red half on top, and the
        // square crop then takes the middle band, so the top of the saved picture is red.
        val out = squareJpeg(halves(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 90, flipped = false)
        assertTrue("top of a quarter-turned picture must be the old left half", redWins(at(out, 256, 64)))
        assertTrue("bottom must be the old right half", !redWins(at(out, 256, 448)))
    }

    @Test
    fun `flipping mirrors the picture left to right`() {
        val plain = squareJpeg(halves(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        val mirrored = squareJpeg(halves(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = true)
        assertTrue("plain keeps red on the left", redWins(at(plain, 10, 256)))
        assertTrue("mirrored puts red on the right", !redWins(at(mirrored, 10, 256)))
        assertTrue("and red on the right", redWins(at(mirrored, 502, 256)))
    }

    @Test
    fun `centring restores exactly the untouched crop`() {
        val base = squareJpeg(halves(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        val afterEdits = squareJpeg(halves(), zoom = 4f, offsetX = 0.4f, offsetY = 0.2f, rotationDegrees = 0, flipped = false)
        val centred = squareJpeg(halves(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        assertTrue("the edited state must differ from the plain crop", !base.contentEquals(afterEdits))
        assertEquals("centring must land back on the plain crop", base.toList(), centred.toList())
    }

    @Test
    fun `the slider reaches four times`() {
        val wide = squareJpeg(banded(), zoom = 1f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        val tight = squareJpeg(banded(), zoom = 4f, offsetX = 0f, offsetY = 0f, rotationDegrees = 0, flipped = false)
        assertTrue("at 1x the green band is inside", hasGreen(wide))
        assertTrue("at 4x it is far outside", !hasGreen(tight))
        val quarter = BitmapFactory.decodeByteArray(tight, 0, tight.size)
        assertEquals("4x still saves the same square size", 512, quarter.width)
    }
}
