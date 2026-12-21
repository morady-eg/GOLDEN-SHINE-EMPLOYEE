package com.goldenshine.employee

import com.goldenshine.employee.data.SAME_PASSWORD
import com.goldenshine.employee.data.samePasswordRefusal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app refuses the password he already has before it calls the server. These pin the comparison
 * the server makes as well: the text is normalised the way every password field is, and a missing
 * old password is not treated as a match.
 */
class SamePasswordRefusalTest {
    @Test
    fun `the same text is refused with the one Arabic sentence`() {
        assertEquals(SAME_PASSWORD, samePasswordRefusal("Shine@2026", "Shine@2026"))
        assertTrue(SAME_PASSWORD.contains("مختلفة"))
    }

    @Test
    fun `spaces around either side do not let it through`() {
        assertEquals(SAME_PASSWORD, samePasswordRefusal("  Shine@2026 ", "Shine@2026  "))
    }

    @Test
    fun `arabic-indic digits are compared as the same password`() {
        assertEquals(SAME_PASSWORD, samePasswordRefusal("Shine@٢٠٢٦", "Shine@2026"))
    }

    @Test
    fun `a different password goes ahead`() {
        assertNull(samePasswordRefusal("Shine@2026", "Shine@2027"))
        assertNull(samePasswordRefusal("shine@2026", "Shine@2026"))
    }

    @Test
    fun `a case-only difference is a different password`() {
        assertNull(samePasswordRefusal("ABCDEF", "abcdef"))
    }

    @Test
    fun `no old password in hand is not a match`() {
        assertNull(samePasswordRefusal(null, "Shine@2026"))
        assertNull(samePasswordRefusal("", "Shine@2026"))
        assertNull(samePasswordRefusal("   ", "Shine@2026"))
    }
}
