package com.goldenshine.employee

import androidx.compose.ui.text.AnnotatedString
import com.goldenshine.employee.ui.design.ThousandsSeparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 23 Dec 2026 — كراش 216 في شاشة المصاريف:
 * `OffsetMapping.transformedToOriginal returned invalid mapping: 5 -> 5 is not in range of original text [0, 4]`
 * النص الأصلي «1500» (٤ حروف) بيتعرض «1,500» (٥)، والـmapping كان Identity فالمؤشر على آخر
 * المعروض كان بيرجّع ٥ للأصلي اللي طوله ٤.
 */
class ThousandsSeparatorTest {
    private fun mapped(raw: String) = ThousandsSeparator.filter(AnnotatedString(raw))

    @Test
    fun theCrashCaseFourDigitsWithASeparator() {
        val out = mapped("1500")
        assertEquals("1,500", out.text.text)
        // اللي كان بيرمي الاستثناء: آخر مكان في النص المعروض.
        assertEquals(4, out.offsetMapping.transformedToOriginal(out.text.text.length))
    }

    @Test
    fun everyOffsetOfEveryLengthStaysInRange() {
        val samples =
            listOf(
                "", "1", "12", "123", "1234", "12345", "123456", "1234567", "1500", "999999",
                "1000000", "20000", "500", "0",
            )
        for (raw in samples) {
            val out = mapped(raw)
            val original = raw.length
            val transformed = out.text.text.length
            for (o in 0..original) {
                val t = out.offsetMapping.originalToTransformed(o)
                assertTrue(
                    "originalToTransformed($o) of «$raw» gave $t, outside 0..$transformed",
                    t in 0..transformed,
                )
            }
            for (t in 0..transformed) {
                val o = out.offsetMapping.transformedToOriginal(t)
                assertTrue(
                    "transformedToOriginal($t) of «$raw» gave $o, outside 0..$original",
                    o in 0..original,
                )
            }
        }
    }

    @Test
    fun theMappingIsMonotonicAndRoundTripsTheCursor() {
        for (raw in listOf("1500", "123456", "1234567", "999999")) {
            val out = mapped(raw)
            var previous = -1
            for (o in 0..raw.length) {
                val t = out.offsetMapping.originalToTransformed(o)
                assertTrue("mapping not monotonic for «$raw» at $o", t >= previous)
                previous = t
                // الرجوع من نفس المكان لازم يوصل لنفس الحرف أو أقرب مكان صحيح بعده.
                val back = out.offsetMapping.transformedToOriginal(t)
                assertTrue("round trip for «$raw» at $o gave $back", back in 0..raw.length)
                assertEquals("round trip for «$raw» at $o", o, back)
            }
        }
    }

    @Test
    fun groupingMatchesTheDigits() {
        assertEquals("1,500", mapped("1500").text.text)
        assertEquals("1,500,000", mapped("1500000").text.text)
        assertEquals("999", mapped("999").text.text)
        assertEquals("1,000", mapped("1000").text.text)
    }

    @Test
    fun aNonDigitTextIsLeftAloneWithAnIdentityMapping() {
        val out = mapped("1a2")
        assertEquals("1a2", out.text.text)
        assertEquals(3, out.offsetMapping.transformedToOriginal(3))
        assertEquals(0, out.offsetMapping.transformedToOriginal(0))
    }
}
