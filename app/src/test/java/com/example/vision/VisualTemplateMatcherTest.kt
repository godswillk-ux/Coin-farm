package com.example.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VisualTemplateMatcherTest {

    private fun makeRectTemplate(w: Int, h: Int, bgArgb: Int, fgArgb: Int): PixelBuffer {
        val pixels = IntArray(w * h) { bgArgb }
        // Draw an inner pill + white icon bar
        for (y in (h / 5) until (h * 4 / 5)) {
            for (x in (w / 6) until (w * 5 / 6)) {
                pixels[y * w + x] = fgArgb
            }
        }
        // Add asymmetric inner mark so correlation is crisp
        for (y in (h / 3) until (h * 2 / 3)) {
            for (x in (w / 4) until (w / 2)) {
                pixels[y * w + x] = 0xFF111827.toInt()
            }
        }
        return PixelBuffer(w, h, pixels)
    }

    private fun stampBuffer(screen: PixelBuffer, tpl: PixelBuffer, dstX: Int, dstY: Int) {
        for (y in 0 until tpl.height) {
            val sy = dstY + y
            if (sy !in 0 until screen.height) continue
            for (x in 0 until tpl.width) {
                val sx = dstX + x
                if (sx !in 0 until screen.width) continue
                screen.argb[sy * screen.width + sx] = tpl.argb[y * tpl.width + x]
            }
        }
    }

    @Test
    fun `matches yellow button at exact placed coordinates`() {
        val matcher = VisualTemplateMatcher()
        val tplBuf = makeRectTemplate(120, 64, 0xFF5B21B6.toInt(), 0xFFFACC15.toInt())
        val prepared = matcher.prepareTemplate(
            TemplateSpec(
                id = "watch_ad",
                name = "Watch ad",
                buffer = tplBuf,
                threshold = 0.78f,
                tapAnchorX = 0.40f,
                tapAnchorY = 0.42f
            ),
            multiScale = true
        )!!

        val screen = PixelBuffer(540, 960, IntArray(540 * 960) { 0xFF1E293B.toInt() })
        val placedX = 210
        val placedY = 640
        stampBuffer(screen, tplBuf, placedX, placedY)

        val result = matcher.findBestMatch(screen, listOf(prepared))
        assertNotNull(result)
        assertEquals("watch_ad", result!!.targetId)
        assertTrue("Expected high confidence, got ${result.confidence}", result.confidence >= 0.85f)

        val expectedTapX = placedX + (120 * 0.40f).toInt()
        val expectedTapY = placedY + (64 * 0.42f).toInt()
        assertTrue("Tap X drift too high: ${result.tapX} vs $expectedTapX", abs(result.tapX - expectedTapX) <= 6)
        assertTrue("Tap Y drift too high: ${result.tapY} vs $expectedTapY", abs(result.tapY - expectedTapY) <= 6)
    }

    @Test
    fun `respects overlay exclusion rectangle`() {
        val matcher = VisualTemplateMatcher()
        val tplBuf = makeRectTemplate(100, 60, 0xFF0F172A.toInt(), 0xFFFFFFFF.toInt())
        val prepared = matcher.prepareTemplate(
            TemplateSpec(
                id = "close_x",
                name = "Close X",
                buffer = tplBuf,
                threshold = 0.75f,
                tapAnchorX = 0.5f,
                tapAnchorY = 0.5f,
                foregroundWeighted = true
            ),
            multiScale = false
        )!!

        val screen = PixelBuffer(400, 700, IntArray(400 * 700) { 0xFF090D16.toInt() })
        stampBuffer(screen, tplBuf, 80, 120)

        val exclusion = listOf(ScreenRect(60, 100, 220, 210))
        val result = matcher.findBestMatch(screen, listOf(prepared), exclusion)
        assertNull(result)
    }
}
