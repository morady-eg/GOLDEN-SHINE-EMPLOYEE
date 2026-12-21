package com.goldenshine.employee

import com.goldenshine.employee.core.GsText
import org.junit.Assert.assertEquals
import org.junit.Test

class GsTextTest {
    @Test
    fun `a local mobile number becomes the server email`() {
        // 0… becomes 2…, so 01001234567 and 201001234567 reach the same account.
        assertEquals("201001234567@gs.local", GsText.phoneToEmail("01001234567"))
        assertEquals("201001234567@gs.local", GsText.phoneToEmail("+201001234567"))
        assertEquals("201001234567@gs.local", GsText.phoneToEmail("00201001234567"))
        assertEquals("201001234567@gs.local", GsText.phoneToEmail("201001234567"))
    }

    @Test
    fun `arabic digits are converted`() {
        assertEquals("01001234567", GsText.latinDigits("٠١٠٠١٢٣٤٥٦٧"))
        assertEquals("201001234567@gs.local", GsText.phoneToEmail("٠١٠٠١٢٣٤٥٦٧"))
    }

    @Test
    fun `the employee never reads the operations manager's real name`() {
        // 17 Dec 2026, his note: the profile row, and any server text that carries the name, print
        // «مدير النظام» instead of the person. Display only — the stored value is untouched.
        assertEquals("مدير النظام", GsText.shownManagerName("أحمد محمود"))
        assertEquals("مدير النظام", GsText.shownManagerName(""))
        assertEquals("مدير النظام", GsText.shownManagerName(null))
        assertEquals("تم اعتماد الطلب من مدير النظام", GsText.managerSafe("تم اعتماد الطلب من أحمد محمود", "أحمد محمود"))
        assertEquals("تم اعتماد الطلب", GsText.managerSafe("تم اعتماد الطلب", ""))
        assertEquals("", GsText.managerSafe("", "أحمد محمود"))
    }
}
