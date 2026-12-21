package com.goldenshine.employee

import com.goldenshine.employee.core.GsText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 17 Dec 2026: sign-in is the mobile number, resolved on the phone with no server lookup. */
class LoginEmailTest {
    @Test
    fun everySpellingOfTheSameNumberGivesOneEmail() {
        val expected = "201027455149@gs.local"
        assertEquals(expected, GsText.loginEmail("+201027455149"))
        assertEquals(expected, GsText.loginEmail("01027455149"))
        assertEquals(expected, GsText.loginEmail("201027455149"))
        assertEquals(expected, GsText.loginEmail("00201027455149"))
        assertEquals(expected, GsText.loginEmail("0102 745 5149"))
        assertEquals(expected, GsText.loginEmail("0102-745-5149"))
        assertEquals(expected, GsText.loginEmail("٠١٠٢٧٤٥٥١٤٩"))
    }

    @Test
    fun anythingThatIsNotAMobileNumberIsRefused() {
        assertNull(GsText.loginEmail(""))
        assertNull(GsText.loginEmail("   "))
        assertNull(GsText.loginEmail("1045")) // an employee code, not a number
        assertNull(GsText.loginEmail("0102745514")) // nine digits
        assertNull(GsText.loginEmail("010274551499")) // twelve digits
        assertNull(GsText.loginEmail("0202745514")) // does not start with 1
    }
}
